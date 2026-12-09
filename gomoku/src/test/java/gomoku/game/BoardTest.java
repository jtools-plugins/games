package gomoku.game;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BoardTest {

    @Test
    void 新棋盘全空且尺寸为15() {
        Board board = new Board();
        assertEquals(15, Board.SIZE);
        assertEquals(0, board.stoneCount());
        assertFalse(board.isFull());
        for (int col = 0; col < Board.SIZE; col++) {
            for (int row = 0; row < Board.SIZE; row++) {
                assertTrue(board.isEmpty(col, row));
            }
        }
    }

    @Test
    void 同一格不能重复落子() {
        Board board = new Board();
        board.place(7, 7, Stone.BLACK);
        assertEquals(Stone.BLACK, board.get(7, 7));
        assertThrows(IllegalStateException.class, () -> board.place(7, 7, Stone.WHITE));
    }

    @Test
    void 越界坐标被拒绝() {
        Board board = new Board();
        assertThrows(IllegalArgumentException.class, () -> board.get(-1, 0));
        assertThrows(IllegalArgumentException.class, () -> board.get(0, 15));
        assertThrows(IllegalArgumentException.class, () -> board.place(15, 15, Stone.BLACK));
    }

    @Test
    void 横向五连可识别并返回完整连线() {
        Board board = new Board();
        for (int col = 3; col <= 7; col++) {
            board.place(col, 5, Stone.BLACK);
        }
        List<BoardPoint> line = board.winningLine(5, 5);
        assertEquals(5, line.size());
        assertEquals(new BoardPoint(3, 5), line.get(0));
        assertEquals(new BoardPoint(7, 5), line.get(4));
    }

    @Test
    void 竖向与两个对角线方向均可识别() {
        // 每项：横步长、纵步长、起点。起点保证 5 子全部落在盘内。
        int[][] cases = {{0, 1, 4, 4}, {1, 1, 4, 4}, {1, -1, 4, 8}};
        for (int[] c : cases) {
            Board board = new Board();
            int stepCol = c[0];
            int stepRow = c[1];
            int startCol = c[2];
            int startRow = c[3];
            for (int i = 0; i < 5; i++) {
                int col = startCol + i * stepCol;
                int row = startRow + i * stepRow;
                assertTrue(board.isInside(col, row), "用例起点越界: " + col + "," + row);
                board.place(col, row, Stone.WHITE);
            }
            int lastCol = startCol + 4 * stepCol;
            int lastRow = startRow + 4 * stepRow;
            assertEquals(5, board.winningLine(lastCol, lastRow).size(),
                    "方向 " + stepCol + "," + stepRow + " 应识别五连");
        }
    }

    @Test
    void 四连不算胜() {
        Board board = new Board();
        for (int col = 0; col < 4; col++) {
            board.place(col, 0, Stone.BLACK);
        }
        assertTrue(board.winningLine(3, 0).isEmpty());
    }

    @Test
    void 被对方棋子隔断不算连() {
        Board board = new Board();
        board.place(0, 0, Stone.BLACK);
        board.place(1, 0, Stone.BLACK);
        board.place(2, 0, Stone.WHITE);
        board.place(3, 0, Stone.BLACK);
        board.place(4, 0, Stone.BLACK);
        assertTrue(board.winningLine(1, 0).isEmpty());
        assertTrue(board.winningLine(3, 0).isEmpty());
    }

    @Test
    void 超过五子返回整条连线() {
        Board board = new Board();
        for (int col = 0; col < 6; col++) {
            board.place(col, 9, Stone.BLACK);
        }
        assertEquals(6, board.winningLine(2, 9).size());
    }

    @Test
    void 拷贝与原棋盘互不影响() {
        Board board = new Board();
        board.place(7, 7, Stone.BLACK);
        Board copy = board.copy();
        copy.place(8, 8, Stone.WHITE);
        assertTrue(board.isEmpty(8, 8));
        assertEquals(Stone.BLACK, copy.get(7, 7));
    }

    @Test
    void 满盘判定() {
        Board board = new Board();
        for (int col = 0; col < Board.SIZE; col++) {
            for (int row = 0; row < Board.SIZE; row++) {
                board.place(col, row, Stone.BLACK);
            }
        }
        assertTrue(board.isFull());
        assertEquals(225, board.stoneCount());
    }

    @Test
    void 空格查询连线返回空() {
        Board board = new Board();
        assertTrue(board.winningLine(0, 0).isEmpty());
        assertNull(board.get(0, 0));
    }
}