param(
    [Parameter(Mandatory = $true)][string]$LightningTechJar,
    [Parameter(Mandatory = $true)][string]$ThunderboltJar,
    [string]$JavaHome = $env:JAVA_HOME,
    [ValidateSet('core', 'ae2', 'lt', 'anvil', 'lt-anvil')][string[]]$Modes = @('core', 'ae2', 'lt'),
    [string[]]$Suites = @('p0', 'p1', 'activation', 'creative', 'phase_flight', 'overload', 'p2', 'parking', 'death', 'actions', 'compat', 'tools', 'menus', 'menu_interactions', 'identity', 'maps', 'state', 'snapshots', 'equipment', 'release', 'ticks'),
    [switch]$Restart,
    [switch]$CapacityRestart,
    [switch]$AdmissionRestart,
    [switch]$CarrierRestart,
    [switch]$RecoveryRestart,
    [switch]$TaskRestart,
    [switch]$Curios,
    [switch]$CuriosRestart,
    [switch]$Mekanism,
    [switch]$MekanismRestart,
    [ValidateSet('corpse', 'tombstone')][string]$GraveMod,
    [switch]$Build
)

$ErrorActionPreference = 'Stop'
$repo = Split-Path -Parent $PSScriptRoot
$java = Join-Path $JavaHome 'bin/java.exe'
if (!(Test-Path -LiteralPath $java)) { throw 'JavaHome must point to a Java 21 installation.' }
foreach ($jar in @($LightningTechJar, $ThunderboltJar)) {
    if (!(Test-Path -LiteralPath $jar -PathType Leaf)) { throw "Missing dependency jar: $jar" }
}
if (Test-Path -LiteralPath '/tmp/thunderbolt-reborn-benchmark.lock') { throw 'Thunderbolt benchmark lock is active.' }
$env:JAVA_HOME = $JavaHome
$stamp = Get-Date -Format 'yyyyMMdd-HHmmss'
$reportDirectory = Join-Path $repo "build/workstation-verification/$stamp"
New-Item -ItemType Directory -Path $reportDirectory -Force | Out-Null
$results = [System.Collections.Generic.List[object]]::new()
$common = @('--no-daemon', '--max-workers=2', "-PlightningTechJar=$LightningTechJar", "-PthunderboltJar=$ThunderboltJar")
$init = @('-I', 'scripts/pigmee-p0-test.init.gradle')

function Invoke-Validation([string]$Name, [string[]]$Arguments, [string]$PassMarker = '', [int]$ExpectedExit = 0) {
    if (Test-Path -LiteralPath '/tmp/thunderbolt-reborn-benchmark.lock') { throw 'Thunderbolt benchmark lock is active.' }
    Write-Host "Running $Name"
    $log = Join-Path $reportDirectory "$Name.log"
    $timer = [System.Diagnostics.Stopwatch]::StartNew()
    & (Join-Path $repo 'gradlew.bat') @common @Arguments *> $log
    $exitCode = $LASTEXITCODE
    $timer.Stop()
    $text = Get-Content -LiteralPath $log -Raw
    $expectedResult = if ($ExpectedExit -eq 86) { $exitCode -ne 0 -and $text.Contains('exit value 86') } else { $exitCode -eq $ExpectedExit }
    $passed = $expectedResult -and (!$PassMarker -or $text.Contains($PassMarker))
    if ($Arguments -contains '-PpigmeeWithAnvilCraft=true') { $passed = $passed -and $text.Contains('(anvilcraft)') }
    if ($Arguments -contains '-PpigmeeWithLightningTech=true') { $passed = $passed -and $text.Contains('(ae2lt)') }
    if ($Arguments -contains '-PpigmeeWithCurios=true') { $passed = $passed -and $text.Contains('(curios)') }
    if ($Arguments -contains '-PpigmeeWithMekanism=true') { $passed = $passed -and $text.Contains('(mekanism)') }
    if ($Arguments -contains '-PpigmeeWithAe2=true') { $passed = $passed -and $text.Contains('(ae2)') }
    if ($GraveMod -and $Arguments -contains "-PpigmeeGraveMod=$GraveMod") {
        $passed = $passed -and $text.Contains("($GraveMod)")
    }
    $results.Add([pscustomobject]@{ name = $Name; passed = $passed; exitCode = $exitCode; seconds = [math]::Round($timer.Elapsed.TotalSeconds, 1) })
    $results | ConvertTo-Json -Depth 4 | Set-Content -LiteralPath (Join-Path $reportDirectory 'results.json') -Encoding utf8
    if (!$passed) { Get-Content -LiteralPath $log -Tail 35; throw "Validation failed: $Name ($log)" }
    Write-Host "Passed $Name"
}

