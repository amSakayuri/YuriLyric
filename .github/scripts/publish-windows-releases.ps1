$ErrorActionPreference = 'Stop'
[Console]::OutputEncoding = [Text.UTF8Encoding]::new($false)

function Invoke-CheckedCommand($executable) {
    & $executable @args
    if ($LASTEXITCODE -ne 0) {
        throw "$executable failed with exit code $LASTEXITCODE."
    }
}

function Get-CommitVersion($sha) {
    $script = Invoke-CheckedCommand git show "${sha}:desktopApp/build.gradle.kts"
    $declarations = @($script | Where-Object { $_ -cmatch '^\s*val\s+appVersion\b' })
    if ($declarations.Count -ne 1 -or
        $declarations[0] -cnotmatch '^\s*val\s+appVersion\s*=\s*"([0-9]+\.[0-9]+\.[0-9]+)"\s*$') {
        throw "$sha must declare exactly one literal appVersion in desktopApp/build.gradle.kts (e.g. 1.3.4)."
    }
    $value = $Matches[1]
    $version = $value -as [version]
    if (!$version -or $version.ToString() -cne $value -or
        $version.Major -gt 255 -or $version.Minor -gt 255 -or $version.Build -gt 65535) {
        throw "Invalid Windows package version '$value' in $sha. Use canonical major.minor.patch up to 255.255.65535."
    }
    return $version
}

function Get-PushedCommits($before, $after) {
    if ($before -notin (Invoke-CheckedCommand git rev-list --first-parent $after)) {
        throw 'Release publishing requires an append-only first-parent history on main.'
    }
    # Validate the entire push in release order before creating any tags or drafts.
    $previous = Get-CommitVersion $before
    $parent = $before
    foreach ($mainCommit in (Invoke-CheckedCommand git rev-list --first-parent --reverse "$before..$after")) {
        foreach ($sha in (Invoke-CheckedCommand git rev-list --topo-order --reverse "$parent..$mainCommit")) {
            $version = Get-CommitVersion $sha
            if ($version -le $previous) {
                throw "Commit $sha declares appVersion $version. Each commit must increase appVersion above $previous."
            }
            [pscustomobject]@{ Sha = $sha; Version = $version }
            $previous = $version
        }
        $parent = $mainCommit
    }
}

function Get-ReleaseTagCommit($tag) {
    $ref = "refs/tags/$tag"
    $refs = @(Invoke-CheckedCommand git ls-remote --tags origin $ref "$ref^{}")
    # Prefer the peeled commit if this is an annotated tag.
    foreach ($entry in $refs) {
        if ($entry.EndsWith("`t$ref^{}")) { return ($entry -split "`t")[0] }
    }
    if ($refs.Count -gt 0) { return ($refs[0] -split "`t")[0] }
}

function Build-WindowsPackages($worktree) {
    Push-Location -LiteralPath $worktree
    try {
        Invoke-CheckedCommand .\gradlew.bat check :desktopApp:packageWindows | Out-Host
    } finally {
        Pop-Location
    }
}

