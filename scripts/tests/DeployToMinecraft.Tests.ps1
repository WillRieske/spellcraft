# Pester 3.4 (built into Windows PowerShell 5.1). Run:
#   powershell -NoProfile -ExecutionPolicy Bypass -Command "Import-Module Pester -RequiredVersion 3.4.0; Invoke-Pester -Path scripts/tests -EnableExit"
# ASCII only. Every test works in a temp folder; none touches the real mods folder or this repo.

# Clear the variables that point git at a repository, as DeployTestEnv.Tests.ps1 does: the
# Get-CheckoutProblem tests run git in temp repos, which must not act on the repository being
# committed to when this runs from a hook in a linked worktree.
$gitRepoVars = @(git rev-parse --local-env-vars)
if ($LASTEXITCODE -ne 0 -or $gitRepoVars.Count -eq 0) {
    throw 'git did not list its repository variables, so they cannot be cleared; no test was run.'
}
foreach ($name in $gitRepoVars) { [Environment]::SetEnvironmentVariable($name, $null) }

Import-Module (Join-Path $PSScriptRoot '..\DeployToMinecraft.psm1') -Force

function New-Dir([string] $Path) {
    New-Item -ItemType Directory -Force -Path $Path | Out-Null
    $Path
}

function Set-File([string] $Path, [string] $Text) {
    New-Dir (Split-Path $Path -Parent) | Out-Null
    [System.IO.File]::WriteAllText($Path, $Text)
}

# A fake repo: gradle.properties with the version and, unless -NoJar, a built jar holding $JarText.
function New-FakeRepo([string] $Name, [string] $Version = '9.9.9', [string] $JarText = 'new jar', [switch] $NoJar) {
    $repo = New-Dir (Join-Path $TestDrive "repo-$Name")
    Set-File (Join-Path $repo 'gradle.properties') "a=1`r`nmod_version=$Version`r`n"
    if (-not $NoJar) { Set-File (Join-Path $repo "build\libs\spellcraft-$Version.jar") $JarText }
    $repo
}

# A fake mods folder holding the named files, each with its own name as contents.
function New-ModsDir([string] $Name, [string[]] $Files = @()) {
    $mods = New-Dir (Join-Path $TestDrive "mods-$Name")
    foreach ($file in $Files) { Set-File (Join-Path $mods $file) $file }
    $mods
}

function Get-Names([string] $Dir) { @(Get-ChildItem -LiteralPath $Dir -Name | Sort-Object) }

# A git repo on main with one commit.
function New-GitRepo([string] $Name) {
    $repo = New-Dir (Join-Path $TestDrive "git-$Name")
    git -C $repo init -q -b main 2>$null
    Set-File (Join-Path $repo 'a.txt') 'a'
    git -C $repo add a.txt
    git -C $repo -c user.name=t -c user.email=t@example.invalid commit -q -m init
    $repo
}

Describe 'Get-ModVersion' {
    It 'reads the version from a CRLF file' {
        $repo = New-FakeRepo 'crlf' -Version '1.4.0' -NoJar
        Get-ModVersion -RepoRoot $repo | Should Be '1.4.0'
    }
    It 'ignores spaces around the equals sign' {
        $repo = New-Dir (Join-Path $TestDrive 'spaces')
        Set-File (Join-Path $repo 'gradle.properties') "mod_version = 2.0.1  `n"
        Get-ModVersion -RepoRoot $repo | Should Be '2.0.1'
    }
    It 'returns null when the line is missing' {
        $repo = New-Dir (Join-Path $TestDrive 'no-line')
        Set-File (Join-Path $repo 'gradle.properties') "minecraft_version=26.3`n"
        Get-ModVersion -RepoRoot $repo | Should BeNullOrEmpty
    }
    It 'returns null when the file is missing' {
        Get-ModVersion -RepoRoot (New-Dir (Join-Path $TestDrive 'no-file')) | Should BeNullOrEmpty
    }
    It 'does not read a commented-out line' {
        $repo = New-Dir (Join-Path $TestDrive 'comment')
        Set-File (Join-Path $repo 'gradle.properties') "#mod_version=0.0.1`nmod_version=3.0.0`n"
        Get-ModVersion -RepoRoot $repo | Should Be '3.0.0'
    }
}

