package xiangqi.game;

/**
 * 一步着法：起点、终点、走子方与该步吃掉的棋子（可能为 null）。不可变。
 */
public final class Move {

    private final Position from;
    private final Position to;
    private final Piece piece;
    private final Piece captured;

    public Move(Position from, Position to, Piece piece, Piece captured) {
        this.from = from;
        this.to = to;
        this.piece = piece;
        this.captured = captured;
    }

    public Position from() {
        return from;
    }

    public Position to() {
        return to;
    }

    public Piece piece() {
        return piece;
    }

    /** 本步吃掉的棋子；未吃子时为 null。 */
    public Piece captured() {
        return captured;
    }

    public boolean isCapture() {
        return captured != null;
    }

    @Override
    public String toString() {
        return piece.typeName() + from + "→" + to;
    }
}