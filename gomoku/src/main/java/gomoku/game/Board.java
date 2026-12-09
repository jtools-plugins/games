package gomoku.game;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 15×15 棋盘。只负责格子内容与连子判定，不含回合与胜负状态（那是 {@link GomokuGame} 的职责）。
 *
 * <p>落子/取子在 {@link GomokuGame} 与 AI 试算中共享，因此是可变对象；
 * 调用方负责保证「同一格不重复落子」这条契约。</p>
 */
public final class Board {

    /** 标准五子棋棋盘边长（格点数）。 */
    public static final int SIZE = 15;

    /** 连成多少子算胜。 */
    public static final int WIN_LENGTH = 5;

    /** 四个扫描方向：横、竖、主对角、副对角。 */
    private static final int[][] DIRECTIONS = {{1, 0}, {0, 1}, {1, 1}, {1, -1}};

    private final Stone[] cells = new Stone[SIZE * SIZE];

    public Stone get(int col, int row) {
        requireInside(col, row);
        return cells[indexOf(col, row)];
    }

    public boolean isEmpty(int col, int row) {
        return get(col, row) == null;
    }

    public void place(int col, int row, Stone stone) {
        requireInside(col, row);
        if (stone == null) {
            throw new IllegalArgumentException("棋子颜色不能为空");
        }
        int index = indexOf(col, row);
        if (cells[index] != null) {
            throw new IllegalStateException("(" + col + "," + row + ") 已有棋子: " + cells[index]);
        }
        cells[index] = stone;
    }

    public void remove(int col, int row) {
        requireInside(col, row);
        cells[indexOf(col, row)] = null;
    }

    /** 深拷贝格子内容，供后台 AI 在副本上试算，避免与 EDT 上的真实棋盘并发读写。 */
    public Board copy() {
        Board copy = new Board();
        System.arraycopy(cells, 0, copy.cells, 0, cells.length);
        return copy;
    }

    public boolean isInside(int col, int row) {
        return col >= 0 && col < SIZE && row >= 0 && row < SIZE;
    }

    public boolean isFull() {
        for (Stone cell : cells) {
            if (cell == null) {
                return false;
            }
        }
        return true;
    }

    public int stoneCount() {
        int count = 0;
        for (Stone cell : cells) {
            if (cell != null) {
                count++;
            }
        }
        return count;
    }

    /**
     * 若在 (col,row) 落下的这手形成五连，返回该连线上全部同色点（按从一端到另一端排序）；
     * 否则返回空列表。交点为空时同样返回空列表。
     */
    public List<BoardPoint> winningLine(int col, int row) {
        requireInside(col, row);
        Stone stone = cells[indexOf(col, row)];
        if (stone == null) {
            return Collections.emptyList();
        }
        for (int[] direction : DIRECTIONS) {
            List<BoardPoint> line = collectLine(col, row, direction[0], direction[1], stone);
            if (line.size() >= WIN_LENGTH) {
                return line;
            }
        }
        return Collections.emptyList();
    }

    /** 以 (col,row) 为起点沿正负两个方向收集连续同色点，结果按一端到另一端排序。 */
    private List<BoardPoint> collectLine(int col, int row, int stepCol, int stepRow, Stone stone) {
        List<BoardPoint> negative = new ArrayList<>();
        int c = col - stepCol;
        int r = row - stepRow;
        while (isInside(c, r) && cells[indexOf(c, r)] == stone) {
            negative.add(new BoardPoint(c, r));
            c -= stepCol;
            r -= stepRow;
        }

        List<BoardPoint> positive = new ArrayList<>();
        c = col + stepCol;
        r = row + stepRow;
        while (isInside(c, r) && cells[indexOf(c, r)] == stone) {
            positive.add(new BoardPoint(c, r));
            c += stepCol;
            r += stepRow;
        }

        List<BoardPoint> line = new ArrayList<>(negative.size() + positive.size() + 1);
        Collections.reverse(negative);
        line.addAll(negative);
        line.add(new BoardPoint(col, row));
        line.addAll(positive);
        return line;
    }

    private int indexOf(int col, int row) {
        return row * SIZE + col;
    }

    private void requireInside(int col, int row) {
        if (!isInside(col, row)) {
            throw new IllegalArgumentException(
                    "坐标越界: (" + col + "," + row + ")，有效范围 0.." + (SIZE - 1));
        }
    }
}