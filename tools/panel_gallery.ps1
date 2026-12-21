# 把 19 张系别背景拼成一张总览图（5 列 × 4 行）
# 用法: pwsh -File tools\panel_gallery.ps1
Add-Type -AssemblyName System.Drawing

$root = 'E:\othergame\Star_Tract_Magic_Forge'
$dir = Join-Path $root 'src\main\resources\assets\star_tract_magic\textures\gui'

$items = @(
    @{ file = 'lightning'; name = '雷系' },
    @{ file = 'fire';      name = '火系' },
    @{ file = 'ice';       name = '冰系' },
    @{ file = 'wind';      name = '风系' },
    @{ file = 'earth';     name = '土系' },
    @{ file = 'water';     name = '水系' },
    @{ file = 'light';     name = '光系' },
    @{ file = 'healing';   name = '治愈系' },
    @{ file = 'mind';      name = '心灵系' },
    @{ file = 'plant';     name = '植物系' },
    @{ file = 'blessing';  name = '祝福系' },
    @{ file = 'shadow';    name = '暗影系' },
    @{ file = 'curse';     name = '诅咒系' },
    @{ file = 'undead';    name = '亡灵系' },
    @{ file = 'poison';    name = '毒系' },
    @{ file = 'summon';    name = '召唤系' },
    @{ file = 'space';     name = '空间系' },
    @{ file = 'sound';     name = '音系' },
    @{ file = 'chaos';     name = '混沌系' }
)

$cols = 5
$cellW = 360
$cellH = 203
$gap = 8
$labelH = 22
$pad = 16
$rows = [Math]::Ceiling($items.Count / $cols)

$width = $pad * 2 + $cols * $cellW + ($cols - 1) * $gap
$height = $pad * 2 + $rows * ($cellH + $labelH) + ($rows - 1) * $gap

$bmp = New-Object System.Drawing.Bitmap $width, $height
$g = [System.Drawing.Graphics]::FromImage($bmp)
$g.Clear([System.Drawing.Color]::FromArgb(8, 8, 12))
$g.InterpolationMode = [System.Drawing.Drawing2D.InterpolationMode]::HighQualityBicubic
$g.TextRenderingHint = [System.Drawing.Text.TextRenderingHint]::ClearTypeGridFit

$font = New-Object System.Drawing.Font 'Microsoft YaHei', 10
$brush = New-Object System.Drawing.SolidBrush ([System.Drawing.Color]::FromArgb(226, 231, 248))

for ($i = 0; $i -lt $items.Count; $i++) {
    $c = $i % $cols
    $r = [Math]::Floor($i / $cols)
    $x = $pad + $c * ($cellW + $gap)
    $y = $pad + $r * ($cellH + $labelH + $gap)

    $img = [System.Drawing.Image]::FromFile((Join-Path $dir ('panel_' + $items[$i].file + '.png')))
    $g.DrawImage($img, $x, $y, $cellW, $cellH)
    $img.Dispose()

    $text = $items[$i].name
    $size = $g.MeasureString($text, $font)
    $g.DrawString($text, $font, $brush, $x + ($cellW - $size.Width) / 2, $y + $cellH + 2)
}

$g.Dispose()
$out = Join-Path $root '法师面板背景总览.png'
$bmp.Save($out, [System.Drawing.Imaging.ImageFormat]::Png)
$bmp.Dispose()
Write-Output "已生成：$out"
