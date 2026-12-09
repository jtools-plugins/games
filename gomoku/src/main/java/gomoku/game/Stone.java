package gomoku.game;

/**
 * 棋子颜色。五子棋只有两方，黑先行。
 */
public enum Stone {

    BLACK("黑棋"),
    WHITE("白棋");

    private final String displayName;

    Stone(String displayName) {
        this.displayName = displayName;
    }

    public String displayName() {
        return displayName;
    }

    public Stone opposite() {
        return this == BLACK ? WHITE : BLACK;
    }
}