$verificationLease = & (Join-Path $PSScriptRoot 'pigmee-verification-lock.ps1') -Repo $repo
Push-Location $repo
try {
    if ($Build) { Invoke-Validation 'build' @('build') }
    foreach ($mode in $Modes) {
        $runtime = @(switch ($mode) {
            'ae2' { @('-PpigmeeWithAe2=true') }
            'lt' { @('-PpigmeeWithLightningTech=true') }
            'anvil' { @('-PpigmeeWithAnvilCraft=true') }
            'lt-anvil' { @('-PpigmeeWithLightningTech=true', '-PpigmeeWithAnvilCraft=true') }
            default { @() }
        })
        if ($Curios) { $runtime += '-PpigmeeWithCurios=true' }
        if ($Mekanism) { $runtime += '-PpigmeeWithMekanism=true' }
        if ($GraveMod) { $runtime += "-PpigmeeGraveMod=$GraveMod" }
        foreach ($suite in $Suites) {
            if ($suite -notmatch '^(p0|p1|activation|creative|phase_flight|overload|p2|parking|carrier|death|grave|recovery|actions|compat|tools|menus|menu_interactions|identity|maps|state|snapshots|equipment|curios|release|ticks|commands|observation|target_actions|authority|task_diagnostics|performance|recipes|recipe_ae2|ae2_commands|gateway|mcp|navigation|production|mekanism|electric_production|tianshu)$') { throw "Unknown suite: $suite" }
            $name = "$mode-$suite"
            Invoke-Validation $name ($init + $runtime + @("-PpigmeeTestNamespace=pigmeecraft_pigmee_$suite", "-PpigmeeGameTestDirectory=matrix-$stamp-$name", 'runGameTestServer')) 'required tests passed'
        }
        if ($CarrierRestart) {
            $directory = "carrier-$stamp-$mode"
            $serverDirectory = Join-Path $repo "build/p0-validation/$directory"
            New-Item -ItemType Directory -Path $serverDirectory -Force | Out-Null
            Set-Content -LiteralPath (Join-Path $serverDirectory 'eula.txt') -Value 'eula=true'
            Set-Content -LiteralPath (Join-Path $serverDirectory 'server.properties') -Value @(
                'online-mode=false', 'server-ip=127.0.0.1', 'server-port=0', 'view-distance=2',
                'simulation-distance=2', 'level-type=minecraft:flat', 'level-seed=0')
            foreach ($phase in @('carrier_pack', 'carrier_deploy', 'carrier_crash', 'carrier_verify_crash')) {
                $marker = "PIGMEE_RESTART_$($phase.ToUpperInvariant())_PASS"
                $exit = if ($phase -eq 'carrier_crash') { 86 } else { 0 }
                Invoke-Validation "$mode-$phase" ($init + $runtime + @("-PpigmeeRestartDirectory=$directory",
                    "-PpigmeeRestartPhase=$phase", 'runServer')) $marker $exit
            }
        }
    }
    if ($RecoveryRestart) {
        $directory = "recovery-$stamp"
        $serverDirectory = Join-Path $repo "build/p0-validation/$directory"
        New-Item -ItemType Directory -Path $serverDirectory -Force | Out-Null
        Set-Content -LiteralPath (Join-Path $serverDirectory 'eula.txt') -Value 'eula=true'
        Set-Content -LiteralPath (Join-Path $serverDirectory 'server.properties') -Value @(
            'online-mode=false', 'server-ip=127.0.0.1', 'server-port=0', 'view-distance=2',
            'simulation-distance=2', 'level-type=minecraft:flat', 'level-seed=0')
        foreach ($phase in @('recovery_prepare', 'recovery_crash', 'recovery_verify')) {
            $marker = "PIGMEE_RESTART_$($phase.ToUpperInvariant())_PASS"
            $exit = if ($phase -eq 'recovery_crash') { 86 } else { 0 }
            Invoke-Validation "restart-$phase" ($init + @("-PpigmeeRestartDirectory=$directory",
                "-PpigmeeRestartPhase=$phase", 'runServer')) $marker $exit
        }
    }
    if ($TaskRestart) {
        $directory = "tasks-$stamp"
        $serverDirectory = Join-Path $repo "build/p0-validation/$directory"
        New-Item -ItemType Directory -Path $serverDirectory -Force | Out-Null
        Set-Content -LiteralPath (Join-Path $serverDirectory 'eula.txt') -Value 'eula=true'
        Set-Content -LiteralPath (Join-Path $serverDirectory 'server.properties') -Value @('online-mode=false', 'server-ip=127.0.0.1', 'server-port=0', 'view-distance=2', 'simulation-distance=2')
        foreach ($phase in @('tasks_prepare', 'tasks_verify')) {
            $marker = if ($phase -eq 'tasks_prepare') { 'PIGMEE_TASKS_PREPARE_PASS' } else { 'PIGMEE_TASKS_VERIFY_PASS' }
            Invoke-Validation $phase ($init + @("-PpigmeeRestartDirectory=$directory", "-PpigmeeRestartPhase=$phase", 'runServer')) $marker
        }
    }
    if ($Restart -or $CapacityRestart) {
        $directory = "restart-$stamp"
        $serverDirectory = Join-Path $repo "build/p0-validation/$directory"
        New-Item -ItemType Directory -Path $serverDirectory -Force | Out-Null
        Set-Content -LiteralPath (Join-Path $serverDirectory 'eula.txt') -Value 'eula=true'
        Set-Content -LiteralPath (Join-Path $serverDirectory 'server.properties') -Value @('online-mode=false', 'server-ip=127.0.0.1', 'server-port=0', 'view-distance=2', 'simulation-distance=2')
        $phases = @(
            @{ phase = 'prepare'; marker = 'PIGMEE_RESTART_PREPARE_PASS'; exit = 0 },
            @{ phase = 'verify'; marker = 'PIGMEE_RESTART_VERIFY_PASS'; exit = 0 },
            @{ phase = 'crash'; marker = 'PIGMEE_CRASH_INJECTION_EXPECTED_EXIT_86'; exit = 86 },
            @{ phase = 'verify_crash'; marker = 'PIGMEE_CRASH_RECOVERY_PASS'; exit = 0 }
        )
        if ($Restart) {
            foreach ($phase in $phases) {
                Invoke-Validation "restart-$($phase.phase)" ($init + @("-PpigmeeRestartDirectory=$directory", "-PpigmeeRestartPhase=$($phase.phase)", 'runServer')) $phase.marker $phase.exit
            }
        }
        $capacityDirectory = "$directory-capacity"
        $capacityServerDirectory = Join-Path $repo "build/p0-validation/$capacityDirectory"
        New-Item -ItemType Directory -Path $capacityServerDirectory -Force | Out-Null
        Copy-Item -LiteralPath (Join-Path $serverDirectory 'eula.txt') -Destination $capacityServerDirectory
        Copy-Item -LiteralPath (Join-Path $serverDirectory 'server.properties') -Destination $capacityServerDirectory
        foreach ($capacityPhase in @('prepare_capacity', 'verify_capacity')) {
            $marker = if ($capacityPhase -eq 'prepare_capacity') { 'PIGMEE_CAPACITY_RESTART_PREPARE_PASS' } else { 'PIGMEE_CAPACITY_RESTART_VERIFY_PASS' }
            Invoke-Validation "restart-$capacityPhase" ($init + @("-PpigmeeRestartDirectory=$capacityDirectory", "-PpigmeeRestartPhase=$capacityPhase", 'runServer')) $marker
        }
    }
    if ($Restart -or $AdmissionRestart) {
        foreach ($admissionMode in $Modes) {
            $admissionDirectory = "admission-$stamp-$admissionMode"
            $admissionServerDirectory = Join-Path $repo "build/p0-validation/$admissionDirectory"
            New-Item -ItemType Directory -Path $admissionServerDirectory -Force | Out-Null
            Set-Content -LiteralPath (Join-Path $admissionServerDirectory 'eula.txt') -Value 'eula=true'
            Set-Content -LiteralPath (Join-Path $admissionServerDirectory 'server.properties') -Value @('online-mode=false', 'server-ip=127.0.0.1', 'server-port=0', 'view-distance=2', 'simulation-distance=2', 'level-type=minecraft:flat', 'level-seed=0')
            $admissionRuntime = switch ($admissionMode) { 'ae2' { @('-PpigmeeWithAe2=true') } 'lt' { @('-PpigmeeWithLightningTech=true') } 'anvil' { @('-PpigmeeWithAnvilCraft=true') } 'lt-anvil' { @('-PpigmeeWithLightningTech=true', '-PpigmeeWithAnvilCraft=true') } default { @() } }
            foreach ($admissionPhase in @('prepare_admission','verify_admission')) {
                $marker = if ($admissionPhase -eq 'prepare_admission') { 'PIGMEE_ADMISSION_SHUTDOWN_PREPARE_PASS' } else { 'PIGMEE_ADMISSION_SHUTDOWN_VERIFY_PASS' }
                Invoke-Validation "$admissionMode-$admissionPhase" ($init + $admissionRuntime + @("-PpigmeeRestartDirectory=$admissionDirectory", "-PpigmeeRestartPhase=$admissionPhase", 'runServer')) $marker
            }
        }
    }
    $optionalRestarts = @(
        @{ enabled = $CuriosRestart; mod = 'curios'; flag = '-PpigmeeWithCurios=true'; phases = @('curios_equip', 'curios_remove', 'curios_restore') },
        @{ enabled = $MekanismRestart; mod = 'mekanism'; flag = '-PpigmeeWithMekanism=true'; phases = @('mekanism_expose', 'mekanism_remove', 'mekanism_restore') }
    )
    foreach ($restartSpec in $optionalRestarts | Where-Object { $_.enabled }) {
        $directory = "$($restartSpec.mod)-restart-$stamp"
        $serverDirectory = Join-Path $repo "build/p0-validation/$directory"
        New-Item -ItemType Directory -Path $serverDirectory -Force | Out-Null
        Set-Content -LiteralPath (Join-Path $serverDirectory 'eula.txt') -Value 'eula=true'
        Set-Content -LiteralPath (Join-Path $serverDirectory 'server.properties') -Value @(
            'online-mode=false', 'server-ip=127.0.0.1', 'server-port=0', 'view-distance=2',
            'simulation-distance=2', 'level-type=minecraft:flat', 'level-seed=0')
        foreach ($phase in $restartSpec.phases) {
            $optional = if ($phase -notlike '*_remove') { @($restartSpec.flag) } else { @() }
            $marker = "PIGMEE_RESTART_$($phase.ToUpperInvariant())_PASS"
            Invoke-Validation "restart-$phase" ($init + $optional + @("-PpigmeeRestartDirectory=$directory",
                "-PpigmeeRestartPhase=$phase", 'runServer')) $marker
        }
    }
    Write-Host "All $($results.Count) validations passed. Report: $reportDirectory/results.json"
} finally { Pop-Location; $verificationLease.Dispose() }
