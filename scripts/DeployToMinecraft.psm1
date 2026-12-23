# Helpers for Deploy-ToMinecraft.ps1: put the built Spellcraft jar into a real Minecraft mods folder.
# Tests: scripts/tests/DeployToMinecraft.Tests.ps1 (Pester 3.4).
# Windows PowerShell 5.1; ASCII only (5.1 reads BOM-less files as ANSI).

Set-StrictMode -Version 2.0

# A Spellcraft release jar: 'spellcraft-' then a version that starts with a digit. Another mod whose
# name merely starts with 'spellcraft-' (spellcraft-addons.jar) does not match.
$script:SpellcraftJarPattern = '^spellcraft-[0-9][0-9A-Za-z.+-]*\.jar$'

<#
.SYNOPSIS
    One value from gradle.properties.
.PARAMETER RepoRoot
    The repo root.
.PARAMETER Name
    The property's name.
.OUTPUTS
    [string], or $null when the file or a '<name>=<value>' line is missing.
#>
function Get-GradleProperty {
    param([Parameter(Mandatory)][string] $RepoRoot, [Parameter(Mandatory)][string] $Name)
    $path = Join-Path $RepoRoot 'gradle.properties'
    if (-not (Test-Path -LiteralPath $path -PathType Leaf)) { return $null }
    $pattern = '^\s*' + [regex]::Escape($Name) + '\s*=\s*(\S+)\s*$'
    foreach ($line in [System.IO.File]::ReadAllLines($path)) {
        if ($line -match $pattern) { return $Matches[1] }
    }
    $null
}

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
    Get-GradleProperty -RepoRoot $RepoRoot -Name 'mod_version'
}

<#
.SYNOPSIS
    The mods folder of the launcher profile for the NeoForge version this checkout builds against.
.DESCRIPTION
    Each NeoForge version has its own game folder, .minecraft\instances\neoforge-<neo_version>, because
    a jar loads only on the exact Minecraft version it was built for. After a NeoForge bump the new folder
    does not exist until its profile is set up, so a deploy stops instead of reaching an older profile.
.PARAMETER RepoRoot
    The repo root.
.PARAMETER AppData
    The roaming application data folder that holds .minecraft.
.OUTPUTS
    [string], or $null when gradle.properties has no 'neo_version=<value>' line.
