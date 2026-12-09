package gomoku.ui;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import javax.swing.JComponent;
import javax.swing.SwingUtilities;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.Point;
import java.awt.event.MouseEvent;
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
 * 界面自测：真实构造面板、真实派发鼠标事件、真实绘制到离屏图片。
 *
 * <p>不依赖 JTools 宿主，因此可在此工程内直接跑。截图为证据，落在
 * {@code build/ui-snapshots/} 下，便于人工核对界面观感。</p>
 */
class PanelUiTest {

    private static final int PANEL_WIDTH = 980;
    private static final int PANEL_HEIGHT = 760;

    @Test
    void 面板能构造并完成首次布局与绘制() throws Exception {
        GomokuPanel panel = onEdt(GomokuPanel::new);
        layoutAndPaint(panel, null);

        assertTrue(panel.statusText().contains("落子"), "状态行应给出可操作提示，实际: " + panel.statusText());
        assertTrue(panel.moveCountText().contains("0"), "初始落子数应为 0，实际: " + panel.moveCountText());
        assertTrue(panel.historyText().contains("尚未落子"));
    }

    @Test
    void 点击棋盘真的会落子并更新状态行与历史() throws Exception {
        GomokuPanel panel = onEdt(GomokuPanel::new);
        layoutAndPaint(panel, null);

        clickBoard(panel, 7, 7);
        assertTrue(panel.statusText().contains("落子") || panel.statusText().contains("白棋"),
                "落子后状态行应更新，实际: " + panel.statusText());
        assertTrue(panel.historyText().contains("8"), "历史应记录 H8，实际: " + panel.historyText());
        assertTrue(panel.moveCountText().contains("1") || panel.isAiThinking(),
                "落子后应显示 1 手或进入电脑思考，实际: " + panel.moveCountText());

        layoutAndPaint(panel, "01-after-one-click.png");
    }

    @Test
    void 在已有棋子处点击会给出可见错误且不增加手数() throws Exception {
        GomokuPanel panel = onEdt(GomokuPanel::new);
        onEdt(() -> {
            panel.modeBox().setSelectedIndex(1, false);
            return null;
        });
        layoutAndPaint(panel, null);

        clickBoard(panel, 7, 7);
        clickBoard(panel, 9, 9);
        int before = moveCount(panel);

        clickBoard(panel, 7, 7);
        int after = moveCount(panel);

        assertEquals(before, after, "重复点击同一格不应增加手数");
        assertTrue(panel.logText().contains("已有棋子"), "错误应写入日志，实际: " + panel.logText());

        layoutAndPaint(panel, "02-reject-occupied.png");
    }

    @Test
    void 双人模式下能走出五连并在棋盘上绘制胜负横幅() throws Exception {
        GomokuPanel panel = onEdt(GomokuPanel::new);
        onEdt(() -> {
            panel.modeBox().setSelectedIndex(1, false);
            return null;
        });
        layoutAndPaint(panel, null);

        // 黑：(4,4)(5,4)(6,4)(7,4)(8,4)  白：(4,9)(5,9)(6,9)(7,9)
        int[][] moves = {{4, 4}, {4, 9}, {5, 4}, {5, 9}, {6, 4}, {6, 9}, {7, 4}, {7, 9}, {8, 4}};
        for (int[] move : moves) {
            clickBoard(panel, move[0], move[1]);
        }

        assertTrue(panel.statusText().contains("获胜"), "状态行应显示获胜，实际: " + panel.statusText());
        assertEquals(9, moveCount(panel));

        layoutAndPaint(panel, "03-black-wins.png");
    }

    @Test
    void 悔棋按钮会回退一手() throws Exception {
        GomokuPanel panel = onEdt(GomokuPanel::new);
        onEdt(() -> {
            panel.modeBox().setSelectedIndex(1, false);
            return null;
        });
        layoutAndPaint(panel, null);

        clickBoard(panel, 7, 7);
        clickBoard(panel, 8, 8);
        assertEquals(2, moveCount(panel), "悔棋前应已落两子");

        clickButton(panel, "悔棋");
        assertEquals(1, moveCount(panel), "悔棋后应剩 1 手，实际状态: " + panel.statusText());

        layoutAndPaint(panel, "04-after-undo.png");
    }

    @Test
    void 新对局按钮会清空棋盘() throws Exception {
        GomokuPanel panel = onEdt(GomokuPanel::new);
        onEdt(() -> {
            panel.modeBox().setSelectedIndex(1, false);
            return null;
        });
        layoutAndPaint(panel, null);

        clickBoard(panel, 7, 7);
        clickBoard(panel, 8, 8);
        clickButton(panel, "新对局");
        assertEquals(0, moveCount(panel));
        assertTrue(panel.historyText().contains("尚未落子"));

        layoutAndPaint(panel, "05-after-new-game.png");
    }

    @Test
    void 提示按钮会给出建议落点() throws Exception {
        GomokuPanel panel = onEdt(GomokuPanel::new);
        onEdt(() -> {
            panel.modeBox().setSelectedIndex(1, false);
            return null;
        });
        layoutAndPaint(panel, null);

        clickBoard(panel, 7, 7);
        clickButton(panel, "提示");
        assertTrue(panel.statusText().contains("建议落子"), "状态行应给出建议，实际: " + panel.statusText());

        layoutAndPaint(panel, "06-hint.png");
    }