function Publish-CommitRelease($repository, $commit) {
    $tag = "v$($commit.Version)"
    $endpoint = "repos/$repository/releases"
    $pagesJson = (Invoke-CheckedCommand gh api --paginate --slurp "${endpoint}?per_page=100") -join "`n"
    $releasePages = ConvertFrom-Json "{`"pages`":$pagesJson}"
    $releases = @($releasePages.pages | ForEach-Object { $_ })
    $release = $releases | Where-Object { $_.tag_name -ceq $tag } | Select-Object -First 1
    $tagCommit = Get-ReleaseTagCommit $tag
    if (($tagCommit -and $tagCommit -ne $commit.Sha) -or
        ($release -and !$tagCommit -and (!$release.draft -or $release.target_commitish -ne $commit.Sha))) {
        throw "$tag is already associated with another commit or has no published tag."
    }

    $assetPaths = @(
        "desktopApp/build/compose/binaries/main/msi/YuriLyric-$($commit.Version).msi"
        "desktopApp/build/compose/binaries/main/portable/YuriLyric-$($commit.Version)-windows-x64.zip"
    )
    $uploadedNames = @($release.assets | Where-Object { $_.state -eq 'uploaded' } | ForEach-Object { $_.name })
    $missingPaths = @($assetPaths | Where-Object { (Split-Path -Leaf $_) -cnotin $uploadedNames })
    if ($release -and !$release.draft) {
        if ($missingPaths.Count -gt 0 -or $release.prerelease) {
            throw "$tag already exists as an incomplete or pre-release version."
        }
        Write-Host "$tag is already published for $($commit.Sha)."
        return
    }

    if ($missingPaths.Count -gt 0) {
        $temporaryRoot = if ($env:RUNNER_TEMP) { $env:RUNNER_TEMP } else { [IO.Path]::GetTempPath() }
        $temporaryPath = Join-Path $temporaryRoot "release-$([guid]::NewGuid().ToString('N'))"
        New-Item -ItemType Directory -Path $temporaryPath | Out-Null
        $worktree = Join-Path $temporaryPath 'source'
        $notesFile = Join-Path $temporaryPath 'release-notes.txt'
        try {
            Invoke-CheckedCommand git worktree add --detach $worktree $commit.Sha | Out-Host
            Build-WindowsPackages $worktree
            $assets = @(foreach ($path in $missingPaths) {
                $asset = Join-Path $worktree $path
                if (!(Test-Path -LiteralPath $asset -PathType Leaf)) { throw "Missing release asset $asset." }
                $asset
            })

            if (!$release) {
                $notes = (Invoke-CheckedCommand git -c i18n.logOutputEncoding=UTF-8 show -s '--format=format:%B' $commit.Sha) -join "`n"
                [IO.File]::WriteAllText($notesFile, $notes)
                $release = (Invoke-CheckedCommand gh api --method POST $endpoint `
                    -f "tag_name=$tag" -f "target_commitish=$($commit.Sha)" -f "name=YuriLyric $($commit.Version)" `
                    -F "body=@$notesFile" -F 'draft=true') -join "`n" | ConvertFrom-Json
            }
            Invoke-CheckedCommand gh release upload $tag @assets --repo $repository --clobber | Out-Host
            $release = (Invoke-CheckedCommand gh api "$endpoint/$($release.id)") -join "`n" | ConvertFrom-Json
            $uploadedNames = @($release.assets | Where-Object { $_.state -eq 'uploaded' } | ForEach-Object { $_.name })
            foreach ($path in $assetPaths) {
                if ((Split-Path -Leaf $path) -cnotin $uploadedNames) { throw "$tag is missing the uploaded asset for $path." }
            }
        } finally {
            try {
                if (Test-Path -LiteralPath (Join-Path $worktree '.git') -PathType Leaf) {
                    Invoke-CheckedCommand git -c core.longpaths=true worktree remove --force $worktree | Out-Host
                }
                if (Test-Path -LiteralPath $notesFile) { Remove-Item -LiteralPath $notesFile }
                if (!(Get-ChildItem -LiteralPath $temporaryPath -Force)) { Remove-Item -LiteralPath $temporaryPath }
            } catch {
                Write-Warning "Could not clean up the build directory for $tag`: $($_.Exception.Message)"
            }
        }
    }

    # A delayed or re-run push must not move Latest back to an older version.
    $makeLatest = 'true'
    foreach ($published in $releases) {
        if (!$published.draft -and !$published.prerelease -and $published.tag_name -cmatch '^v(\d+\.\d+\.\d+)$' -and
            [version]$Matches[1] -gt $commit.Version) {
            $makeLatest = 'false'
            break
        }
    }
    Invoke-CheckedCommand gh api --method PATCH "$endpoint/$($release.id)" `
        -F 'draft=false' -F 'prerelease=false' -f "make_latest=$makeLatest" --jq '.html_url' | Out-Host
}

$push = Get-Content -LiteralPath $env:GITHUB_EVENT_PATH -Raw | ConvertFrom-Json
if ($push.forced) { throw 'Forced pushes to main cannot publish Windows releases.' }
$commits = @(Get-PushedCommits $push.before $push.after)
$failedCommits = foreach ($commit in $commits) {
    try {
        Write-Host "Processing v$($commit.Version) for $($commit.Sha)."
        Publish-CommitRelease $env:GITHUB_REPOSITORY $commit
    } catch {
        Write-Warning "$($commit.Sha): $($_.Exception.Message)"
        $commit.Sha
    }
}
if ($failedCommits) { throw "Failed to release commits: $($failedCommits -join ', ')" }