#>
function Get-DefaultModsDir {
    param([Parameter(Mandatory)][string] $RepoRoot, [Parameter(Mandatory)][string] $AppData)
    $neo = Get-GradleProperty -RepoRoot $RepoRoot -Name 'neo_version'
    if (-not $neo) { return $null }
    Join-Path $AppData ".minecraft\instances\neoforge-$neo\mods"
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
    A running Minecraft keeps every loaded mod jar open. The file is opened for reading with no
    sharing, which fails while any other handle is open whatever sharing mode the holder used, and
    needs no write access (a read-only jar is not 'locked'). Access denied also counts as locked: the
    deploy cannot replace or delete such a file either.
.PARAMETER Path
    The file.
.OUTPUTS
    [bool]; $false when the file does not exist.
#>
function Test-FileLocked {
    param([Parameter(Mandatory)][string] $Path)
    if (-not (Test-Path -LiteralPath $Path -PathType Leaf)) { return $false }
    try {
        $stream = [System.IO.File]::Open($Path, 'Open', 'Read', 'None')
        $stream.Dispose()
        $false
    } catch [System.IO.IOException] {
        $true
    } catch [System.UnauthorizedAccessException] {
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
    package's private copy (LocalCache\Roaming for %APPDATA%, LocalCache\Local for %LOCALAPPDATA%).
    The probe is removed afterwards. Paths are compared as written: a folder that reaches AppData
    through a junction, a subst drive or a short (8.3) name is not probed.
.PARAMETER Dir
    The folder to test (a full path). One outside both AppData folders is never redirected.
.PARAMETER AppDataDir
    The roaming AppData folder (default $env:APPDATA).
.PARAMETER LocalAppDataDir
    The local AppData folder (default $env:LOCALAPPDATA).
.PARAMETER PackagesDir
    The folder holding the packages' private copies (default %LOCALAPPDATA%\Packages).
.OUTPUTS
    [bool]
#>
function Test-WriteRedirected {
    param(
        [Parameter(Mandatory)][string] $Dir,
        [string] $AppDataDir = $env:APPDATA,
        [string] $LocalAppDataDir = $env:LOCALAPPDATA,
        [string] $PackagesDir = (Join-Path $env:LOCALAPPDATA 'Packages')
    )
    $full = [System.IO.Path]::GetFullPath($Dir).TrimEnd('\')
    $relative = $null
    foreach ($root in @(@{ Dir = $AppDataDir; Copy = 'Roaming' }, @{ Dir = $LocalAppDataDir; Copy = 'Local' })) {
        if (-not $root.Dir) { continue }
        $rootFull = [System.IO.Path]::GetFullPath($root.Dir).TrimEnd('\')
        if ($full.StartsWith($rootFull + '\', [StringComparison]::OrdinalIgnoreCase)) {
            $relative = Join-Path "LocalCache\$($root.Copy)" $full.Substring($rootFull.Length + 1)
            break
        }
    }
    if (-not $relative) { return $false }
    $probeName = '.spellcraft-deploy-probe-' + [guid]::NewGuid().ToString('N') + '.tmp'
    $probe = Join-Path $full $probeName
    [System.IO.File]::WriteAllText($probe, 'probe')
    try {
        if (-not (Test-Path -LiteralPath $PackagesDir)) { return $false }
        foreach ($package in @(Get-ChildItem -LiteralPath $PackagesDir -Directory -ErrorAction SilentlyContinue)) {
            $copy = Join-Path $package.FullName (Join-Path $relative $probeName)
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
    Copy a jar to a '.partial' file, check it, and rename it over the target.
.DESCRIPTION
    Every error, thrown or not, ends the step: the '.partial' file is removed and the reason is
    returned. A read-only target is made writable first, since it is about to be replaced. .NET
    calls, not cmdlets, so a caller's -WhatIf cannot turn any of it into a no-op.
.PARAMETER Jar
    The built jar.
.PARAMETER Target
    The jar's path in the mods folder (full path).
.PARAMETER Partial
    The temporary file to copy into (full path).
.OUTPUTS
    [string] why it failed, or $null when the target now matches the jar.
#>
function Install-JarFile {
    param(
        [Parameter(Mandatory)][string] $Jar,
        [Parameter(Mandatory)][string] $Target,
        [Parameter(Mandatory)][string] $Partial
    )
    $ErrorActionPreference = 'Stop'
    try {
        [System.IO.File]::Copy($Jar, $Partial, $true)
        $sourceHash = (Get-FileHash -LiteralPath $Jar -Algorithm SHA256).Hash
        if ((Get-FileHash -LiteralPath $Partial -Algorithm SHA256).Hash -ne $sourceHash) {
            [System.IO.File]::Delete($Partial)
            return 'the copy did not match the built jar.'
        }
        if ([System.IO.File]::Exists($Target)) {
            # File.Replace swaps in place when the jar already exists (a redeploy of the same version).
            [System.IO.File]::SetAttributes($Target, 'Normal')
            [System.IO.File]::Replace($Partial, $Target, [NullString]::Value)
        } else {
            [System.IO.File]::Move($Partial, $Target)
        }
        if ((Get-FileHash -LiteralPath $Target -Algorithm SHA256).Hash -ne $sourceHash) {
            return 'the installed jar did not match the built jar after the rename.'
        }
        $null
    } catch {
        if ([System.IO.File]::Exists($Partial)) { [System.IO.File]::Delete($Partial) }
        $message = $_.Exception.Message
        if ($_.Exception.InnerException) { $message = $_.Exception.InnerException.Message }
        $message
    }
}

<#
.SYNOPSIS
    Build (optionally) and copy the Spellcraft jar into a Minecraft mods folder, replacing older ones.
.DESCRIPTION
    Order: version, checkout, mods folder, redirect probe, build, jar, locks; then copy to a
    '.partial' file, compare hashes, rename it over the jar, check it again, and only then delete
    the old jars. Any failure in that phase (a thrown error included) removes the '.partial' file and
    keeps every old jar, so a failed install never costs the jar that was there. A '.partial' left
    by an earlier crashed run is removed first. Every step that stops says why on one line.
.PARAMETER RepoRoot
    The repo root.
.PARAMETER ModsDir
    The Minecraft mods folder. Resolved once to a full path, so PowerShell and .NET agree on it.
.PARAMETER Build
    A script block that builds and returns Gradle's exit code; $null skips the build.
.PARAMETER Force
    Deploy from a branch other than main or with uncommitted changes.
.PARAMETER DryRun
    Run every check, print what would change, change nothing (the build still runs).
.OUTPUTS
    [int] exit code: 0 deployed (or dry run done); 1 a check failed (version, checkout, mods folder,
    redirect, missing jar); 2 the build failed; 3 a Spellcraft jar is in use (Minecraft is running)
    or an old jar could not be deleted; 4 the jar could not be copied into place or did not match.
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
    $ModsDir = (Resolve-Path -LiteralPath $ModsDir -ErrorAction Stop).ProviderPath.TrimEnd('\')
    if (Test-WriteRedirected -Dir $ModsDir) {
        Write-Host "Writes to $ModsDir land in an app's private copy, not the real folder. Run this from a normal PowerShell window."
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
    foreach ($stale in @(Get-ChildItem -LiteralPath $ModsDir -File -ErrorAction Stop | Where-Object { $_.Name -match ($script:SpellcraftJarPattern.TrimEnd('$') + '\.partial$') })) {
        if ($DryRun) { Write-Host "Dry run: would remove $($stale.Name) (left by an earlier run)." }
        else { [System.IO.File]::Delete($stale.FullName); Write-Host "Removed $($stale.Name) (left by an earlier run)." }
    }
    if ($DryRun) {
        Write-Host "Dry run: would copy $name (built $built) to $ModsDir."
        foreach ($file in $old) { Write-Host "Dry run: would remove $($file.Name)." }
        return 0
    }
    $partial = "$target.partial"
    $installError = Install-JarFile -Jar $jar -Target $target -Partial $partial
    if ($installError) {
        Write-Host "Could not install $name into $ModsDir`: $installError Old jars kept."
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

Export-ModuleMember -Function Get-ModVersion, Get-DefaultModsDir, Get-CheckoutProblem, Select-OldSpellcraftJars, Test-FileLocked, Test-WriteRedirected, Install-JarFile, Invoke-MinecraftDeploy
