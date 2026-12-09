package gomoku.ui;

import gomoku.game.Stone;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollBar;
import javax.swing.JTextArea;
import javax.swing.SwingConstants;
import javax.swing.border.AbstractBorder;
import javax.swing.plaf.basic.BasicScrollBarUI;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Insets;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;

/**
 * 面板用的小型 Swing 控件集合。全部自绘，保证悬停/按下/禁用三种状态都有可见变化——
 * 默认 Metal 按钮在深色主题里几乎看不出反馈。
 */
public final class UiKit {

    private UiKit() {
    }

    /** 圆角按钮：主按钮实心，次按钮描边；悬停加深、按下下沉、禁用变灰。 */
    public static final class Button extends JButton {

        private final boolean primary;
        private boolean hovering;
        private boolean pressing;

        public Button(String text, boolean primary) {
            super(text);
            this.primary = primary;
            setFont(Theme.font(Font.BOLD, 12.5f));
            setContentAreaFilled(false);
            setFocusPainted(false);
            setBorderPainted(false);
            setOpaque(false);
            setRolloverEnabled(true);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

            MouseAdapter feedback = new MouseAdapter() {
                @Override
                public void mouseEntered(MouseEvent e) {
                    hovering = true;
                    repaint();
                }

                @Override
                public void mouseExited(MouseEvent e) {
                    hovering = false;
                    pressing = false;
                    repaint();
                }

                @Override
                public void mousePressed(MouseEvent e) {
                    pressing = true;
                    repaint();
                }

                @Override
                public void mouseReleased(MouseEvent e) {
                    pressing = false;
                    repaint();
                }
            };
            addMouseListener(feedback);
        }

        @Override
        public Dimension getPreferredSize() {
            FontMetrics metrics = getFontMetrics(getFont());
            Insets insets = getInsets();
            int width = metrics.stringWidth(getText()) + insets.left + insets.right + 26;
            int height = Math.max(30, metrics.getHeight() + insets.top + insets.bottom + 12);
            return new Dimension(width, height);
        }

        @Override
        public Insets getInsets() {
            return new Insets(6, 14, 6, 14);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            try {
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,
                        RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

                boolean enabled = isEnabled();
                int width = getWidth();
                int height = getHeight();
                RoundRectangle2D shape = new RoundRectangle2D.Double(0.7, 0.7, width - 1.4, height - 1.4, 9, 9);

                Color fill;
                Color textColor;
                Color borderColor;
                if (primary) {
                    fill = !enabled ? Theme.DISABLED_FILL
                            : pressing ? Theme.ACCENT_DARK
                            : hovering ? Theme.ACCENT_HOVER : Theme.ACCENT;
                    textColor = enabled ? Color.WHITE : Theme.DISABLED_TEXT;
                    borderColor = fill.darker();
                } else {
                    fill = !enabled ? Theme.DISABLED_FILL
                            : pressing ? Theme.CARD_PRESSED
                            : hovering ? Theme.CARD_HOVER : Theme.CARD;
                    textColor = enabled ? Theme.TEXT : Theme.DISABLED_TEXT;
                    borderColor = !enabled ? Theme.DISABLED_FILL
                            : hovering ? Theme.ACCENT : Theme.BORDER;
                }
                g2.setColor(fill);
                g2.fill(shape);
                g2.setColor(borderColor);
                g2.setStroke(new BasicStroke(1.2f));
                g2.draw(shape);

                // 按下时内容下沉 1px，给出物理反馈
                int offset = pressing ? 1 : 0;
                g2.setFont(getFont());
                g2.setColor(textColor);
                FontMetrics metrics = g2.getFontMetrics();
                int textX = (width - metrics.stringWidth(getText())) / 2;
                int textY = (height - metrics.getHeight()) / 2 + metrics.getAscent() + offset;
                g2.drawString(getText(), textX, textY);
            } finally {
                g2.dispose();
            }
        }
    }

    /** 棋子徽标：用于状态行与轮次提示。 */
    public static final class StoneBadge extends JComponent {

        private Stone stone;
        private final int diameter;

        public StoneBadge(Stone stone, int diameter) {
            this.stone = stone;
            this.diameter = diameter;
            setPreferredSize(new Dimension(diameter, diameter));
            setMinimumSize(new Dimension(diameter, diameter));
        }

        public void setStone(Stone next) {
            if (stone == next) {
                return;
            }
            this.stone = next;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            // JComponent 没有 UI delegate，须自己铺背景；否则滚动/重绘时会闪出父级底色。
            g.setColor(Theme.CARD);
            g.fillRect(0, 0, getWidth(), getHeight());

            Graphics2D g2 = (Graphics2D) g.create();
            try {
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                double d = Math.min(getWidth(), getHeight()) - 1;
                Ellipse2D body = new Ellipse2D.Double(0.5, 0.5, d, d);
                g2.setColor(stone == Stone.BLACK ? Theme.STONE_BLACK : Theme.STONE_WHITE);
                g2.fill(body);
                // 深色盘面下黑子需浅色描边、白子需深色描边，否则轮廓会消失。
                g2.setColor(stone == Stone.BLACK ? Theme.STONE_BLACK_RIM : Theme.STONE_WHITE_RIM);
                g2.setStroke(new BasicStroke(1.1f));
                g2.draw(body);
            } finally {
                g2.dispose();
            }
        }
    }

