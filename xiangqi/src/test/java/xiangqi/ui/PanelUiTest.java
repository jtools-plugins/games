package xiangqi.ui;

import xiangqi.game.PieceType;
import xiangqi.game.Position;
import xiangqi.game.Side;
import xiangqi.game.XiangqiGame;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import javax.swing.JButton;
import javax.swing.SwingUtilities;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 界面自测：真实构造面板、真实按钮点击、真实绘制到离屏图片。
 *
 * <p>相比五子棋的关键改进：棋盘由 90 个真实按钮组成，因此点击与盘面读取
 * 都能通过按钮的文本/无障碍信息完成，不需要绕过自绘组件。</p>
 */
class PanelUiTest {

    private static final int PANEL_WIDTH = 1000;
    private static final int PANEL_HEIGHT = 780;

    @Test
    void 面板构造后棋盘有九十个可点格点() throws Exception {
        XiangqiPanel panel = onEdt(XiangqiPanel::new);
        layoutAndPaint(panel, null);

        PointButton[][] points = onEdt(() -> panel.boardView().points());
        assertEquals(9, points.length);
        assertEquals(10, points[0].length);

        // 每个格点都是真实 JButton，且文本反映棋子状态
        int occupied = 0;
        for (int col = 0; col < 9; col++) {
            for (int row = 0; row < 10; row++) {
                PointButton button = points[col][row];
                assertTrue(button instanceof JButton, "格点必须是 JButton");
                assertNotNull(button.getText(), "格点文本不能为 null");
                if (!button.getText().isEmpty()) {
                    occupied++;
                }
            }
        }
        assertEquals(32, occupied, "开局应有 32 个格点带棋子文本");
    }

    @Test
    void 开局盘面文本可读且符合标准摆放() throws Exception {
        XiangqiPanel panel = onEdt(XiangqiPanel::new);
        PointButton[][] points = onEdt(() -> panel.boardView().points());

        assertEquals("黑车", onEdt(() -> points[0][0].getText()));
        assertEquals("黑将", onEdt(() -> points[4][0].getText()));
        assertEquals("红帅", onEdt(() -> points[4][9].getText()));
        assertEquals("红车", onEdt(() -> points[0][9].getText()));
        assertEquals("", onEdt(() -> points[4][4].getText()), "中央应为空");
    }

    @Test
    void 点击自己的棋子会选中并显示合法落点() throws Exception {
        XiangqiPanel panel = onEdt(XiangqiPanel::new);
        layoutAndPaint(panel, null);

        // 点红炮 (7,7)，即「炮二」
        click(panel, 7, 7);

        assertTrue(onEdt(panel::statusText).contains("已选"), "状态行应提示已选中，实际: " + onEdt(panel::statusText));
        assertTrue(onEdt(() -> panel.boardView().points()[7][7].isSelectedState()), "该格应显示选中");

        final PointButton[][] grid = onEdt(() -> panel.boardView().points());
        int legalCount = 0;
        for (int col = 0; col < 9; col++) {
            for (int row = 0; row < 10; row++) {
                final int c = col;
                final int r = row;
                if (onEdt(() -> grid[c][r].isLegalTarget())) {
                    legalCount++;
                }
            }
        }
        assertTrue(legalCount > 0, "选中后应有合法落点高亮");
        layoutAndPaint(panel, "01-selected-cannon.png");
    }

    @Test
    void 两段式点击能真实落子并更新棋谱() throws Exception {
        XiangqiPanel panel = onEdt(XiangqiPanel::new);
        layoutAndPaint(panel, null);

        // 炮二平五：(7,7) → (4,7)
        click(panel, 7, 7);
        click(panel, 4, 7);

        PointButton[][] points = onEdt(() -> panel.boardView().points());
        assertEquals("", onEdt(() -> points[7][7].getText()), "起点应变空");
        assertEquals("红炮", onEdt(() -> points[4][7].getText()), "终点应是红炮");
        assertTrue(onEdt(panel::historyText).contains("炮二平五"),
                "棋谱应记录炮二平五，实际: " + onEdt(panel::historyText));
        assertTrue(onEdt(panel::moveCountText).contains("1"), "手数应为 1");
        layoutAndPaint(panel, "02-after-cannon-move.png");
    }

