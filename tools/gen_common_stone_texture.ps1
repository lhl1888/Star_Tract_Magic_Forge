# 生成"普通觉醒石"的 16x16 物品贴图（灰色原石 + 一点青色微光，表示"没有系别加成"）
# 用法：在工程根目录执行  pwsh -File tools\gen_common_stone_texture.ps1
Add-Type -AssemblyName System.Drawing

$out = Join-Path $PSScriptRoot "..\src\main\resources\assets\star_tract_magic\textures\item\common_stone.png"
$out = [System.IO.Path]::GetFullPath($out)

# 16x16 像素画：'.' 透明，其余是调色板 key
$rows = @(
    "................",
    "......oooo......",
    ".....ommmmo.....",
    "....ommllmmo....",
    "...ommllllmmo...",
    "...omllwwllmo...",
    "..omllwccwllmo..",
    "..omllwccwllmo..",
    "..omllllllllmo..",
    "..omdlllllldmo..",
    "...omdlllldmo...",
    "...ommdlldmmo...",
    "....omdlddmo....",
    ".....omddmo.....",
    "......oooo......",
    "................"
)

$palette = @{
    'o' = @(58, 58, 68)      # 描边
    'd' = @(85, 85, 95)      # 暗面
    'm' = @(120, 120, 132)   # 主体
    'l' = @(160, 160, 172)   # 亮面
    'h' = @(200, 200, 212)   # 高光
    'c' = @(127, 232, 224)   # 青色微光
    'w' = @(223, 255, 252)   # 近白的青光
}

$bmp = New-Object System.Drawing.Bitmap 16, 16
for ($y = 0; $y -lt 16; $y++) {
    $line = $rows[$y]
    if ($line.Length -ne 16) { throw "第 $y 行不是 16 个字符" }
    for ($x = 0; $x -lt 16; $x++) {
        $ch = [string]$line[$x]
        if ($ch -eq '.') { continue }
        if (-not $palette.ContainsKey($ch)) { throw "未知调色板字符 $ch" }
        $c = $palette[$ch]
        $bmp.SetPixel($x, $y, [System.Drawing.Color]::FromArgb(255, $c[0], $c[1], $c[2]))
    }
}

$dir = Split-Path $out -Parent
if (-not (Test-Path $dir)) { New-Item -ItemType Directory -Path $dir -Force | Out-Null }

$bmp.Save($out, [System.Drawing.Imaging.ImageFormat]::Png)
$bmp.Dispose()

Write-Output "已生成：$out"
