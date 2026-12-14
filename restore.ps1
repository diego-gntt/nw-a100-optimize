# Undo the optimization: reinstall every package in uninstall.txt, re-enable it, and restore NFC and Wi-Fi.
# Usage: connect the Walkman with USB debugging on, then run:
#   powershell -ExecutionPolicy Bypass -File restore.ps1
# Packages listed in before_disabled_packages.txt were disabled before the optimization;
# they are disabled again here so the device returns to its original state.
$list = Join-Path $PSScriptRoot 'uninstall.txt'
$beforeFile = Join-Path $PSScriptRoot 'before_disabled_packages.txt'
$wasDisabled = @()
if (Test-Path $beforeFile) {
    $wasDisabled = Get-Content $beforeFile | ForEach-Object { ($_ -replace 'package:', '').Trim() }
} else {
    Write-Host 'before_disabled_packages.txt not found: every package will be re-enabled'
}
Get-Content $list | Where-Object { $_ -and -not $_.StartsWith('#') } | ForEach-Object {
    $p = $_.Trim()
    Write-Host "restore $p"
    adb shell cmd package install-existing $p
    if ($wasDisabled -contains $p) { adb shell pm disable-user --user 0 $p } else { adb shell pm enable $p }
}
adb shell svc nfc enable
# Network settings as they were before apply.ps1
$netFile = Join-Path $PSScriptRoot 'before_network.txt'
if (Test-Path $netFile) {
    $net = @{}
    Get-Content $netFile | ForEach-Object { $k, $v = $_ -split '=', 2; $net[$k] = $v.Trim() }
    foreach ($k in 'wifi_scan_always_enabled', 'wifi_wakeup_enabled', 'ble_scan_always_enabled') {
        if ($net[$k] -match '^[01]$') { adb shell settings put global $k $net[$k] }
    }
    if ($net['wifi_on'] -eq '1') { adb shell svc wifi enable }
}
# Undo the full AOT compilation (back to the stock "quicken" state)
Get-Content (Join-Path $PSScriptRoot 'compile.txt') | Where-Object { $_ -and -not $_.StartsWith('#') } | ForEach-Object {
    # --reset is refused to the shell ("Only the system can clear all profile data")
    adb shell cmd package compile -m quicken -f $_.Trim()
}
# Put the stock home app back in charge and remove the custom one
adb shell cmd package set-home-activity com.android.launcher3/com.android.launcher3.Launcher
adb uninstall local.walkman.home
Write-Host 'Waiting 30s so Android saves the package states...'
Start-Sleep 30
Write-Host 'Done. Reboot the Walkman to finish.'