Describe 'Get-DefaultModsDir' {
    It 'names the game folder after the NeoForge version' {
        $repo = New-Dir (Join-Path $TestDrive 'neo')
        Set-File (Join-Path $repo 'gradle.properties') "#neo_version=1.0`nneo_version=26.4.1.5-beta`n"
        Get-DefaultModsDir -RepoRoot $repo -AppData 'C:\roaming' |
            Should Be 'C:\roaming\.minecraft\instances\neoforge-26.4.1.5-beta\mods'
    }
    It 'returns null when gradle.properties names no NeoForge version' {
        Get-DefaultModsDir -RepoRoot (New-FakeRepo 'no-neo' -NoJar) -AppData 'C:\roaming' | Should BeNullOrEmpty
    }
}

Describe 'Get-CheckoutProblem' {
    It 'returns null on a clean main' {
        Get-CheckoutProblem -RepoRoot (New-GitRepo 'clean') | Should BeNullOrEmpty
    }
    It 'names the branch when it is not main' {
        $repo = New-GitRepo 'branch'
        git -C $repo checkout -q -b feat/x
        Get-CheckoutProblem -RepoRoot $repo | Should Match "branch 'feat/x'"
    }
    It 'reports a detached HEAD' {
        $repo = New-GitRepo 'detached'
        git -C $repo checkout -q --detach
        Get-CheckoutProblem -RepoRoot $repo | Should Match 'detached HEAD'
    }
    It 'reports a modified file' {
        $repo = New-GitRepo 'modified'
        Set-File (Join-Path $repo 'a.txt') 'changed'
        Get-CheckoutProblem -RepoRoot $repo | Should Match 'uncommitted changes \(1 paths\)'
    }
    It 'reports an untracked file' {
        $repo = New-GitRepo 'untracked'
        Set-File (Join-Path $repo 'new.txt') 'n'
        Get-CheckoutProblem -RepoRoot $repo | Should Match 'uncommitted changes'
    }
    It 'reports a folder that is not a git repo' {
        Get-CheckoutProblem -RepoRoot (New-Dir (Join-Path $TestDrive 'not-git')) | Should Match 'git could not'
    }
}

Describe 'Select-OldSpellcraftJars' {
    It 'returns the other Spellcraft release jars and nothing else' {
        $mods = New-ModsDir 'select' @('spellcraft-1.2.2.jar', 'spellcraft-1.3.0.jar', 'spellcraft-1.0.0+mc.jar',
            'spellcraft-addons.jar', 'spellcraft-1.1.0.jar.disabled', 'fabric-api-0.165.0+26.3.jar', 'x.mcpack')
        $names = @(Select-OldSpellcraftJars -ModsDir $mods -Keep 'spellcraft-1.3.0.jar' | ForEach-Object Name | Sort-Object)
        $names -join ',' | Should Be 'spellcraft-1.0.0+mc.jar,spellcraft-1.2.2.jar'
    }
    It 'returns nothing when only the kept jar is there' {
        $mods = New-ModsDir 'only-kept' @('spellcraft-1.3.0.jar')
        @(Select-OldSpellcraftJars -ModsDir $mods -Keep 'spellcraft-1.3.0.jar').Count | Should Be 0
    }
}

