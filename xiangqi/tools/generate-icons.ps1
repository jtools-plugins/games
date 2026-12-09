# 生成 xiangqi 插件图标。
# 纯 Swing 插件用 ImageIcon 加载固定尺寸 PNG，不依赖 IntelliJ IconLoader，
# 因此不生成 @2x 变体（Icon 接口尺寸固定为 48/14，宿主不会自动替换）。
#
# 视觉口径与插件内棋盘一致：暖木盘 + 象牙色棋子 + 朱砂红/近黑楷体字面。
# 绘制策略：
#   48px —— 按 SS 倍超采样绘制，再用 HighQualityBicubic 降采样，得到干净的线宽与抗锯齿边缘；
#   14px —— 不做抗锯齿绘制，按整数像素逐点填色（该尺寸下任何亚像素线条都会糊成噪点）。

param(
    [string]$OutDir = (Join-Path $PSScriptRoot '..\src\main\resources\icons')
)

Add-Type -AssemblyName System.Drawing

$SS = 16

# ---- 与 xiangqi.ui.Theme 同源的配色（此处必须独立写死：PowerShell 无法读 Java 常量）
$WoodLight = [System.Drawing.Color]::FromArgb(255, 42, 47, 54)
$WoodDark = [System.Drawing.Color]::FromArgb(255, 25, 29, 34)
$WoodEdge = [System.Drawing.Color]::FromArgb(255, 71, 79, 89)
$GridLine = [System.Drawing.Color]::FromArgb(140, 92, 105, 120)
$FaceLight = [System.Drawing.Color]::FromArgb(255, 128, 138, 150)
$FaceBase = [System.Drawing.Color]::FromArgb(255, 96, 104, 115)
$FaceDark = [System.Drawing.Color]::FromArgb(255, 74, 81, 90)
$Rim = [System.Drawing.Color]::FromArgb(255, 160, 172, 186)
$Ring = [System.Drawing.Color]::FromArgb(255, 148, 158, 170)
$RedInk = [System.Drawing.Color]::FromArgb(255, 255, 111, 94)
$BlackInk = [System.Drawing.Color]::FromArgb(255, 227, 232, 238)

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

