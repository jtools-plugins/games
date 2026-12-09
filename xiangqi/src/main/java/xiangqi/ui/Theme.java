package xiangqi.ui;

import java.awt.Color;
import java.awt.Font;
import java.awt.GraphicsEnvironment;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/**
 * 面板配色与字体。深色主题，取值向 IntelliJ IDEA New UI 靠拢，
 * 使插件面板与宿主界面连成一片。
 *
 * <p>所有自绘组件必须从这里取色，不得在绘制代码里写字面色值。</p>
 */
public final class Theme {

    // ------------------------------------------------------------ 基调

    public static final Color BACKGROUND = new Color(0x2B2D30);

    public static final Color CARD = new Color(0x35383D);

    public static final Color CARD_HOVER = new Color(0x3E4248);

    public static final Color CARD_PRESSED = new Color(0x2A2C30);

    public static final Color TEXT = new Color(0xDFE1E5);

    public static final Color MUTED = new Color(0x9AA0A6);

    public static final Color BORDER = new Color(0x4A4E54);

    public static final Color DISABLED_FILL = new Color(0x2F3236);

    public static final Color DISABLED_TEXT = new Color(0x6B7076);

    // ------------------------------------------------------------ 主色

    public static final Color ACCENT = new Color(0x3574F0);

    public static final Color ACCENT_DARK = new Color(0x2B60CC);

    public static final Color ACCENT_HOVER = new Color(0x4A85F5);

    // ------------------------------------------------------------ 棋盘

    /**
     * 棋盘底：深墨色。整盘向 IDEA New UI 靠拢，不再是木色亮盘。
     *
     * <p>棋子也是深色，因此不能靠「棋子比棋盘亮」拉开层次，必须靠
     * 渐变、描边与投影做材质区别。</p>
     */
    public static final Color BOARD_LIGHT = new Color(0x2A2F36);

    public static final Color BOARD_DARK = new Color(0x191D22);

    public static final Color BOARD_EDGE = new Color(0x474F59);

    /** 棋盘装饰：地图式等高线/纹理。alpha 需足够才看得见（实测 14 几乎不可见）。 */
    public static final Color BOARD_PATTERN = new Color(0x4E5C6B);

    public static final Color BOARD_VIGNETTE = new Color(0x0E1114);

    /** 棋盘线与九宫斜线：冷灰蓝，在深墨底上清晰但不刺眼。 */
    public static final Color GRID = new Color(0x5E6B7A);

    /** 楚河汉界文字。 */
    public static final Color RIVER_TEXT = new Color(0x7FA6D6);

    /**
     * 河界区：一层更深的沉水色。深色盘上河界可以稍稍压深，
     * 不会像浅色盘那样把画面切成两块。
     */
    public static final Color RIVER_BAND = new Color(0x11161B);

    /** 河界水纹。 */
    public static final Color RIVER_WAVE = new Color(0x3E566E);

    // ------------------------------------------------------------ 棋子

    /** 棋子面：石墨。两方同面，靠字形颜色与描边区分红黑。 */
    public static final Color PIECE_FACE = new Color(0x4A5058);

    /** 顶面高光侧 / 暗侧：用 45° 线性渐变（不是径向），才读成平顶圆片。 */
    public static final Color PIECE_FACE_LIGHT = new Color(0x5E656E);

    public static final Color PIECE_FACE_DARK = new Color(0x3A4047);

    /** 棋子侧面：比顶面暗一档，漏在底部形成厚度。 */
    public static final Color PIECE_SIDE = new Color(0x2A2F35);

    /** 棋子外圈描边：冷银灰。只做极淡的轮廓暗示，不能亮到像金属环。 */
    public static final Color PIECE_RIM = new Color(0x6E7885);

    /** 棋子内圈细线（传统双圈）。 */
    public static final Color PIECE_RING = new Color(0x666F7A);

    /** 红方字：亮朱砂，深盘上必须提亮才读得出。 */
    public static final Color RED_TEXT = new Color(0xFF6F5E);

    /** 黑方字：冷白。 */
    public static final Color BLACK_TEXT = new Color(0xE3E8EE);

    /** 旧名保留为棋子面的别名，避免徽标等处取到不同色。 */
    public static final Color RED_FILL = PIECE_FACE;

    public static final Color RED_BORDER = PIECE_RIM;

    public static final Color BLACK_FILL = PIECE_FACE;

    public static final Color BLACK_BORDER = PIECE_RIM;

    /** 选中棋子：青蓝描边，深盘上比橙红更跳。 */
    public static final Color SELECTED = new Color(0x4EA8FF);

    /** 可落点提示（空格）。 */
    public static final Color LEGAL_DOT = new Color(0x7BD98A);

    /** 可吃子标记（吃子目标）：用暖橙色与空格的绿点区分开。 */
    public static final Color CAPTURE_MARK = new Color(0xFF8A4C);

    /** 最后一步的起止标记。 */
    public static final Color LAST_MOVE = new Color(0xF0C24B);

    /** 被将军时的将/帅高亮。 */
    public static final Color IN_CHECK = new Color(0xFF5A4F);

    // ------------------------------------------------------------ 语义色

    public static final Color ERROR = new Color(0xF7544E);

    public static final Color OK = new Color(0x5FB865);

    public static final Color BUSY = new Color(0xD6A62B);

    public static final Color SCROLL_THUMB = new Color(0x6A7178);

    /** 字体候选优先级：棋子用楷体类手写体，界面文字仍用无衬线体。 */
    private static final String BASE_FAMILY = pickBaseFamily();

    private static final String PIECE_FAMILY = pickPieceFamily();

    private Theme() {
    }

    public static Font font(int style, float size) {
        return new Font(BASE_FAMILY, style, Math.max(9, Math.round(size)));
    }

    /**
     * 棋子字体：楷体。
     *
     * <p>象棋棋子用无衬线体（微软雅黑等）时字形均一、重心方正，像表单按钮而不像棋子；
     * 带笔意的手写体（楷体/华文楷体）在小尺寸下仍能看出起笔收笔，才有棋子的样子。
     * 同时不加粗：楷体自身已有笔重，再叠加 BOLD 会糊成一团。</p>
     */
    public static Font pieceFont(float size) {
        return new Font(PIECE_FAMILY, Font.PLAIN, Math.max(9, Math.round(size)));
    }

    public static Color alpha(Color color, int alpha) {
        return new Color(color.getRed(), color.getGreen(), color.getBlue(), alpha);
    }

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

    private static String pickPieceFamily() {
        Set<String> available = new HashSet<>(Arrays.asList(
                GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames()));
        for (String candidate : new String[]{"华文楷体", "楷体", "STKaiti", "Kaiti SC",
                "KaiTi", "Noto Serif CJK SC", "Source Han Serif SC", "SimSun", "宋体"}) {
            if (available.contains(candidate)) {
                return candidate;
            }
        }
        // 取不到彉体时退回界面字体，而不是画不出字
        return pickBaseFamily();
    }
}