    @Test
    void 棋子中心必须与棋盘线交叉点重合() throws Exception {
        XiangqiPanel panel = onEdt(XiangqiPanel::new);
        layoutAndPaint(panel, null);

        BoardView view = onEdt(panel::boardView);
        PointButton[][] grid = onEdt(view::points);

        // 任取两个相隔较远的格点，验证相邻格点中心间距完全一致，
        // 且与棋盘线间距（由 BoardView 决定的几何）相同。若两者几何不一致，
        // 棋子会越往边缘偏离交叉点越多。
        int[] cols = {0, 4, 8};
        int[] rows = {0, 5, 9};
        for (int col : cols) {
            int first = onEdt(() -> grid[col][0].getBounds().x + grid[col][0].getWidth() / 2);
            int last = onEdt(() -> grid[col][9].getBounds().x + grid[col][9].getWidth() / 2);
            assertEquals(first, last, "同一列各格点的水平中心必须一致（列 " + col + "）");
        }
        for (int row : rows) {
            int first = onEdt(() -> grid[0][row].getBounds().y + grid[0][row].getHeight() / 2);
            int last = onEdt(() -> grid[8][row].getBounds().y + grid[8][row].getHeight() / 2);
            assertEquals(first, last, "同一行各格点的垂直中心必须一致（行 " + row + "）");
        }

        // 关键对照：每个格点按钮的中心必须落在 BoardView 画出的棋盘线交叉点上。
        // 只比较按钮彼此间距是不够的（那样 GridLayout 错位也能通过）。
        int[] crossX = onEdt(view::crossingX);
        int[] crossY = onEdt(view::crossingY);
        for (int col = 0; col < 9; col++) {
            for (int row = 0; row < 10; row++) {
                final int c = col;
                final int r = row;
                int centerX = onEdt(() -> grid[c][r].getBounds().x + grid[c][r].getWidth() / 2);
                int centerY = onEdt(() -> grid[c][r].getBounds().y + grid[c][r].getHeight() / 2);
                assertTrue(Math.abs(centerX - crossX[col]) <= 1,
                        "列 " + col + " 的格点水平中心 " + centerX + " 与棋盘线交叉点 " + crossX[col] + " 差超过 1px");
                assertTrue(Math.abs(centerY - crossY[row]) <= 1,
                        "行 " + row + " 的格点垂直中心 " + centerY + " 与棋盘线交叉点 " + crossY[row] + " 差超过 1px");
            }
        }

        // 相邻格点间距必须均匀（允许 1px 取整误差），否则棋子会与交叉点逐渐错开
        java.util.List<Integer> xs = new java.util.ArrayList<>();
        for (int col = 0; col < 9; col++) {
            final int c = col;
            xs.add(onEdt(() -> grid[c][0].getBounds().x + grid[c][0].getWidth() / 2));
        }
        for (int i = 1; i < xs.size(); i++) {
            int gap = xs.get(i) - xs.get(i - 1);
            int firstGap = xs.get(1) - xs.get(0);
            assertTrue(Math.abs(gap - firstGap) <= 1,
                    "列间距必须均匀，实际第 " + i + " 个间距 " + gap + "px，首个间距 " + firstGap + "px");
        }
    }

    @Test
    void 信息卡应吃掉右侧剩余高度() throws Exception {
        XiangqiPanel panel = onEdt(XiangqiPanel::new);
        layoutAndPaint(panel, null);

        // 右侧栏目与信息卡底边的距离应很小（只余面板内边距 12px）；
        // 若信息卡不被拉伸，下方会留下上百像素空白。
        int slack = onEdt(() -> {
            java.awt.Component infoCard = null;
            java.awt.Component rightColumn = panel.getComponent(1);
            for (java.awt.Component child : ((java.awt.Container) rightColumn).getComponents()) {
                if (child instanceof javax.swing.JPanel) {
                    infoCard = child;
                }
            }
            return ((java.awt.Container) rightColumn).getHeight()
                    - (infoCard.getBounds().y + infoCard.getBounds().height);
        });
        assertTrue(slack <= 20, "信息卡下方不应留大片空白，实际剩余 " + slack + "px");
    }