# 单颗棋子：象牙面 + 径向渐变浮雕 + 双圈 + 楷体字
function Draw-Piece([System.Drawing.Graphics]$g, [double]$cx, [double]$cy, [double]$r, [System.Drawing.Color]$ink, [string]$glyph) {
    # 投影
    $sh = New-Object System.Drawing.SolidBrush ([System.Drawing.Color]::FromArgb(110, 0, 0, 0))
    $g.FillEllipse($sh, [single]($cx - $r), [single]($cy - $r + 1.4 * $SS), [single](2 * $r), [single](2 * $r))
    $sh.Dispose()

    # 侧面厚度
    $side = New-Object System.Drawing.SolidBrush ([System.Drawing.Color]::FromArgb(255, 42, 47, 53))
    $g.FillEllipse($side, [single]($cx - $r), [single]($cy - $r + 0.8 * $SS), [single](2 * $r), [single](2 * $r))
    $side.Dispose()

    # 棋子面：45° 线性渐变（平顶面斜向受光）。
    # 不用径向渐变：径向渐变 + 亮描边会读成 UI 里的球面/金属按钮。
    $bevel = $r * 0.87
    $p1 = New-Object System.Drawing.PointF ([single]($cx - $r * 0.7)), ([single]($cy - $r * 0.7))
    $p2 = New-Object System.Drawing.PointF ([single]($cx + $r * 0.7)), ([single]($cy + $r * 0.7))
    $lg = New-Object System.Drawing.Drawing2D.LinearGradientBrush $p1, $p2, $FaceLight, $FaceDark
    $blend = New-Object System.Drawing.Drawing2D.ColorBlend 3
    $blend.Colors = [System.Drawing.Color[]]@($FaceLight, $FaceBase, $FaceDark)
    $blend.Positions = [single[]]@(0.0, 0.42, 1.0)
    $lg.InterpolationColors = $blend
    $g.FillEllipse($lg, [single]($cx - $bevel), [single]($cy - $bevel), [single]($bevel * 2), [single]($bevel * 2))
    $lg.Dispose()

    # 顶面收边：暗线而不是亮线
    $edgePen = New-Object System.Drawing.Pen ([System.Drawing.Color]::FromArgb(140, 0, 0, 0)), ([single](0.8 * $SS))
    $g.DrawEllipse($edgePen, [single]($cx - $bevel), [single]($cy - $bevel), [single]($bevel * 2), [single]($bevel * 2))
    $edgePen.Dispose()

    # 只画一道淡外轮廓。**不画内圈**：48px 下两道亮同心圆会把图标读成靶心而不是棋子。
    $rimPen = New-Object System.Drawing.Pen ([System.Drawing.Color]::FromArgb(150, $Rim)), ([single](1.0 * $SS))
    $g.DrawEllipse($rimPen, [single]($cx - $r), [single]($cy - $r), [single](2 * $r), [single](2 * $r))
    $rimPen.Dispose()

    # 字：楷体。不能用 StringFormat.Center 对齐——那个对齐基于行框而非字形，
    # 楷体的「炮」左右留白不对称，会明显偏左直到压住棋子边缘。
    # 改用 GraphicsPath 测量字的真实墨迹边界（visual bounds）再回推原点。
    # 字：楷体，按字形墨迹边界居中（StringFormat.Center 对齐的是行框，楷体会偏左）。
    # 传空字串则不画字：48px 图标内的小棋子装不下可辨的笔画。
    if (-not [string]::IsNullOrEmpty($glyph)) {
        $font = New-Object System.Drawing.Font '华文楷体', ([single]($r * 0.98)), ([System.Drawing.FontStyle]::Regular), ([System.Drawing.GraphicsUnit]::Pixel)
        $origin = New-Object System.Drawing.PointF 0, 0
        $sf = New-Object System.Drawing.StringFormat
        $sf.Alignment = [System.Drawing.StringAlignment]::Near
        $sf.LineAlignment = [System.Drawing.StringAlignment]::Near
        $inkPath = New-Object System.Drawing.Drawing2D.GraphicsPath
        $inkPath.AddString($glyph, $font.FontFamily, [int]$font.Style, $font.Size, $origin, $sf)
        $bounds = $inkPath.GetBounds()
        $sf.Dispose()
        $inkPath.Dispose()

        # 以墨迹中心对齐棋子圆心（负号：描字原点要把墨迹往上/左推掉一半尺寸）
        $tx = [single]($cx - $bounds.X - $bounds.Width / 2)
        $ty = [single]($cy - $bounds.Y - $bounds.Height / 2)

        # 字下淡影：深色棋子上用深黑影，不用白（白影会变成重影）
        $shadowInk = New-Object System.Drawing.SolidBrush ([System.Drawing.Color]::FromArgb(80, 0, 0, 0))
        $g.DrawString($glyph, $font, $shadowInk, [single]$tx, [single]($ty + 0.3 * $SS))
        $shadowInk.Dispose()

        $inkBrush = New-Object System.Drawing.SolidBrush $ink
        $g.DrawString($glyph, $font, $inkBrush, [single]$tx, [single]$ty)
        $inkBrush.Dispose()
        $font.Dispose()
    }
}

