$ErrorActionPreference = 'Stop'
$portable = $env:YURILYRIC_UPDATE_PORTABLE -eq 'true'
$homePath = [IO.Path]::GetFullPath($env:YURILYRIC_UPDATE_HOME)
$stage = [IO.Path]::GetFullPath($env:YURILYRIC_UPDATE_STAGE)
$stageParent = if ($portable) { $homePath } else { [IO.Path]::GetFullPath([IO.Path]::GetTempPath()) }
if ((Split-Path -Parent $stage).TrimEnd('\') -ne $stageParent.TrimEnd('\') -or
    (Split-Path -Leaf $stage) -notmatch '^\.?yurilyric-update-[0-9]+$') {
    throw 'Invalid update staging directory.'
}
$launcher = Join-Path $homePath 'YuriLyric.exe'
$canClean = $true

try {
    # The old process must release its bundled JVM and close its playback state first.
    $player = Get-Process -Id ([int]$env:YURILYRIC_UPDATE_PARENT) -ErrorAction SilentlyContinue
    if ($player -and !$player.WaitForExit(60000)) { throw 'Player did not exit.' }

    if (!$portable) {
        $msiexec = Join-Path $env:SystemRoot 'System32\msiexec.exe'
        $msiArguments = '/i "' + $env:YURILYRIC_UPDATE_PACKAGE + '" /norestart'
        $installer = Start-Process -FilePath $msiexec -ArgumentList $msiArguments -PassThru -Wait
        if ($installer.ExitCode -notin @(0, 1602, 1641, 3010)) { throw "Windows Installer exited with $($installer.ExitCode)." }
        return
    }

    $source = Join-Path $stage 'YuriLyric'
    $backup = New-Item -ItemType Directory -Path (Join-Path $stage 'backup')
    $moved = @()
    $installed = @()
    try {
        foreach ($name in @('YuriLyric.exe', 'app', 'runtime', '.yurilyric-portable')) {
            $target = Join-Path $homePath $name
            Move-Item -LiteralPath $target -Destination $backup.FullName -Force
            $moved += $name
            Move-Item -LiteralPath (Join-Path $source $name) -Destination $target -Force
            $installed += $name
        }
        Start-Process -FilePath $launcher -WorkingDirectory $homePath
    } catch {
        $canClean = $false
        foreach ($name in $installed) {
            Move-Item -LiteralPath (Join-Path $homePath $name) -Destination $source -Force
        }
        foreach ($name in $moved) {
            Move-Item -LiteralPath (Join-Path $backup.FullName $name) -Destination $homePath -Force
        }
        $canClean = $true
        throw
    }
} catch {
    Add-Type -AssemblyName System.Windows.Forms
    $message = '无法安装 YuriLyric 更新。请重新打开播放器后重试。'
    if (!$canClean) { $message += [Environment]::NewLine + "旧版本文件保留在 $stage。" }
    [void][System.Windows.Forms.MessageBox]::Show($message, 'YuriLyric')
} finally {
    if ($canClean) { Remove-Item -LiteralPath $stage -Recurse -Force -ErrorAction SilentlyContinue }
}