Describe 'Test-FileLocked' {
    It 'is false for a file nobody holds' {
        $mods = New-ModsDir 'unlocked' @('a.jar')
        Test-FileLocked -Path (Join-Path $mods 'a.jar') | Should Be $false
    }
    It 'is true while another handle holds the file open' {
        $mods = New-ModsDir 'locked' @('a.jar')
        $stream = [System.IO.File]::Open((Join-Path $mods 'a.jar'), 'Open', 'Read', 'Read')
        try { Test-FileLocked -Path (Join-Path $mods 'a.jar') | Should Be $true }
        finally { $stream.Dispose() }
    }
    It 'is false for a read-only file nobody holds' {
        $mods = New-ModsDir 'readonly' @('a.jar')
        Set-ItemProperty -LiteralPath (Join-Path $mods 'a.jar') -Name IsReadOnly -Value $true
        Test-FileLocked -Path (Join-Path $mods 'a.jar') | Should Be $false
    }
    It 'is false for a missing file' {
        Test-FileLocked -Path (Join-Path $TestDrive 'missing.jar') | Should Be $false
    }
}

Describe 'Test-WriteRedirected' {
    # A fake AppData with a mods folder, and a fake Packages folder holding one package.
    $appData = New-Dir (Join-Path $TestDrive 'AppData\Roaming')
    $localAppData = New-Dir (Join-Path $TestDrive 'AppData\Local')
    $mods = New-Dir (Join-Path $appData '.minecraft\mods')
    $packages = New-Dir (Join-Path $TestDrive 'Packages')
    $copy = New-Dir (Join-Path $packages 'App_1\LocalCache\Roaming\.minecraft\mods')

    It 'is false when the probe lands in the real folder only, and removes the probe' {
        Test-WriteRedirected -Dir $mods -AppDataDir $appData -LocalAppDataDir $localAppData -PackagesDir $packages | Should Be $false
        @(Get-ChildItem -LiteralPath $mods -Force).Count | Should Be 0
    }
    # A Context, because a Pester 3.4 Mock lasts until the end of its Describe or Context.
    Context 'is true when the probe shows up in a package private copy, and removes the probe' {
        It 'is true when the probe shows up in a package private copy, and removes the probe' {
            # Stand-in for the redirect: the probe "exists" at the matching path in the package's copy.
            $expected = [regex]::Escape($copy + '\.spellcraft-deploy-probe-') + '[0-9a-f]{32}\.tmp$'
            Mock -ModuleName DeployToMinecraft Test-Path { $true } -ParameterFilter { $LiteralPath -match $expected }
            Test-WriteRedirected -Dir $mods -AppDataDir $appData -LocalAppDataDir $localAppData -PackagesDir $packages | Should Be $true
            @(Get-ChildItem -LiteralPath $mods -Force).Count | Should Be 0
        }
    }
    It 'removes the probe even when the caller runs with -WhatIf' {
        $global:WhatIfPreference = $true
        try { Test-WriteRedirected -Dir $mods -AppDataDir $appData -LocalAppDataDir $localAppData -PackagesDir $packages | Should Be $false }
        finally { $global:WhatIfPreference = $false }
        @(Get-ChildItem -LiteralPath $mods -Force).Count | Should Be 0
    }
    It 'is false for a folder outside AppData, without writing a probe there' {
        $outside = New-Dir (Join-Path $TestDrive 'elsewhere')
        Test-WriteRedirected -Dir $outside -AppDataDir $appData -LocalAppDataDir $localAppData -PackagesDir $packages | Should Be $false
        @(Get-ChildItem -LiteralPath $outside -Force).Count | Should Be 0
    }
    Context 'is false for a folder whose name only starts like AppData' {
        It 'is false for a folder whose name only starts like AppData, without probing' {
            $sibling = New-Dir (Join-Path $TestDrive 'AppData\Roaming2\mods')
            # Any probe looked up in a private copy would be "found", so only not probing returns false.
            $anyCopy = '^' + [regex]::Escape($packages + '\')
            Mock -ModuleName DeployToMinecraft Test-Path { $true } -ParameterFilter { $LiteralPath -match $anyCopy }
            Test-WriteRedirected -Dir $sibling -AppDataDir $appData -LocalAppDataDir $localAppData -PackagesDir $packages | Should Be $false
            @(Get-ChildItem -LiteralPath $sibling -Force).Count | Should Be 0
        }
    }
    Context 'is true when a folder under LocalAppData shows up in the LocalCache\Local copy' {
        It 'is true when a folder under LocalAppData shows up in the LocalCache\Local copy' {
            $launcher = New-Dir (Join-Path $localAppData 'Launcher\mods')
            $expected = [regex]::Escape((Join-Path $packages 'App_1\LocalCache\Local\Launcher\mods\.spellcraft-deploy-probe-')) + '[0-9a-f]{32}\.tmp$'
            Mock -ModuleName DeployToMinecraft Test-Path { $true } -ParameterFilter { $LiteralPath -match $expected }
            Test-WriteRedirected -Dir $launcher -AppDataDir $appData -LocalAppDataDir $localAppData -PackagesDir $packages | Should Be $true
            @(Get-ChildItem -LiteralPath $launcher -Force).Count | Should Be 0
        }
    }
}

Describe 'Invoke-MinecraftDeploy' {
    Mock -ModuleName DeployToMinecraft Get-CheckoutProblem { $null }
    Mock -ModuleName DeployToMinecraft Test-WriteRedirected { $false }
    Mock -ModuleName DeployToMinecraft Write-Host {}

    It 'copies the jar, removes older Spellcraft jars and keeps other mods' {
        $repo = New-FakeRepo 'happy'
        $mods = New-ModsDir 'happy' @('spellcraft-1.2.2.jar', 'spellcraft-1.0.0.jar', 'fabric-api.jar')
        Invoke-MinecraftDeploy -RepoRoot $repo -ModsDir $mods | Should Be 0
        (Get-Names $mods) -join ',' | Should Be 'fabric-api.jar,spellcraft-9.9.9.jar'
        [System.IO.File]::ReadAllText((Join-Path $mods 'spellcraft-9.9.9.jar')) | Should Be 'new jar'
    }
    It 'replaces a jar of the same version in place' {
        $repo = New-FakeRepo 'same-version' -JarText 'rebuilt'
        $mods = New-ModsDir 'same-version' @('spellcraft-9.9.9.jar')
        Invoke-MinecraftDeploy -RepoRoot $repo -ModsDir $mods | Should Be 0
        (Get-Names $mods) -join ',' | Should Be 'spellcraft-9.9.9.jar'
        [System.IO.File]::ReadAllText((Join-Path $mods 'spellcraft-9.9.9.jar')) | Should Be 'rebuilt'
    }
    It 'stops with 1 and changes nothing when the version line is missing' {
        $repo = New-Dir (Join-Path $TestDrive 'repo-noversion')
        Set-File (Join-Path $repo 'gradle.properties') "a=1`n"
        $mods = New-ModsDir 'noversion' @('spellcraft-1.2.2.jar')
        Invoke-MinecraftDeploy -RepoRoot $repo -ModsDir $mods | Should Be 1
        (Get-Names $mods) -join ',' | Should Be 'spellcraft-1.2.2.jar'
        Assert-MockCalled -ModuleName DeployToMinecraft Write-Host -ParameterFilter { $Object -match "No 'mod_version" }
    }
    Context 'stops with 1 before building when the checkout has a problem' {
        It 'stops with 1 before building when the checkout has a problem' {
            Mock -ModuleName DeployToMinecraft Get-CheckoutProblem { 'the checkout is on branch ''x'', not main.' }
            $repo = New-FakeRepo 'dirty'
            $mods = New-ModsDir 'dirty' @('spellcraft-1.2.2.jar')
            $script:built = $false
            Invoke-MinecraftDeploy -RepoRoot $repo -ModsDir $mods -Build { $script:built = $true; 0 } | Should Be 1
            $script:built | Should Be $false
            (Get-Names $mods) -join ',' | Should Be 'spellcraft-1.2.2.jar'
        }
    }
    Context 'deploys despite a checkout problem with -Force, and says so' {
        It 'deploys despite a checkout problem with -Force, and says so' {
            Mock -ModuleName DeployToMinecraft Get-CheckoutProblem { 'the checkout is on branch ''x'', not main.' }
            $repo = New-FakeRepo 'forced'
            $mods = New-ModsDir 'forced'
            Invoke-MinecraftDeploy -RepoRoot $repo -ModsDir $mods -Force | Should Be 0
            (Get-Names $mods) -join ',' | Should Be 'spellcraft-9.9.9.jar'
            Assert-MockCalled -ModuleName DeployToMinecraft Write-Host -ParameterFilter { $Object -match 'Deploying anyway' }
        }
    }
    It 'stops with 1 when the mods folder does not exist' {
        $repo = New-FakeRepo 'nomods'
        Invoke-MinecraftDeploy -RepoRoot $repo -ModsDir (Join-Path $TestDrive 'missing-mods') | Should Be 1
    }
    Context 'stops with 1 and changes nothing when writes are redirected' {
        It 'stops with 1 and changes nothing when writes are redirected' {
            Mock -ModuleName DeployToMinecraft Test-WriteRedirected { $true }
            $repo = New-FakeRepo 'redirected'
            $mods = New-ModsDir 'redirected' @('spellcraft-1.2.2.jar')
            Invoke-MinecraftDeploy -RepoRoot $repo -ModsDir $mods | Should Be 1
            (Get-Names $mods) -join ',' | Should Be 'spellcraft-1.2.2.jar'
        }
    }
    It 'stops with 2 and changes nothing when the build fails' {
        $repo = New-FakeRepo 'buildfail'
        $mods = New-ModsDir 'buildfail' @('spellcraft-1.2.2.jar')
        Invoke-MinecraftDeploy -RepoRoot $repo -ModsDir $mods -Build { 1 } | Should Be 2
        (Get-Names $mods) -join ',' | Should Be 'spellcraft-1.2.2.jar'
    }
    It 'deploys the jar the build wrote' {
        $repo = New-FakeRepo 'buildok' -NoJar
        $mods = New-ModsDir 'buildok'
        $jar = Join-Path $repo 'build\libs\spellcraft-9.9.9.jar'
        New-Dir (Join-Path $repo 'build\libs') | Out-Null
        Invoke-MinecraftDeploy -RepoRoot $repo -ModsDir $mods -Build ({ [System.IO.File]::WriteAllText($jar, 'fresh'); 0 }.GetNewClosure()) | Should Be 0
        [System.IO.File]::ReadAllText((Join-Path $mods 'spellcraft-9.9.9.jar')) | Should Be 'fresh'
    }
    It 'stops with 1 when there is no built jar' {
        $repo = New-FakeRepo 'nojar' -NoJar
        Invoke-MinecraftDeploy -RepoRoot $repo -ModsDir (New-ModsDir 'nojar') | Should Be 1
    }
    It 'stops with 3 and changes nothing when an old jar is in use' {
        $repo = New-FakeRepo 'locked-old'
        $mods = New-ModsDir 'locked-old' @('spellcraft-1.2.2.jar')
        $stream = [System.IO.File]::Open((Join-Path $mods 'spellcraft-1.2.2.jar'), 'Open', 'Read', 'Read')
        try { Invoke-MinecraftDeploy -RepoRoot $repo -ModsDir $mods | Should Be 3 }
        finally { $stream.Dispose() }
        (Get-Names $mods) -join ',' | Should Be 'spellcraft-1.2.2.jar'
        Assert-MockCalled -ModuleName DeployToMinecraft Write-Host -ParameterFilter { $Object -match 'close Minecraft first.*spellcraft-1\.2\.2\.jar' }
    }
    It 'stops with 3 and changes nothing when the same-version jar is in use' {
        $repo = New-FakeRepo 'locked-same' -JarText 'rebuilt'
        $mods = New-ModsDir 'locked-same' @('spellcraft-9.9.9.jar')
        $stream = [System.IO.File]::Open((Join-Path $mods 'spellcraft-9.9.9.jar'), 'Open', 'Read', 'Read')
        try { Invoke-MinecraftDeploy -RepoRoot $repo -ModsDir $mods | Should Be 3 }
        finally { $stream.Dispose() }
        [System.IO.File]::ReadAllText((Join-Path $mods 'spellcraft-9.9.9.jar')) | Should Be 'spellcraft-9.9.9.jar'
    }
    It 'changes nothing on a dry run, and says what it would do' {
        $repo = New-FakeRepo 'dryrun'
        $mods = New-ModsDir 'dryrun' @('spellcraft-1.2.2.jar')
        Invoke-MinecraftDeploy -RepoRoot $repo -ModsDir $mods -DryRun | Should Be 0
        (Get-Names $mods) -join ',' | Should Be 'spellcraft-1.2.2.jar'
        Assert-MockCalled -ModuleName DeployToMinecraft Write-Host -ParameterFilter { $Object -match 'would remove spellcraft-1\.2\.2\.jar' }
    }
    Context 'stops with 4, keeps the old jars and leaves no partial file when the copy does not match' {
        It 'stops with 4, keeps the old jars and leaves no partial file when the copy does not match' {
            $repo = New-FakeRepo 'badcopy'
            $mods = New-ModsDir 'badcopy' @('spellcraft-1.2.2.jar')
            # The hash of the copy differs from the hash of the built jar.
            Mock -ModuleName DeployToMinecraft Get-FileHash { [pscustomobject]@{ Hash = 'COPY' } } -ParameterFilter { $LiteralPath -like '*.partial' }
            Invoke-MinecraftDeploy -RepoRoot $repo -ModsDir $mods | Should Be 4
            (Get-Names $mods) -join ',' | Should Be 'spellcraft-1.2.2.jar'
        }
    }
    Context 'returns 3 and names the jar when an old jar cannot be removed after the copy' {
        It 'returns 3 and names the jar when an old jar cannot be removed after the copy' {
            $repo = New-FakeRepo 'removefail'
            $mods = New-ModsDir 'removefail' @('spellcraft-1.2.2.jar')
            Mock -ModuleName DeployToMinecraft Remove-Item { throw 'in use' } -ParameterFilter { $LiteralPath -like '*1.2.2.jar' }
            Invoke-MinecraftDeploy -RepoRoot $repo -ModsDir $mods | Should Be 3
            (Get-Names $mods) -join ',' | Should Be 'spellcraft-1.2.2.jar,spellcraft-9.9.9.jar'
            Assert-MockCalled -ModuleName DeployToMinecraft Write-Host -ParameterFilter { $Object -match 'Could not remove spellcraft-1\.2\.2\.jar' }
        }
    }
    It 'replaces a read-only jar of the same version' {
        $repo = New-FakeRepo 'readonly-target' -JarText 'rebuilt'
        $mods = New-ModsDir 'readonly-target' @('spellcraft-9.9.9.jar')
        Set-ItemProperty -LiteralPath (Join-Path $mods 'spellcraft-9.9.9.jar') -Name IsReadOnly -Value $true
        Invoke-MinecraftDeploy -RepoRoot $repo -ModsDir $mods | Should Be 0
        [System.IO.File]::ReadAllText((Join-Path $mods 'spellcraft-9.9.9.jar')) | Should Be 'rebuilt'
    }
    It 'stops with 4, keeps the old jars and leaves no partial file when the rename throws' {
        $repo = New-FakeRepo 'renamefail'
        $mods = New-ModsDir 'renamefail' @('spellcraft-1.2.2.jar')
        # A folder with the jar's name: the rename cannot put a file there.
        New-Dir (Join-Path $mods 'spellcraft-9.9.9.jar') | Out-Null
        Invoke-MinecraftDeploy -RepoRoot $repo -ModsDir $mods | Should Be 4
        (Get-Names $mods) -join ',' | Should Be 'spellcraft-1.2.2.jar,spellcraft-9.9.9.jar'
        Test-Path -LiteralPath (Join-Path $mods 'spellcraft-9.9.9.jar') -PathType Container | Should Be $true
        Assert-MockCalled -ModuleName DeployToMinecraft Write-Host -ParameterFilter { $Object -match 'Could not install spellcraft-9\.9\.9\.jar.*Old jars kept' }
    }
    It 'removes a partial file left by an earlier run' {
        $repo = New-FakeRepo 'stale-partial'
        $mods = New-ModsDir 'stale-partial' @('spellcraft-1.2.2.jar.partial', 'other.jar.partial')
        Invoke-MinecraftDeploy -RepoRoot $repo -ModsDir $mods | Should Be 0
        (Get-Names $mods) -join ',' | Should Be 'other.jar.partial,spellcraft-9.9.9.jar'
    }
    It 'keeps a partial file left by an earlier run on a dry run' {
        $repo = New-FakeRepo 'stale-partial-dry'
        $mods = New-ModsDir 'stale-partial-dry' @('spellcraft-1.2.2.jar.partial')
        Invoke-MinecraftDeploy -RepoRoot $repo -ModsDir $mods -DryRun | Should Be 0
        (Get-Names $mods) -join ',' | Should Be 'spellcraft-1.2.2.jar.partial'
    }
    It 'prints the full mods path when given one with a trailing separator' {
        $repo = New-FakeRepo 'trailing'
        $mods = New-ModsDir 'trailing'
        Invoke-MinecraftDeploy -RepoRoot $repo -ModsDir ($mods + '\') | Should Be 0
        Assert-MockCalled -ModuleName DeployToMinecraft Write-Host -ParameterFilter { $Object -eq "Deployed spellcraft-9.9.9.jar (built $((Get-Item -LiteralPath (Join-Path $repo 'build\libs\spellcraft-9.9.9.jar')).LastWriteTime.ToString('yyyy-MM-dd HH:mm'))) to $mods." }
    }
    Context 'stops with 4 and keeps the old jars when the installed jar does not match after the rename' {
        It 'stops with 4 and keeps the old jars when the installed jar does not match after the rename' {
            $repo = New-FakeRepo 'badrename'
            $mods = New-ModsDir 'badrename' @('spellcraft-1.2.2.jar')
            $target = Join-Path $mods 'spellcraft-9.9.9.jar'
            Mock -ModuleName DeployToMinecraft Get-FileHash { [pscustomobject]@{ Hash = 'TARGET' } } -ParameterFilter { $LiteralPath -eq $target }
            Invoke-MinecraftDeploy -RepoRoot $repo -ModsDir $mods | Should Be 4
            (Get-Names $mods) -join ',' | Should Be 'spellcraft-1.2.2.jar,spellcraft-9.9.9.jar'
        }
    }
}

Describe 'Deploy-ToMinecraft.ps1 (the real script; changes nothing)' {
    It 'takes a relative -ModsDir from the folder it is run in' {
        $script = Join-Path $PSScriptRoot '..\Deploy-ToMinecraft.ps1'
        $cwd = New-Dir (Join-Path $TestDrive 'caller')
        Push-Location -LiteralPath $cwd
        try { $out = @(powershell.exe -NoProfile -ExecutionPolicy Bypass -File $script -SkipBuild -Force -ModsDir 'nope' 2>&1) }
        finally { Pop-Location }
        $LASTEXITCODE | Should Be 1
        $expected = 'No mods folder at ' + (Join-Path $cwd 'nope') + '.'
        ($out -join "`n") | Should Match ([regex]::Escape($expected))
    }
    It 'defaults to the game folder of the NeoForge version in gradle.properties' {
        $script = Join-Path $PSScriptRoot '..\Deploy-ToMinecraft.ps1'
        $repo = (Resolve-Path (Join-Path $PSScriptRoot '..\..')).Path
        $appData = $env:APPDATA
        $env:APPDATA = New-Dir (Join-Path $TestDrive 'roaming')
        try {
            $expected = "No mods folder at $(Get-DefaultModsDir -RepoRoot $repo -AppData $env:APPDATA)."
            $out = @(powershell.exe -NoProfile -ExecutionPolicy Bypass -File $script -SkipBuild -Force 2>&1)
        } finally { $env:APPDATA = $appData }
        $LASTEXITCODE | Should Be 1
        ($out -join "`n") | Should Match ([regex]::Escape($expected))
    }
}
