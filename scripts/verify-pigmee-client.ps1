param(
    [Parameter(Mandatory = $true)][string]$SourceWorld,
    [Parameter(Mandatory = $true)][string]$LightningTechJar,
    [Parameter(Mandatory = $true)][string]$ThunderboltJar,
    [string]$JavaHome = $env:JAVA_HOME,
    [ValidateSet('basic', 'actions', 'remote', 'shutdown', 'overlap', 'lifecycle', 'menus', 'carrier', 'dimension', 'capacity', 'hands', 'gear', 'visuals', 'state', 'gateway', 'ui')][string]$Probe = 'remote',
    [ValidateSet('vanilla', 'sodium', 'embeddium')][string]$Renderer = 'vanilla',
    [string]$RendererJar,
    [ValidateSet('core', 'ae2', 'lt', 'anvil', 'lt-anvil')][string]$Mode = 'core',
    [switch]$Curios,
    [switch]$Mekanism,
    [switch]$Negative,
    [switch]$Restore
)

$ErrorActionPreference = 'Stop'
if ($Negative -and $Probe -ne 'overlap') { throw 'Negative coordinates apply to the overlap probe.' }
if ($Restore -and $Probe -notin @('basic', 'shutdown')) { throw 'Restore requires the basic activation or active-view shutdown probe.' }
$repo = Split-Path -Parent $PSScriptRoot
$world = (Resolve-Path -LiteralPath $SourceWorld).Path
if (!(Test-Path -LiteralPath (Join-Path $world 'level.dat'))) { throw 'SourceWorld must be a clean, saved PigmeeQA world.' }
if (Test-Path -LiteralPath (Join-Path $world 'data/pigmeecraft_pigmee_p0.running')) { throw 'SourceWorld has an unfinished workstation save.' }
foreach ($path in @((Join-Path $JavaHome 'bin/java.exe'), $LightningTechJar, $ThunderboltJar)) {
    if (!(Test-Path -LiteralPath $path -PathType Leaf)) { throw "Missing dependency: $path" }
}
if ($Renderer -ne 'vanilla' -and !(Test-Path -LiteralPath $RendererJar -PathType Leaf)) { throw 'RendererJar is required for an optional renderer.' }
$name = "client-$(Get-Date -Format 'yyyyMMdd-HHmmss-fff')-$Mode-$Renderer-$Probe"
$directory = Join-Path $repo "build/p0-validation/$name"
if (Test-Path -LiteralPath $directory) { throw 'Client validation needs a new directory.' }
New-Item -ItemType Directory -Path (Join-Path $directory 'saves') | Out-Null
Copy-Item -LiteralPath $world -Destination (Join-Path $directory 'saves/PigmeeQA') -Recurse
if ($Renderer -ne 'vanilla') {
    New-Item -ItemType Directory -Path (Join-Path $directory 'mods') | Out-Null
    Copy-Item -LiteralPath $RendererJar -Destination (Join-Path $directory 'mods')
}
Set-Content -LiteralPath (Join-Path $directory 'options.txt') -Encoding utf8 -Value @(
    'onboardAccessibility:false', 'fullscreen:false', 'pauseOnLostFocus:false',
    'renderDistance:4', 'simulationDistance:5', 'maxFps:60', 'guiScale:2')
$arguments = @('--no-daemon', '--max-workers=2', '-I', 'scripts/pigmee-p0-test.init.gradle',
    "-PlightningTechJar=$LightningTechJar", "-PthunderboltJar=$ThunderboltJar", "-PpigmeeClientDirectory=$name")
