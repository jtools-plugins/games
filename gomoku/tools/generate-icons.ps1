# 生成 gomoku 插件图标。
# 纯 Swing 插件用 ImageIcon 加载固定尺寸 PNG，不依赖 IntelliJ IconLoader，
# 因此不生成 @2x 变体（Icon 接口尺寸固定为 48/14，宿主不会自动替换）。
#
# 绘制策略：按 SS 倍超采样绘制，再用 HighQualityBicubic 降采样，
# 得到干净的 1px 线宽与抗锯齿边缘。Pen/Brush 一律用构造器新建，不复用 System.Drawing.Pens.*。

param(
    [string]$OutDir = (Join-Path $PSScriptRoot '..\src\main\resources\icons')
)

Add-Type -AssemblyName System.Drawing

$SS = 16

function New-RoundedPath([double]$x, [double]$y, [double]$w, [double]$h, [double]$r) {
    $p = New-Object System.Drawing.Drawing2D.GraphicsPath
    $d = $r * 2
    $p.AddArc([single]$x, [single]$y, [single]$d, [single]$d, 180, 90)
    $p.AddArc([single]($x + $w - $d), [single]$y, [single]$d, [single]$d, 270, 90)
    $p.AddArc([single]($x + $w - $d), [single]($y + $h - $d), [single]$d, [single]$d, 0, 90)
    $p.AddArc([single]$x, [single]($y + $h - $d), [single]$d, [single]$d, 90, 90)
    $p.CloseFigure()
    return $p
}

function Draw-Board([System.Drawing.Graphics]$g, [int]$canvas, [double]$inset, [int]$lines, [double]$corner, [double]$stoneRadius, [int]$blackCol, [int]$blackRow, [int]$whiteCol, [int]$whiteRow) {
    $g.SmoothingMode = [System.Drawing.Drawing2D.SmoothingMode]::AntiAlias
    $g.PixelOffsetMode = [System.Drawing.Drawing2D.PixelOffsetMode]::HighQuality

    # 棋盘底：圆角 + 木色对角渐变 + 深色描边
    $board = New-RoundedPath 0 0 $canvas $canvas $corner
    $rect = New-Object System.Drawing.RectangleF 0, 0, $canvas, $canvas
    $light = [System.Drawing.Color]::FromArgb(255, 235, 199, 148)
    $dark = [System.Drawing.Color]::FromArgb(255, 201, 149, 84)
    $bg = New-Object System.Drawing.Drawing2D.LinearGradientBrush $rect, $light, $dark, 55.0
    $g.FillPath($bg, $board)
    $bg.Dispose()

    $edge = New-Object System.Drawing.Pen ([System.Drawing.Color]::FromArgb(255, 138, 92, 40)), ([single](2 * $SS))
    $g.DrawPath($edge, $board)
    $edge.Dispose()

    # 网格：只画内部线，线宽 1px（按超采样换算）
    $gridPen = New-Object System.Drawing.Pen ([System.Drawing.Color]::FromArgb(190, 122, 79, 34)), ([single](1 * $SS))
    $gridPen.StartCap = [System.Drawing.Drawing2D.LineCap]::Round
    $gridPen.EndCap = [System.Drawing.Drawing2D.LineCap]::Round
    $inner = $canvas - 2 * $inset
    $step = $inner / ($lines - 1)
    for ($i = 0; $i -lt $lines; $i++) {
        $pos = $inset + $i * $step
        $g.DrawLine($gridPen, [single]$inset, [single]$pos, [single]($canvas - $inset), [single]$pos)
        $g.DrawLine($gridPen, [single]$pos, [single]$inset, [single]$pos, [single]($canvas - $inset))
    }
    $gridPen.Dispose()

    # 棋子：先阴影再本体，白子带深色描边保证与木色有对比
    $r = $stoneRadius
    $centers = @(
        @{ C = $blackCol; R = $blackRow; Fill1 = [System.Drawing.Color]::FromArgb(255, 88, 88, 92); Fill2 = [System.Drawing.Color]::FromArgb(255, 12, 12, 16); Ring = [System.Drawing.Color]::FromArgb(255, 0, 0, 0) },
        @{ C = $whiteCol; R = $whiteRow; Fill1 = [System.Drawing.Color]::White; Fill2 = [System.Drawing.Color]::FromArgb(255, 214, 214, 219); Ring = [System.Drawing.Color]::FromArgb(255, 88, 62, 30) }
    )

    foreach ($s in $centers) {
        $cx = $inset + $s.C * $step
        $cy = $inset + $s.R * $step

        $shadowRect = New-Object System.Drawing.RectangleF ([single]($cx - $r)), ([single]($cy - $r + 1.6 * $SS)), ([single](2 * $r)), ([single](2 * $r))
        $shadow = New-Object System.Drawing.SolidBrush ([System.Drawing.Color]::FromArgb(70, 90, 56, 20))
        $g.FillEllipse($shadow, $shadowRect)
        $shadow.Dispose()

        $stoneRect = New-Object System.Drawing.RectangleF ([single]($cx - $r)), ([single]($cy - $r)), ([single](2 * $r)), ([single](2 * $r))
        $grad = New-Object System.Drawing.Drawing2D.LinearGradientBrush $stoneRect, $s.Fill1, $s.Fill2, 125.0
        $g.FillEllipse($grad, $stoneRect)
        $grad.Dispose()

        $ring = New-Object System.Drawing.Pen $s.Ring, ([single](0.8 * $SS))
        $g.DrawEllipse($ring, $stoneRect)
        $ring.Dispose()
    }
}

