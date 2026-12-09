package gomoku.ui;

import java.awt.Color;
import java.awt.Font;
import java.awt.GraphicsEnvironment;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/**
 * 面板配色与字体。集中一处，保证所有自绘控制的颜色来源一致。
 *
 * <p>深色主题，取值向 IntelliJ IDEA 默认深色 LAF（New UI / Darcula）靠拢：
 * 面板底色对齐 IDE 工具窗的 {@code #2B2D30}，主色用 IDE 的蓝 {@code #3574F0}，
 * 棋盘也改为深色盘面而不是木质浅盘。目的是让插件面板与宿主界面连成一片，
 * 不出现一块突兀的亮色区域。</p>
 *
 * <p>所有自绘组件都必须从这里取色，不得在绘制代码里写字面色值。</p>
 */
public final class Theme {

    // ------------------------------------------------------------ 基调

    /** 面板底色，对齐 IDEA New UI 工具窗背景。 */
    public static final Color BACKGROUND = new Color(0x2B2D30);

    /** 卡片/输入区底色，比面板底色略亮一档，形成层次但不刺眼。 */
    public static final Color CARD = new Color(0x35383D);

    /** 控件在卡片上的悬停底色。 */
    public static final Color CARD_HOVER = new Color(0x3E4248);

    /** 控件按下底色。 */
    public static final Color CARD_PRESSED = new Color(0x2A2C30);

    public static final Color TEXT = new Color(0xDFE1E5);

    public static final Color MUTED = new Color(0x9AA0A6);

    public static final Color BORDER = new Color(0x4A4E54);

    /** 禁用态填充与文字，保证禁用与启用一眼可分。 */
    public static final Color DISABLED_FILL = new Color(0x2F3236);

    public static final Color DISABLED_TEXT = new Color(0x6B7076);

    // ------------------------------------------------------------ 主色

    /** 主色：IDEA 蓝，用于主按钮与选中态。 */
    public static final Color ACCENT = new Color(0x3574F0);

    /** 主色的悬停/按下态。 */
    public static final Color ACCENT_DARK = new Color(0x2B60CC);

    public static final Color ACCENT_HOVER = new Color(0x4A85F5);

    // ------------------------------------------------------------ 棋盘

    /** 棋盘盘面渐变（深色），不用木质浅色以免整块面板发亮。 */
    public static final Color BOARD_LIGHT = new Color(0x3B4046);

    public static final Color BOARD_DARK = new Color(0x2E3237);

    public static final Color BOARD_EDGE = new Color(0x4C525A);

    /** 网格线与坐标标号。 */
    public static final Color GRID = new Color(0x767E88);

    /** 黑棋：本体近黑，描边用浅灰保证在深盘面上有轮廓。 */
    public static final Color STONE_BLACK = new Color(0x17181A);

    public static final Color STONE_BLACK_HIGHLIGHT = new Color(0x4A4F57);

    public static final Color STONE_BLACK_RIM = new Color(0x8A9099);

    /** 白棋：本体浅灰而非纯白，避免在深色面板上过亮。 */
    public static final Color STONE_WHITE = new Color(0xE4E5E7);

    public static final Color STONE_WHITE_HIGHLIGHT = new Color(0xFFFFFF);

    public static final Color STONE_WHITE_SHADE = new Color(0xC3C6CA);

    public static final Color STONE_WHITE_RIM = new Color(0x2A2C30);

    /** 五连高亮：金色在深色盘面上辨识度最高。 */
    public static final Color WIN = new Color(0xE3B341);

    /** 最后一手标记。 */
    public static final Color LAST_MOVE = new Color(0x3574F0);

    // ------------------------------------------------------------ 语义色

    public static final Color ERROR = new Color(0xF7544E);

    public static final Color OK = new Color(0x5FB865);

    public static final Color BUSY = new Color(0xD6A62B);

    /** 滚动条滑块。取值比卡片底色亮三档，保证在 #35383D 上真实可见。 */
    public static final Color SCROLL_THUMB = new Color(0x6A7178);

    private static final String BASE_FAMILY = pickBaseFamily();

    private Theme() {
    }

    public static Font font(int style, float size) {
        return new Font(BASE_FAMILY, style, Math.max(9, Math.round(size)));
    }

    public static Color alpha(Color color, int alpha) {
        return new Color(color.getRed(), color.getGreen(), color.getBlue(), alpha);
    }

    /** 选择一款能显示中文的字体族；全部候选都不可用时退回 {@code Dialog}（由 JRE 兜底合成）。 */
    private static String pickBaseFamily() {
        Set<String> available = new HashSet<>(Arrays.asList(
                GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames()));
        for (String candidate : new String[]{"Microsoft YaHei UI", "Microsoft YaHei",
                "PingFang SC", "Noto Sans CJK SC", "Source Han Sans SC"}) {
            if (available.contains(candidate)) {
                return candidate;
            }
        }
        return Font.DIALOG;
    }
}