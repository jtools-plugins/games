package xiangqi.game;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BoardTest {

    @Test
    void 开局摆放正确() {
        Board board = Board.initial();
        assertNull(board.get(4, 4), "开局中央应为空");

        // 黑方底线
        assertPiece(board, 0, 0, PieceType.CHARIOT, Side.BLACK);
        assertPiece(board, 1, 0, PieceType.HORSE, Side.BLACK);
        assertPiece(board, 2, 0, PieceType.ELEPHANT, Side.BLACK);
        assertPiece(board, 3, 0, PieceType.ADVISOR, Side.BLACK);
        assertPiece(board, 4, 0, PieceType.KING, Side.BLACK);
        assertPiece(board, 8, 0, PieceType.CHARIOT, Side.BLACK);

        // 黑炮在行 2 的列 1、7
        assertPiece(board, 1, 2, PieceType.CANNON, Side.BLACK);
        assertPiece(board, 7, 2, PieceType.CANNON, Side.BLACK);

        // 黑卒在行 3 的偶数列
        for (int col = 0; col < 9; col += 2) {
            assertPiece(board, col, 3, PieceType.SOLDIER, Side.BLACK);
        }

        // 红方
        assertPiece(board, 4, 9, PieceType.KING, Side.RED);
        assertPiece(board, 1, 7, PieceType.CANNON, Side.RED);
        assertPiece(board, 7, 7, PieceType.CANNON, Side.RED);
        for (int col = 0; col < 9; col += 2) {
            assertPiece(board, col, 6, PieceType.SOLDIER, Side.RED);
        }
    }

    @Test
    void 开局棋子总数为三十二() {
        Board board = Board.initial();
        int count = 0;
        for (int row = 0; row < Board.ROWS; row++) {
            for (int col = 0; col < Board.COLS; col++) {
                if (!board.isEmpty(col, row)) {
                    count++;
                }
            }
        }
        assertEquals(32, count);
    }

    @Test
    void 炮不在马位而单独占位() {
        // 开局炮应在行 2/7 的列 1、7；马在行 0/9 的列 1、7，两者不冲突
        Board board = Board.initial();
        assertEquals(PieceType.HORSE, board.get(1, 0).type());
        assertEquals(PieceType.CANNON, board.get(1, 2).type());
        assertEquals(PieceType.HORSE, board.get(1, 9).type());
        assertEquals(PieceType.CANNON, board.get(1, 7).type());
    }

    @Test
    void 拷贝与原棋盘互不影响() {
        Board board = Board.initial();
        Board copy = board.copy();
        copy.remove(4, 9);
        assertNotNull(board.get(4, 9));
        assertNull(copy.get(4, 9));
    }

    @Test
    void 找将帅() {
        Board board = Board.initial();
        assertEquals(new Position(4, 9), board.findKing(Side.RED));
        assertEquals(new Position(4, 0), board.findKing(Side.BLACK));
    }

    @Test
    void 九宫与过河判定() {
        assertTrue(new Position(4, 9).inPalace(Side.RED));
        assertTrue(new Position(3, 7).inPalace(Side.RED));
        assertFalse(new Position(2, 9).inPalace(Side.RED), "列 2 在九宫外");
        assertFalse(new Position(4, 6).inPalace(Side.RED), "行 6 在九宫外");
        assertTrue(new Position(4, 0).inPalace(Side.BLACK));

        assertFalse(new Position(4, 5).crossedRiver(Side.RED), "红方未过河");
        assertTrue(new Position(4, 4).crossedRiver(Side.RED), "红方已过河");
        assertFalse(new Position(4, 4).crossedRiver(Side.BLACK));
        assertTrue(new Position(4, 5).crossedRiver(Side.BLACK));
    }

    @Test
    void 中间子数统计() {
        Board board = new Board();
        board.put(0, 0, new Piece(PieceType.CHARIOT, Side.RED));
        board.put(2, 0, new Piece(PieceType.SOLDIER, Side.BLACK));
        board.put(5, 0, new Piece(PieceType.SOLDIER, Side.RED));
        board.put(8, 0, new Piece(PieceType.CHARIOT, Side.BLACK));
        assertEquals(0, board.countBetween(0, 0, 1, 0));
        assertEquals(1, board.countBetween(0, 0, 4, 0));
        assertEquals(2, board.countBetween(0, 0, 8, 0));
    }

    private void assertPiece(Board board, int col, int row, PieceType type, Side side) {
        Piece piece = board.get(col, row);
        assertNotNull(piece, "(" + col + "," + row + ") 应有棋子");
        assertEquals(type, piece.type(), "(" + col + "," + row + ") 兵种不符");
        assertEquals(side, piece.side(), "(" + col + "," + row + ") 所属方不符");
    }
}