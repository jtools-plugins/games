package xiangqi.ui;

import xiangqi.game.Piece;
import xiangqi.game.PieceType;
import xiangqi.game.Position;
import xiangqi.game.Side;

import javax.swing.JButton;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.awt.font.TextLayout;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Point2D;

/**
 * 棋盘点位按钮：一个格点就是一个真实 {@link JButton}。
 *
 * <p>这样做的原因（关键设计）：宿主的界面自动化只能对按钮做语义点击，
 * 整块自绘棋盘无法被点击与读取。把 90 个格点都做成按钮后，</p>
 * <ul>
 *   <li>{@code getText()} 返回该格当前状态（空 = ""，有子 = "红车" / "黑将"），
 *       界面自动化可直接读出整个盘面；</li>
 *   <li>每个格点都能被语义点击，两段式落子（选子 → 落子）可被完整验证；</li>
 *   <li>无障碍工具也能读到每个格点。</li>
 * </ul>
 *
 * <p>按钮本身自绘（透明底、无边框），棋盘线由 {@link BoardView} 统一绘制在底层。</p>
 */
public final class PointButton extends JButton {

    private final Position position;

    /** 该格当前棋子；null 表示空格。 */
    private Piece piece;

    private boolean selected;
    private boolean legalTarget;
    private boolean lastMoveFrom;
    private boolean lastMoveTo;
    private boolean inCheckKing;

    public PointButton(Position position) {
        this.position = position;
        setContentAreaFilled(false);
        setBorderPainted(false);
        setFocusPainted(false);
        setOpaque(false);
        setRolloverEnabled(true);
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        // 无障碍/自动化的名字：空格也给出可读位置，便于断言
        getAccessibleContext().setAccessibleName(accessibilityText());
    }

    public Position position() {
        return position;
    }

    public Piece piece() {
        return piece;
    }

    /** 该格是否有棋子。 */
    public boolean occupied() {
        return piece != null;
    }

    /** 更新该格的棋子，同时同步按钮文本（文本是自动化读取盘面的唯一通道）。 */
    public void setPiece(Piece piece) {
        this.piece = piece;
        setText(piece == null ? "" : piece.displayName());
        getAccessibleContext().setAccessibleName(accessibilityText());
        repaint();
    }

    public void setSelectedState(boolean selected) {
        if (this.selected == selected) {
            return;
        }
        this.selected = selected;
        repaint();
    }

    public boolean isSelectedState() {
        return selected;
    }

    public void setLegalTarget(boolean legalTarget) {
        if (this.legalTarget == legalTarget) {
            return;
        }
        this.legalTarget = legalTarget;
        repaint();
    }

    public boolean isLegalTarget() {
        return legalTarget;
    }

    public void setLastMove(boolean from, boolean to) {
        this.lastMoveFrom = from;
        this.lastMoveTo = to;
        repaint();
    }

    public void setInCheckKing(boolean inCheckKing) {
        if (this.inCheckKing == inCheckKing) {
            return;
        }
        this.inCheckKing = inCheckKing;
        repaint();
    }

    /** 供自动化断言的可读描述，含坐标与棋子。 */
    public String accessibilityText() {
        String coord = String.valueOf((char) ('A' + position.col())) + (position.row() + 1);
        return piece == null ? coord + " 空" : coord + " " + piece.displayName();
    }

    @Override
    public Dimension getPreferredSize() {
        return new Dimension(40, 40);
    }

    @Override
    public Dimension getMinimumSize() {
        return new Dimension(24, 24);
    }

    @Override
    protected void paintComponent(Graphics g) {
        // 不调用 super：宿主 LAF 会给按钮画实心块，盖住棋盘线。
        // 只画「选中/可落点/最后一步/被将军」这些叠加标记，棋子本体在 paintChildren 后由父级统一画？
        // 不：棋子必须在本按钮内绘制，才能随按钮尺寸自适应与点击热区一致。
        Graphics2D g2 = (Graphics2D) g.create();
        try {
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,
                    RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

            double d = Math.min(getWidth(), getHeight()) - 2;
            double cx = getWidth() / 2.0;
            double cy = getHeight() / 2.0;
            // 棋子直径只取格距的 0.82：留出间隙才不会与相邻棋子贴成一片
            double radius = d / 2.0 * 0.82;

            if (lastMoveFrom || lastMoveTo) {
                // 最后一步用细环标记，不用实心填充：实心大色块会盖掉棋子与棋盘线
                double band = radius * 1.12;
                g2.setColor(Theme.alpha(Theme.LAST_MOVE, 190));
                g2.setStroke(new BasicStroke(1.6f));
                g2.draw(new Ellipse2D.Double(cx - band, cy - band, band * 2, band * 2));
            }

            if (piece != null) {
                paintPiece(g2, cx, cy, radius);
            }

            if (selected) {
                // 只在棋子外沿画一圈描边，不用半透明色块镇底：
                // 那会把象牙色棋子面染成橙色，脏掉棋子本色。
                double ring = radius * 1.06;
                g2.setColor(Theme.SELECTED);
                g2.setStroke(new BasicStroke(2.6f));
                g2.draw(new Ellipse2D.Double(cx - ring, cy - ring, ring * 2, ring * 2));
            }

            if (legalTarget) {
                // 两种目标必须一眼可分：空格 = 实心圆点，吃子位 = 四角括号。
                // 之前都用细圆环，在深色盘上两种标记几乎看不出区别，玩家会
                // 把「能吃对方子」当成「可走了步」。
                if (piece == null) {
                    double r = Math.max(3.5, radius * 0.26);
                    g2.setColor(Theme.alpha(Theme.LEGAL_DOT, 235));
                    g2.fill(new Ellipse2D.Double(cx - r, cy - r, r * 2, r * 2));
                } else {
                    // 吃子：在棋子外圈画四个角括号（每段 50°，间隔 40°）。
                    // 不能用接近 360° 的长弧（之前 74° + 16° 缺口），那样四段会连成
                    // 一个整圆，与「选中」描边、「最后一步」圆环混在一起无法区分。
                    double arm = radius * 1.12;
                    g2.setColor(Theme.CAPTURE_MARK);
                    g2.setStroke(new BasicStroke(2.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_MITER));
                    int[] starts = {20, 110, 200, 290};
                    for (int start : starts) {
                        g2.draw(new java.awt.geom.Arc2D.Double(
                                cx - arm, cy - arm, arm * 2, arm * 2,
                                start, 50, java.awt.geom.Arc2D.OPEN));
                    }
                }
            }

            if (inCheckKing) {
                g2.setColor(Theme.IN_CHECK);
                g2.setStroke(new BasicStroke(2.6f));
                g2.draw(new Ellipse2D.Double(cx - radius, cy - radius, radius * 2, radius * 2));
            }
        } finally {
            g2.dispose();
        }
    }

