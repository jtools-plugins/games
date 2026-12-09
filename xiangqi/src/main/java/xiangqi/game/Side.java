package xiangqi.game;

/**
 * 对局双方。红方先行。
 */
public enum Side {

    RED("红方", -1),
    BLACK("黑方", 1);

    private final String displayName;

    /**
     * 前进方向的行增量。棋盘行号 0 在最上、9 在最下，红方在下往上走。
     */
    private final int forwardRowDelta;

    Side(String displayName, int forwardRowDelta) {
        this.displayName = displayName;
        this.forwardRowDelta = forwardRowDelta;
    }

    public String displayName() {
        return displayName;
    }

    /** 该方「向前」走时的行号增量（红为 -1，黑为 +1）。 */
    public int forwardRowDelta() {
        return forwardRowDelta;
    }

    public Side opposite() {
        return this == RED ? BLACK : RED;
    }
}