if ($Mode -eq 'ae2') { $arguments += '-PpigmeeWithAe2=true' }
if ($Mode -in @('lt', 'lt-anvil')) { $arguments += '-PpigmeeWithLightningTech=true' }
if ($Mode -in @('anvil', 'lt-anvil')) { $arguments += '-PpigmeeWithAnvilCraft=true' }
if ($Curios) { $arguments += '-PpigmeeWithCurios=true' }
if ($Mekanism) { $arguments += '-PpigmeeWithMekanism=true' }
if ($Probe -eq 'actions') { $arguments += '-PpigmeeActionClientProbe=true' }
if ($Probe -eq 'menus') { $arguments += '-PpigmeeMenuClientProbe=true' }
if ($Probe -eq 'carrier') { $arguments += '-PpigmeeCarrierClientProbe=true' }
if ($Probe -eq 'dimension') { $arguments += @('-PpigmeeRemoteView=true', '-PpigmeeDimensionClientProbe=true') }
if ($Probe -eq 'capacity') { $arguments += '-PpigmeeCapacityClientProbe=true' }
if ($Probe -eq 'hands') { $arguments += '-PpigmeeHandClientProbe=true' }
if ($Probe -eq 'gear') { $arguments += '-PpigmeeGearClientProbe=true' }
if ($Probe -eq 'visuals') { $arguments += '-PpigmeeVisualStateProbe=true' }
if ($Probe -eq 'state') { $arguments += '-PpigmeePlayerStateProbe=true' }
if ($Probe -eq 'gateway') { $arguments += '-PpigmeeGatewayClientProbe=true' }
if ($Probe -eq 'ui') { $arguments += '-PpigmeeUiClientProbe=true' }
if ($Probe -eq 'overlap') { $arguments += @('-PpigmeeRemoteView=true', '-PpigmeeOverlapClientProbe=true') }
if ($Probe -eq 'lifecycle') { $arguments += @('-PpigmeeRemoteView=true', '-PpigmeeViewLifecycleProbe=true') }
if ($Negative) {
    $arguments += '-PpigmeeOverlapNegative=true'
}
if ($Probe -in @('remote', 'shutdown')) {
    $arguments += @('-PpigmeeRemoteView=true', '-PpigmeeRemoteClientProbe=true', '-PpigmeeRemoteFreshActivation=true')
    if ($Probe -eq 'shutdown') { $arguments += '-PpigmeeRemoteShutdownProbe=true' }
}
$env:JAVA_HOME = $JavaHome
$log = Join-Path $directory 'validation.log'
$verificationLease = & (Join-Path $PSScriptRoot 'pigmee-verification-lock.ps1') -Repo $repo
$previousClientHttpToken = $env:PIGMEE_CLIENT_HTTP_TOKEN
$previousHttpCredentials = $env:PIGMEE_HTTP_CREDENTIALS
if ($Probe -in @('gateway', 'ui')) {
    $env:PIGMEE_CLIENT_HTTP_TOKEN = "client-test-$([guid]::NewGuid())"
    $env:PIGMEE_HTTP_CREDENTIALS = Join-Path $directory 'gateway-fixture-credentials.json'
}
Push-Location $repo
try {
    & (Join-Path $repo 'gradlew.bat') @arguments runPigmeeClient *> $log
    $code = $LASTEXITCODE
    $text = Get-Content -LiteralPath $log -Raw
    $passed = $code -eq 0 -and ($Renderer -eq 'vanilla' -or $text.Contains("($Renderer)"))
    if ($Mode -in @('ae2','lt','lt-anvil')) { $passed = $passed -and $text.Contains('(ae2)') }
    if ($Mode -in @('lt','lt-anvil')) { $passed = $passed -and $text.Contains('(ae2lt)') }
    if ($Mode -in @('anvil','lt-anvil')) { $passed = $passed -and $text.Contains('(anvilcraft)') }
    if ($Curios) { $passed = $passed -and $text.Contains('(curios)') }
    if ($Mekanism) { $passed = $passed -and $text.Contains('(mekanism)') }
    $restoreCode = $null
    if ($passed -and $Restore) {
        $restoreArguments = @($arguments | Where-Object { $_ -ne '-PpigmeeRemoteShutdownProbe=true' }) + $(if ($Probe -eq 'basic') { '-PpigmeeClientRestore=true' } else { '-PpigmeeRemoteRestoreProbe=true' })
        $restoreLog = Join-Path $directory 'restore-validation.log'
        & (Join-Path $repo 'gradlew.bat') @restoreArguments runPigmeeClient *> $restoreLog
        $restoreCode = $LASTEXITCODE
        $restoreText = Get-Content -LiteralPath $restoreLog -Raw
        $passed = $restoreCode -eq 0 -and $restoreText.Contains($(if ($Probe -eq 'basic') { 'PIGMEE_CLIENT_RESTORE_PASS' } else { 'PIGMEE_REMOTE_RESTORE_PASS' }))
        if ($Renderer -ne 'vanilla') { $passed = $passed -and $restoreText.Contains("($Renderer)") }
        if ($Mode -in @('ae2','lt','lt-anvil')) { $passed = $passed -and $restoreText.Contains('(ae2)') }
        if ($Mode -in @('lt','lt-anvil')) { $passed = $passed -and $restoreText.Contains('(ae2lt)') }
        if ($Mode -in @('anvil','lt-anvil')) { $passed = $passed -and $restoreText.Contains('(anvilcraft)') }
        if ($Curios) { $passed = $passed -and $restoreText.Contains('(curios)') }
        if ($Mekanism) { $passed = $passed -and $restoreText.Contains('(mekanism)') }
        if (!$passed) { $log = $restoreLog }
    }
    [pscustomobject]@{ passed = $passed; exitCode = $code; renderer = $Renderer; probe = $Probe; mode = $Mode; curios = $Curios.IsPresent; mekanism = $Mekanism.IsPresent; negative = $Negative.IsPresent; restore = $Restore.IsPresent; restoreExitCode = $restoreCode } |
        ConvertTo-Json | Set-Content -LiteralPath (Join-Path $directory 'results.json') -Encoding utf8
    if (!$passed) { Get-Content -LiteralPath $log -Tail 30; throw "Client validation failed: $log" }
    Write-Host "Passed $name. Report: $directory/results.json"
} finally {
    Pop-Location; $verificationLease.Dispose()
    $env:PIGMEE_CLIENT_HTTP_TOKEN = $previousClientHttpToken
    $env:PIGMEE_HTTP_CREDENTIALS = $previousHttpCredentials
}
