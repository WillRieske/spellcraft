# Helpers for Deploy-ToMinecraft.ps1: put the built Spellcraft jar into a real Minecraft mods folder.
# Tests: scripts/tests/DeployToMinecraft.Tests.ps1 (Pester 3.4).
# Windows PowerShell 5.1; ASCII only (5.1 reads BOM-less files as ANSI).

Set-StrictMode -Version 2.0

# A Spellcraft release jar: 'spellcraft-' then a version that starts with a digit. Another mod whose
# name merely starts with 'spellcraft-' (spellcraft-addons.jar) does not match.
$script:SpellcraftJarPattern = '^spellcraft-[0-9][0-9A-Za-z.+-]*\.jar$'

<#
.SYNOPSIS
    The mod version from gradle.properties.
.PARAMETER RepoRoot
    The repo root.
.OUTPUTS
    [string], or $null when the file or a 'mod_version=<value>' line is missing.
#>
function Get-ModVersion {
    param([Parameter(Mandatory)][string] $RepoRoot)
    $path = Join-Path $RepoRoot 'gradle.properties'
    if (-not (Test-Path -LiteralPath $path -PathType Leaf)) { return $null }
    foreach ($line in [System.IO.File]::ReadAllLines($path)) {
        if ($line -match '^\s*mod_version\s*=\s*(\S+)\s*$') { return $Matches[1] }
    }
    $null
}

<#
.SYNOPSIS
    Why this checkout should not be deployed, if anything.
.DESCRIPTION
    A deploy should be a jar built from main with nothing uncommitted, so the installed jar is a
    commit anyone can find again. Untracked files count: Gradle packages a file under src/ whether
    or not git tracks it.
.PARAMETER RepoRoot
    The repo root.
.OUTPUTS
    [string] the reason, or $null when the checkout is on main and clean.
#>
function Get-CheckoutProblem {
    param([Parameter(Mandatory)][string] $RepoRoot)
    $branch = @(git -C $RepoRoot branch --show-current 2>$null)
    if ($LASTEXITCODE -ne 0) { return 'git could not read the current branch.' }
    $name = if ($branch.Count -gt 0) { [string]$branch[0] } else { '' }
    if ($name -ne 'main') {
        $shown = if ($name) { "branch '$name'" } else { 'a detached HEAD' }
        return "the checkout is on $shown, not main."
    }
    $status = @(git -C $RepoRoot status --porcelain 2>$null)
    if ($LASTEXITCODE -ne 0) { return 'git could not read the working tree status.' }
    if ($status.Count -gt 0) { return "the working tree has uncommitted changes ($($status.Count) paths)." }
    $null
}

<#
.SYNOPSIS
    The Spellcraft jars in a mods folder, other than the one to keep.
.PARAMETER ModsDir
    The mods folder.
.PARAMETER Keep
    The file name to leave out (the jar being deployed).
.OUTPUTS
    System.IO.FileInfo, one per jar; nothing when there are none.
#>
function Select-OldSpellcraftJars {
    param([Parameter(Mandatory)][string] $ModsDir, [Parameter(Mandatory)][string] $Keep)
    Get-ChildItem -LiteralPath $ModsDir -File -ErrorAction Stop |
        Where-Object { $_.Name -match $script:SpellcraftJarPattern -and $_.Name -ne $Keep }
}

<#
.SYNOPSIS
    Whether another process holds a file open, so it cannot be replaced or deleted.
.DESCRIPTION
    A running Minecraft keeps every loaded mod jar open.
.PARAMETER Path
    The file.
.OUTPUTS
    [bool]; $false when the file does not exist.
#>
function Test-FileLocked {
    param([Parameter(Mandatory)][string] $Path)
    if (-not (Test-Path -LiteralPath $Path -PathType Leaf)) { return $false }
    try {
        $stream = [System.IO.File]::Open($Path, 'Open', 'ReadWrite', 'None')
        $stream.Dispose()
        $false
    } catch [System.IO.IOException] {
        $true
    }
}

