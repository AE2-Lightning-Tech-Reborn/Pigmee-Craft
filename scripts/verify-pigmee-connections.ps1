param(
    [Parameter(Mandatory = $true)][string]$LightningTechJar,
    [Parameter(Mandatory = $true)][string]$ThunderboltJar,
    [string]$JavaHome = $env:JAVA_HOME,
    [ValidateSet('core', 'ae2', 'lt', 'anvil', 'lt-anvil')][string]$Mode = 'core',
    [switch]$LargeSnapshots,
    [switch]$MenuPressure,
    [int]$CompressionThreshold = 256
)
$ErrorActionPreference = 'Stop'
if ($MenuPressure -and !$LargeSnapshots) { throw 'MenuPressure requires LargeSnapshots.' }
$repo = Split-Path -Parent $PSScriptRoot
$java = Join-Path $JavaHome 'bin/java.exe'
foreach ($path in @($java, $LightningTechJar, $ThunderboltJar)) {
    if (!(Test-Path -LiteralPath $path -PathType Leaf)) { throw "Missing dependency: $path" }
}
$name = "connections-$(Get-Date -Format 'yyyyMMdd-HHmmss-fff')-$Mode"
$root = Join-Path $repo "build/p0-validation/$name"
$shared = Join-Path $root 'shared'
New-Item -ItemType Directory -Path $shared | Out-Null
$serverDirectory = Join-Path $root 'server'
New-Item -ItemType Directory -Path $serverDirectory | Out-Null
$listener = [System.Net.Sockets.TcpListener]::new([System.Net.IPAddress]::Loopback, 0)
$listener.Start(); $port = $listener.LocalEndpoint.Port; $listener.Stop()
Set-Content -LiteralPath (Join-Path $serverDirectory 'eula.txt') -Value 'eula=true'
Set-Content -LiteralPath (Join-Path $serverDirectory 'server.properties') -Value @(
    'online-mode=false', 'server-ip=127.0.0.1', "server-port=$port", 'view-distance=4', 'simulation-distance=5',
    'spawn-protection=0', 'level-type=minecraft:flat', 'difficulty=peaceful', 'max-tick-time=60000', "network-compression-threshold=$CompressionThreshold",
    'generator-settings={"layers":[{"block":"minecraft:bedrock","height":1},{"block":"minecraft:dirt","height":2},{"block":"minecraft:grass_block","height":1}],"biome":"minecraft:plains","structure_overrides":[]}')
$env:JAVA_HOME = $JavaHome
$arguments = @('--no-daemon', '--max-workers=2', '-I', 'scripts/pigmee-p0-test.init.gradle',
    "-PlightningTechJar=$LightningTechJar", "-PthunderboltJar=$ThunderboltJar", '-PpigmeeRemoteView=true',
    "-PpigmeeConnectionDirectory=$shared", "-PpigmeeRestartDirectory=$name/server", "-PpigmeeClientDirectory=$name/owner",
    '-PpigmeeClientUsername=PigmeeOwnerQA', '-PpigmeeConnectionRole=owner', "-PpigmeeConnectionEndpoint=127.0.0.1:$port")
