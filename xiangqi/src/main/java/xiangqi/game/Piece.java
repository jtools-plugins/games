package xiangqi.game;

/**
 * 一枚棋子：兵种 + 所属方。不可变。
 */
public final class Piece {

    private final PieceType type;
    private final Side side;

    public Piece(PieceType type, Side side) {
        if (type == null || side == null) {
            throw new IllegalArgumentException("兵种与所属方均不能为空");
        }
        this.type = type;
        this.side = side;
    }

    public PieceType type() {
        return type;
    }

    public Side side() {
        return side;
    }

    /** 展示用名称，如「红车」「黑将」。 */
    public String displayName() {
        return side.displayName().charAt(0) + type.nameOf(side);
    }

    /** 只取棋子名，如「车」「将」。 */
    public String typeName() {
        return type.nameOf(side);
    }

    @Override
    public String toString() {
        return displayName();
    }
}