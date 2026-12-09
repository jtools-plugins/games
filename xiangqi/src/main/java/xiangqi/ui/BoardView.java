package xiangqi.ui;

import xiangqi.game.Board;
import xiangqi.game.GameResult;
import xiangqi.game.Move;
import xiangqi.game.Piece;
import xiangqi.game.Position;
import xiangqi.game.Side;
import xiangqi.game.XiangqiGame;

import javax.swing.JPanel;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.geom.Ellipse2D;
import java.awt.geom.GeneralPath;
import java.awt.geom.Line2D;
import java.awt.geom.Point2D;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 棋盘容器：底层自绘棋盘线、河界与九宫，上层是 9×10 个 {@link PointButton}。
 *
 * <p>分工：本类只画「静态棋盘装饰」和把点击转成意图回抛；
 * 是否可选、是否合法、状态如何变化全部由 {@code XiangqiPanel} 决定。</p>
 */
public final class BoardView extends JPanel {

    /** 格点边长（逻辑像素），用于计算首选尺寸。 */
    private static final int CELL = 48;

    /**
     * 标号带宽度，按格距的比例计算。
     *
     * <p>格点按钮以交叉点为中心，向上/下/左/右都会伸出半个格距；
     * 因此让「棋盘线之外」留有超过半个格距的空间，坐标标号才不会被
     * 按钮热区与棋子盖住。0.8 留出的空隙约 0.3 格距，足够放一行小字。</p>
     */
    private static final double LABEL_BAND = 0.8;

    /** 格点边长下限，保证窗口被压得很小时仍可点击。 */
    private static final int MIN_CELL = 22;
    private final XiangqiGame game;
    private final PointButton[][] points = new PointButton[Board.COLS][Board.ROWS];
    private final MoveListener moveListener;

    /** 最近一步，用于标记起止点。 */
    private Move lastMove;

    /** 被将军一方的将/帅位置，用于高亮。 */
    private Position checkedKing;

    public BoardView(XiangqiGame game, MoveListener moveListener) {
        this.game = game;
        this.moveListener = moveListener;

        setOpaque(true);
        setBackground(Theme.BACKGROUND);
        // 用绝对定位而不是 GridLayout：棋子必须与 paintComponent 画出的棋盘线
        // 落在同一组交叉点上。GridLayout 均分容器宽高，与棋盘线间距不会一致，
        // 会出现「棋子逐个偏离交叉点」的错位。
        setLayout(null);

        for (int row = 0; row < Board.ROWS; row++) {
            for (int col = 0; col < Board.COLS; col++) {
                Position position = new Position(col, row);
                PointButton button = new PointButton(position);
                button.addActionListener(e -> moveListener.pointClicked(position));
                points[col][row] = button;
                add(button);
            }
        }
        syncPieces();
    }

    /** 全部格点按钮，供同包界面自测遍历。 */
    PointButton[][] points() {
        return points;
    }

    /** 按当前局面刷新所有格点的棋子文本。 */
    public void syncPieces() {
        for (int col = 0; col < Board.COLS; col++) {
            for (int row = 0; row < Board.ROWS; row++) {
                points[col][row].setPiece(game.board().get(col, row));
            }
        }
        repaint();
    }

    public void setLastMove(Move move) {
        this.lastMove = move;
        refreshLastMoveMarks();
    }

    public void setCheckedKing(Position king) {
        this.checkedKing = king;
        refreshCheckMarks();
    }

    /** 高亮选中的格点。 */
    public void setSelected(Position selected) {
        for (int col = 0; col < Board.COLS; col++) {
            for (int row = 0; row < Board.ROWS; row++) {
                points[col][row].setSelectedState(
                        selected != null && selected.col() == col && selected.row() == row);
            }
        }
    }

    /** 标记全部合法落点。 */
    public void setLegalTargets(List<Position> targets) {
        List<Position> safe = targets == null ? new ArrayList<>() : targets;
        for (int col = 0; col < Board.COLS; col++) {
            for (int row = 0; row < Board.ROWS; row++) {
                points[col][row].setLegalTarget(safe.contains(new Position(col, row)));
            }
        }
    }

