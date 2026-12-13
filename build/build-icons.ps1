# Keystone Profiles — icon build
# Reads the projector reference image and generates ic_launcher + ic_launcher_round
# at all launcher densities (mdpi..xxxhdpi). Deterministic: no network needed when
# the source PNG is present.
#
# Source: src\app-overlay\icons\projector-source.png (447x447, projector glyph on an
# orange circle, transparent corners). The circle is used full-bleed, so the square
# launcher icon keeps its transparent corners and the round icon IS the circle.
#
# Usage: powershell -ExecutionPolicy Bypass -File build\build-icons.ps1
param([switch]$CopySource = $false, [string]$SourceIn)

$ErrorActionPreference = 'Stop'
$root = (Get-Item .).FullName
Add-Type -AssemblyName System.Drawing

$iconsDir = "$root\src\app-overlay\icons"
$source   = "$iconsDir\projector-source.png"

if ($CopySource) {
    if (-not $SourceIn) { throw "pass the path with -SourceIn" }
    New-Item -ItemType Directory -Path $iconsDir -Force | Out-Null
    Copy-Item $SourceIn $source -Force
    Write-Host "source recorded: $source"
}
if (-not (Test-Path $source)) { throw "source icon missing: $source" }

$src = [System.Drawing.Image]::FromFile($source)
Write-Host ("source image: {0}x{1}" -f $src.Width, $src.Height)

try {
    foreach ($item in @(
        @{ dir = 'mipmap-mdpi';    size = 48  },
        @{ dir = 'mipmap-hdpi';    size = 72  },
        @{ dir = 'mipmap-xhdpi';   size = 96  },
        @{ dir = 'mipmap-xxhdpi';  size = 144 },
        @{ dir = 'mipmap-xxxhdpi'; size = 192 }
    )) {
        $outDir = Join-Path $iconsDir $item.dir
        New-Item -ItemType Directory -Path $outDir -Force | Out-Null

        foreach ($name in @('ic_launcher', 'ic_launcher_round')) {
            $bmp = New-Object System.Drawing.Bitmap($item.size, $item.size)
            $g = [System.Drawing.Graphics]::FromImage($bmp)
            $g.InterpolationMode  = [System.Drawing.Drawing2D.InterpolationMode]::HighQualityBicubic
            $g.SmoothingMode      = [System.Drawing.Drawing2D.SmoothingMode]::HighQuality
            $g.PixelOffsetMode    = [System.Drawing.Drawing2D.PixelOffsetMode]::HighQuality
            $g.CompositingQuality = [System.Drawing.Drawing2D.CompositingQuality]::HighQuality
            $g.DrawImage($src, 0, 0, $item.size, $item.size)
            $g.Dispose()

            $outPath = Join-Path $outDir "$name.png"
            $bmp.Save($outPath, [System.Drawing.Imaging.ImageFormat]::Png)
            $bmp.Dispose()
            Write-Host ("  {0}\{1}.png ({2}x{2})" -f $item.dir, $name, $item.size)
        }
    }
    # TV banner (320x180, xhdpi): the icon on a dark tile, then the app name.
    $outDir = Join-Path $iconsDir 'mipmap-xhdpi'
    $bmp = New-Object System.Drawing.Bitmap(320, 180)
    $g = [System.Drawing.Graphics]::FromImage($bmp)
    $g.InterpolationMode = [System.Drawing.Drawing2D.InterpolationMode]::HighQualityBicubic
    $g.SmoothingMode     = [System.Drawing.Drawing2D.SmoothingMode]::HighQuality
    $g.TextRenderingHint = [System.Drawing.Text.TextRenderingHint]::AntiAliasGridFit
    $g.Clear([System.Drawing.Color]::FromArgb(255, 32, 33, 36))
    # The source has opaque white corners: clip to the orange circle.
    $clip = New-Object System.Drawing.Drawing2D.GraphicsPath
    $clip.AddEllipse(21, 41, 98, 98)
    $g.SetClip($clip)
    $g.DrawImage($src, 20, 40, 100, 100)
    $g.ResetClip()
    $clip.Dispose()
    $font = New-Object System.Drawing.Font('Segoe UI', 26, [System.Drawing.FontStyle]::Bold, [System.Drawing.GraphicsUnit]::Pixel)
    $g.DrawString("Keystone`nProfiles", $font, [System.Drawing.Brushes]::White, 134, 52)
    $font.Dispose()
    $g.Dispose()
    $bmp.Save((Join-Path $outDir 'banner.png'), [System.Drawing.Imaging.ImageFormat]::Png)
    $bmp.Dispose()
    Write-Host "  mipmap-xhdpi\banner.png (320x180)"
    Write-Host "icons generated under $iconsDir"
} finally {
    $src.Dispose()
}
