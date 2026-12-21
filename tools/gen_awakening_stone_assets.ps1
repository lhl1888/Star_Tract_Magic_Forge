# 生成"觉醒石"贴图（19 系 × 4 品阶 = 76 张 16×16 像素图）+ 预览图 + 中英文语言文件。
#
# 只依赖 Windows 自带的 System.Drawing，不联网、不需要装任何东西。
# 改颜色 / 形状：改下面 $ELEMENTS 里的色值，然后重新跑：
#   pwsh -File tools\gen_awakening_stone_assets.ps1
#
# 生成物：
#   src/main/resources/assets/star_tract_magic/textures/item/<系>_stone_<档>.png
#   src/main/resources/assets/star_tract_magic/lang/zh_cn.json / en_us.json
#   觉醒石贴图预览.png（只给自己看，不打包）

Add-Type -AssemblyName System.Drawing

$root = Split-Path -Parent $PSScriptRoot
$assets = Join-Path $root 'src\main\resources\assets\star_tract_magic'
$itemDir = Join-Path $assets 'textures\item'
$modelDir = Join-Path $assets 'models\item'
$langDir = Join-Path $assets 'lang'
$previewPath = Join-Path $root '觉醒石贴图预览.png'

foreach ($dir in @($itemDir, $modelDir, $langDir)) {
    if (-not (Test-Path $dir)) {
        New-Item -ItemType Directory -Force $dir | Out-Null
    }
}

# 系：itemId 前缀 = 枚举名小写；Colour = 主色；Zh/En = 显示名
$ELEMENTS = @(
    @{ Id = 'lightning'; Colour = '#C9A0FF'; Zh = '雷';   En = 'Lightning' },
    @{ Id = 'fire';      Colour = '#FF6B3D'; Zh = '火';   En = 'Fire' },
    @{ Id = 'ice';       Colour = '#7FE3FF'; Zh = '冰';   En = 'Ice' },
    @{ Id = 'wind';      Colour = '#9BE8A8'; Zh = '风';   En = 'Wind' },
    @{ Id = 'earth';     Colour = '#C79A5B'; Zh = '土';   En = 'Earth' },
    @{ Id = 'water';     Colour = '#4C8DFF'; Zh = '水';   En = 'Water' },
    @{ Id = 'light';     Colour = '#FFF2A8'; Zh = '光';   En = 'Light' },
    @{ Id = 'healing';   Colour = '#8CF0B4'; Zh = '治愈'; En = 'Healing' },
    @{ Id = 'mind';      Colour = '#C3A8FF'; Zh = '心灵'; En = 'Mind' },
    @{ Id = 'plant';     Colour = '#7ED957'; Zh = '植物'; En = 'Plant' },
    @{ Id = 'blessing';  Colour = '#FFD98A'; Zh = '祝福'; En = 'Blessing' },
    @{ Id = 'shadow';    Colour = '#7A6A9E'; Zh = '暗影'; En = 'Shadow' },
    @{ Id = 'curse';     Colour = '#C2586F'; Zh = '诅咒'; En = 'Curse' },
    @{ Id = 'undead';    Colour = '#9AA79B'; Zh = '亡灵'; En = 'Undead' },
    @{ Id = 'poison';    Colour = '#A8D94C'; Zh = '毒';   En = 'Poison' },
    @{ Id = 'summon';    Colour = '#E3A0FF'; Zh = '召唤'; En = 'Summon' },
    @{ Id = 'space';     Colour = '#9FC8FF'; Zh = '空间'; En = 'Space' },
    @{ Id = 'sound';     Colour = '#FFB6DD'; Zh = '音';   En = 'Sound' },
    @{ Id = 'chaos';     Colour = '#FF9E6B'; Zh = '混沌'; En = 'Chaos' }
)

