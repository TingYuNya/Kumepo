# Launch Kumepo Android Debug APK in a visible Windows desktop Android Emulator window
$ErrorActionPreference = "Stop"

$SdkRoot = if ($env:ANDROID_HOME) { $env:ANDROID_HOME } else { "D:\unkemao\AndroidReverseLab\android-sdk" }
$Emulator = Join-Path $SdkRoot "emulator\emulator.exe"
$Adb = "adb"
$ApkPath = Join-Path $PSScriptRoot "..\apps\android\app\build\outputs\apk\debug\app-debug.apk"
$AvdName = "Medium_Phone_API_37.0"

if (-not (Test-Path $ApkPath)) {
    Write-Host "Building Kumepo Android Debug APK..." -ForegroundColor Cyan
    Push-Location (Join-Path $PSScriptRoot "..\apps\android")
    gradle assembleDebug --no-daemon
    Pop-Location
}

Write-Host "Starting visible Android Emulator ($AvdName)..." -ForegroundColor Green
Start-Process -FilePath $Emulator -ArgumentList "-avd", $AvdName, "-no-snapshot-load" -WindowStyle Normal

Write-Host "Waiting for emulator boot..." -ForegroundColor Cyan
& $Adb wait-for-device
while ((& $Adb shell getprop sys.boot_completed).Trim() -ne "1") {
    Start-Sleep -Seconds 2
}

Write-Host "Installing & launching Kumepo..." -ForegroundColor Green
& $Adb install -r $ApkPath
& $Adb shell am start -n app.kumepo.mobile/.MainActivity
Write-Host "Kumepo is now running on your desktop Android emulator!" -ForegroundColor Magenta
