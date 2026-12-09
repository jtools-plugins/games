package gomoku.ui;

import gomoku.game.Board;
import gomoku.game.BoardNotation;
import gomoku.game.BoardPoint;
import gomoku.game.GameResult;
import gomoku.game.GomokuGame;
import gomoku.game.Stone;

import javax.swing.JComponent;
import javax.swing.JPanel;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Point2D;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.List;

/**
 * 棋盘绘制与交互。只读 {@link GomokuGame} 的快照，落子意图通过 {@link MoveListener} 回抛，
 * 不自行修改对局状态——所有状态变更都集中在 {@code GomokuPanel}。
 */
public final class BoardView extends JComponent {

    /** 每格的标准像素尺寸；实际尺寸按可用空间自适应，不小于最小值。 */
    private static final int CELL = 34;

    /** 棋盘木盘左侧最大留白；实际留白随格点尺寸自适应，保证标号不被裁掉。 */
    private static final int PADDING = 34;

    /** 标号所需的最小留白；格点变小到极限时仍由它兜底。 */
    private static final int MIN_PADDING = 18;

    private final GomokuGame game;
    private final MoveListener moveListener;

    /** 鼠标悬停的可落子点；为 null 表示当前没有预览。 */
    private BoardPoint hover;

    /** 最近一手，用于画落点标记。 */
    private BoardPoint lastMove;

    /** 点击被拒后的提示（如「该点已有棋子」），红色描边一次性提示。 */
    private BoardPoint rejected;

