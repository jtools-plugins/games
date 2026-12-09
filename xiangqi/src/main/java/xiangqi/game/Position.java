package xiangqi.game;

import java.util.Objects;

/**
 * 棋盘格点：列 0..8（左到右），行 0..9（上到下）。
 *
 * <p>记谱约定：列用 1..9 表示，行用 1..10 表示，与常见象棋坐标一致。</p>
 */
public final class Position {

    /** 棋盘列数。 */
    public static final int COLS = 9;

    /** 棋盘行数。 */
    public static final int ROWS = 10;

    private final int col;
    private final int row;

    public Position(int col, int row) {
        this.col = col;
        this.row = row;
    }

    public int col() {
        return col;
    }

    public int row() {
        return row;
    }

    public boolean isInside() {
        return col >= 0 && col < COLS && row >= 0 && row < ROWS;
    }

    /** 是否在指定方的九宫内：列为 3..5，行为红 7..9 或黑 0..2。 */
    public boolean inPalace(Side side) {
        if (col < 3 || col > 5) {
            return false;
        }
        return side == Side.RED ? (row >= 7 && row <= 9) : (row >= 0 && row <= 2);
    }

    /** 红方从行 5 起算过河，黑方从行 4 起算。 */
    public boolean crossedRiver(Side side) {
        return side == Side.RED ? row <= 4 : row >= 5;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof Position)) {
            return false;
        }
        Position that = (Position) other;
        return col == that.col && row == that.row;
    }

    @Override
    public int hashCode() {
        return Objects.hash(col, row);
    }

    @Override
    public String toString() {
        return "(" + col + "," + row + ")";
    }
}