    @Test
    void 人机模式下电脑会自动应手() throws Exception {
        GomokuPanel panel = onEdt(GomokuPanel::new);
        layoutAndPaint(panel, null);

        clickBoard(panel, 7, 7);
        // 电脑在后台线程思考，等待它回到 EDT 落子
        long deadline = System.nanoTime() + 5_000_000_000L;
        while (System.nanoTime() < deadline && moveCount(panel) < 2) {
            Thread.sleep(30);
        }
        assertTrue(moveCount(panel) >= 2, "电脑应完成应手，实际手数: " + panel.moveCountText());

        layoutAndPaint(panel, "07-ai-replied.png");
    }

    @Test
    void 局部重绘必须自己铺满背景而不是泄出宿主底色() throws Exception {
        GomokuPanel panel = onEdt(GomokuPanel::new);
        layoutAndPaint(panel, null);

        // 模拟鼠标划入触发的局部 repaint：只重绘棋盘左上角一小块脏区。
        //
        // 这里不能用“宿主深灰”当检测色：深色主题下面板底色本身也接近宿主底色，
        // 两者无法区分。改用与任何主题色都不相同的哨兵色铺满底图，
        // 只要脏区里还残留哨兵色，就说明自绘组件没有自己铺满背景。
        final Color sentinel = new Color(0xFF00FF);
        BufferedImage image = onEdt(() -> {
            BoardView view = panel.boardView();
            BufferedImage buffer = new BufferedImage(view.getWidth(), view.getHeight(),
                    BufferedImage.TYPE_INT_RGB);
            Graphics2D g2 = buffer.createGraphics();
            try {
                g2.setColor(sentinel);
                g2.fillRect(0, 0, buffer.getWidth(), buffer.getHeight());
                // 只重绘左上角 60x60 的脏区
                g2.setClip(0, 0, 60, 60);
                view.paint(g2);
            } finally {
                g2.dispose();
            }
            return buffer;
        });

        Color background = Theme.BACKGROUND;
        // 采样点必须落在棋盘盘面之外。盘面边界由离屏截图实测：左边界 ≈28px、上边界 ≈34px，
        // 因此只取紧靠边角、确定在盘面外的点，避免误采到盘面渐变。
        int[][] samples = {{8, 8}, {24, 8}, {8, 24}, {24, 24}, {4, 30}, {12, 30}};
        for (int[] point : samples) {
            Color actual = new Color(image.getRGB(point[0], point[1]));
            assertFalse(isNear(actual, sentinel, 40),
                    "脏区采样点 " + point[0] + "," + point[1] + " 残留了哨兵色，说明未自铺背景: " + actual);
            assertTrue(isNear(actual, background, 12),
                    "脏区采样点 " + point[0] + "," + point[1] + " 应铺面板底色，实际: " + actual);
        }
    }

    private static boolean isNear(Color a, Color b, int tolerance) {
        return Math.abs(a.getRed() - b.getRed()) < tolerance
                && Math.abs(a.getGreen() - b.getGreen()) < tolerance
                && Math.abs(a.getBlue() - b.getBlue()) < tolerance;
    }

    // ------------------------------------------------------------ 工具方法

    private static int moveCount(GomokuPanel panel) throws Exception {
        String text = onEdt(panel::moveCountText);
        String digits = text.replaceAll("[^0-9]", "");
        return digits.isEmpty() ? -1 : Integer.parseInt(digits);
    }

    private static void clickBoard(GomokuPanel panel, int col, int row) throws Exception {
        onEdt(() -> {
            BoardView view = panel.boardView();
            Point point = view.centerOf(col, row);
            long now = System.currentTimeMillis();
            view.dispatchEvent(new MouseEvent(view, MouseEvent.MOUSE_MOVED, now, 0, point.x, point.y, 0, false));
            view.dispatchEvent(new MouseEvent(view, MouseEvent.MOUSE_CLICKED, now, 0, point.x, point.y, 1, false,
                    MouseEvent.BUTTON1));
            return null;
        });
    }

    private static void clickButton(GomokuPanel panel, String text) throws Exception {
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

    private static void layoutAndPaint(GomokuPanel panel, String snapshotName) throws Exception {
        Assumptions.assumeFalse(GraphicsEnvironment.isHeadless(), "无图形环境，跳过界面截图");
        BufferedImage image = onEdt(() -> {
            panel.setSize(PANEL_WIDTH, PANEL_HEIGHT);
            panel.doLayout();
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

        // 一张全同色图说明绘制没生效，视为失败
        assertFalse(isSingleColor(image), "截图不应是全同色图，说明界面未真实绘制: " + file);
    }

    private static void layoutRecursively(java.awt.Container container) {
        container.doLayout();
        for (java.awt.Component child : container.getComponents()) {
            if (child instanceof java.awt.Container) {
                layoutRecursively((java.awt.Container) child);
            }
        }
    }

    private static boolean isSingleColor(BufferedImage image) {
        int first = image.getRGB(0, 0);
        for (int y = 0; y < image.getHeight(); y += 3) {
            for (int x = 0; x < image.getWidth(); x += 3) {
                if (image.getRGB(x, y) != first) {
                    return false;
                }
            }
        }
        return true;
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