    public BoardView(GomokuGame game, MoveListener moveListener) {
        this.game = game;
        this.moveListener = moveListener;

        setOpaque(true);
        setBackground(Theme.BACKGROUND);
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        setToolTipText("click 落子");

        MouseAdapter mouse = new MouseAdapter() {
            @Override
            public void mouseMoved(MouseEvent e) {
                BoardPoint point = pointAt(e.getX(), e.getY());
                setHover(point);
            }

            @Override
            public void mouseExited(MouseEvent e) {
                setHover(null);
            }

            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getButton() != MouseEvent.BUTTON1) {
                    return;
                }
                BoardPoint point = pointAt(e.getX(), e.getY());
                if (point == null) {
                    return;
                }
                moveListener.moveRequested(point);
                repaint();
            }
        };
        addMouseListener(mouse);
        addMouseMotionListener(mouse);
    }

    public void setLastMove(BoardPoint lastMove) {
        this.lastMove = lastMove;
        this.rejected = null;
        repaint();
    }

    public void setRejected(BoardPoint rejected) {
        this.rejected = rejected;
        repaint();
    }

    @Override
    public Dimension getPreferredSize() {
        int size = PADDING * 2 + CELL * (Board.SIZE - 1);
        return new Dimension(size, size);
    }

    @Override
    public Dimension getMinimumSize() {
        return new Dimension(PADDING * 2 + 12 * (Board.SIZE - 1), PADDING * 2 + 12 * (Board.SIZE - 1));
    }

    /**
     * 当前可用边长下的留白。只依赖组件尺寸，不反向依赖格点，避免相互递归。
     * 取可用边长的 5.5%，并夹在 [MIN_PADDING, PADDING] 之间。
     */
    private double padding() {
        double available = Math.min(getWidth(), getHeight());
        return Math.max(MIN_PADDING, Math.min(PADDING, available * 0.055));
    }

    /** 棋盘为正方形并居中；返回格点间距。 */
    private double cellSize() {
        double available = Math.min(getWidth(), getHeight()) - padding() * 2.0;
        return Math.max(8, available / (double) (Board.SIZE - 1));
    }

    private double originX() {
        double span = cellSize() * (Board.SIZE - 1);
        // 居中，但为左侧行标号留出额外位置。
        return (getWidth() - span + padding() * 0.35) / 2.0;
    }

    private double originY() {
        double span = cellSize() * (Board.SIZE - 1);
        return (getHeight() - span) / 2.0;
    }

    private double centerX(int col) {
        return originX() + col * cellSize();
    }

    private double centerY(int row) {
        return originY() + row * cellSize();
    }

    /** 把像素坐标换算成最近格点；超出棋盘外接范围时返回 null。 */
    BoardPoint pointAt(int x, int y) {
        double cell = cellSize();
        int col = (int) Math.round((x - originX()) / cell);
        int row = (int) Math.round((y - originY()) / cell);
        if (col < 0 || col >= Board.SIZE || row < 0 || row >= Board.SIZE) {
            return null;
        }
        double dx = x - centerX(col);
        double dy = y - centerY(row);
        // 距格点过远视为「点在格与格之间」，避免误落。
        if (Math.hypot(dx, dy) > cell * 0.55) {
            return null;
        }
        return new BoardPoint(col, row);
    }

    /** 格点中心像素坐标，供同包界面自测定位点击点。 */
    Point centerOf(int col, int row) {
        return new Point((int) Math.round(centerX(col)), (int) Math.round(centerY(row)));
    }

    private void setHover(BoardPoint point) {
        this.hover = point;
        boolean playable = point != null && !game.isOver() && game.board().isEmpty(point.col(), point.row());
        setCursor(Cursor.getPredefinedCursor(playable ? Cursor.HAND_CURSOR : Cursor.DEFAULT_CURSOR));
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g) {
        // 基类 {@code JComponent} 没有 UI delegate，super.paintComponent 不会铺背景；
        // 而本组件是 opaque，Swing 就不会再重绘父容器，未绘制处会泄漏出宿主底色（深灰）。
        // 鼠标划入触发的局部 repaint 会把这一点暴露成黑块，因此这里必须自己铺满。
        g.setColor(getBackground());
        g.fillRect(0, 0, getWidth(), getHeight());

        Graphics2D g2 = (Graphics2D) g.create();
        try {
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,
                    RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            paintBoard(g2);
            paintStones(g2);
            paintOverlays(g2);
        } finally {
            g2.dispose();
        }
    }

    private void paintBoard(Graphics2D g2) {
        double cell = cellSize();
        double x = originX() - cell * 0.62;
        double y = originY() - cell * 0.62;
        double edge = cell * (Board.SIZE - 1) + cell * 1.24;

        // 盘面 + 落影（深色盘面，与 IDE 工具窗连成一片）
        g2.setColor(Theme.alpha(Color.BLACK, 90));
        g2.fill(new RoundRectangle2D.Double(x + 3, y + 4, edge, edge, cell * 0.5, cell * 0.5));

        g2.setPaint(new java.awt.GradientPaint(
                (float) x, (float) y, Theme.BOARD_LIGHT,
                (float) (x + edge), (float) (y + edge), Theme.BOARD_DARK));
        g2.fill(new RoundRectangle2D.Double(x, y, edge, edge, cell * 0.5, cell * 0.5));

        g2.setColor(Theme.BOARD_EDGE);
        g2.setStroke(new BasicStroke(1.2f));
        g2.draw(new RoundRectangle2D.Double(x, y, edge, edge, cell * 0.5, cell * 0.5));

        // 网格
        g2.setColor(Theme.alpha(Theme.GRID, 150));
        g2.setStroke(new BasicStroke(1f));
        for (int i = 0; i < Board.SIZE; i++) {
            double px = originX() + i * cell;
            double py = originY() + i * cell;
            g2.draw(new java.awt.geom.Line2D.Double(originX(), py, originX() + cell * (Board.SIZE - 1), py));
            g2.draw(new java.awt.geom.Line2D.Double(px, originY(), px, originY() + cell * (Board.SIZE - 1)));
        }

        // 天元与星位
        g2.setColor(Theme.alpha(Theme.GRID, 210));
        for (int[] star : new int[][]{{3, 3}, {11, 3}, {3, 11}, {11, 11}, {7, 7}}) {
            double r = cell * 0.11;
            g2.fill(new Ellipse2D.Double(centerX(star[0]) - r, centerY(star[1]) - r, r * 2, r * 2));
        }

        paintCoordinates(g2, cell);
    }

    /**
     * 画列标号与行标号。两者都必须落在留白区域内：
     * 列标号基线距网格顶边 {@code cell*0.45}，行标号距网格左边 {@code cell*0.45}，
     * 配合 {@code PADDING=34} 的最小留白，任何组件尺寸下都不会被裁掉。
     */
    private void paintCoordinates(Graphics2D g2, double cell) {
        Font font = Theme.font(Font.PLAIN, (float) Math.max(9, Math.min(cell * 0.36, 12)));
        g2.setFont(font);
        g2.setColor(Theme.alpha(Theme.GRID, 180));
        FontMetrics metrics = g2.getFontMetrics();

        double labelGap = cell * 0.45;
        for (int i = 0; i < Board.SIZE; i++) {
            String column = String.valueOf((char) ('A' + i));
            float cx = (float) (centerX(i) - metrics.stringWidth(column) / 2.0);
            float cy = (float) (originY() - labelGap);
            g2.drawString(column, cx, cy);

            String rowLabel = String.valueOf(i + 1);
            float rx = (float) (originX() - labelGap - metrics.stringWidth(rowLabel));
            float ry = (float) (centerY(i) + metrics.getAscent() / 2.0 - metrics.getDescent() / 2.0);
            g2.drawString(rowLabel, rx, ry);
        }
    }

    private void paintStones(Graphics2D g2) {
        double cell = cellSize();
        double radius = cell * 0.42;

        List<BoardPoint> winLine = game.result().winningLine();

        for (int col = 0; col < Board.SIZE; col++) {
            for (int row = 0; row < Board.SIZE; row++) {
                Stone stone = game.board().get(col, row);
                if (stone == null) {
                    continue;
                }
                boolean onWinLine = winLine.contains(new BoardPoint(col, row));
                paintStone(g2, centerX(col), centerY(row), radius, stone, onWinLine);
            }
        }
    }

    private void paintStone(Graphics2D g2, double cx, double cy, double radius, Stone stone, boolean onWinLine) {
        // 落影
        g2.setColor(Theme.alpha(Color.BLACK, 110));
        g2.fill(new Ellipse2D.Double(cx - radius, cy - radius + radius * 0.16,
                radius * 2, radius * 2));

        Ellipse2D body = new Ellipse2D.Double(cx - radius, cy - radius, radius * 2, radius * 2);
        // 深色盘面下，黑子靠浅灰高光拉出立体感，白子用浅灰而非纯白以免过亮。
        Color light = stone == Stone.BLACK ? Theme.STONE_BLACK_HIGHLIGHT : Theme.STONE_WHITE_HIGHLIGHT;
        Color dark = stone == Stone.BLACK ? Theme.STONE_BLACK : Theme.STONE_WHITE_SHADE;
        g2.setPaint(new RadialGradientPaint(
                new Point2D.Double(cx - radius * 0.35, cy - radius * 0.4), (float) (radius * 1.5),
                new float[]{0f, 1f},
                new Color[]{light, dark}));
        g2.fill(body);

        // 黑子用浅色描边、白子用深色描边，否则在深盘面上轮廓会消失。
        g2.setColor(stone == Stone.BLACK
                ? Theme.alpha(Theme.STONE_BLACK_RIM, 200)
                : Theme.alpha(Theme.STONE_WHITE_RIM, 170));
        g2.setStroke(new BasicStroke(1f));
        g2.draw(body);

        if (onWinLine) {
            g2.setColor(Theme.alpha(Theme.WIN, 210));
            g2.setStroke(new BasicStroke(2.2f));
            g2.draw(new Ellipse2D.Double(cx - radius * 1.16, cy - radius * 1.16,
                    radius * 2.32, radius * 2.32));
        }
    }

    private void paintOverlays(Graphics2D g2) {
        double cell = cellSize();

        if (lastMove != null) {
            double r = cell * 0.1;
            g2.setColor(Theme.LAST_MOVE);
            g2.fill(new Ellipse2D.Double(centerX(lastMove.col()) - r, centerY(lastMove.row()) - r, r * 2, r * 2));
        }

        if (rejected != null) {
            double r = cell * 0.5;
            g2.setColor(Theme.alpha(Theme.ERROR, 210));
            g2.setStroke(new BasicStroke(2f));
            double cx = centerX(rejected.col());
            double cy = centerY(rejected.row());
            g2.draw(new Ellipse2D.Double(cx - r, cy - r, r * 2, r * 2));
        }

        BoardPoint point = hover;
        if (point != null && !game.isOver() && game.board().isEmpty(point.col(), point.row())) {
            double r = cell * 0.42;
            double cx = centerX(point.col());
            double cy = centerY(point.row());
            Stone preview = game.turn();
            Color fill = preview == Stone.BLACK
                    ? Theme.alpha(Theme.STONE_BLACK, 140)
                    : Theme.alpha(Theme.STONE_WHITE, 130);
            g2.setColor(fill);
            g2.fill(new Ellipse2D.Double(cx - r, cy - r, r * 2, r * 2));
            g2.setColor(Theme.alpha(preview == Stone.BLACK ? Theme.STONE_BLACK_RIM : Theme.STONE_WHITE_RIM, 150));
            g2.setStroke(new BasicStroke(1f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_BEVEL,
                    1f, new float[]{3f, 3f}, 0f));
            g2.draw(new Ellipse2D.Double(cx - r, cy - r, r * 2, r * 2));
        }

        GameResult result = game.result();
        if (result.isOver()) {
            paintResultBanner(g2, result);
        }
    }

    /** 终局时在棋盘中央压一条半透明横幅，避免结果只出现在状态行而被忽略。 */
    private void paintResultBanner(Graphics2D g2, GameResult result) {
        String text = result.isWin()
                ? result.winner().displayName() + "获胜"
                : "平局";
        String sub = result.isWin()
                ? "五连：" + joinLine(result.winningLine())
                : "棋盘已满";

        Font titleFont = Theme.font(Font.BOLD, 22f);
        Font subFont = Theme.font(Font.PLAIN, 13f);
        FontMetrics tm = g2.getFontMetrics(titleFont);
        FontMetrics sm = g2.getFontMetrics(subFont);

        int width = Math.max(tm.stringWidth(text), sm.stringWidth(sub)) + 44;
        int height = tm.getHeight() + sm.getHeight() + 34;
        double x = (getWidth() - width) / 2.0;
        double y = (getHeight() - height) / 2.0;

        // 横幅用比盘面更深的实色底 + 主色粗边，否则在深盘面上会“洏”进去看不清。
        g2.setColor(Theme.alpha(new Color(0x121316), 244));
        g2.fill(new RoundRectangle2D.Double(x, y, width, height, 16, 16));
        g2.setColor(Theme.ACCENT);
        g2.setStroke(new BasicStroke(1.8f));
        g2.draw(new RoundRectangle2D.Double(x, y, width, height, 16, 16));

        g2.setFont(titleFont);
        // 胜方颜色即标题颜色：黑胜偏灰白、白胜偏纯白，都比纯白在白底上清晰
        g2.setColor(result.isWin() && result.winner() == Stone.BLACK
                ? Theme.STONE_WHITE
                : Color.WHITE);
        g2.drawString(text, (float) (x + (width - tm.stringWidth(text)) / 2.0),
                (float) (y + 14 + tm.getAscent()));

        g2.setFont(subFont);
        g2.setColor(Theme.MUTED);
        g2.drawString(sub, (float) (x + (width - sm.stringWidth(sub)) / 2.0),
                (float) (y + 14 + tm.getHeight() + sm.getAscent()));
    }

    private String joinLine(List<BoardPoint> line) {
        List<String> parts = new ArrayList<>();
        for (BoardPoint point : line) {
            parts.add(BoardNotation.of(point.col(), point.row()));
        }
        return String.join(" → ", parts);
    }

    /** 面板把落子意图转成对局变更。 */
    public interface MoveListener {
        void moveRequested(BoardPoint point);
    }
}