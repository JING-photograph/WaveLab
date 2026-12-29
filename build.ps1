# Gradle (AGP 9 + Kotlin Compose) build, then sign with the existing pk8/pem key.
[CmdletBinding()]
param(
    [string]$OutApk = ""
)
$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $MyInvocation.MyCommand.Path
$env:JAVA_HOME = 'D:\STM32CubeMX\jre'
$env:GRADLE_USER_HOME = 'D:\gradle-home'
$env:ANDROID_HOME = 'D:\android-sdk'
$env:ANDROID_SDK_ROOT = 'D:\android-sdk'
$gradle = 'D:\Tools\gradle\gradle-9.9.4\bin\gradle.bat'
$bt = 'D:\android-sdk\build-tools\37.0.0'
$keyDir = Join-Path $env:USERPROFILE '.dsh\skills\android-icon-swap\keys'

& $gradle -p $root :app:assembleRelease --console=plain --no-daemon
if ($LASTEXITCODE -ne 0) { throw 'gradle build failed' }

$unsigned = Join-Path $root 'app\build\outputs\apk\release\app-release-unsigned.apk'
$verLine = Select-String -Path (Join-Path $root 'app\build.gradle.kts') -Pattern 'versionName = "([^"]+)"' | Select-Object -First 1
$ver = $verLine.Matches[0].Groups[1].Value
if (-not $OutApk) { $OutApk = Join-Path $root "build\频率发生器-$ver.apk" }
New-Item -ItemType Directory -Force -Path (Split-Path -Parent $OutApk) | Out-Null

& "$env:JAVA_HOME\bin\java.exe" -jar "$bt\lib\apksigner.jar" sign `
    --key (Join-Path $keyDir 'apk-sign.pk8') `
    --cert (Join-Path $keyDir 'apk-sign.pem') `
    --out $OutApk $unsigned
if ($LASTEXITCODE -ne 0) { throw 'apksigner failed' }
& "$env:JAVA_HOME\bin\java.exe" -jar "$bt\lib\apksigner.jar" verify --verbose $OutApk
if ($LASTEXITCODE -ne 0) { throw 'apksigner verify failed' }
& "$bt\aapt2.exe" dump badging $OutApk | Select-Object -First 4
Write-Host "OK -> $OutApk ($((Get-Item $OutApk).Length) bytes)"
