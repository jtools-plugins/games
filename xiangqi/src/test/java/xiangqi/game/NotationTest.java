package xiangqi.game;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * 中国式记谱（纵线记法）逐条验证。
 *
 * <p>规则：红方从右往左 1..9，黑方从左往右 1..9；红「进」为行号减小，黑「进」为行号增大；
 * 直线子进退写「走几格」，斜线子写「目标纵线」；同线同兵种用「前/后」区分。</p>
 */
class NotationTest {

    @Test
    void 纵线编号红方从右往左() {
        assertEquals(1, Notation.fileNumber(8, Side.RED));
        assertEquals(5, Notation.fileNumber(4, Side.RED));
        assertEquals(9, Notation.fileNumber(0, Side.RED));
    }

    @Test
    void 纵线编号黑方从左往右() {
        assertEquals(1, Notation.fileNumber(0, Side.BLACK));
        assertEquals(5, Notation.fileNumber(4, Side.BLACK));
        assertEquals(9, Notation.fileNumber(8, Side.BLACK));
    }

    @Test
    void 纵线号可反算回列号() {
        for (int col = 0; col < 9; col++) {
            int file = Notation.fileNumber(col, Side.RED);
            assertEquals(col, Notation.columnOf(file, Side.RED));
        }
        for (int col = 0; col < 9; col++) {
            int file = Notation.fileNumber(col, Side.BLACK);
            assertEquals(col, Notation.columnOf(file, Side.BLACK));
        }
    }

    @Test
    void 开局炮二平五() {
        // 红炮在 (7,7) 即纵线 2；平移到 (4,7) 即纵线 5
        Board board = Board.initial();
        Piece cannon = board.get(7, 7);
        Move move = new Move(new Position(7, 7), new Position(4, 7), cannon, null);
        assertEquals("炮二平五", Notation.format(board, move));
    }

    @Test
    void 马二进三() {
        // 红马在 (1,9) 纵线 8？不对：红马在列 1 → 纵线 8；列 7 → 纵线 2
        Board board = Board.initial();
        Piece horse = board.get(7, 9);
        Move move = new Move(new Position(7, 9), new Position(6, 7), horse, null);
        assertEquals("马二进三", Notation.format(board, move));
    }

    @Test
    void 车九平八() {
        Board board = Board.initial();
        Piece chariot = board.get(0, 9);
        Move move = new Move(new Position(0, 9), new Position(1, 9), chariot, null);
        assertEquals("车九平八", Notation.format(board, move));
    }

    @Test
    void 兵三进一() {
        Board board = Board.initial();
        Piece soldier = board.get(6, 6);
        Move move = new Move(new Position(6, 6), new Position(6, 5), soldier, null);
        assertEquals("兵三进一", Notation.format(board, move));
    }

    @Test
    void 黑方进写作进且行号增大() {
        Board board = Board.initial();
        Piece soldier = board.get(6, 3);
        Move move = new Move(new Position(6, 3), new Position(6, 4), soldier, null);
        // 黑卒在列 6 → 纵线 7
        assertEquals("卒七进一", Notation.format(board, move));
    }

    @Test
    void 同线双车用前后区分() {
        Board board = new Board();
        board.put(0, 9, new Piece(PieceType.CHARIOT, Side.RED));
        board.put(0, 5, new Piece(PieceType.CHARIOT, Side.RED));
        // 红方「前」= 更靠近对方 = 行号更小，即 (0,5) 是前车
        Move front = new Move(new Position(0, 5), new Position(2, 5), board.get(0, 5), null);
        assertEquals("前车平七", Notation.format(board, front));

        Move back = new Move(new Position(0, 9), new Position(2, 9), board.get(0, 9), null);
        assertEquals("后车平七", Notation.format(board, back));
    }

    @Test
    void 同线三子用前中后区分() {
        Board board = new Board();
        board.put(0, 9, new Piece(PieceType.CHARIOT, Side.RED));
        board.put(0, 6, new Piece(PieceType.CHARIOT, Side.RED));
        board.put(0, 3, new Piece(PieceType.CHARIOT, Side.RED));
        Move front = new Move(new Position(0, 3), new Position(2, 3), board.get(0, 3), null);
        assertEquals("前车平七", Notation.format(board, front));
        Move middle = new Move(new Position(0, 6), new Position(2, 6), board.get(0, 6), null);
        assertEquals("中车平七", Notation.format(board, middle));
        Move back = new Move(new Position(0, 9), new Position(2, 9), board.get(0, 9), null);
        assertEquals("后车平七", Notation.format(board, back));
    }

    @Test
    void 同线超过三子时报错而不是给出错记谱() {
        Board board = new Board();
        for (int row : new int[]{9, 7, 5, 3}) {
            board.put(0, row, new Piece(PieceType.CHARIOT, Side.RED));
        }
        Move move = new Move(new Position(0, 3), new Position(2, 3), board.get(0, 3), null);
        assertThrows(IllegalStateException.class, () -> Notation.format(board, move));
    }
}