if ($Mode -eq 'ae2') { $arguments += '-PpigmeeWithAe2=true' }
if ($Mode -in @('lt', 'lt-anvil')) { $arguments += '-PpigmeeWithLightningTech=true' }
if ($Mode -in @('anvil', 'lt-anvil')) { $arguments += '-PpigmeeWithAnvilCraft=true' }
if ($LargeSnapshots) { $arguments += '-PpigmeeLargeSnapshots=true' }
if ($MenuPressure) { $arguments += '-PpigmeeMenuPressure=true' }
$processes = [System.Collections.Generic.List[object]]::new()
function ArgLine([string]$Value) { return '"' + $Value.Replace('\', '/').Replace('"', '\"') + '"' }
function Start-Probe([string]$Role, [string]$Run) {
    $directory = if ($Role -eq 'server') { $serverDirectory } else { Join-Path $root $Role }
    if ($Role -ne 'server') {
        New-Item -ItemType Directory -Path $directory -Force | Out-Null
        Set-Content -LiteralPath (Join-Path $directory 'options.txt') -Encoding utf8 -Value @(
            'onboardAccessibility:false', 'fullscreen:false', 'pauseOnLostFocus:false', 'renderDistance:4', 'simulationDistance:5', 'maxFps:40', 'guiScale:2')
    }
    $moddev = Join-Path $repo 'build/p0-validation/moddev'
    $vm = Get-Content -LiteralPath (Join-Path $moddev "$($Run)RunVmArgs.txt")
    $program = Get-Content -LiteralPath (Join-Path $moddev "$($Run)RunProgramArgs.txt")
    if ($Role -ne 'server') { $program = $program -replace '^PigmeeOwnerQA$', $(if ($Role -eq 'intruder') { 'PigmeeOtherQA' } else { 'PigmeeOwnerQA' }) }
    $classpath = @((Join-Path $repo 'build/p0-validation/classes/java/main'), (Join-Path $repo 'build/p0-validation/resources/main'),
        (Join-Path $moddev 'artifacts/neoforge-21.1.220.jar')) + @(Get-Content -LiteralPath (Join-Path $moddev "$($Run)LegacyClasspath.txt")) `
        + @(Get-Content -LiteralPath (Join-Path $moddev 'pigmeeConnectionRuntimeClasspath.txt'))
    $launcher = Get-ChildItem -LiteralPath (Join-Path $env:USERPROFILE '.gradle/caches/modules-2/files-2.1/net.neoforged/DevLaunch/1.0.2') -Recurse -Filter '*.jar' | Select-Object -First 1
    if (!$launcher) { throw 'DevLaunch runtime is missing.' }
    $classpath += $launcher.FullName
    $folders = @('classes/java/main', 'resources/main', 'classes/java/jdb', 'resources/jdb') | ForEach-Object { 'pigmeecraft%%' + (Join-Path $repo "build/p0-validation/$_").Replace('\', '/') }
    $vmPath = Join-Path $directory 'launch-vm.txt'; $programPath = Join-Path $directory 'launch-program.txt'
    $vm += @( (ArgLine ("-Dfml.modFolders=" + ($folders -join ';'))), '-cp', (ArgLine ($classpath -join ';')) )
    if ($Role -ne 'server') { $vm += "-Dpigmeecraft.pigmeeConnectionRole=$Role" }
    Set-Content -LiteralPath $vmPath -Value $vm -Encoding utf8NoBOM
    Set-Content -LiteralPath $programPath -Value $program -Encoding utf8NoBOM
    $process = Start-Process -FilePath $java -ArgumentList @((ArgLine "@$vmPath"), 'net.neoforged.devlaunch.Main', (ArgLine "@$programPath")) `
        -WorkingDirectory $directory -WindowStyle Hidden -PassThru -RedirectStandardOutput (Join-Path $directory 'stdout.log') -RedirectStandardError (Join-Path $directory 'stderr.log')
    $processes.Add([pscustomobject]@{ role = $Role; process = $process; directory = $directory })
    Write-Host "Started $Role process $($process.Id)"
    return $process
}
function Wait-Signal([string]$Signal, [int]$Seconds = 240) {
    $deadline = (Get-Date).AddSeconds($Seconds)
    while (!(Test-Path -LiteralPath (Join-Path $shared $Signal))) {
        if (Test-Path -LiteralPath (Join-Path $shared 'server-fail')) { throw (Get-Content -LiteralPath (Join-Path $shared 'server-fail') -Raw) }
        foreach ($entry in $processes) {
            $entry.process.Refresh()
            if ($entry.process.HasExited -and $entry.role -eq 'server') { throw 'Dedicated probe server exited before the required signal.' }
            $report = Join-Path $entry.directory "pigmee-connection-$($entry.role)-result.txt"
            if (Test-Path -LiteralPath $report) { if ((Get-Content -LiteralPath $report -Raw).Contains('_FAIL')) { throw (Get-Content -LiteralPath $report -Raw) } }
            elseif ($entry.process.HasExited -and $entry.role -ne 'server') { throw "Client $($entry.role) exited without a probe result." }
        }
        if ((Get-Date) -gt $deadline) { throw "Timeout waiting for $Signal" }
        Start-Sleep -Milliseconds 500
    }
}
function Wait-Client($Process, [string]$Role) {
    if (!$Process.WaitForExit(60000)) { throw "Client $Role did not exit" }
    $report = Join-Path $root "$Role/pigmee-connection-$Role-result.txt"
    if (!(Test-Path -LiteralPath $report) -or !(Get-Content -LiteralPath $report -Raw).StartsWith("PIGMEE_CONNECTION_CLIENT_$($Role.ToUpperInvariant())_PASS") -or $Process.ExitCode -ne 0) { throw "Client $Role failed ($report)" }
}
$verificationLease = & (Join-Path $PSScriptRoot 'pigmee-verification-lock.ps1') -Repo $repo
Push-Location $repo
try {
    & (Join-Path $repo 'gradlew.bat') @arguments compileJdbJava processJdbResources writePigmeeConnectionClasspath prepareServerRun preparePigmeeClientRun *> (Join-Path $root 'prepare.log')
    if ($LASTEXITCODE -ne 0) { throw "Connection probe compile/prepare failed: $root/prepare.log" }
    $server = Start-Probe 'server' 'server'; Wait-Signal 'server-ready'
    $owner = Start-Probe 'owner' 'pigmeeClient'; Wait-Signal 'owner-heartbeat'
    $intruder = Start-Probe 'intruder' 'pigmeeClient'; Wait-Signal 'intruder-pass'; Wait-Client $intruder 'intruder'
    Wait-Signal 'reconnect-ready'; Wait-Client $owner 'owner'
    $reconnect = Start-Probe 'reconnect' 'pigmeeClient'; Wait-Signal 'server-pass'; Wait-Client $reconnect 'reconnect'
    if (!$server.WaitForExit(60000) -or $server.ExitCode -ne 0) { throw 'Dedicated server failed clean shutdown.' }
    if (Test-Path -LiteralPath (Join-Path $serverDirectory 'world/data/pigmeecraft_pigmee_p0.running')) { throw 'Connection suite did not complete a verified workstation save.' }
    $serverLog = Get-Content -LiteralPath (Join-Path $serverDirectory 'stdout.log') -Raw
    if (!$serverLog.Contains('All dimensions are saved')) { throw 'Dedicated server did not finish world save.' }
    if ($serverLog.Contains('Exception caught in connection') -or $serverLog.Contains('P0 disabled or not server thread')) { throw 'Connection packet handler failed during shutdown.' }
    if ($Mode -in @('ae2','lt','lt-anvil') -and !$serverLog.Contains('(ae2)')) { throw 'The requested AE2 runtime was not loaded.' }
    if ($Mode -in @('lt','lt-anvil') -and !$serverLog.Contains('(ae2lt)')) { throw 'The requested LT runtime was not loaded.' }
    if ($Mode -in @('anvil','lt-anvil') -and !$serverLog.Contains('(anvilcraft)')) { throw 'The requested AnvilCraft runtime was not loaded.' }
    if (!(Test-Path -LiteralPath (Join-Path $shared 'shutdown-packets-sent'))) { throw 'Client did not exercise packets during server shutdown.' }
    if ($LargeSnapshots -and !(Test-Path -LiteralPath (Join-Path $shared 'large-snapshots-pass'))) { throw 'Large inventory/menu scenario did not complete.' }
    if ($MenuPressure -and !(Test-Path -LiteralPath (Join-Path $shared 'menu-pressure-pass'))) { throw 'Menu pressure scenario did not complete.' }
    [pscustomobject]@{ passed = $true; mode = $Mode; server = 'dedicated'; clients = 3; transport = 'TCP loopback'; largeSnapshots = [bool]$LargeSnapshots; menuPressure = [bool]$MenuPressure; compressionThreshold = $CompressionThreshold } |
        ConvertTo-Json | Set-Content -LiteralPath (Join-Path $root 'results.json') -Encoding utf8
    Write-Host "Connection lifecycle passed. Report: $root/results.json"
} finally {
    foreach ($entry in $processes) {
        $entry.process.Refresh()
        if (!$entry.process.HasExited) {
            $actual = Get-CimInstance Win32_Process -Filter "ProcessId=$($entry.process.Id)"
            if ($actual -and $actual.CommandLine.Replace('/', '\') -like "*$root*launch-vm.txt*") { Stop-Process -Id $entry.process.Id -Force }
        }
    }
    Pop-Location
    $verificationLease.Dispose()
}