function Save-Icon([int]$size, [scriptblock]$draw, [string]$path) {
    $canvas = $size * $SS
    $big = New-Object System.Drawing.Bitmap $canvas, $canvas, ([System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
    $g = [System.Drawing.Graphics]::FromImage($big)
    $g.Clear([System.Drawing.Color]::Transparent)
    & $draw $g $canvas
    $g.Dispose()

    $out = New-Object System.Drawing.Bitmap $size, $size, ([System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
    $og = [System.Drawing.Graphics]::FromImage($out)
    $og.InterpolationMode = [System.Drawing.Drawing2D.InterpolationMode]::HighQualityBicubic
    $og.PixelOffsetMode = [System.Drawing.Drawing2D.PixelOffsetMode]::HighQuality
    $og.SmoothingMode = [System.Drawing.Drawing2D.SmoothingMode]::HighQuality
    $og.DrawImage($big, (New-Object System.Drawing.Rectangle 0, 0, $size, $size))
    $og.Dispose()
    $big.Dispose()

    $out.Save($path, [System.Drawing.Imaging.ImageFormat]::Png)
    "$path = $($out.Width)x$($out.Height)"
    $out.Dispose()
}

New-Item -ItemType Directory -Force -Path $OutDir | Out-Null

# 48px 插件图标：7x7 网格，黑白各一子表达对弈
Save-Icon 48 {
    param($g, $canvas)
    Draw-Board $g $canvas ($canvas * 0.115) 7 ($canvas * 0.13) ($canvas * 0.09) 2 2 4 3
} (Join-Path $OutDir 'plugin.png')

# 14px 标签图标：不走抗锯齿绘制。该尺寸下任何亚像素线条都会糊成噪点，
# 因此按整数像素逐点绘制：木色底 + 1px 边框 + 3x3 网格 + 中心一颗黑子。
function Save-TabIcon([string]$path) {
    $size = 14
    $bmp = New-Object System.Drawing.Bitmap $size, $size, ([System.Drawing.Imaging.PixelFormat]::Format32bppArgb)

    $wood = [System.Drawing.Color]::FromArgb(255, 226, 188, 138)
    $border = [System.Drawing.Color]::FromArgb(255, 150, 101, 45)
    $grid = [System.Drawing.Color]::FromArgb(255, 133, 88, 36)
    $stone = [System.Drawing.Color]::FromArgb(255, 24, 24, 28)

    for ($x = 0; $x -lt $size; $x++) {
        for ($y = 0; $y -lt $size; $y++) {
            $isBorder = ($x -eq 0 -or $y -eq 0 -or $x -eq $size - 1 -or $y -eq $size - 1)
            $bmp.SetPixel($x, $y, $(if ($isBorder) { $border } else { $wood }))
        }
    }

    # 3x3 网格：线落在 2 / 7 / 11 三个整数坐标上，不再做任何缩放
    foreach ($p in @(2, 7, 11)) {
        for ($i = 1; $i -lt $size - 1; $i++) {
            if ($bmp.GetPixel($i, $p).ToArgb() -eq $wood.ToArgb()) { $bmp.SetPixel($i, $p, $grid) }
            if ($bmp.GetPixel($p, $i).ToArgb() -eq $wood.ToArgb()) { $bmp.SetPixel($p, $i, $grid) }
        }
    }

    # 中心黑子：5x5 手写圆形掩码，硬边、无抗锯齿
    $mask = @(
        ' ### ',
        '#####',
        '#####',
        '#####',
        ' ### '
    )
    for ($row = 0; $row -lt 5; $row++) {
        for ($col = 0; $col -lt 5; $col++) {
            if ($mask[$row][$col] -ne ' ') {
                $bmp.SetPixel(5 + $col, 5 + $row, $stone)
            }
        }
    }

    $bmp.Save($path, [System.Drawing.Imaging.ImageFormat]::Png)
    "$path = $($bmp.Width)x$($bmp.Height)"
    $bmp.Dispose()
}

Save-TabIcon (Join-Path $OutDir 'tab.png')