    /** 卡片容器：深色底、圆角描边、内边距一致。 */
    public static JPanel card() {
        // 重写 getMaximumSize：放在 BoxLayout(Y_AXIS) 里时只按内容高度占位，
        // 不被拉伸成一片空白（拉伸后 GridBagLayout 会把内容垂直居中，上方出现空隙）。
        JPanel panel = new JPanel() {
            @Override
            public Dimension getMaximumSize() {
                return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
            }
        };
        panel.setOpaque(true);
        panel.setBackground(Theme.CARD);
        panel.setBorder(BorderFactory.createCompoundBorder(
                new RoundedOutline(),
                BorderFactory.createEmptyBorder(10, 12, 10, 12)));
        return panel;
    }

    /**
     * 深色滚动条。宿主 LAF 的滚动条与自绘卡片色调不一致，
     * 因此用 {@link BasicScrollBarUI} 自绘：无箭头按钮、无高光、4px 宽滑块。
     */
    public static void applyThemedScrollBar(JScrollBar bar) {
        bar.setUI(new BasicScrollBarUI() {
            @Override
            protected void configureScrollBarColors() {
                trackColor = Theme.CARD;
                thumbColor = Theme.SCROLL_THUMB;
            }

            @Override
            protected JButton createDecreaseButton(int orientation) {
                return zeroButton();
            }

            @Override
            protected JButton createIncreaseButton(int orientation) {
                return zeroButton();
            }

            private JButton zeroButton() {
                JButton button = new JButton();
                button.setPreferredSize(new Dimension(0, 0));
                button.setMinimumSize(new Dimension(0, 0));
                button.setMaximumSize(new Dimension(0, 0));
                return button;
            }

            @Override
            protected void paintTrack(Graphics g, JComponent c, Rectangle trackBounds) {
                g.setColor(Theme.CARD);
                g.fillRect(trackBounds.x, trackBounds.y, trackBounds.width, trackBounds.height);
            }

            @Override
            protected void paintThumb(Graphics g, JComponent c, Rectangle thumbBounds) {
                if (thumbBounds.isEmpty() || !scrollbar.isEnabled()) {
                    return;
                }
                Graphics2D g2 = (Graphics2D) g.create();
                try {
                    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                            RenderingHints.VALUE_ANTIALIAS_ON);
                    g2.setColor(thumbColor);
                    g2.fillRoundRect(thumbBounds.x + 2, thumbBounds.y + 2,
                            thumbBounds.width - 4, thumbBounds.height - 4, 4, 4);
                } finally {
                    g2.dispose();
                }
            }
        });
        bar.setPreferredSize(new Dimension(8, 100));
        bar.setBackground(Theme.CARD);
        bar.setOpaque(true);
    }

    private static final class RoundedOutline extends AbstractBorder {

        @Override
        public void paintBorder(java.awt.Component c, Graphics g, int x, int y, int width, int height) {
            Graphics2D g2 = (Graphics2D) g.create();
            try {
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(Theme.BORDER);
                g2.setStroke(new BasicStroke(1.1f));
                g2.draw(new RoundRectangle2D.Double(x + 0.6, y + 0.6, width - 1.2, height - 1.2, 10, 10));
            } finally {
                g2.dispose();
            }
        }

        @Override
        public Insets getBorderInsets(java.awt.Component c) {
            return new Insets(1, 1, 1, 1);
        }
    }

    /** 小节标题：小号大写风格文字。 */
    public static JLabel sectionLabel(String text) {
        JLabel label = new JLabel(text);
        label.setFont(Theme.font(Font.BOLD, 10.5f));
        label.setForeground(Theme.MUTED);
        return label;
    }

    /** 只读多行文本域，用于展示历史与说明。 */
    public static JTextArea readOnlyArea(String text) {
        JTextArea area = new JTextArea(text);
        area.setEditable(false);
        area.setLineWrap(true);
        area.setWrapStyleWord(true);
        area.setFont(Theme.font(Font.PLAIN, 11.5f));
        area.setForeground(Theme.TEXT);
        area.setBackground(Theme.CARD);
        area.setBorder(BorderFactory.createEmptyBorder());
        area.setOpaque(true);
        return area;
    }

    public static JLabel label(String text, Font font, Color color) {
        JLabel label = new JLabel(text, SwingConstants.LEFT);
        label.setFont(font);
        label.setForeground(color);
        return label;
    }
}