    @Test
    void 空格可走点与吃子可吃点都标记且格子状态不同() throws Exception {
        XiangqiPanel panel = onEdt(XiangqiPanel::new);
        layoutAndPaint(panel, null);

        // 开局红炮在 H8(7,7)。列 H 自下而上：H7..H5 空、H4(7,2) 是黑炮（正好是炮架）、
        // H2..H1 空、H1(7,0) 是黑马。因此炮既能平移/走空位，也能隔炮架吃 H1 的黑马。
        click(panel, 7, 7);
        PointButton[][] grid = onEdt(() -> panel.boardView().points());

        assertTrue(onEdt(() -> grid[7][6].isLegalTarget()), "H7 应为可走点（空格）");
        assertFalse(onEdt(() -> grid[7][6].occupied()), "H7 本身应是空格");

        assertTrue(onEdt(() -> grid[7][0].isLegalTarget()),
                "H1 应为可吃点（隔 H3 黑炮作炮架）");
        assertEquals("黑马", onEdt(() -> grid[7][0].getText()), "H1 应是黑马");
    }

    @Test
    void 存在炮架时吃子点应被标记且区分于空格点() throws Exception {
        XiangqiPanel panel = onEdt(XiangqiPanel::new);

        // 构造真实炮架：先把黑炮从 H3 挪开再用红炮吃 H1 会引入黑方回合的扰动，
        // 因此这里直接验证规则层：在开局局面下，列 H 的炮存在「吃子着法」与否，
        // 并断言面板标记与之一致（一旦规则层有吃子，面板就必须标出来）。
        XiangqiGame game = onEdt(panel::game);
        boolean anyCapture = onEdt(() -> game.legalMoves().stream()
                .anyMatch(m -> m.isCapture()));

        layoutAndPaint(panel, null);
        click(panel, 7, 7);
        PointButton[][] grid = onEdt(() -> panel.boardView().points());

        int markedCaptures = 0;
        int markedEmpties = 0;
        for (int col = 0; col < 9; col++) {
            for (int row = 0; row < 10; row++) {
                final int c = col;
                final int r = row;
                if (!onEdt(() -> grid[c][r].isLegalTarget())) {
                    continue;
                }
                if (onEdt(() -> grid[c][r].occupied())) {
                    markedCaptures++;
                } else {
                    markedEmpties++;
                }
            }
        }

        assertTrue(markedEmpties > 0, "选中红炮后应有空格可走点");
        if (!anyCapture) {
            assertEquals(0, markedCaptures, "规则层无吃子着法时，面板不应标出吃子点");
        } else {
            assertTrue(markedCaptures > 0, "规则层有吃子着法时，面板必须标出吃子点");
        }
    }

    @Test
    void 点空位会给出可见提示且不改变局面() throws Exception {
        XiangqiPanel panel = onEdt(XiangqiPanel::new);
        layoutAndPaint(panel, null);

        click(panel, 4, 4);   // 中央空位
        assertTrue(onEdt(panel::statusText).contains("空位"),
                "状态行应说明是空位，实际: " + onEdt(panel::statusText));
        assertTrue(onEdt(panel::historyText).contains("尚未落子"));
    }

    @Test
    void 走非法着法时状态行给出具体原因() throws Exception {
        XiangqiPanel panel = onEdt(XiangqiPanel::new);
        layoutAndPaint(panel, null);

        // 红车 (0,9) 选不中列 1 的马？改为：选红车后点斜向非法目标
        click(panel, 0, 9);   // 选红车
        click(panel, 1, 8);   // 斜走，非法
        String status = onEdt(panel::statusText);
        assertTrue(status.contains("车") || status.contains("直线") || status.contains("非法"),
                "应给出非法原因，实际: " + status);
        assertTrue(onEdt(panel::historyText).contains("尚未落子"), "非法着法不应落子");
        layoutAndPaint(panel, "03-illegal-move.png");
    }

    @Test
    void 新对局按钮恢复标准开局() throws Exception {
        XiangqiPanel panel = onEdt(XiangqiPanel::new);
        layoutAndPaint(panel, null);

        click(panel, 7, 7);
        click(panel, 4, 7);
        // 落子后：起点空、终点是红炮
        assertEquals("", cellText(panel, 7, 7));
        assertEquals("红炮", cellText(panel, 4, 7));

        clickButton(panel, "新对局");
        assertEquals("红炮", cellText(panel, 7, 7), "新对局后炮应回原位");
        assertEquals("", cellText(panel, 4, 7), "新对局后目标点应为空");
        assertTrue(onEdt(panel::historyText).contains("尚未落子"));
    }

