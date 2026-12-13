# Build environment for Keystone Profiles.
#
# Usage (from the workspace root):
#   . .\tools\env.ps1
#
# It exposes the portable toolchain kept under tools\ without installing
# anything system-wide.

$tools = $PSScriptRoot

# JDK: reuse the JDK that provides javac.
$javac = Get-Command javac -ErrorAction SilentlyContinue
if ($javac) {
  $env:JAVA_HOME = Split-Path -Parent (Split-Path -Parent $javac.Source)
} elseif (-not $env:JAVA_HOME) {
  $env:JAVA_HOME = 'C:\Program Files\Microsoft\jdk-17.0.15.6-hotspot'
}

# Portable tools on PATH for this session.
$env:PATH = (@(
  (Join-Path $tools 'platform-tools'),
  (Join-Path $tools 'build-tools'),
  (Join-Path $tools 'apktool')
) + $env:PATH) -join ';'

Write-Host "build env ready -> adb, apksigner, zipalign, aapt2, apktool"
Write-Host "JAVA_HOME = $env:JAVA_HOME"
