# Builds the Google Play listing graphics from the app logo and emulator screenshots.
# Usage: powershell -File make-assets.ps1 <screenshot folder>
param([string]$Shots = 'D:\Android\shots')
Add-Type -AssemblyName System.Drawing
$out = $PSScriptRoot
$bg = [Drawing.ColorTranslator]::FromHtml('#0F172A')

function Draw-Logo([Drawing.Graphics]$g, [float]$x, [float]$y, [float]$size) {
    # The 100x100 PingTick logo (circle, pulse, tick) drawn at ($x,$y) with width $size.
    $s = $size / 100
    $g.SmoothingMode = 'AntiAlias'
    $ring = New-Object Drawing.Pen ([Drawing.ColorTranslator]::FromHtml('#F8FAFC')), (6 * $s)
    $g.DrawEllipse($ring, $x + 5 * $s, $y + 5 * $s, 90 * $s, 90 * $s)
    $pulse = New-Object Drawing.Pen ([Drawing.ColorTranslator]::FromHtml('#3B82F6')), (6 * $s)
    $pulse.StartCap = 'Round'; $pulse.EndCap = 'Round'
    $p = { param($a, $b) New-Object Drawing.PointF ($x + $a * $s), ($y + $b * $s) }
    $g.DrawBeziers($pulse, [Drawing.PointF[]]@(
        (& $p 20 50), (& $p 30 33.33), (& $p 40 33.33), (& $p 50 50),
        (& $p 60 66.67), (& $p 70 66.67), (& $p 80 50)))
    $tick = New-Object Drawing.Pen ([Drawing.ColorTranslator]::FromHtml('#10B981')), (8 * $s)
    $tick.StartCap = 'Round'; $tick.EndCap = 'Round'; $tick.LineJoin = 'Round'
    $g.DrawLines($tick, [Drawing.PointF[]]@((& $p 30 55), (& $p 45 70), (& $p 70 30)))
}

# App icon: 512x512, full square (Play applies its own rounded mask).
$icon = New-Object Drawing.Bitmap 512, 512
$g = [Drawing.Graphics]::FromImage($icon); $g.Clear($bg)
Draw-Logo $g 86 86 340
$icon.Save("$out\icon-512.png", [Drawing.Imaging.ImageFormat]::Png); $g.Dispose()

# Feature graphic: 1024x500.
$fg = New-Object Drawing.Bitmap 1024, 500
$g = [Drawing.Graphics]::FromImage($fg); $g.Clear($bg)
$g.TextRenderingHint = 'AntiAliasGridFit'
Draw-Logo $g 90 130 240
$white = New-Object Drawing.SolidBrush ([Drawing.ColorTranslator]::FromHtml('#F8FAFC'))
$muted = New-Object Drawing.SolidBrush ([Drawing.ColorTranslator]::FromHtml('#94A3B8'))
$g.DrawString('PingTick', (New-Object Drawing.Font 'Segoe UI Semibold', 64), $white, 380, 140)
$g.DrawString("Network monitor for your phone", (New-Object Drawing.Font 'Segoe UI', 26), $white, 386, 250)
$g.DrawString(("Ping {0} TCP port {0} SSL expiry {0} DNS" -f [char]0x00B7), (New-Object Drawing.Font 'Segoe UI', 20), $muted, 388, 300)
$fg.Save("$out\feature-1024x500.png", [Drawing.Imaging.ImageFormat]::Png); $g.Dispose()

# Screenshots: Play allows at most 2:1, so centre each 1080x2400 shot on a 1200x2400 canvas
# filled with the screenshot's own background colour.
$i = 1
foreach ($name in '05-list', '08-insights-ok', '22-dark', '14-settings') {
    $src = [Drawing.Image]::FromFile("$Shots\$name.png")
    $edge = ([Drawing.Bitmap]$src).GetPixel(5, 1200)
    $canvas = New-Object Drawing.Bitmap 1200, 2400
    $g = [Drawing.Graphics]::FromImage($canvas); $g.Clear($edge)
    $g.DrawImage($src, 60, 0, 1080, 2400)
    $canvas.Save("$out\phone-$i-$name.png", [Drawing.Imaging.ImageFormat]::Png)
    $g.Dispose(); $src.Dispose(); $i++
}
Get-ChildItem $out -Filter *.png | Select-Object Name, Length
