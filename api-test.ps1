# Solax API Test Script
# Usage: .\api-test.ps1 [-Token "XXX"] [-SN "YYY"]

param(
    [string]$Token,
    [string]$SN
)

# Load credentials from separate file if not provided via params
if (-not $Token -or -not $SN) {
    $credFile = Join-Path (Split-Path -Parent $MyInvocation.MyCommand.Path) "api-credentials.ps1"
    if (Test-Path $credFile) {
        . $credFile
    } else {
        Write-Host "Missing credentials. Create api-credentials.ps1 or pass -Token and -SN params." -ForegroundColor Red
        exit 1
    }
}

$url = "https://www.solaxcloud.com:9443/proxy/api/getRealtimeInfo.do?tokenId=$Token&sn=$SN"

Write-Host "Fetching Solax API..." -ForegroundColor Cyan

try {
    $response = Invoke-RestMethod -Uri $url -Method Get

    if ($response.success) {
        $r = $response.result

        # Calculate derived values
        $consumption = $r.acpower - $r.feedinpower - $r.batPower
        $gridStatus = if ($r.feedinpower -gt 0) { "Selling ($($r.feedinpower) W)" } else { "Buying ($([Math]::Abs($r.feedinpower)) W)" }

        Write-Host "`n=== Solax API Test Results ===" -ForegroundColor Green
        Write-Host "Status: Query successful`n"

        Write-Host "--- Key Metrics ---" -ForegroundColor Yellow
        Write-Host "Solar Power:    $($r.acpower) W"
        Write-Host "Battery SOC:    $($r.soc)%"
        Write-Host "Battery Power:  $($r.batPower) W"
        Write-Host "Grid Power:     $($r.feedinpower) W"
        Write-Host "Today's Yield:  $($r.yieldtoday) kWh"
        Write-Host "Total Yield:    $($r.yieldtotal) kWh"

        Write-Host "`n--- Derived Values ---" -ForegroundColor Yellow
        Write-Host "Consumption:    $consumption W"
        Write-Host "Grid Status:    $gridStatus"

        Write-Host "`n--- Additional Info ---" -ForegroundColor Yellow
        Write-Host "Inverter SN:    $($r.inverterSN)"
        Write-Host "Upload Time:    $($r.uploadTime)"
        Write-Host "DC Power 1:     $($r.powerdc1) W"
        Write-Host "DC Power 2:     $($r.powerdc2) W"

        # Save to api-test.json
        $scriptDir = Split-Path -Parent $MyInvocation.MyCommand.Path
        $jsonPath = Join-Path $scriptDir "api-test.json"
        $response | ConvertTo-Json -Depth 10 | Set-Content $jsonPath -Encoding UTF8
        Write-Host "`nSaved to api-test.json" -ForegroundColor Green
    }
    else {
        Write-Host "API Error: $($response.exception)" -ForegroundColor Red
    }
}
catch {
    Write-Host "Request failed: $_" -ForegroundColor Red
}
