package gomoku;

import com.lhstack.tools.plugins.IPlugin;
import com.lhstack.tools.plugins.IdeInfo;
import com.lhstack.tools.plugins.Support;
import gomoku.ui.GomokuPanel;

import javax.swing.Icon;
import javax.swing.ImageIcon;
import javax.swing.JComponent;
import java.net.URL;
import java.util.Objects;

/**
 * 五子棋插件入口。纯 Swing 实现，不使用任何 IntelliJ 平台 API，
 * 因此无需 gradle-idea 模板与平台构建依赖。
 */
public final class GomokuPlugin implements IPlugin {

    /**
     * 每项目一个面板即可：棋局本身就是唯一焦点，多开只会让用户分不清哪盘是哪盘。
     */
    @Override
    public boolean supportMultiOpens() {
        return false;
    }

    @Override
    public Support support(Integer buildBaselineVersion, IdeInfo ideInfo) {
        return Support.SUPPORT;
    }

    @Override
    public JComponent createPanel(String locationHash) {
        return new GomokuPanel();
    }

    @Override
    public void closePanel(String locationHash, JComponent panel) {
        if (!(panel instanceof GomokuPanel)) {
            throw new IllegalArgumentException("面板类型不匹配: " + panel);
        }
        ((GomokuPanel) panel).close();
    }

    @Override
    public Icon pluginIcon() {
        return icon("/icons/plugin.png", 48);
    }

    @Override
    public Icon pluginTabIcon() {
        return icon("/icons/tab.png", 14);
    }

    @Override
    public String pluginName() {
        return "Gomoku";
    }

    @Override
    public String pluginDesc() {
        return "五子棋对局：人机或双人对战，15×15 标准棋盘，可悔棋与提示";
    }

    @Override
    public String pluginVersion() {
        return "1.0.0";
    }

    private Icon icon(String path, int size) {
        URL resource = Objects.requireNonNull(GomokuPlugin.class.getResource(path), "缺少图标资源: " + path);
        ImageIcon icon = new ImageIcon(resource);
        if (icon.getIconWidth() != size || icon.getIconHeight() != size) {
            throw new IllegalArgumentException(
                    path + " 必须为 " + size + "×" + size + "，实际 " + icon.getIconWidth() + "×" + icon.getIconHeight());
        }
        return icon;
    }
}