function Draw-XiangqiBoard([System.Drawing.Graphics]$g, [int]$canvas) {
    $g.SmoothingMode = [System.Drawing.Drawing2D.SmoothingMode]::AntiAlias
    $g.PixelOffsetMode = [System.Drawing.Drawing2D.PixelOffsetMode]::HighQuality
    $g.TextRenderingHint = [System.Drawing.Text.TextRenderingHint]::AntiAlias

    # 底板：圆角深墨渐变
    $corner = $canvas * 0.14
    $board = New-RoundedPath 0 0 $canvas $canvas $corner
    $rect = New-Object System.Drawing.RectangleF 0, 0, $canvas, $canvas
    $bg = New-Object System.Drawing.Drawing2D.LinearGradientBrush $rect, $WoodLight, $WoodDark, 50.0
    $g.FillPath($bg, $board)
    $bg.Dispose()

    $edge = New-Object System.Drawing.Pen $WoodEdge, ([single](1.6 * $SS))
    $g.DrawPath($edge, $board)
    $edge.Dispose()

    # 网格只在圆角底板内画，不能溢到透明区。
    # PowerShell 对 SetClip(Region) 的重载解析会歧义，因此用强类型变量调用。
    [System.Drawing.Region]$oldRegion = $g.Clip
    $g.SetClip($board, [System.Drawing.Drawing2D.CombineMode]::Replace)

    # 网格：48px 下用横 5 + 竖 5（间距约 8px），中间空出河界。
    # 棋子只占两个角，网格能完整读出来。
    $gridPen = New-Object System.Drawing.Pen $GridLine, ([single](1.5 * $SS))
    $gridPen.StartCap = [System.Drawing.Drawing2D.LineCap]::Round
    $gridPen.EndCap = [System.Drawing.Drawing2D.LineCap]::Round

    $inset = $canvas * 0.10
    $inner = $canvas - 2 * $inset
    for ($i = 0; $i -lt 5; $i++) {
        $y = $inset + $inner * $i / 4.0
        $g.DrawLine($gridPen, [single]$inset, [single]$y, [single]($canvas - $inset), [single]$y)
    }
    for ($i = 0; $i -lt 5; $i++) {
        $x = $inset + $inner * $i / 4.0
        # 中间三道竖线在河界处断开，保留象棋盘的敞口特征
        if ($i -ge 1 -and $i -le 3) {
            $g.DrawLine($gridPen, [single]$x, [single]$inset, [single]$x, [single]($canvas * 0.46))
            $g.DrawLine($gridPen, [single]$x, [single]($canvas * 0.54), [single]$x, [single]($canvas - $inset))
        } else {
            $g.DrawLine($gridPen, [single]$x, [single]$inset, [single]$x, [single]($canvas - $inset))
        }
    }
    $gridPen.Dispose()

    [System.Drawing.Region]$restoreRegion = $oldRegion
    $g.SetClip($restoreRegion, [System.Drawing.Drawing2D.CombineMode]::Replace)
    $oldRegion.Dispose()
    $board.Dispose()

    # 单颗主棋子居中，直径取画布 0.72（=35px@48）。
    #
    # 【尺寸权衡（实测探针对比结论）】
    #   48px 图标里同时做到“字形可辨 + 棋盘可读”只有这一种布局：
    #   棋子直径 < 32px 时任何汉字都会散成色块（双小圆方案在 24px 缩略下
    #   退化成两个点，已否决）；棋子 ≥ 36px 后网格可降淡为底纹，不抢主休。
    #   字形辨识交给这颗主棋子，棋盘结构交给淡网格。
    $radius = $canvas * 0.36
    Draw-Piece $g ($canvas / 2.0) ($canvas / 2.0) $radius $RedInk '帅'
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

# 48px 插件图标：完整 9×10 盘面 + 一红一黑两颗象牙棋子
Save-Icon 48 {
    param($g, $canvas)
    Draw-XiangqiBoard $g $canvas
} (Join-Path $OutDir 'plugin.png')

# 14px 标签图标：逐像素手绘，无抗锯齿。
#
# 与 48px 保持同一视觉语汇：深墨底 + 棋盘格 + 一颗带红字的棋子。
# 之前用两颗 5px 小圆点，在 14px 下像两个杂点，中间又是空白，
# 会读成上下两块而有没“棋子”感。
function Save-TabIcon([string]$path) {
    $size = 14
    $bmp = New-Object System.Drawing.Bitmap $size, $size, ([System.Drawing.Imaging.PixelFormat]::Format32bppArgb)

    $bgTop = [System.Drawing.Color]::FromArgb(255, 42, 47, 54)
    $bgBottom = [System.Drawing.Color]::FromArgb(255, 25, 29, 34)
    $grid = [System.Drawing.Color]::FromArgb(255, 74, 85, 98)
    $face = [System.Drawing.Color]::FromArgb(255, 118, 128, 140)
    $faceEdge = [System.Drawing.Color]::FromArgb(255, 168, 180, 194)
    $redInk = [System.Drawing.Color]::FromArgb(255, 255, 121, 104)

    # 底色：上亮下暗，模拟 48px 的竖直渐变
    for ($y = 0; $y -lt $size; $y++) {
        $c = $(if ($y -lt 7) { $bgTop } else { $bgBottom })
        for ($x = 0; $x -lt $size; $x++) {
            $bmp.SetPixel($x, $y, $c)
        }
    }

    # 棋盘暗示：只在四角各画 2px 的 L 形角标。
    # 之前画两条完整横线+两条完整竖线，在 14px 下读成窗框，
    # 而且十字会从棋子后面穿过去，把圆形切碎。
    foreach ($p in @(@(1,1),@(12,1),@(1,12),@(12,12))) {
        $bmp.SetPixel($p[0], $p[1], $grid)
    }
    foreach ($p in @(@(2,1),@(1,2),@(11,1),@(12,2),@(2,12),@(1,11),@(11,12),@(12,11))) {
        $bmp.SetPixel($p[0], $p[1], $grid)
    }

    # 主棋子：8×8 圆掩码，按圆方程 x²+y²≤r² 逐格判定。
    # 圆心取 (3.5,3.5)（8×8 的几何中心），公式对 3.5 中心严格对称，
    # 左右/上下必逐行一致。之前手写字符串掩码行宽不一致、循环又只画 7 行，
    # 导致最后一行丢失且外圈判定失效（$row -eq 7 永不成立）。
    $top = 3
    $left = 3
    $grid8 = 8
    $cx = ($grid8 - 1) / 2.0   # 3.5
    $cy = ($grid8 - 1) / 2.0
    $r2 = 15.5                 # 半径²：边中点(3.5²+0.5²=12.5)在内，四角(24.5)在外
    $mask = New-Object 'bool[,]' $grid8, $grid8
    for ($row = 0; $row -lt $grid8; $row++) {
        for ($col = 0; $col -lt $grid8; $col++) {
            $dx = $col - $cx
            $dy = $row - $cy
            if ($dx * $dx + $dy * $dy -le $r2) { $mask[$col, $row] = $true }
        }
    }
    for ($row = 0; $row -lt $grid8; $row++) {
        for ($col = 0; $col -lt $grid8; $col++) {
            if (-not $mask[$col, $row]) { continue }
            # 外圈：任一 8 邻或棋盘边界邻居为空 → 视为边缘（用亮边色画厚度感）
            $isEdge = $false
            foreach ($o in @(@(1,0),@(-1,0),@(0,1),@(0,-1),@(1,1),@(1,-1),@(-1,1),@(-1,-1))) {
                $nc = $col + $o[0]; $nr = $row + $o[1]
                if ($nc -lt 0 -or $nc -ge $grid8 -or $nr -lt 0 -or $nr -ge $grid8 -or -not $mask[$nc, $nr]) {
                    $isEdge = $true; break
                }
            }
            $bmp.SetPixel($left + $col, $top + $row, $(if ($isEdge) { $faceEdge } else { $face }))
        }
    }

    # 红字：棋子正中 2×2 竖块（绝对坐标 6..7,6..7，位于 8×8 掩码中心），读成「红方刻字」
    foreach ($p in @(@(6,6),@(7,6),@(6,7),@(7,7))) {
        $bmp.SetPixel($p[0], $p[1], $redInk)
    }

    $bmp.Save($path, [System.Drawing.Imaging.ImageFormat]::Png)
    "$path = $($bmp.Width)x$($bmp.Height)"
    $bmp.Dispose()
}

Save-TabIcon (Join-Path $OutDir 'tab.png')