    private void refreshLastMoveMarks() {
        for (int col = 0; col < Board.COLS; col++) {
            for (int row = 0; row < Board.ROWS; row++) {
                boolean isFrom = lastMove != null
                        && lastMove.from().col() == col && lastMove.from().row() == row;
                boolean isTo = lastMove != null
                        && lastMove.to().col() == col && lastMove.to().row() == row;
                points[col][row].setLastMove(isFrom, isTo);
            }
        }
        repaint();
    }

    private void refreshCheckMarks() {
        for (int col = 0; col < Board.COLS; col++) {
            for (int row = 0; row < Board.ROWS; row++) {
                points[col][row].setInCheckKing(checkedKing != null
                        && checkedKing.col() == col && checkedKing.row() == row);
            }
        }
        repaint();
    }

    // ---------------------------------------------------------------- 绘制

    @Override
    public Dimension getPreferredSize() {
        int width = (int) Math.round(CELL * (Board.COLS - 1 + LABEL_BAND * 2));
        int height = (int) Math.round(CELL * (Board.ROWS - 1 + LABEL_BAND * 2));
        return new Dimension(width, height);
    }

    /**
     * 把 90 个格点按钮摆到棋盘线的交叉点上。
     * 尺寸完全由 {@link #cellSize()} 决定，与 {@link #paintComponent} 使用同一套几何，
     * 因此棋子永远压在交叉线上，窗口缩放也不会错位。
     */
    @Override
    public void doLayout() {
        double cell = cellSize();
        int size = (int) Math.round(cell);
        double x0 = originX();
        double y0 = originY();
        for (int col = 0; col < Board.COLS; col++) {
            for (int row = 0; row < Board.ROWS; row++) {
                int x = (int) Math.round(x0 + col * cell - size / 2.0);
                int y = (int) Math.round(y0 + row * cell - size / 2.0);
                points[col][row].setBounds(x, y, size, size);
            }
        }
    }

    /**
     * 棋盘线交叉点的水平坐标（第 0..8 列）。
     *
     * <p>仅供同包界面自测使用：棋子中心必须与这些坐标重合，否则棋子会
     * 逐个偏离交叉点。绘制与布局都以同一套几何为准，测试也断言这组坐标。</p>
     */
    int[] crossingX() {
        double cell = cellSize();
        int[] result = new int[Board.COLS];
        for (int col = 0; col < Board.COLS; col++) {
            result[col] = (int) Math.round(originX() + col * cell);
        }
        return result;
    }

    /** 棋盘线交叉点的垂直坐标（第 0..9 行），同 {@link #crossingX()}。 */
    int[] crossingY() {
        double cell = cellSize();
        int[] result = new int[Board.ROWS];
        for (int row = 0; row < Board.ROWS; row++) {
            result[row] = (int) Math.round(originY() + row * cell);
        }
        return result;
    }

    /** 当前格点边长，随可用空间自适应；两侧扣掉标号带。 */
    private double cellSize() {
        // 总需宽度 = 隔跨 cell*(COLS-1) + 两侧标号带 cell*LABEL_BAND*2
        double byW = getWidth() / (Board.COLS - 1 + LABEL_BAND * 2);
        double byH = getHeight() / (Board.ROWS - 1 + LABEL_BAND * 2);
        return Math.max(MIN_CELL, Math.min(byW, byH));
    }

    private double originX() {
        double span = cellSize() * (Board.COLS - 1);
        return (getWidth() - span) / 2.0;
    }

    private double originY() {
        double span = cellSize() * (Board.ROWS - 1);
        return (getHeight() - span) / 2.0;
    }

    @Override
    protected void paintComponent(Graphics g) {
        // JComponent/JPanel 在这里必须自己铺满背景（面板 opaque，父级不会重绘）
        g.setColor(getBackground());
        g.fillRect(0, 0, getWidth(), getHeight());

        Graphics2D g2 = (Graphics2D) g.create();
        try {
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,
                    RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            paintBoardBackground(g2);
            paintGrid(g2);
            paintPalaces(g2);
            paintRiver(g2);
            paintStarPoints(g2);
            paintCoordinates(g2);
            paintResultBanner(g2);
        } finally {
            g2.dispose();
        }
    }