<#
.SYNOPSIS
    Whether a write into a folder lands in a packaged app's private copy instead of the real folder.
.DESCRIPTION
    The Claude desktop app is MSIX-packaged. From its own shells, a new folder under %APPDATA% is
    created in the app's private copy (%LOCALAPPDATA%\Packages\<app>\LocalCache\Roaming), while a
    folder that already exists is written in place (both verified 2026-12-15). The process has no
    package identity, so the only reliable test is to write a probe file and look for it in every
    package's private copy. The probe is removed afterwards.
.PARAMETER Dir
    The folder to test. One outside AppDataDir is never redirected.
.PARAMETER AppDataDir
    The roaming AppData folder (default $env:APPDATA).
.PARAMETER PackagesDir
    The folder holding the packages' private copies (default %LOCALAPPDATA%\Packages).
.OUTPUTS
    [bool]
#>
function Test-WriteRedirected {
    param(
        [Parameter(Mandatory)][string] $Dir,
        [string] $AppDataDir = $env:APPDATA,
        [string] $PackagesDir = (Join-Path $env:LOCALAPPDATA 'Packages')
    )
    $full = [System.IO.Path]::GetFullPath($Dir).TrimEnd('\')
    $appData = [System.IO.Path]::GetFullPath($AppDataDir).TrimEnd('\')
    if (-not $full.StartsWith($appData + '\', [StringComparison]::OrdinalIgnoreCase)) { return $false }
    $relative = $full.Substring($appData.Length + 1)
    $probeName = '.spellcraft-deploy-probe-' + [guid]::NewGuid().ToString('N') + '.tmp'
    $probe = Join-Path $full $probeName
    [System.IO.File]::WriteAllText($probe, 'probe')
    try {
        if (-not (Test-Path -LiteralPath $PackagesDir)) { return $false }
        foreach ($package in @(Get-ChildItem -LiteralPath $PackagesDir -Directory -ErrorAction SilentlyContinue)) {
            $copy = Join-Path $package.FullName (Join-Path 'LocalCache\Roaming' (Join-Path $relative $probeName))
            if (Test-Path -LiteralPath $copy) { return $true }
        }
        $false
    } finally {
        # .NET, not Remove-Item: a caller's -WhatIf reaches Remove-Item and would leave the probe behind.
        [System.IO.File]::Delete($probe)
    }
}

<#
.SYNOPSIS
    Build (optionally) and copy the Spellcraft jar into a Minecraft mods folder, replacing older ones.
.DESCRIPTION
    Order: version, checkout, mods folder, redirect probe, build, jar, locks; then copy to a
    '.partial' file, compare hashes, rename it over the jar, and only then delete the old jars. A
    failed or mismatched copy therefore never costs the jar that was there. Every step that stops
    says why on one line.
.PARAMETER RepoRoot
    The repo root.
.PARAMETER ModsDir
    The Minecraft mods folder.
.PARAMETER Build
    A script block that builds and returns Gradle's exit code; $null skips the build.
.PARAMETER Force
    Deploy from a branch other than main or with uncommitted changes.
.PARAMETER DryRun
    Run every check, print what would change, change nothing (the build still runs).
.OUTPUTS
    [int] exit code: 0 deployed (or dry run done); 1 a check failed (version, checkout, mods folder,
    redirect, missing jar); 2 the build failed; 3 a Spellcraft jar is in use (Minecraft is running)
    or an old jar could not be deleted; 4 the copy did not match the built jar.
#>
function Invoke-MinecraftDeploy {
    param(
        [Parameter(Mandatory)][string] $RepoRoot,
        [Parameter(Mandatory)][string] $ModsDir,
        [scriptblock] $Build,
        [switch] $Force,
        [switch] $DryRun
    )
    $version = Get-ModVersion -RepoRoot $RepoRoot
    if (-not $version) {
        Write-Host "No 'mod_version=<value>' line in $(Join-Path $RepoRoot 'gradle.properties')."
        return 1
    }
    $problem = Get-CheckoutProblem -RepoRoot $RepoRoot
    if ($problem) {
        if (-not $Force) {
            Write-Host "Not deploying: $problem Use -Force to deploy it anyway."
            return 1
        }
        Write-Host "Deploying anyway (-Force): $problem"
    }
    if (-not (Test-Path -LiteralPath $ModsDir -PathType Container)) {
        Write-Host "No mods folder at $ModsDir."
        return 1
    }
    if (Test-WriteRedirected -Dir $ModsDir) {
        Write-Host "Writes to $ModsDir land in an app's private copy, not the real folder. Run this from a normal PowerShell window (or the Claude Terminal panel)."
        return 1
    }
    if ($Build) {
        $code = & $Build
        if ($code -ne 0) {
            Write-Host "The build failed (exit $code); nothing deployed."
            return 2
        }
    }
    $name = "spellcraft-$version.jar"
    $jar = Join-Path $RepoRoot "build\libs\$name"
    if (-not (Test-Path -LiteralPath $jar -PathType Leaf)) {
        Write-Host "No built jar at $jar. Build first, or leave out -SkipBuild."
        return 1
    }
    $target = Join-Path $ModsDir $name
    $old = @(Select-OldSpellcraftJars -ModsDir $ModsDir -Keep $name)
    $locked = @(@($target) + @($old | ForEach-Object { $_.FullName }) | Where-Object { Test-FileLocked -Path $_ })
    if ($locked.Count -gt 0) {
        Write-Host "In use (close Minecraft first): $(($locked | ForEach-Object { Split-Path $_ -Leaf }) -join ', '). Nothing changed."
        return 3
    }
    $built = (Get-Item -LiteralPath $jar).LastWriteTime.ToString('yyyy-MM-dd HH:mm')
    if ($DryRun) {
        Write-Host "Dry run: would copy $name (built $built) to $ModsDir."
        foreach ($file in $old) { Write-Host "Dry run: would remove $($file.Name)." }
        return 0
    }
    $partial = "$target.partial"
    Copy-Item -LiteralPath $jar -Destination $partial -Force -ErrorAction Stop
    $sourceHash = (Get-FileHash -LiteralPath $jar -Algorithm SHA256).Hash
    if ((Get-FileHash -LiteralPath $partial -Algorithm SHA256).Hash -ne $sourceHash) {
        Remove-Item -LiteralPath $partial -Force -ErrorAction SilentlyContinue
        Write-Host "The copy of $name did not match the built jar; nothing changed."
        return 4
    }
    # File.Replace swaps in place when the jar already exists (a redeploy of the same version).
    if (Test-Path -LiteralPath $target) { [System.IO.File]::Replace($partial, $target, [NullString]::Value) }
    else { [System.IO.File]::Move($partial, $target) }
    if ((Get-FileHash -LiteralPath $target -Algorithm SHA256).Hash -ne $sourceHash) {
        Write-Host "$target does not match the built jar after the rename; old jars kept."
        return 4
    }
    $failed = @()
    foreach ($file in $old) {
        try {
            Remove-Item -LiteralPath $file.FullName -Force -ErrorAction Stop
            Write-Host "Removed $($file.Name)."
        } catch {
            $failed += $file.Name
        }
    }
    Write-Host "Deployed $name (built $built) to $ModsDir."
    if ($failed.Count -gt 0) {
        Write-Host "Could not remove $($failed -join ', '): NeoForge will refuse two Spellcraft jars. Close Minecraft and delete them."
        return 3
    }
    0
}

Export-ModuleMember -Function Get-ModVersion, Get-CheckoutProblem, Select-OldSpellcraftJars, Test-FileLocked, Test-WriteRedirected, Invoke-MinecraftDeploy