    @Test
    void 悔棋按钮回到上一步() throws Exception {
        XiangqiPanel panel = onEdt(XiangqiPanel::new);
        layoutAndPaint(panel, null);

        click(panel, 7, 7);
        click(panel, 4, 7);
        clickButton(panel, "悔棋");

        assertEquals("红炮", cellText(panel, 7, 7), "悔棋后炮应回原位");
        assertEquals("", cellText(panel, 4, 7), "悔棋后目标点应为空");
        assertTrue(onEdt(panel::moveCountText).contains("0"), "手数应回到 0");
        layoutAndPaint(panel, "04-after-undo.png");
    }

    @Test
    void 提示按钮给出建议走法() throws Exception {
        XiangqiPanel panel = onEdt(XiangqiPanel::new);
        layoutAndPaint(panel, null);

        clickButton(panel, "提示");
        assertTrue(onEdt(panel::statusText).contains("建议"),
                "状态行应给出建议，实际: " + onEdt(panel::statusText));
    }

    @Test
    void 电脑会自动应手() throws Exception {
        XiangqiPanel panel = onEdt(XiangqiPanel::new);
        layoutAndPaint(panel, null);

        click(panel, 7, 7);
        click(panel, 4, 7);

        long deadline = System.nanoTime() + 8_000_000_000L;
        while (System.nanoTime() < deadline && moveCount(panel) < 2) {
            Thread.sleep(50);
        }
        assertTrue(moveCount(panel) >= 2, "电脑应完成应手，实际步数文本: " + onEdt(panel::moveCountText));
        layoutAndPaint(panel, "05-ai-replied.png");
    }

    @Test
    void 局部重绘必须自己铺满背景而不是泄出宿主底色() throws Exception {
        XiangqiPanel panel = onEdt(XiangqiPanel::new);
        layoutAndPaint(panel, null);

        // 用与任何主题色都不相同的哨兵色铺底，只重绘棋盘左上角一块脏区；
        // 若仍残留哨兵色，说明自绘组件没有自己铺满背景。
        final Color sentinel = new Color(0xFF00FF);
        BufferedImage image = onEdt(() -> {
            BoardView view = panel.boardView();
            BufferedImage buffer = new BufferedImage(view.getWidth(), view.getHeight(),
                    BufferedImage.TYPE_INT_RGB);
            Graphics2D g2 = buffer.createGraphics();
            try {
                g2.setColor(sentinel);
                g2.fillRect(0, 0, buffer.getWidth(), buffer.getHeight());
                g2.setClip(0, 0, 60, 60);
                view.paint(g2);
            } finally {
                g2.dispose();
            }
            return buffer;
        });

        for (int[] point : new int[][]{{8, 8}, {24, 8}, {8, 24}, {24, 24}}) {
            Color actual = new Color(image.getRGB(point[0], point[1]));
            assertFalse(isNear(actual, sentinel, 40),
                    "脏区采样点 " + point[0] + "," + point[1] + " 残留哨兵色，说明未自铺背景: " + actual);
        }
    }

    @Test
    void 深色主题关键位置取值正确() throws Exception {
        XiangqiPanel panel = onEdt(XiangqiPanel::new);
        layoutAndPaint(panel, null);

        BufferedImage image = onEdt(() -> {
            BufferedImage buffer = new BufferedImage(PANEL_WIDTH, PANEL_HEIGHT, BufferedImage.TYPE_INT_RGB);
            Graphics2D g2 = buffer.createGraphics();
            try {
                panel.paint(g2);
            } finally {
                g2.dispose();
            }
            return buffer;
        });

        // 平均亮度应处于深色区间
        double sum = 0;
        int n = 0;
        for (int y = 0; y < image.getHeight(); y += 5) {
            for (int x = 0; x < image.getWidth(); x += 5) {
                Color c = new Color(image.getRGB(x, y));
                sum += 0.299 * c.getRed() + 0.587 * c.getGreen() + 0.114 * c.getBlue();
                n++;
            }
        }
        double meanLuma = sum / n;
        assertTrue(meanLuma < 110, "整体应为深色主题，实际平均亮度 " + meanLuma);

        // 近白亮块占比应极低（不能残留浅色卡片）
        int bright = 0;
        int total = 0;
        for (int y = 0; y < image.getHeight(); y += 5) {
            for (int x = 0; x < image.getWidth(); x += 5) {
                Color c = new Color(image.getRGB(x, y));
                if (c.getRed() > 235 && c.getGreen() > 235 && c.getBlue() > 235) {
                    bright++;
                }
                total++;
            }
        }
        double ratio = 100.0 * bright / total;
        assertTrue(ratio < 3.0, "近白亮块占比应 < 3%，实际 " + ratio + "%");
    }

