param(
    [string]$Serial = "emulator-5554",
    [switch]$Connected
)

$ErrorActionPreference = "Stop"
$adb = Join-Path $env:LOCALAPPDATA "Android\Sdk\platform-tools\adb.exe"
$evidence = Join-Path $PSScriptRoot "evidence"
New-Item -ItemType Directory -Force $evidence | Out-Null

& .\gradlew.bat :app:testDebugUnitTest :app:compileDebugAndroidTestKotlin :app:assembleDebug :app:lintDebug :app:verifyStringEncoding *>&1 | Tee-Object (Join-Path $evidence "gradle.log")
if ($Connected) {
    & .\gradlew.bat :app:connectedDebugAndroidTest *>&1 | Tee-Object (Join-Path $evidence "connected.log")
}
& $adb devices -l 2>&1 | Tee-Object (Join-Path $evidence "adb-device.log")
& $adb -s $Serial shell dumpsys meminfo com.majyd.casa 2>&1 | Tee-Object (Join-Path $evidence "meminfo.log")
& $adb -s $Serial shell dumpsys cpuinfo 2>&1 | Tee-Object (Join-Path $evidence "cpuinfo.log")
& $adb -s $Serial shell logcat -d -b crash -v brief 2>&1 | Tee-Object (Join-Path $evidence "crash.log")