    /** 棋盘整体背景：深墨底 + 暗角 + 等高线纹理 + 内框。 */
    private void paintBoardBackground(Graphics2D g2) {
        double cell = cellSize();
        double pad = cell * 0.62;
        double x = originX() - pad;
        double y = originY() - pad;
        double w = cell * (Board.COLS - 1) + pad * 2;
        double h = cell * (Board.ROWS - 1) + pad * 2;
        double arc = cell * 0.42;

        // 多层投影：单层硬影在深色面板上会显得很脏
        for (int i = 4; i >= 1; i--) {
            g2.setColor(Theme.alpha(Color.BLACK, 18));
            g2.fill(new RoundRectangle2D.Double(x + i * 1.4, y + i * 1.8, w, h, arc, arc));
        }

        RoundRectangle2D board = new RoundRectangle2D.Double(x, y, w, h, arc, arc);
        g2.setPaint(new GradientPaint(
                (float) x, (float) y, Theme.BOARD_LIGHT,
                (float) x, (float) (y + h), Theme.BOARD_DARK));
        g2.fill(board);

        // 以下图案全部限制在盘面之内
        java.awt.Shape oldClip = g2.getClip();
        g2.clip(board);
        paintBoardContours(g2, x, y, w, h);
        paintBoardVignette(g2, x, y, w, h);
        g2.setClip(oldClip);

        // 外框
        g2.setColor(Theme.BOARD_EDGE);
        g2.setStroke(new BasicStroke(1.4f));
        g2.draw(board);

        // 内框：双线框让盘面像一张装裱过的地图
        double inset = cell * 0.20;
        g2.setColor(Theme.alpha(Theme.BOARD_EDGE, 150));
        g2.setStroke(new BasicStroke(1.0f));
        g2.draw(new RoundRectangle2D.Double(x + inset, y + inset,
                w - inset * 2, h - inset * 2, arc * 0.6, arc * 0.6));
    }

    /**
     * 地图式底纹：不规则闭合等高线 + 经纬弧线。
     *
     * <p>同心椭圆无论多淡都会读成靶心/水波。真正的等高线是一组「形状相似、
     * 逐层内缩」的不规则闭合曲线，因此这里用固定谐波 (与环号无关) 生成轮廓，
     * 只让尺寸逐环收小——形状一致才像同一座山的地形线。</p>
     */
    private void paintBoardContours(Graphics2D g2, double x, double y, double w, double h) {
        double cx = x + w / 2;
        double cy = y + h / 2;

        g2.setStroke(new BasicStroke(0.9f));
        for (int ring = 1; ring <= 6; ring++) {
            double rx = w * (0.62 - 0.075 * ring);
            double ry = h * (0.60 - 0.075 * ring);
            GeneralPath path = new GeneralPath();
            for (int i = 0; i <= 180; i++) {
                double a = i * 2 * Math.PI / 180;
                // 固定谐波：所有环用同一组系数，只差尺寸，形状才“相似”
                double wobble = 1
                        + 0.13 * Math.sin(a * 2 + 0.6)
                        + 0.07 * Math.sin(a * 3 - 1.1)
                        + 0.04 * Math.sin(a * 5 + 2.2);
                double px = cx + Math.cos(a) * rx * wobble;
                double py = cy + Math.sin(a) * ry * wobble;
                if (i == 0) {
                    path.moveTo((float) px, (float) py);
                } else {
                    path.lineTo((float) px, (float) py);
                }
            }
            path.closePath();
            // 越靠内的环稍亮一点，形成“山峰越高”的错觉
            g2.setColor(Theme.alpha(Theme.BOARD_PATTERN, 34 + ring * 3));
            g2.draw(path);
        }

        // 经纬弧线：像地图的经线，弧度很轻
        g2.setStroke(new BasicStroke(0.7f));
        g2.setColor(Theme.alpha(Theme.BOARD_PATTERN, 26));
        for (int i = 1; i <= 3; i++) {
            double t = i / 4.0;
            g2.draw(new java.awt.geom.QuadCurve2D.Double(
                    x + w * t, y,
                    x + w * t + w * 0.08, y + h * 0.5,
                    x + w * t, y + h));
        }
        for (int i = 1; i <= 4; i++) {
            double t = i / 5.0;
            g2.draw(new java.awt.geom.QuadCurve2D.Double(
                    x, y + h * t,
                    x + w * 0.5, y + h * t + h * 0.05,
                    x + w, y + h * t));
        }

        // 峰顶标记：一个小十字，像地图上的高程点
        double peakX = cx - w * 0.06;
        double peakY = cy - h * 0.04;
        double arm = Math.max(2.5, w * 0.010);
        g2.setStroke(new BasicStroke(0.9f));
        g2.setColor(Theme.alpha(Theme.BOARD_PATTERN, 60));
        g2.draw(new Line2D.Double(peakX - arm, peakY, peakX + arm, peakY));
        g2.draw(new Line2D.Double(peakX, peakY - arm, peakX, peakY + arm));
    }

