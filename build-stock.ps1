[CmdletBinding()]
param(
    [switch]$Checks,
    [switch]$Online,
    [switch]$InstallQa,
    [switch]$Release,
    [string]$Device
)

$ErrorActionPreference = 'Stop'
$projectRoot = $PSScriptRoot
$androidTools = Join-Path ([Environment]::GetFolderPath('UserProfile')) 'stock-tracker/android-app'
$defaultJdk = Join-Path $androidTools 'tools/jdk-21.0.10+7'
$defaultSdk = Join-Path $androidTools 'android-sdk'
$environmentNames = @('JAVA_HOME', 'ANDROID_HOME', 'GRADLE_USER_HOME')
$originalEnvironment = @{}
foreach ($name in $environmentNames) {
    $originalEnvironment[$name] = [Environment]::GetEnvironmentVariable($name)
}

Push-Location $projectRoot
try {
    if (-not $env:JAVA_HOME -and (Test-Path -LiteralPath $defaultJdk)) {
        $env:JAVA_HOME = $defaultJdk
    }
    if (-not $env:ANDROID_HOME -and -not $env:ANDROID_SDK_ROOT -and (Test-Path -LiteralPath $defaultSdk)) {
        $env:ANDROID_HOME = $defaultSdk
    }
    if (-not $env:GRADLE_USER_HOME) {
        $env:GRADLE_USER_HOME = Join-Path $projectRoot '.gradle-user-home'
    }

    $gradleArgs = @('--no-daemon', '--max-workers=1', '--console=plain')
    if (-not $Online) { $gradleArgs += '--offline' }
    if ($InstallQa) { $gradleArgs += '-PstockIsolatedQa' }
    if ($Release) {
        $gradleArgs += ':app:assembleRelease'
        if (-not $Online) {
            $gradleArgs += @('-x', 'lintVitalRelease', '-x', 'lintVitalAnalyzeRelease', '-x', 'lintVitalReportRelease')
        }
    } else {
        $gradleArgs += ':app:assembleDebug'
    }
    if ($Checks) { $gradleArgs += ':app:testDebugUnitTest' }
    & (Join-Path $projectRoot 'gradlew.bat') @gradleArgs
    if ($LASTEXITCODE -ne 0) { throw "Gradle failed with exit code $LASTEXITCODE." }

    $apk = if ($Release) {
        Join-Path $projectRoot 'app/build/outputs/apk/release/app-release.apk'
    } else {
        Join-Path $projectRoot 'app/build/outputs/apk/debug/app-debug.apk'
    }
    $metadata = Get-Content -LiteralPath (Join-Path (Split-Path $apk) 'output-metadata.json') -Raw |
        ConvertFrom-Json
    $expected = if ($InstallQa) { 'com.roinur.stocktracker.qa' } else { 'com.roinur.stocktracker' }
    if ($metadata.applicationId -cne $expected -or -not (Test-Path -LiteralPath $apk -PathType Leaf)) {
        throw "Expected APK for $expected."
    }
    Write-Host "APK: $apk ($expected)"

    if ($InstallQa) {
        $sdk = if ($env:ANDROID_HOME) { $env:ANDROID_HOME } else { $env:ANDROID_SDK_ROOT }
        $adb = if ($sdk) { Join-Path $sdk 'platform-tools/adb.exe' } else { 'adb' }
        $adbArgs = @()
        if ($Device) { $adbArgs = @('-s', $Device) }
        & $adb @adbArgs install -r $apk
        if ($LASTEXITCODE -ne 0) { throw "QA installation failed with exit code $LASTEXITCODE." }
        & $adb @adbArgs shell am start -n "$expected/com.example.saucetracker.MainActivity"
        if ($LASTEXITCODE -ne 0) { throw "QA launch failed with exit code $LASTEXITCODE." }
    }
} finally {
    Pop-Location
    foreach ($name in $environmentNames) {
        [Environment]::SetEnvironmentVariable($name, $originalEnvironment[$name])
    }
}
