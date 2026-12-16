param(
    [string]$Serial = "emulator-5554",
    [int]$Minutes = 60,
    [int]$IntervalSeconds = 10
)

$ErrorActionPreference = "Stop"
$adb = Join-Path $env:LOCALAPPDATA "Android\Sdk\platform-tools\adb.exe"
$evidence = Join-Path $PSScriptRoot "evidence\resistance"
New-Item -ItemType Directory -Force $evidence | Out-Null
$csv = Join-Path $evidence "cpu.csv"
"timestamp,iteration,pid,cpu_line" | Set-Content -Path $csv -Encoding utf8

$iterations = [math]::Ceiling(($Minutes * 60) / $IntervalSeconds)
for ($i = 1; $i -le $iterations; $i++) {
    Start-Sleep -Seconds $IntervalSeconds
    $pidValue = ((& $adb -s $Serial shell pidof com.majyd.casa) -join " ").Trim()
    $cpuLine = ((& $adb -s $Serial shell dumpsys cpuinfo) | Select-String "com\.majyd\.casa") -join " "
    [pscustomobject]@{
        timestamp = (Get-Date).ToString("o")
        iteration = $i
        pid = $pidValue
        cpu_line = $cpuLine
    } | ConvertTo-Csv -NoTypeInformation | Select-Object -Skip 1 | Add-Content -Path $csv -Encoding utf8
}
