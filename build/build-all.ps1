# Keystone Profiles — full build pipeline
# Produces:
#   out\KeystoneProfiles.apk   (signed with the key named in keys\signing.ps1)
#
# Usage (from workspace root):
#   powershell -ExecutionPolicy Bypass -File build\build-all.ps1
param([switch]$Clean)

# App version written into the APK (keep in step with docs\CHANGELOG.md).
$VersionName = '3.1.0'
$VersionCode = 310

$ErrorActionPreference = 'Stop'
$root = (Get-Item .).FullName

function Log($m) { Write-Host "[build] $m" }

# ---------- 0. env ----------
. "$root\tools\env.ps1" 2>&1 | Out-Null
$apktool = "$root\tools\apktool\apktool.bat"
$aapt2   = "$root\tools\build-tools\aapt2.exe"
$zipalign= "$root\tools\build-tools\zipalign.exe"
$apksigner = "$root\tools\build-tools\apksigner.bat"
$jar     = "$env:JAVA_HOME\bin\jar.exe"
$dex     = "$root\work\dex\classes2.dex"
# rebuild the dex FIRST so the pipeline can never ship a stale classes2.dex
& powershell -ExecutionPolicy Bypass -File "$root\build\build-dex.ps1"
if ($LASTEXITCODE -ne 0) { throw "build-dex failed (exit $LASTEXITCODE)" }
if (-not (Test-Path $dex)) { throw "classes2.dex not found after build-dex." }

# ---------- 1. clean ----------
if ($Clean) {
    if (Test-Path "$root\work\build-main") { Remove-Item "$root\work\build-main" -Recurse -Force }
    if (Test-Path "$root\out") { Remove-Item "$root\out" -Recurse -Force }
}
New-Item -ItemType Directory -Path "$root\out" -Force | Out-Null

# ---------- 2. helper: build one variant ----------
function Build-Variant([string]$Variant, [string]$ManifestOverlay, [string]$Keystore, [string]$KeyAlias, [string]$KsPass, [string]$KeyPass, [string]$OutApk) {
    Log("=== Building variant: $Variant ===")
    $tree = "$root\work\build-$Variant"
    if (Test-Path $tree) { Remove-Item $tree -Recurse -Force }

    # copy decoded tree (skip build/ and original/ helper dirs)
    foreach ($item in (Get-ChildItem "$root\work\decoded" -Exclude @('build','original'))) {
        if ($item.PSIsContainer) {
            Copy-Item $item.FullName (Join-Path $tree $item.Name) -Recurse -Force
        } else {
            Copy-Item $item.FullName (Join-Path $tree $item.Name) -Force
        }
    }

    # app version (the decoded tree carries the vendor app's 11 / 30)
    $yml = Join-Path $tree 'apktool.yml'
    $y = Get-Content $yml -Raw
    $y = $y -replace '(?m)^  versionCode: .*$', "  versionCode: $VersionCode" -replace '(?m)^  versionName: .*$', "  versionName: $VersionName"
    Set-Content $yml $y -NoNewline

    # overlay manifest
    Copy-Item (Join-Path $root "src\app-overlay\$ManifestOverlay") (Join-Path $tree 'AndroidManifest.xml') -Force

    # overlay launcher icons (replace original ic_launcher* with projector glyph)
    foreach ($iconDir in (Get-ChildItem "$root\src\app-overlay\icons" -Directory | Where-Object { $_.Name -like 'mipmap-*' })) {
        $target = Join-Path $tree ("res\" + $iconDir.Name)
        if (-not (Test-Path $target)) { throw "missing target density dir: $target" }
        Copy-Item (Join-Path $iconDir.FullName '*.png') $target -Force
    }

    # overlay values + resources
    $resValues = Join-Path $tree 'res\values'
    Copy-Item (Join-Path $root 'src\app-overlay\res\values\mod_strings.xml') (Join-Path $resValues 'mod_strings.xml') -Force
    Copy-Item (Join-Path $root 'src\app-overlay\res\values\styles.xml')   (Join-Path $resValues 'styles.xml') -Force
    Copy-Item (Join-Path $root 'src\app-overlay\res\values\mod_colors.xml') (Join-Path $resValues 'mod_colors.xml') -Force

    # apply smali patch
    Log("  applying smali patch...")
    powershell -ExecutionPolicy Bypass -File "$root\build\apply-smali-patch.ps1" -Tree $tree
    if ($LASTEXITCODE -ne 0) { throw "smali patch failed for $Variant" }

    # apktool build
    $unsigned = Join-Path $tree "$Variant-unsigned.apk"
    Log("  apktool build -> $unsigned")
    & $apktool b $tree -o $unsigned
    if ($LASTEXITCODE -ne 0) { throw "apktool build failed for $Variant" }

    # inject classes2.dex
    Log("  injecting classes2.dex...")
    Push-Location "$root\work\dex"
    & $jar uf (Resolve-Path $unsigned) classes2.dex
    Pop-Location
    if ($LASTEXITCODE -ne 0) { throw "jar inject failed for $Variant" }

    # zipalign
    $aligned = Join-Path $tree "$Variant-aligned.apk"
    Log("  zipalign -> $aligned")
    & $zipalign -v 4 $unsigned $aligned
    if ($LASTEXITCODE -ne 0) { throw "zipalign failed for $Variant" }

    # sign
    Log("  signing -> $OutApk")
    & $apksigner sign --ks $Keystore --ks-key-alias $KeyAlias `
        --ks-pass pass:$KsPass --key-pass pass:$KeyPass --out $OutApk $aligned
    if ($LASTEXITCODE -ne 0) { throw "apksigner sign failed for $Variant" }

    # verify
    Log("  verifying signature...")
    & $apksigner verify -v $OutApk
    if ($LASTEXITCODE -ne 0) { throw "apksigner verify failed for $Variant" }

    # badging
    Log("  badging:")
    & $aapt2 dump badging $OutApk | Select-Object -First 12

    Log("=== variant $Variant done: $OutApk ===")
}

# ---------- 3. build ----------
# Signing key: keys\signing.ps1 (untracked) sets $Keystore, $KeyAlias, $KsPass and $KeyPass.
# The README shows how to create one with keytool.
$signing = "$root\keys\signing.ps1"
if (-not (Test-Path $signing)) { throw "missing $signing (signing key settings, see README > Build)" }
. $signing
Build-Variant -Variant 'main' `
    -ManifestOverlay 'AndroidManifest.main.xml' `
    -Keystore $Keystore -KeyAlias $KeyAlias -KsPass $KsPass -KeyPass $KeyPass `
    -OutApk "$root\out\KeystoneProfiles.apk"

Log("ALL DONE")
Get-ChildItem "$root\out" | ForEach-Object { Log("output: $($_.Name) ($($_.Length) bytes)") }
