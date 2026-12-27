param(
    [Parameter(Mandatory)] [string] $Msi,
    [Parameter(Mandatory)] [string] $Version,
    [Parameter(Mandatory)] [string] $Work
)

$ErrorActionPreference = 'Stop'
$Scripts = $PSScriptRoot
$Out = Join-Path $Work 'out'
$Repository = Join-Path $Work 'main-repo'
$Report = Join-Path $Out 'report.json'
$ShimFolder = Join-Path $env:USERPROFILE '.taxilane\bin'
$GitBash = Join-Path $env:ProgramFiles 'Git\bin\bash.exe'
$Failures = 0

function Get-SessionPath {
    $machine = [Environment]::GetEnvironmentVariable('Path', 'Machine')
    $user = [Environment]::GetEnvironmentVariable('Path', 'User')
    (@($machine, $user) | Where-Object { $_ }) -join ';'
}

function Start-WithSessionPath([string] $FilePath, [string[]] $Arguments, [hashtable] $Variables, [string] $Folder) {
    $info = [System.Diagnostics.ProcessStartInfo]::new($FilePath)
    foreach ($argument in $Arguments) { $info.ArgumentList.Add($argument) }
    $info.UseShellExecute = $false
    $info.RedirectStandardOutput = $true
    $info.RedirectStandardInput = $true
    $info.WorkingDirectory = $Folder
    $info.Environment['PATH'] = Get-SessionPath
    foreach ($name in $Variables.Keys) { $info.Environment[$name] = $Variables[$name] }
    $process = [System.Diagnostics.Process]::Start($info)
    $process.StandardInput.Close()
    $output = $process.StandardOutput.ReadToEnd()
    $process.WaitForExit()
    [pscustomobject]@{ ExitCode = $process.ExitCode; Output = $output }
}

function Invoke-Check([string] $Check, [string[]] $Arguments) {
    $converted = @($Arguments | ForEach-Object { $_ -replace '\\', '/' })
    & bash ((Join-Path $Scripts $Check) -replace '\\', '/') @converted | Out-Host
    if ($LASTEXITCODE -ne 0) { throw "$Check failed." }
}

function Expect-Report($Actual, $Expected, [string] $Name) {
    if ("$Actual" -eq "$Expected") {
        Write-Host "ok: $Name = $Expected"
    } else {
        Write-Host "::error::Smoke test report: $Name is '$Actual', expected '$Expected'."
        $script:Failures++
    }
}

function Copy-Logs {
    $logs = Join-Path $env:USERPROFILE '.taxilane\logs'
    if (Test-Path $logs) { Copy-Item $logs (Join-Path $Out 'app-logs') -Recurse -Force }
}

function Start-SmokeTestMode([string] $Executable, [string] $SampleRepository, [string] $ReportPath) {
    & bash (Join-Path $Scripts 'prepare-repository.sh') ($SampleRepository -replace '\\', '/') | Out-Host
    if ($LASTEXITCODE -ne 0) { throw 'Preparing the sample repository failed.' }

    Write-Host 'Starting the app with the PATH a new session reads from the registry.'
    $run = Start-WithSessionPath $Executable @() @{
        TAXILANE_SMOKE_TEST_REPORT = $ReportPath
        TAXILANE_SMOKE_TEST_REPOSITORY = $SampleRepository
        TAXILANE_SMOKE_TEST_LOCAL_FILES = '.env.local'
    } $Work
    Write-Host "The app exited with $($run.ExitCode)."
    if (-not (Test-Path $ReportPath)) { throw "The app exited without writing $ReportPath." }
    Get-Content $ReportPath | Out-Host
    Get-Content $ReportPath -Raw | ConvertFrom-Json
}

function Complete-Report($Result) {
    foreach ($step in $Result.steps | Where-Object { $_.status -eq 'failed' }) {
        Write-Host "::error::Step $($step.name) failed: $($step.detail)"
    }
    if ($script:Failures -gt 0) { throw 'The smoke test report doesn''t match this machine.' }
}

function Test-Window([string] $Executable) {
    Write-Host 'Opening the window of the installed app.'
    $window = Join-Path $Out 'window.txt'
    $info = [System.Diagnostics.ProcessStartInfo]::new($Executable)
    $info.UseShellExecute = $false
    $info.WorkingDirectory = $Work
    $info.Environment['PATH'] = Get-SessionPath
    $info.Environment['TAXILANE_SMOKE_TEST_WINDOW'] = $window
    $process = [System.Diagnostics.Process]::Start($info)
    if (-not $process.WaitForExit(210000)) { throw 'The app was still open after 210 seconds.' }
    if (-not (Test-Path $window)) { throw "The app exited with $($process.ExitCode) without drawing its window." }
    if ($process.ExitCode -ne 0) { throw "The app drew its window and exited with $($process.ExitCode)." }
    Invoke-Check 'check-window.sh' @($Version, $window)
}

