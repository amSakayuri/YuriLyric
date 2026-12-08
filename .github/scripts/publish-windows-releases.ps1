$ErrorActionPreference = 'Stop'
[Console]::OutputEncoding = [Text.UTF8Encoding]::new($false)

function Invoke-CheckedCommand($executable) {
    & $executable @args
    if ($LASTEXITCODE -ne 0) {
        throw "$executable failed with exit code $LASTEXITCODE."
    }
}

function Get-PushedCommits($before, $after) {
    # The last local version before automated releases was 1.2.0.
    $baseline = 'e87e77118cc2ae854b582f85099182ca8397dc99'
    $mainHistory = @(Invoke-CheckedCommand git rev-list --first-parent $after)
    if ($baseline -notin $mainHistory -or $before -notin $mainHistory) {
        throw 'Release numbering requires an append-only first-parent history on main.'
    }

    $baselineCount = [int](Invoke-CheckedCommand git rev-list --count $baseline)
    $patch = [int](Invoke-CheckedCommand git rev-list --count $before) - $baselineCount
    if ($patch -lt 0) {
        throw 'The push starts before the release baseline.'
    }

    # Number each merge's new ancestors relative to its first parent so later pushes and re-runs agree.
    $parent = $before
    foreach ($mainCommit in (Invoke-CheckedCommand git rev-list --first-parent --reverse "$before..$after")) {
        foreach ($sha in (Invoke-CheckedCommand git rev-list --topo-order --reverse "$parent..$mainCommit")) {
            $patch++
            if ($patch -gt 65535) {
                throw 'The Windows Installer build number has reached its limit. Advance the release series.'
            }
            [pscustomobject]@{ Sha = $sha; Version = [version]"1.2.$patch" }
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

function Build-WindowsPackages($worktree, $version) {
    $buildFile = Join-Path $worktree 'desktopApp/build.gradle.kts'
    $buildScript = [IO.File]::ReadAllText($buildFile)
    $versionDeclaration = [regex]'(?m)^val appVersion = "[0-9]+\.[0-9]+\.[0-9]+"(?=\r?$)'
    if ($versionDeclaration.Matches($buildScript).Count -ne 1) {
        throw 'Expected a single appVersion declaration in desktopApp/build.gradle.kts.'
    }
    [IO.File]::WriteAllText($buildFile, $versionDeclaration.Replace($buildScript, "val appVersion = `"$version`""))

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
            Build-WindowsPackages $worktree $commit.Version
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
