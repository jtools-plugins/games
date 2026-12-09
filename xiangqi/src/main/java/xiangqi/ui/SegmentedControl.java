package xiangqi.ui;

import javax.swing.JButton;
import javax.swing.JPanel;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Insets;
import java.awt.RenderingHints;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * 分段单选控件（segmented control）：一组紧邻的胶囊按钮，同一时刻只有一个选中。
 *
 * <p>不用 {@code JComboBox} 的原因有两条，都是实测结论：</p>
 * <ol>
 *   <li>宿主是 Darcula/IntelliJ LAF，组合框会被渲染成深灰底，与面板浅色主题割裂；</li>
 *   <li>下拉的弹出层是独立 {@code JPopupMenu} 窗口，不在面板组件树内，
 *       无障碍工具与界面自动化都看不到、点不到——真实用户能点，但界面无法被可靠驱动和验证。</li>
 * </ol>
 *
 * <p>分段按钮把每个选项直接放进面板树：每个选项都是独立的 {@link JButton}，
 * 既能被读到文本、也能被点击，观感也更贴合现代界面。</p>
 */
public final class SegmentedControl extends JPanel {

    private final List<Segment> segments = new ArrayList<>();
    private final List<Consumer<Integer>> listeners = new ArrayList<>();

    private int selectedIndex;
    private boolean enabled = true;

    public SegmentedControl(String... options) {
        if (options == null || options.length == 0) {
            throw new IllegalArgumentException("至少需要一个选项");
        }
        setLayout(new FlowLayout(FlowLayout.LEFT, 0, 0));
        setOpaque(false);

        for (int i = 0; i < options.length; i++) {
            final int index = i;
            Segment segment = new Segment(options[i], index);
            segment.addActionListener(e -> setSelectedIndex(index, false));
            segments.add(segment);
            add(segment);
        }
        refreshVisualState();
    }

    public int getSelectedIndex() {
        return selectedIndex;
    }

    public String getSelectedItem() {
        return segments.get(selectedIndex).optionText();
    }

    /** 设置选中项；{@code silent=true} 时不触发选择回调，用于内部状态同步。 */
    public void setSelectedIndex(int index, boolean silent) {
        if (index < 0 || index >= segments.size()) {
            throw new IllegalArgumentException("索引越界: " + index + "，选项数 " + segments.size());
        }
        if (selectedIndex == index) {
            return;
        }
        selectedIndex = index;
        refreshVisualState();
        if (!silent) {
            for (Consumer<Integer> listener : listeners) {
                listener.accept(index);
            }
        }
    }

    public void addSelectionListener(Consumer<Integer> listener) {
        listeners.add(listener);
    }

    @Override
    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
        for (Segment segment : segments) {
            segment.setEnabled(enabled);
        }
        refreshVisualState();
    }

    @Override
    public boolean isEnabled() {
        return enabled;
    }

    @Override
    public Dimension getPreferredSize() {
        int width = 0;
        int height = 0;
        for (Segment segment : segments) {
            Dimension size = segment.getPreferredSize();
            width += size.width;
            height = Math.max(height, size.height);
        }
        return new Dimension(width, height);
    }

    private void refreshVisualState() {
        for (int i = 0; i < segments.size(); i++) {
            segments.get(i).setSelectedState(i == selectedIndex);
        }
        repaint();
    }

    /** 单个选项：胶囊左/右端各自圆角，中间选项为直角，形成连续分段外观。 */
    private static final class Segment extends JButton {

        private final String option;
        private final int index;
        private boolean selectedState;

        private Segment(String option, int index) {
            super(option);
            this.option = option;
            this.index = index;
            setFont(Theme.font(Font.PLAIN, 11.5f));
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setOpaque(false);
            setRolloverEnabled(true);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        }

        private String optionText() {
            return option;
        }

        private void setSelectedState(boolean selectedState) {
            this.selectedState = selectedState;
            setFont(Theme.font(selectedState ? Font.BOLD : Font.PLAIN, 11.5f));
            repaint();
        }

        @Override
        public Insets getInsets() {
            return new Insets(5, 11, 5, 11);
        }

        @Override
        public Dimension getPreferredSize() {
            FontMetrics metrics = getFontMetrics(Theme.font(Font.PLAIN, 11.5f));
            Insets insets = getInsets();
            int width = metrics.stringWidth(option) + insets.left + insets.right;
            int height = metrics.getHeight() + insets.top + insets.bottom;
            // 左右端各留一点圆角余量，避免文字贴到弧线
            if (index == 0 || isLastEdge()) {
                width += 2;
            }
            return new Dimension(width, Math.max(26, height));
        }

        private boolean isLastEdge() {
            java.awt.Container parent = getParent();
            return parent != null && getParent().getComponentCount() - 1 == index;
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            try {
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,
                        RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

                int w = getWidth();
                int h = getHeight();
                boolean first = index == 0;
                boolean last = isLastEdge();
                int radius = 8;

                // 只画外侧圆角，内侧用直角，靠相邻描边拼出连续分段
                RoundRectangle2D shape = new RoundRectangle2D.Double(
                        first ? 0.6 : -radius, 0.6,
                        (first ? w : w + radius) - (last ? 1.2 : 0), h - 1.2,
                        radius * 2, radius * 2);

                boolean active = selectedState && isEnabled();
                Color fill = active ? Theme.ACCENT
                        : !isEnabled() ? Theme.DISABLED_FILL
                        : getModel().isRollover() ? Theme.CARD_HOVER : Theme.CARD;
                g2.setColor(fill);
                g2.fill(shape);

                g2.setColor(!isEnabled() ? Theme.DISABLED_FILL : Theme.BORDER);
                g2.setStroke(new BasicStroke(1.1f));
                g2.draw(shape);

                g2.setFont(getFont());
                g2.setColor(active ? Color.WHITE : isEnabled() ? Theme.TEXT : Theme.DISABLED_TEXT);
                FontMetrics metrics = g2.getFontMetrics();
                int textX = (w - metrics.stringWidth(option)) / 2;
                int textY = (h - metrics.getHeight()) / 2 + metrics.getAscent();
                g2.drawString(option, textX, textY);
            } finally {
                g2.dispose();
            }
        }
    }
}