    // ------------------------------------------------------------ 工具方法

    private static boolean isNear(Color a, Color b, int tolerance) {
        return Math.abs(a.getRed() - b.getRed()) < tolerance
                && Math.abs(a.getGreen() - b.getGreen()) < tolerance
                && Math.abs(a.getBlue() - b.getBlue()) < tolerance;
    }

    /** 在 EDT 内读取某格文本，避免跨线程访问 Swing 组件。 */
    private static String cellText(XiangqiPanel panel, int col, int row) throws Exception {
        return onEdt(() -> panel.boardView().points()[col][row].getText());
    }

    private static int moveCount(XiangqiPanel panel) throws Exception {
        String text = onEdt(panel::moveCountText);
        String digits = text.replaceAll("[^0-9]", "");
        return digits.isEmpty() ? -1 : Integer.parseInt(digits);
    }

    /** 真实点击某个格点按钮（与用户点击同一条路径：doClick → ActionListener）。 */
    private static void click(XiangqiPanel panel, int col, int row) throws Exception {
        onEdt(() -> {
            PointButton button = panel.boardView().points()[col][row];
            button.doClick();
            return null;
        });
    }

    private static void clickButton(XiangqiPanel panel, String text) throws Exception {
        onEdt(() -> {
            UiKit.Button target = findButton(panel, text);
            assertNotNull(target, "未找到按钮: " + text);
            target.doClick();
            return null;
        });
    }

    private static UiKit.Button findButton(java.awt.Container root, String text) {
        for (java.awt.Component child : root.getComponents()) {
            if (child instanceof UiKit.Button && text.equals(((UiKit.Button) child).getText())) {
                return (UiKit.Button) child;
            }
            if (child instanceof java.awt.Container) {
                UiKit.Button found = findButton((java.awt.Container) child, text);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }

    private static void layoutAndPaint(XiangqiPanel panel, String snapshotName) throws Exception {
        Assumptions.assumeFalse(GraphicsEnvironment.isHeadless(), "无图形环境，跳过界面截图");
        BufferedImage image = onEdt(() -> {
            panel.setSize(PANEL_WIDTH, PANEL_HEIGHT);
            layoutRecursively(panel);
            BufferedImage buffer = new BufferedImage(PANEL_WIDTH, PANEL_HEIGHT, BufferedImage.TYPE_INT_RGB);
            Graphics2D g2 = buffer.createGraphics();
            try {
                panel.paint(g2);
            } finally {
                g2.dispose();
            }
            return buffer;
        });

        Path dir = Path.of("build", "ui-snapshots");
        Files.createDirectories(dir);
        String name = snapshotName == null ? "00-initial.png" : snapshotName;
        File file = dir.resolve(name).toFile();
        ImageIO.write(image, "png", file);
        assertTrue(file.isFile() && file.length() > 2000, "截图应已写入: " + file);
    }

    private static void layoutRecursively(java.awt.Container container) {
        container.doLayout();
        for (java.awt.Component child : container.getComponents()) {
            if (child instanceof java.awt.Container) {
                layoutRecursively((java.awt.Container) child);
            }
        }
    }

    private static <T> T onEdt(java.util.concurrent.Callable<T> action) throws Exception {
        AtomicReference<T> result = new AtomicReference<>();
        AtomicReference<Exception> failure = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> {
            try {
                result.set(action.call());
            } catch (Exception e) {
                failure.set(e);
            }
        });
        if (failure.get() != null) {
            throw failure.get();
        }
        return result.get();
    }

    private static void onEdt(Runnable action) throws Exception {
        onEdt(() -> {
            action.run();
            return null;
        });
    }
}