param([ValidateSet('Debug','Release')][string]$Configuration = 'Debug')
$ErrorActionPreference = 'Stop'
Set-Location (Split-Path -Parent $PSScriptRoot)
if (-not (Get-Command java -ErrorAction SilentlyContinue)) { throw 'Install JDK 17 or 21' }
$sdk = $env:ANDROID_HOME
if (-not $sdk) { $sdk = $env:ANDROID_SDK_ROOT }
if (-not $sdk -and (Test-Path "$env:LOCALAPPDATA\Android\Sdk")) { $sdk = "$env:LOCALAPPDATA\Android\Sdk" }
if (-not $sdk -or -not (Test-Path "$sdk\platforms\android-35\android.jar")) { throw 'Install Android SDK Platform 35 and set ANDROID_HOME' }
$env:ANDROID_HOME = $sdk
if (Test-Path '.\gradlew.bat') { & .\gradlew.bat ":app:assemble$Configuration" }
else {
    if (-not (Get-Command gradle -ErrorAction SilentlyContinue)) { throw 'Install Gradle 8.9 or use Android Studio; wrapper is not included' }
    & gradle ":app:assemble$Configuration"
}
if ($LASTEXITCODE -ne 0) { throw 'Gradle build failed' }
$variant = $Configuration.ToLowerInvariant()
Get-Item ".\app\build\outputs\apk\$variant\app-$variant.apk"