# 品阶：Id = 物品 id 后缀；Zh = 中文；En = 英文；Sparkle = 闪光点数量（越高级越多）
$TIERS = @(
    @{ Id = 'mortal'; Zh = '凡种'; En = 'Mortal'; Sparkle = 0 },
    @{ Id = 'spirit'; Zh = '灵种'; En = 'Spirit'; Sparkle = 1 },
    @{ Id = 'mixed';  Zh = '混种'; En = 'Mixed';  Sparkle = 2 },
    @{ Id = 'heaven'; Zh = '天种'; En = 'Heaven'; Sparkle = 3 }
)

function ConvertTo-Shade {
    param([string]$Hex, [double]$Factor)
    $c = [System.Drawing.ColorTranslator]::FromHtml($Hex)
    $r = [Math]::Min(255, [Math]::Max(0, [int]($c.R * $Factor)))
    $g = [Math]::Min(255, [Math]::Max(0, [int]($c.G * $Factor)))
    $b = [Math]::Min(255, [Math]::Max(0, [int]($c.B * $Factor)))
    return [System.Drawing.Color]::FromArgb(255, $r, $g, $b)
}

function New-StoneTexture {
    param([string]$Base, [int]$Sparkle, [string]$OutFile)

    $baseC = [System.Drawing.ColorTranslator]::FromHtml($Base)
    $hiC = ConvertTo-Shade $Base 1.45
    $shC = ConvertTo-Shade $Base 0.62
    $lineC = ConvertTo-Shade $Base 0.30

    $bmp = New-Object System.Drawing.Bitmap 16, 16

    for ($y = 0; $y -lt 16; $y++) {
        for ($x = 0; $x -lt 16; $x++) {
            $dx = [Math]::Abs($x - 7.5)
            $dy = [Math]::Abs($y - 7.5)

            # 菱形宝石
            $d = ($dx / 6.4) + ($dy / 6.9)
            if ($d -gt 1.0) {
                continue
            }

            if ($d -gt 0.84) {
                $c = $lineC
            } elseif (($x -eq 7 -or $x -eq 8) -and $y -gt 2 -and $y -lt 13) {
                $c = $shC          # 中缝切面
            } elseif (($x + $y) -le 11) {
                $c = $hiC
            } elseif (($x + $y) -ge 17) {
                $c = $shC
            } else {
                $c = $baseC
            }

            $bmp.SetPixel($x, $y, $c)
        }
    }

    # 闪光点：品阶越高越多，位置固定在宝石左侧偏上，避免盖住中缝
    $sparkles = @(@(4, 3), @(11, 4), @(5, 11))
    for ($i = 0; $i -lt [Math]::Min($Sparkle, $sparkles.Count); $i++) {
        $bmp.SetPixel($sparkles[$i][0], $sparkles[$i][1], [System.Drawing.Color]::White)
    }

    $bmp.Save($OutFile, [System.Drawing.Imaging.ImageFormat]::Png)
    $bmp.Dispose()
}

# ===== 1. 生成 76 张贴图 + 76 个物品模型 + 语言文件 =====
$zhLines = New-Object System.Collections.Generic.List[string]
$enLines = New-Object System.Collections.Generic.List[string]

$zhLines.Add('{')
$zhLines.Add('  "item.star_tract_magic.star_dust": "星尘碎片",')
$zhLines.Add('  "block.star_tract_magic.awakening_altar": "觉醒台",')
$zhLines.Add('  "itemGroup.star_tract_magic": "魔法材料",')

$enLines.Add('{')
$enLines.Add('  "item.star_tract_magic.star_dust": "Star Dust Shard",')
$enLines.Add('  "block.star_tract_magic.awakening_altar": "Awakening Altar",')
$enLines.Add('  "itemGroup.star_tract_magic": "Magic Materials",')

$count = 0