    /** 暗角：四周压深，把视线收到盘心。
     * alpha 不能太强：实测 190 会把边缘连同等高线一起吞掉，地图感全失。 */
    private void paintBoardVignette(Graphics2D g2, double x, double y, double w, double h) {
        float radius = (float) (Math.max(w, h) * 0.78);
        g2.setPaint(new RadialGradientPaint(
                new Point2D.Float((float) (x + w / 2), (float) (y + h / 2)),
                radius,
                new float[]{0.58f, 1f},
                new Color[]{Theme.alpha(Theme.BOARD_VIGNETTE, 0), Theme.alpha(Theme.BOARD_VIGNETTE, 105)}));
        g2.fill(new RoundRectangle2D.Double(x, y, w, h, w, h));
    }

    /** 棋盘主体直线：列线在河界处断开（九宫斜线另外画）。 */
    private void paintGrid(Graphics2D g2) {
        double cell = cellSize();
        double x0 = originX();
        double y0 = originY();
        double x1 = x0 + cell * (Board.COLS - 1);
        double y1 = y0 + cell * (Board.ROWS - 1);
        double riverTop = y0 + cell * 4;
        double riverBottom = y0 + cell * 5;

        g2.setColor(Theme.GRID);
        g2.setStroke(new BasicStroke(1.1f));

        // 横线：10 条
        for (int row = 0; row < Board.ROWS; row++) {
            double y = y0 + row * cell;
            g2.draw(new Line2D.Double(x0, y, x1, y));
        }

        // 竖线：两端列贯通，中间列在河界处断开
        for (int col = 0; col < Board.COLS; col++) {
            double x = x0 + col * cell;
            if (col == 0 || col == Board.COLS - 1) {
                g2.draw(new Line2D.Double(x, y0, x, y1));
            } else {
                g2.draw(new Line2D.Double(x, y0, x, riverTop));
                g2.draw(new Line2D.Double(x, riverBottom, x, y1));
            }
        }
    }

    /** 九宫斜线：双方的 3×3 九宫各两条对角线。 */
    private void paintPalaces(Graphics2D g2) {
        double cell = cellSize();
        g2.setColor(Theme.alpha(Theme.GRID, 200));
        g2.setStroke(new BasicStroke(1.0f));

        // 黑方九宫：行 0..2，列 3..5
        double bx0 = originX() + 3 * cell;
        double by0 = originY();
        double bx2 = originX() + 5 * cell;
        double by2 = originY() + 2 * cell;
        g2.draw(new Line2D.Double(bx0, by0, bx2, by2));
        g2.draw(new Line2D.Double(bx2, by0, bx0, by2));

        // 红方九宫：行 7..9
        double rx0 = originX() + 3 * cell;
        double ry0 = originY() + 7 * cell;
        double rx2 = originX() + 5 * cell;
        double ry2 = originY() + 9 * cell;
        g2.draw(new Line2D.Double(rx0, ry0, rx2, ry2));
        g2.draw(new Line2D.Double(rx2, ry0, rx0, ry2));
    }

