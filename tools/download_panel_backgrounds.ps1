# 下载 19 张系别法阵背景，缩放到 1024x576 存成 GUI 贴图
# 用法: pwsh -File tools\download_panel_backgrounds.ps1
Add-Type -AssemblyName System.Drawing

$root = 'E:\othergame\Star_Tract_Magic_Forge'
$dir = Join-Path $root 'src\main\resources\assets\star_tract_magic\textures\gui'

$urls = [ordered]@{
    lightning = 'https://aka.doubaocdn.com/s/XQRMPyjDg7'
    fire      = 'https://aka.doubaocdn.com/s/7nUVVgG14S'
    ice       = 'https://aka.doubaocdn.com/s/Len8DO0zSI'
    wind      = 'https://aka.doubaocdn.com/s/NfHPnFMU81'
    earth     = 'https://aka.doubaocdn.com/s/zj7KL5c2m8'
    water     = 'https://aka.doubaocdn.com/s/F9zlRLD8Ov'
    light     = 'https://aka.doubaocdn.com/s/DadR2mC9vf'
    healing   = 'https://aka.doubaocdn.com/s/WQoXLFacAA'
    mind      = 'https://aka.doubaocdn.com/s/LzxhfjV8ug'
    plant     = 'https://aka.doubaocdn.com/s/5E0tlVxWRx'
    blessing  = 'https://aka.doubaocdn.com/s/qBWPLMaSZP'
    shadow    = 'https://aka.doubaocdn.com/s/vcIg5qlkEL'
    curse     = 'https://aka.doubaocdn.com/s/mZb6DZVODD'
    undead    = 'https://aka.doubaocdn.com/s/siHD30NzNQ'
    poison    = 'https://aka.doubaocdn.com/s/VMyAMv3J9p'
    summon    = 'https://aka.doubaocdn.com/s/ZpcVUTHZou'
    space     = 'https://aka.doubaocdn.com/s/IhQkJHt3o1'
    sound     = 'https://aka.doubaocdn.com/s/DxVdebzfV9'
    chaos     = 'https://aka.doubaocdn.com/s/bX1Ehu4qXH'
}

$width = 1024
$height = 576
$temp = Join-Path $env:TEMP 'stm_panel_bg'

if (-not (Test-Path $temp)) {
    New-Item -ItemType Directory -Path $temp | Out-Null
}

foreach ($key in $urls.Keys) {
    $raw = Join-Path $temp "$key.png"
    $out = Join-Path $dir "panel_$key.png"

    if (Test-Path $out) {
        Write-Output "跳过（已存在）: panel_$key.png"
        continue
    }

    Invoke-WebRequest -Uri $urls[$key] -OutFile $raw -TimeoutSec 120

    $img = [System.Drawing.Image]::FromFile($raw)
    $bmp = New-Object System.Drawing.Bitmap $width, $height
    $g = [System.Drawing.Graphics]::FromImage($bmp)
    $g.InterpolationMode = [System.Drawing.Drawing2D.InterpolationMode]::HighQualityBicubic
    $g.PixelOffsetMode = [System.Drawing.Drawing2D.PixelOffsetMode]::HighQuality
    $g.DrawImage($img, 0, 0, $width, $height)
    $bmp.Save($out, [System.Drawing.Imaging.ImageFormat]::Png)

    $g.Dispose()
    $bmp.Dispose()
    $img.Dispose()

    $size = [Math]::Round((Get-Item $out).Length / 1KB)
    Write-Output "完成: panel_$key.png  ${size}KB"
}

# 恶魔系（枚举占位，暂时借用光系的图）
$demon = Join-Path $dir 'panel_demon.png'
$lightFile = Join-Path $dir 'panel_light.png'

if ((Test-Path $lightFile) -and -not (Test-Path $demon)) {
    Copy-Item $lightFile $demon
    Write-Output '恶魔系: 复用 panel_light.png'
}

Write-Output '---'
Get-ChildItem $dir -Filter 'panel_*.png' | Measure-Object -Property Length -Sum |
    ForEach-Object { Write-Output ("共 {0} 张，合计 {1} MB" -f $_.Count, [Math]::Round($_.Sum / 1MB, 1)) }
