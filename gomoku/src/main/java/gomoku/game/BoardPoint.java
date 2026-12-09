package gomoku.game;

import java.util.Objects;

/**
 * 棋盘坐标：列为 x 轴（0 起），行为 y 轴（0 起），原点在左上角。
 */
public final class BoardPoint {

    private final int col;
    private final int row;

    public BoardPoint(int col, int row) {
        this.col = col;
        this.row = row;
    }

    public int col() {
        return col;
    }

    public int row() {
        return row;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof BoardPoint)) {
            return false;
        }
        BoardPoint that = (BoardPoint) other;
        return col == that.col && row == that.row;
    }

    @Override
    public int hashCode() {
        return Objects.hash(col, row);
    }

    @Override
    public String toString() {
        return BoardNotation.of(col, row);
    }
}