    /** 河界：沉水色渐变带 + 水纹，两端「楚河」「汉界」。 */
    private void paintRiver(Graphics2D g2) {
        double cell = cellSize();
        double x0 = originX();
        double y0 = originY() + cell * 4;
        double w = cell * (Board.COLS - 1);
        double h = cell;

        // 水体：透镜形（两端尖、中间饱），而不是横贯全宽的矩形带。
        // 矩形/全宽椭圆在视觉上都仍是一条横幅，读成 UI 分隔条；
        // 透镜形两端收尖，才读成「一条河从盘面中部穿过」。
        double cx = x0 + w / 2;
        double cy = y0 + h / 2;
        GeneralPath water = new GeneralPath();
        int steps = 120;
        // 上半弧：从左端到右端
        for (int i = 0; i <= steps; i++) {
            double t = i / (double) steps;
            double px = x0 + w * t;
            // sin 形轮廓：两端为 0、中段最厚，形成两端渐尖的水道。
            // 0.62 比 0.46 饱一些：太尖会读成一叶扁舟而不是河。
            double thick = Math.sin(Math.PI * t) * h * 0.62;
            double py = cy - thick;
            if (i == 0) {
                water.moveTo((float) px, (float) py);
            } else {
                water.lineTo((float) px, (float) py);
            }
        }
        // 下半弧：从右端回左端
        for (int i = steps; i >= 0; i--) {
            double t = i / (double) steps;
            double px = x0 + w * t;
            double thick = Math.sin(Math.PI * t) * h * 0.62;
            water.lineTo((float) px, (float) (cy + thick));
        }
        water.closePath();

        // 水色：沿垂直方向的渐变，中间深、上下淡，配合透镜轮廓
        g2.setColor(Theme.alpha(Theme.RIVER_BAND, 165));
        g2.fill(water);

        // 水纹只画在水体内
        java.awt.Shape oldClip = g2.getClip();
        g2.clip(water);
        paintRiverWaves(g2, x0, y0, w, h);
        g2.setClip(oldClip);

        Font font = Theme.font(Font.BOLD, (float) Math.max(10, cell * 0.24));
        g2.setFont(font);
        FontMetrics metrics = g2.getFontMetrics();
        int textY = (int) Math.round(cy + (metrics.getAscent() - metrics.getDescent()) / 2.0);
        // 文字需要描边才在深水面上读得清：先描深色，再填亮色
        String left = "楚 河";
        String right = "汉 界";
        float leftX = (float) (originX() + w * 0.18);
        float rightX = (float) (originX() + w * 0.82 - metrics.stringWidth(right));
        for (int pass = 0; pass < 2; pass++) {
            if (pass == 0) {
                g2.setColor(Theme.alpha(Theme.RIVER_BAND, 235));
            } else {
                g2.setColor(Theme.alpha(Theme.RIVER_TEXT, 205));
            }
            int ox = pass == 0 ? 1 : 0;
            g2.drawString(left, leftX + ox, textY + ox);
            g2.drawString(right, rightX + ox, textY + ox);
        }
    }

    /** 河界水纹：正弦波，振幅与可见度均向两端衰减，避免形成又一道硬横线。 */
    private void paintRiverWaves(Graphics2D g2, double x0, double y0, double w, double h) {
        g2.setStroke(new BasicStroke(0.9f));
        for (int line = 0; line < 3; line++) {
            double baseY = y0 + h * (0.30 + line * 0.20);
            double amp = h * 0.05;
            double phase = line * 1.1;
            GeneralPath path = new GeneralPath();
            boolean first = true;
            for (double t = 0; t <= 1.0001; t += 0.01) {
                double px = x0 + w * t;
                double py = baseY + Math.sin(t * Math.PI * 9 + phase) * amp;
                if (first) {
                    path.moveTo((float) px, (float) py);
                    first = false;
                } else {
                    path.lineTo((float) px, (float) py);
                }
            }
            g2.setColor(Theme.alpha(Theme.RIVER_WAVE, 105 - line * 22));
            g2.draw(path);
        }
    }