function New-HerdrStandIn([string] $Folder) {
    New-Item -ItemType Directory -Force -Path $Folder | Out-Null
    $source = Join-Path $Folder 'Herdr.cs'
    @'
using System;
using System.IO;
public static class Herdr
{
    public static int Main(string[] arguments)
    {
        File.AppendAllText(Environment.GetEnvironmentVariable("SMOKE_HERDR_CALLS"), string.Join(" ", arguments) + "\n");
        Console.WriteLine("{\"result\":{\"agents\":[]}}");
        return 0;
    }
}
'@ | Set-Content $source
    & powershell.exe -NoProfile -Command "Add-Type -Path '$source' -OutputAssembly '$(Join-Path $Folder 'herdr.exe')' -OutputType ConsoleApplication"
    if ($LASTEXITCODE -ne 0 -or -not (Test-Path (Join-Path $Folder 'herdr.exe'))) { throw 'The stand-in herdr.exe could not be compiled.' }
}

function Test-Hooks([string] $Name) {
    $folder = Join-Path $Work $Name
    New-HerdrStandIn $folder
    Write-Host 'Running the installed hooks in Git Bash, with the PATH of a new session.'
    $check = (Join-Path $Scripts 'check-hooks.sh') -replace '\\', '/'
    $results = (Join-Path $Out $Name) -replace '\\', '/'
    $hooks = Start-WithSessionPath $GitBash @($check, $Repository, $results) @{ PATH = "$folder;$(Get-SessionPath)" } $Repository
    Write-Host $hooks.Output
    if ($hooks.ExitCode -ne 0) { throw 'The check of the installed hooks failed.' }
}

function Invoke-Taxilane([string] $Arguments, [string] $Launcher = 'taxilane') {
    $result = Start-WithSessionPath $env:ComSpec @('/d', '/c', "$Launcher $Arguments") @{} $Work
    Write-Host $result.Output
    if ($result.ExitCode -ne 0) { throw "taxilane $Arguments exited with $($result.ExitCode)." }
    $result.Output
}