foreach ($element in $ELEMENTS) {
    foreach ($tier in $TIERS) {
        $id = "$($element.Id)_stone_$($tier.Id)"
        New-StoneTexture -Base $element.Colour -Sparkle $tier.Sparkle -OutFile (Join-Path $itemDir "$id.png")

        $model = @"
{
  "parent": "minecraft:item/generated",
  "textures": {
    "layer0": "star_tract_magic:item/$id"
  }
}
"@
        [IO.File]::WriteAllText((Join-Path $modelDir "$id.json"), $model, (New-Object System.Text.UTF8Encoding($false)))

        $zhLines.Add("  `"item.star_tract_magic.$id`": `"$($element.Zh)系觉醒石·$($tier.Zh)`",")
        $enLines.Add("  `"item.star_tract_magic.$id`": `"$($element.En) Awakening Stone ($($tier.En))`",")

        $count++
    }
}

# 去掉最后一个逗号，闭合 json
$zhLines[$zhLines.Count - 1] = $zhLines[$zhLines.Count - 1].TrimEnd(',')
$enLines[$enLines.Count - 1] = $enLines[$enLines.Count - 1].TrimEnd(',')
$zhLines.Add('}')
$enLines.Add('}')

[IO.File]::WriteAllLines((Join-Path $langDir 'zh_cn.json'), $zhLines, (New-Object System.Text.UTF8Encoding($false)))
[IO.File]::WriteAllLines((Join-Path $langDir 'en_us.json'), $enLines, (New-Object System.Text.UTF8Encoding($false)))

Write-Output "已生成 $count 张觉醒石贴图 + 对应模型 + 语言文件"

# ===== 2. 预览图：19 行（每系一行）× 4 列（凡/灵/混/天）=====
$scale = 3
$tile = 16 * $scale          # 48
$labelW = 96
$rowH = $tile + 6
$padTop = 40
$width = $labelW + 4 * ($tile + 8) + 16
$height = $padTop + $ELEMENTS.Count * $rowH + 16

$preview = New-Object System.Drawing.Bitmap $width, $height
$g = [System.Drawing.Graphics]::FromImage($preview)
$g.Clear([System.Drawing.Color]::FromArgb(255, 20, 22, 30))
$g.InterpolationMode = [System.Drawing.Drawing2D.InterpolationMode]::NearestNeighbor
$g.PixelOffsetMode = [System.Drawing.Drawing2D.PixelOffsetMode]::Half
$g.TextRenderingHint = [System.Drawing.Text.TextRenderingHint]::ClearTypeGridFit

$font = New-Object System.Drawing.Font('Microsoft YaHei', 9)
$headerFont = New-Object System.Drawing.Font('Microsoft YaHei', 10, [System.Drawing.FontStyle]::Bold)
$textBrush = New-Object System.Drawing.SolidBrush ([System.Drawing.Color]::FromArgb(255, 220, 224, 232))

# 列标题：凡种 / 灵种 / 混种 / 天种
for ($t = 0; $t -lt $TIERS.Count; $t++) {
    $x = $labelW + $t * ($tile + 8)
    $g.DrawString($TIERS[$t].Zh, $headerFont, $textBrush, $x + 4, 12)
}

for ($e = 0; $e -lt $ELEMENTS.Count; $e++) {
    $y = $padTop + $e * $rowH

    # 系名（带颜色）
    $nameBrush = New-Object System.Drawing.SolidBrush ([System.Drawing.ColorTranslator]::FromHtml($ELEMENTS[$e].Colour))
    $g.DrawString($ELEMENTS[$e].Zh + '系', $font, $nameBrush, 8, ($y + 14))
    $nameBrush.Dispose()

    for ($t = 0; $t -lt $TIERS.Count; $t++) {
        $x = $labelW + $t * ($tile + 8)
        $file = Join-Path $itemDir "$($ELEMENTS[$e].Id)_stone_$($TIERS[$t].Id).png"
        $img = [System.Drawing.Image]::FromFile($file)
        $g.DrawImage($img, $x, $y, $tile, $tile)
        $img.Dispose()
    }
}

$g.Dispose()
$preview.Save($previewPath, [System.Drawing.Imaging.ImageFormat]::Png)
$preview.Dispose()
$font.Dispose()
$headerFont.Dispose()
$textBrush.Dispose()

Write-Output "预览图已生成: $previewPath"