    /** 兵位与炮位的星标：画成十字花，比单纯圆点更像传统棋盘。 */
    private void paintStarPoints(Graphics2D g2) {
        double cell = cellSize();
        int[][] stars = {
                {1, 2}, {7, 2}, {1, 7}, {7, 7},
                {0, 3}, {2, 3}, {4, 3}, {6, 3}, {8, 3},
                {0, 6}, {2, 6}, {4, 6}, {6, 6}, {8, 6}
        };
        double arm = Math.max(2.6, cell * 0.10);
        double gap = Math.max(1.4, cell * 0.05);
        g2.setColor(Theme.alpha(Theme.GRID, 200));
        g2.setStroke(new BasicStroke(1.3f));
        for (int[] star : stars) {
            double cx = originX() + star[0] * cell;
            double cy = originY() + star[1] * cell;
            // 四个方向各一段短线，中间留空，形成十字花
            g2.draw(new Line2D.Double(cx - gap - arm, cy, cx - gap, cy));
            g2.draw(new Line2D.Double(cx + gap, cy, cx + gap + arm, cy));
            g2.draw(new Line2D.Double(cx, cy - gap - arm, cx, cy - gap));
            g2.draw(new Line2D.Double(cx, cy + gap, cx, cy + gap + arm));
        }
    }

    /** 列标号 A..I 与行标号 1..10，画在棋盘线外侧的标号带上。 */
    private void paintCoordinates(Graphics2D g2) {
        double cell = cellSize();
        Font font = Theme.font(Font.PLAIN, (float) Math.max(10, Math.min(cell * 0.28, 13)));
        g2.setFont(font);
        // 标号是辅助信息，不能抢棋子：用木底上的低对比褐色
        g2.setColor(Theme.alpha(Theme.GRID, 170));
        FontMetrics metrics = g2.getFontMetrics();

        // 标号必须完全位于按钮热区之外：格点按钮从交叉点向外伸出半个格距，
        // 所以基线再往上提 4px，文字才不会被棋子盖住。
        float topBaseline = (float) (originY() - cell * 0.5 - 4);
        float leftEdge = (float) (originX() - cell * 0.5 - 6);

        for (int col = 0; col < Board.COLS; col++) {
            String label = String.valueOf((char) ('A' + col));
            float x = (float) (originX() + col * cell - metrics.stringWidth(label) / 2.0);
            g2.drawString(label, x, topBaseline);
        }
        for (int row = 0; row < Board.ROWS; row++) {
            String label = String.valueOf(row + 1);
            float x = leftEdge - metrics.stringWidth(label);
            float y = (float) (originY() + row * cell
                    + (metrics.getAscent() - metrics.getDescent()) / 2.0);
            g2.drawString(label, x, y);
        }
    }

    /** 终局横幅，避免结果只出现在状态行而被忽略。 */
    private void paintResultBanner(Graphics2D g2) {
        GameResult result = game.result();
        if (!result.isOver()) {
            return;
        }
        String text = result.describe();
        Font titleFont = Theme.font(Font.BOLD, 20f);
        FontMetrics metrics = g2.getFontMetrics(titleFont);
        int width = metrics.stringWidth(text) + 48;
        int height = metrics.getHeight() + 28;
        double x = (getWidth() - width) / 2.0;
        double y = (getHeight() - height) / 2.0;

        g2.setColor(Theme.alpha(new java.awt.Color(0x121316), 244));
        g2.fill(new RoundRectangle2D.Double(x, y, width, height, 14, 14));
        g2.setColor(Theme.ACCENT);
        g2.setStroke(new BasicStroke(1.8f));
        g2.draw(new RoundRectangle2D.Double(x, y, width, height, 14, 14));

        g2.setFont(titleFont);
        g2.setColor(java.awt.Color.WHITE);
        g2.drawString(text,
                (float) (x + (width - metrics.stringWidth(text)) / 2.0),
                (float) (y + 14 + metrics.getAscent()));
    }

    /** 把格点点击意图回抛给面板。 */
    public interface MoveListener {
        void pointClicked(Position position);
    }
}