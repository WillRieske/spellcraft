<#
.SYNOPSIS
    Build Spellcraft and put the jar into the real Minecraft mods folder. Never launches the game.
.DESCRIPTION
    Runs 'gradlew build' (spotlessCheck, Error Prone, unit tests, jar), then copies
    build\libs\spellcraft-<mod_version>.jar into the mods folder and removes the other Spellcraft
    jars there; other mods are left alone. Gradle decides whether the jar is current, so a deploy
    never installs a jar older than the sources.
    Refuses when the checkout is not main or has uncommitted changes (-Force overrides), when a
    Spellcraft jar in the mods folder is in use (Minecraft is running), and when a probe file shows
    that writes to the mods folder land in a packaged app's private copy (the Claude desktop app's own
    shells write there when the folder exists only in that copy). Run it from a normal PowerShell window.
    The new jar goes in before any old one is removed; a failed install keeps the old jars.
    The flow lives in Invoke-MinecraftDeploy (scripts/DeployToMinecraft.psm1).
    Exit codes: 0 deployed (or dry run done); 1 a check failed; 2 the build failed; 3 Minecraft holds
    a Spellcraft jar, or an old jar could not be removed; 4 the jar could not be copied into place or
    did not match; 5 an unexpected error (printed).
.PARAMETER ModsDir
    The mods folder. Default: %APPDATA%\.minecraft\instances\neoforge-<neo_version>\mods, the game folder of
    the launcher profile for the NeoForge version in gradle.properties. A relative path is taken from the
    folder you run the script in.
.PARAMETER SkipBuild
    Deploy the jar already in build\libs without building. It may be older than the sources.
.PARAMETER Force
    Deploy from a branch other than main, or with uncommitted changes.
.PARAMETER WhatIf
    Run the checks and the build, print what would be copied and removed, change nothing.
.EXAMPLE
    powershell -NoProfile -ExecutionPolicy Bypass -File scripts\Deploy-ToMinecraft.ps1
.EXAMPLE
    powershell -NoProfile -ExecutionPolicy Bypass -File scripts\Deploy-ToMinecraft.ps1 -SkipBuild -WhatIf
#>
[CmdletBinding(SupportsShouldProcess)]
param(
    [string] $ModsDir,
    [switch] $SkipBuild,
    [switch] $Force
)

Set-StrictMode -Version 2.0
# No global $ErrorActionPreference = 'Stop': when this script's output is redirected, Windows
# PowerShell 5.1 turns Gradle's stderr into error records, and Stop would abort on them. Gradle
# failures are caught by $LASTEXITCODE instead.
Import-Module (Join-Path $PSScriptRoot 'DeployToMinecraft.psm1') -Force -ErrorAction Stop

$repoRoot = (Resolve-Path -LiteralPath (Join-Path $PSScriptRoot '..') -ErrorAction Stop).Path
if (-not (Test-Path -LiteralPath (Join-Path $repoRoot 'gradlew.bat') -PathType Leaf)) {
    Write-Host "gradlew.bat not found in $repoRoot; is this script inside the spellcraft repo?"
    exit 1
}
if (-not $ModsDir) { $ModsDir = Get-DefaultModsDir -RepoRoot $repoRoot -AppData $env:APPDATA }
if (-not $ModsDir) {
    Write-Host "No 'neo_version=<value>' line in $(Join-Path $repoRoot 'gradle.properties'). Give -ModsDir."
    exit 1
}
# Before Set-Location, so a relative -ModsDir means the caller's folder.
$ModsDir = $ExecutionContext.SessionState.Path.GetUnresolvedProviderPathFromPSPath($ModsDir)
Set-Location -LiteralPath $repoRoot

# Out-Host keeps Gradle's output on screen and out of the returned value, which is only the exit code.
$build = if ($SkipBuild) { $null } else { { & .\gradlew.bat build | Out-Host; $LASTEXITCODE } }
try {
    $exitCode = Invoke-MinecraftDeploy -RepoRoot $repoRoot -ModsDir $ModsDir -Build $build `
        -Force:$Force -DryRun:$WhatIfPreference
} catch {
    Write-Host "Unexpected error: $($_.Exception.Message)"
    exit 5
}
exit $exitCode