    private void paintPiece(Graphics2D g2, double cx, double cy, double radius) {
        Side side = piece.side();
        Ellipse2D body = new Ellipse2D.Double(cx - radius, cy - radius, radius * 2, radius * 2);

        // 投影：深色盘上靠更深的落影把棋子从盘面括起来
        g2.setColor(Theme.alpha(Color.BLACK, 150));
        g2.fill(new Ellipse2D.Double(cx - radius * 1.02, cy - radius * 1.02 + 2.6,
                radius * 2.04, radius * 2.04));

        // 棋子侧面厚度：从底部漏一圈更深的石墨色
        g2.setColor(Theme.PIECE_FACE_DARK.darker());
        g2.fill(new Ellipse2D.Double(cx - radius, cy - radius + 1.6, radius * 2, radius * 2));

        // 棋子面：扁平圆片，不是球体。
        // 关键区别：用 45° 线性渐变（平顶面斜向受光），而不是径向渐变（球面）。
        // 径向渐变 + 亮描边会读成 UI 里的金属/塑料按钮。
        double bevel = radius * 0.87;

        // 侧面：底部漏出一圈深色，形成棋子厚度
        g2.setColor(Theme.PIECE_SIDE);
        g2.fill(body);

        // 顶面：左上偏亮、右下偏暗的斜向线性渐变，且高光只占很小比例
        g2.setPaint(new java.awt.LinearGradientPaint(
                (float) (cx - radius * 0.7), (float) (cy - radius * 0.7),
                (float) (cx + radius * 0.7), (float) (cy + radius * 0.7),
                new float[]{0f, 0.42f, 1f},
                new Color[]{Theme.PIECE_FACE_LIGHT, Theme.PIECE_FACE, Theme.PIECE_FACE_DARK}));
        g2.fill(new Ellipse2D.Double(cx - bevel, cy - bevel, bevel * 2, bevel * 2));

        // 顶面边缘：一道极细（0.8f）的暗线收边
        g2.setColor(Theme.alpha(Color.BLACK, 120));
        g2.setStroke(new BasicStroke(0.8f));
        g2.draw(new Ellipse2D.Double(cx - bevel, cy - bevel, bevel * 2, bevel * 2));

        // 外轮廓：只在最外侧极淡地勒一道，不能亮到像金属环（之前 alpha=120 且 1.0f 偏重）
        g2.setColor(Theme.alpha(Theme.PIECE_RIM, 70));
        g2.setStroke(new BasicStroke(0.9f));
        g2.draw(body);

        // 内圈细线（传统双圈）：深刻线，比字淡一档
        double inner = bevel * 0.82;
        g2.setColor(Theme.alpha(Theme.PIECE_RING, 110));
        g2.setStroke(new BasicStroke(0.9f));
        g2.draw(new Ellipse2D.Double(cx - inner, cy - inner, inner * 2, inner * 2));

        String text = piece.typeName();
        Font font = Theme.pieceFont((float) Math.max(9, radius * 0.92));
        g2.setFont(font);

        // 视觉居中：不能用 stringWidth/ascent（那含字面与行距空白，楷体两侧极不对称，
        // 按它居中会明显偏左下）。改用 TextLayout 的真实字形边界来对齐。
        TextLayout layout = new TextLayout(text, font, g2.getFontRenderContext());
        java.awt.geom.Rectangle2D ink = layout.getBounds();
        float x = (float) (cx - ink.getX() - ink.getWidth() / 2.0);
        float y = (float) (cy - ink.getY() - ink.getHeight() / 2.0);

        // 深色棋子上的字：盘面本身已够深（lum≈70），亮色字对比充分，
        // 不需要再做 8 方向黑描边（那会把字糊成黑块）；只用一道向下 1px 的淡影。
        g2.setColor(Theme.alpha(Color.BLACK, 90));
        layout.draw(g2, x, y + 1f);

        g2.setColor(side == Side.RED ? Theme.RED_TEXT : Theme.BLACK_TEXT);
        layout.draw(g2, x, y);
    }

    /** 该格是哪个兵种（测试与状态行用）。 */
    public PieceType pieceTypeOrNull() {
        return piece == null ? null : piece.type();
    }
}
