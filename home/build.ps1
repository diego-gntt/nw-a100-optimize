# Builds home.apk without Gradle, using the Android SDK on this PC.
#   powershell -ExecutionPolicy Bypass -File build.ps1
$ErrorActionPreference = 'Stop'
$sdk = "$env:LOCALAPPDATA\Android\Sdk"
$bt  = "$sdk\build-tools\29.0.3"
$jar = "$sdk\platforms\android-28\android.jar"
$here = $PSScriptRoot
$out = Join-Path $here 'build'

if (Test-Path $out) { Remove-Item -Recurse -Force $out }
New-Item -ItemType Directory -Force "$out\classes", "$out\dex" | Out-Null

$src = @(Get-ChildItem -Recurse "$here\src" -Filter *.java | ForEach-Object { $_.FullName })
& javac -source 8 -target 8 -bootclasspath $jar -encoding UTF-8 -nowarn -d "$out\classes" $src
if ($LASTEXITCODE) { throw 'javac failed' }
& jar cf "$out\classes.jar" -C "$out\classes" .
& "$bt\d8.bat" --release --min-api 28 --lib $jar --output "$out\dex" "$out\classes.jar"
if ($LASTEXITCODE) { throw 'd8 failed' }

& "$bt\aapt2.exe" link -I $jar --manifest "$here\AndroidManifest.xml" -o "$out\unsigned.apk"
if ($LASTEXITCODE) { throw 'aapt2 link failed' }
Push-Location "$out\dex"
& "$bt\aapt.exe" add "$out\unsigned.apk" classes.dex | Out-Null
Pop-Location

& "$bt\zipalign.exe" -f 4 "$out\unsigned.apk" "$out\aligned.apk"
& "$bt\apksigner.bat" sign --ks "$env:USERPROFILE\.android\debug.keystore" --ks-pass pass:android `
    --out "$here\home.apk" "$out\aligned.apk"
if ($LASTEXITCODE) { throw 'apksigner failed' }
Write-Host "Built $here\home.apk"
