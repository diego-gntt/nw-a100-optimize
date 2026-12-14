# Apply the optimization (undo it with restore.ps1).
# Usage: connect the Walkman with USB debugging on, then run:
#   powershell -ExecutionPolicy Bypass -File apply.ps1
$ErrorActionPreference = 'Stop'
$here = $PSScriptRoot
$pkgs = { param($file) Get-Content (Join-Path $here $file) | Where-Object { $_ -and -not $_.StartsWith('#') } | ForEach-Object { $_.Trim() } }
$apk = Join-Path $here 'home\home.apk'
if (-not (Test-Path $apk)) {
    throw "home\home.apk not found: build it with home\build.ps1, or download it from the GitHub release into home\"
}

# Record this unit's state once, so restore.ps1 can return it exactly to how it was
$before = Join-Path $here 'before_disabled_packages.txt'
if (-not (Test-Path $before)) {
    adb shell pm list packages -d | Set-Content -Encoding ascii $before
    adb shell pm list packages -e | Set-Content -Encoding ascii (Join-Path $here 'before_enabled_packages.txt')
    Write-Host "Saved the current package state to $before"
}
# Record the radio settings once (any key not recorded yet), for restore.ps1
$radioKeys = 'wifi_on', 'wifi_scan_always_enabled', 'wifi_wakeup_enabled', 'ble_scan_always_enabled'
$net = Join-Path $here 'before_network.txt'
$recorded = if (Test-Path $net) { Get-Content $net | ForEach-Object { ($_ -split '=', 2)[0] } } else { @() }
foreach ($k in $radioKeys) {
    if ($recorded -notcontains $k) { Add-Content -Encoding ascii $net "$k=$(adb shell settings get global $k)" }
}
$ErrorActionPreference = 'Continue'

# Note: after restore.ps1, Google Play services registers itself as a device admin ("Find My
# Device"), so its uninstall fails with DELETE_FAILED_DEVICE_POLICY_MANAGER. The shell cannot
# remove a non-test admin: turn it off in Settings > Security & location > Advanced >
# Device admin apps, then run this script again.
foreach ($p in (& $pkgs 'uninstall.txt')) {
    Write-Host "uninstall $p"
    adb shell pm uninstall --user 0 $p
}
adb shell svc nfc disable

# Cut the internet off without airplane mode. The Walkman has no cellular radio, so Wi-Fi is the
# only way out: turn it off, stop it from turning itself back on near saved networks, and stop
# the Wi-Fi and Bluetooth scanning that location runs even while the radios are off.
# Bluetooth itself is left alone, so wireless headphones still work.
adb shell svc wifi disable
adb shell settings put global wifi_wakeup_enabled 0
adb shell settings put global wifi_scan_always_enabled 0
adb shell settings put global ble_scan_always_enabled 0

adb install -r $apk
adb shell cmd package set-home-activity local.walkman.home/.HomeActivity

foreach ($p in (& $pkgs 'compile.txt')) {
    Write-Host "compile $p"
    adb shell cmd package compile -m speed -f $p
}
Write-Host 'Waiting 30s so Android saves the package states...'
Start-Sleep 30
Write-Host 'Done. Reboot the Walkman to finish.'
