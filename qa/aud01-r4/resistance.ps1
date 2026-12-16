param(
    [string]$Serial = "emulator-5554",
    [int]$Minutes = 60,
    [int]$IntervalSeconds = 10
)

$ErrorActionPreference = "Stop"
$adb = Join-Path $env:LOCALAPPDATA "Android\Sdk\platform-tools\adb.exe"
$evidence = Join-Path $PSScriptRoot "evidence\resistance"
New-Item -ItemType Directory -Force $evidence | Out-Null
$csv = Join-Path $evidence "samples.csv"
"timestamp,iteration,pid,pss_kb,rss_kb,crash_lines" | Set-Content $csv
$iterations = [math]::Ceiling(($Minutes * 60) / $IntervalSeconds)

for ($i = 1; $i -le $iterations; $i++) {
    if ($i % 6 -eq 1) {
        & $adb -s $Serial shell input keyevent KEYCODE_HOME | Out-Null
        & $adb -s $Serial shell monkey -p com.majyd.casa 1 | Out-Null
    }
    if ($i % 18 -eq 0) {
        & $adb -s $Serial shell am force-stop com.majyd.casa
        & $adb -s $Serial shell monkey -p com.majyd.casa 1 | Out-Null
    }
    Start-Sleep -Seconds $IntervalSeconds
    $pidValue = (& $adb -s $Serial shell pidof com.majyd.casa).Trim()
    $mem = (& $adb -s $Serial shell dumpsys meminfo com.majyd.casa) -join "`n"
    $pss = if ($mem -match "TOTAL PSS:\s+(\d+)") { $Matches[1] } else { "" }
    $rss = if ($mem -match "TOTAL RSS:\s+(\d+)") { $Matches[1] } else { "" }
    $crash = (& $adb -s $Serial shell logcat -d -b crash -v brief) -join "`n"
    $crashLines = if ([string]::IsNullOrWhiteSpace($crash)) { 0 } else { ($crash -split "`n").Count }
    "{0},{1},{2},{3},{4},{5}" -f (Get-Date -Format o),$i,$pidValue,$pss,$rss,$crashLines | Add-Content $csv
    & $adb -s $Serial shell logcat -c | Out-Null
}
