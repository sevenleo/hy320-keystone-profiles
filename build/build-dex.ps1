# Keystone Profiles — build classes2.dex from src\java
# Usage: powershell -ExecutionPolicy Bypass -File build\build-dex.ps1 [-Out work\dex\classes2.dex]
param([string]$Out = "work\dex\classes2.dex")

$ErrorActionPreference = 'Stop'
$root = (Get-Item .).FullName
$androidJar = Join-Path $root 'tools\android-30\android.jar'
if (-not (Test-Path $androidJar)) { throw "android.jar not found: $androidJar" }

$srcRoot = Join-Path $root 'src\java'
$classDir = Join-Path $root 'work\dex-classes'
$dexDir = Join-Path $root 'work\dex'
# Start empty: leftover .class files (for example from a renamed package) would end up in the dex.
if (Test-Path $classDir) { Remove-Item $classDir -Recurse -Force }
New-Item -ItemType Directory -Path $classDir -Force | Out-Null
New-Item -ItemType Directory -Path $dexDir -Force | Out-Null

# Collect all .java files
$javaFiles = Get-ChildItem -Path $srcRoot -Recurse -Filter '*.java' -File
if ($javaFiles.Count -eq 0) { throw "No java sources under $srcRoot" }
Write-Host "Java sources: $($javaFiles.Count)"
foreach ($f in $javaFiles) { Write-Host "  $($f.FullName.Substring($root.Length))" }

# 1) javac --release 11 -classpath android.jar -d work\dex-classes
Write-Host "--- javac ---"
& "$env:JAVA_HOME\bin\javac.exe" --release 11 -classpath $androidJar -d $classDir $javaFiles.FullName
if ($LASTEXITCODE -ne 0) { throw "javac failed (exit $LASTEXITCODE)" }

# 2) d8 --min-api 30 --lib android.jar --output work\dex <all .class>
$classFiles = Get-ChildItem -Path $classDir -Recurse -Filter '*.class' -File
if ($classFiles.Count -eq 0) { throw "No .class produced" }
Write-Host "--- d8 ---"
& "$root\tools\build-tools\d8.bat" --min-api 30 --lib $androidJar --output $dexDir $classFiles.FullName
if ($LASTEXITCODE -ne 0) { throw "d8 failed (exit $LASTEXITCODE)" }

# 3) copy work\dex\classes.dex -> $Out (classes2.dex)
$produced = Join-Path $dexDir 'classes.dex'
if (-not (Test-Path $produced)) { throw "d8 did not produce classes.dex" }
Copy-Item $produced $Out -Force
$size = (Get-Item $Out).Length
Write-Host "Dex written: $Out ($size bytes)"

# 4) count descriptors
$bytes = [System.IO.File]::ReadAllBytes($Out)
$text = [System.Text.Encoding]::UTF8.GetString($bytes)
$count = ([regex]::Matches($text, 'Lio/github/sevenleo/keystoneprofiles/')).Count
Write-Host "Descriptor occurrences Lio/github/sevenleo/keystoneprofiles/: $count"