function Test-UpdatedInstall([string] $Executable) {
    Write-Host 'Leaving the command and the hooks as version 1.4.1 left them.'
    $installFolder = Split-Path $Executable
    $command = Join-Path $ShimFolder 'taxilane.cmd'
    Remove-Item (Join-Path $ShimFolder 'taxilane')
    [IO.File]::WriteAllText($command, "@`"$installFolder\runtime\bin\java.exe`" -cp `"$installFolder\app\*`" dev.taxilane.MainKt %*`r`n")
    $preferences = Join-Path $env:USERPROFILE '.taxilane\settings.json'
    $values = if (Test-Path $preferences) { Get-Content $preferences -Raw | ConvertFrom-Json } else { [pscustomobject]@{} }
    $values | Add-Member -NotePropertyName 'claudeHooksNoticeDismissed' -NotePropertyValue $true -Force
    $values | ConvertTo-Json -Depth 20 | Set-Content $preferences
    $bash = Start-WithSessionPath $GitBash @('-c', 'command -v taxilane') @{} $Work
    if ($bash.ExitCode -eq 0) { throw "Git Bash still finds taxilane at $($bash.Output), so this isn't what 1.4.1 left." }

    $doctor = Start-WithSessionPath $env:ComSpec @('/d', '/c', 'taxilane doctor --json') @{} $Repository
    $doctor.Output | Set-Content (Join-Path $Out 'doctor-updated.json')
    $check = ($doctor.Output | ConvertFrom-Json).checks | Where-Object { $_.id -eq 'claude-hooks' }
    Expect-Report $check.state 'failed' 'doctor claude-hooks'
    Expect-Report $check.summary "Claude Code hooks run 'taxilane', which is incomplete" 'doctor claude-hooks summary'

    $result = Start-SmokeTestMode $Executable (Join-Path $Work 'updated-repo') (Join-Path $Out 'updated-report.json')
    $steps = @{}
    foreach ($step in $result.steps) { $steps[$step.name] = $step }
    Expect-Report $result.passed 'True' 'passed'
    Expect-Report $steps['read-command'].detail "INCOMPLETE at $command" 'read-command'
    Expect-Report $result.hooks.repairSuggested 'True' 'hooks.repairSuggested'
    Expect-Report $steps['install-command'].status 'passed' 'install-command'
    Expect-Report $result.commandLineTool.state 'AVAILABLE' 'commandLineTool.state'
    Expect-Report $result.hooks.state 'INSTALLED' 'hooks.state'
    Complete-Report $result

    Test-Hooks 'herdr-updated'
    Write-Host 'ok: the app repaired the command 1.4.1 left and its hooks run'
}

function Test-Uninstall {
    foreach ($second in 1..60) {
        $running = Get-CimInstance Win32_Process -Filter "Name = 'java.exe'" | Where-Object { $_.CommandLine -match 'hook (notify-pending|herdr-state)' }
        if (-not $running) { break }
        Start-Sleep -Seconds 1
    }
    if ($running) { throw "A background command of the hooks is still running: $($running.CommandLine)" }
    Copy-Logs

    Write-Host "Installing the agents' guides and the Gradle init script, so every item is there to remove."
    Invoke-Taxilane 'guide install --agent codex --yes' | Out-Null
    Invoke-Taxilane 'guide install --agent gemini --yes' | Out-Null
    $installed = Invoke-Taxilane 'simulator gradle-init install --yes'
    $initScript = [regex]::Match("$installed", '(?m)^Installed (.+?)\r?$').Groups[1].Value
    Invoke-Check 'check-items.sh' @('installed', $initScript)

    $launcher = Join-Path $Work 'taxilane-again.cmd'
    Copy-Item (Join-Path $ShimFolder 'taxilane.cmd') $launcher
    $unknown = Start-WithSessionPath $env:ComSpec @('/d', '/c', 'taxilane no-such-command') @{} $Work
    if ($unknown.ExitCode -eq 0) { throw 'taxilane.cmd hides the exit code of a command that failed.' }
    Write-Host "ok: taxilane.cmd keeps the exit code of a failed command, $($unknown.ExitCode)"

    Write-Host 'Running taxilane uninstall --yes.'
    Invoke-Taxilane 'uninstall --yes' | Out-Null
    Invoke-Check 'check-items.sh' @('removed', $initScript)
    if ((Get-SessionPath) -split ';' | Where-Object { $_.TrimEnd('\') -ieq $ShimFolder }) { throw "Uninstalling left $ShimFolder on the user's PATH." }
    $again = Invoke-Taxilane 'uninstall --yes' $launcher
    if ("$again" -notmatch 'Nothing to remove') { throw "Uninstalling again found something to remove: $again" }
    Write-Host 'ok: taxilane uninstall left nothing'
}

New-Item -ItemType Directory -Force -Path $Out | Out-Null
if (Test-Path (Join-Path $env:USERPROFILE '.taxilane')) { throw "$env:USERPROFILE\.taxilane already exists, so this isn't a clean machine." }

try {
    $install = Start-Process msiexec.exe -ArgumentList @('/i', "`"$Msi`"", '/qn', '/l*v', "`"$(Join-Path $Out 'msi.log')`"") -Wait -PassThru
    if ($install.ExitCode -ne 0) { throw "msiexec exited with $($install.ExitCode); see msi.log." }
    $app = Get-ChildItem -Path $env:ProgramFiles, ${env:ProgramFiles(x86)}, (Join-Path $env:LOCALAPPDATA 'Programs') -Filter 'Taxilane.exe' -Recurse -ErrorAction SilentlyContinue | Select-Object -First 1
    if (-not $app) { throw 'The .msi installed no Taxilane.exe.' }
    Write-Host "Installed $($app.FullName) from $(Split-Path $Msi -Leaf)."

    $result = Start-SmokeTestMode $app.FullName $Repository $Report
    $steps = @{}
    foreach ($step in $result.steps) { $steps[$step.name] = $step }
    Expect-Report $result.passed 'True' 'passed'
    Expect-Report $steps['install-command'].status 'passed' 'install-command'
    Expect-Report $result.commandLineTool.state 'INSTALLED_NOT_ON_PATH' 'commandLineTool.state'
    Expect-Report $result.commandLineTool.restartNeeded 'True' 'commandLineTool.restartNeeded'
    Expect-Report $result.commandLineTool.folder $ShimFolder 'commandLineTool.folder'
    Expect-Report $result.hooks.state 'INSTALLED' 'hooks.state'
    Expect-Report $result.hooks.repairSuggested 'False' 'hooks.repairSuggested'
    Expect-Report $result.tour.reached 'OPEN_AGENT' 'tour.reached'
    Expect-Report ($result.worktree.copiedFiles -join ',') '.env.local,config/local.json' 'worktree.copiedFiles'
    Complete-Report $result

    $sessionPath = Get-SessionPath
    if (-not ($sessionPath -split ';' | Where-Object { $_.TrimEnd('\') -ieq $ShimFolder })) { throw "$ShimFolder isn't on the user's PATH in the registry." }

    Write-Host 'Running taxilane new from a new session, with the PATH read again from the registry.'
    $created = Start-WithSessionPath $env:ComSpec @('/d', '/c', 'taxilane new smoke-cli --json') @{} $Repository
    Write-Host $created.Output
    if ($created.ExitCode -ne 0) { throw "taxilane new exited with $($created.ExitCode)." }
    $worktree = ($created.Output | ConvertFrom-Json).path
    Invoke-Check 'check-worktree.sh' @($Repository, $worktree)

    Write-Host 'Running taxilane doctor from a new session.'
    $doctor = Start-WithSessionPath $env:ComSpec @('/d', '/c', 'taxilane doctor --json') @{} $Repository
    $doctor.Output | Set-Content (Join-Path $Out 'doctor.json')
    Invoke-Check 'check-doctor.sh' @((Join-Path $Out 'doctor.json'))

    Test-Window $app.FullName
    Test-Hooks 'herdr'
    Test-UpdatedInstall $app.FullName
    Test-Uninstall
} finally {
    Copy-Logs
}
