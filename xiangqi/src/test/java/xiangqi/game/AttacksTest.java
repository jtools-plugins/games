package xiangqi.game;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AttacksTest {

    @Test
    void 车正照将判定为被将军() {
        Board board = new Board();
        board.put(4, 9, new Piece(PieceType.KING, Side.RED));
        board.put(4, 0, new Piece(PieceType.CHARIOT, Side.BLACK));
        assertTrue(Attacks.inCheck(board, Side.RED), "黑车正照红帅，应判将军");
        assertFalse(Attacks.inCheck(board, Side.BLACK), "黑方未被将军");
    }

    @Test
    void 车照将被中间棋子挡住则不算将军() {
        Board board = new Board();
        board.put(4, 9, new Piece(PieceType.KING, Side.RED));
        board.put(4, 0, new Piece(PieceType.CHARIOT, Side.BLACK));
        board.put(4, 5, new Piece(PieceType.SOLDIER, Side.RED));
        assertFalse(Attacks.inCheck(board, Side.RED), "有子阻挡，不算将军");
    }

    @Test
    void 马与炮都能构成将军() {
        Board board = new Board();
        board.put(4, 9, new Piece(PieceType.KING, Side.RED));
        board.put(3, 7, new Piece(PieceType.HORSE, Side.BLACK));
        assertTrue(Attacks.inCheck(board, Side.RED), "马应能将军");

        Board board2 = new Board();
        board2.put(4, 9, new Piece(PieceType.KING, Side.RED));
        board2.put(4, 0, new Piece(PieceType.CANNON, Side.BLACK));
        board2.put(4, 5, new Piece(PieceType.SOLDIER, Side.BLACK));
        assertTrue(Attacks.inCheck(board2, Side.RED), "炮隔一子应能将军");
    }

    @Test
    void 帅将照面视为将军() {
        Board board = new Board();
        board.put(4, 9, new Piece(PieceType.KING, Side.RED));
        board.put(4, 0, new Piece(PieceType.KING, Side.BLACK));
        assertTrue(Attacks.inCheck(board, Side.RED), "同列无子，应判将军");
        assertTrue(Attacks.inCheck(board, Side.BLACK), "双方都被照面");
    }

    @Test
    void 不能走出让自己被将军的着法() {
        Board board = new Board();
        board.put(4, 9, new Piece(PieceType.KING, Side.RED));
        board.put(4, 0, new Piece(PieceType.CHARIOT, Side.BLACK));
        board.put(0, 9, new Piece(PieceType.CHARIOT, Side.RED));
        // 红车在 (0,9)，若它移到 (4,9) 之外的位置不影响；这里改测「挪开挡子导致照将」
        Board board2 = new Board();
        board2.put(4, 9, new Piece(PieceType.KING, Side.RED));
        board2.put(4, 0, new Piece(PieceType.CHARIOT, Side.BLACK));
        board2.put(4, 5, new Piece(PieceType.SOLDIER, Side.RED));
        Move blocking = new Move(new Position(4, 5), new Position(3, 5),
                new Piece(PieceType.SOLDIER, Side.RED), null);
        assertTrue(Attacks.isLegal(board2, blocking) == false,
                "移开唯一挡子会导致自己被杀，应判非法");
    }

    @Test
    void 被将军时只有解将着法合法() {
        Board board = new Board();
        board.put(4, 9, new Piece(PieceType.KING, Side.RED));
        board.put(4, 0, new Piece(PieceType.CHARIOT, Side.BLACK));
        board.put(0, 9, new Piece(PieceType.CHARIOT, Side.RED));

        assertTrue(Attacks.inCheck(board, Side.RED));
        List<Move> legal = Attacks.legalMoves(board, Side.RED);
        assertFalse(legal.isEmpty(), "应有解将着法");
        for (Move move : legal) {
            Board probe = board.copy();
            probe.move(move.from(), move.to());
            assertFalse(Attacks.inCheck(probe, Side.RED),
                    "合法着法走完后不能仍被将军: " + move);
        }
    }

    @Test
    void 被将军时所有走法都必须解将() {
        Board board = new Board();
        board.put(4, 9, new Piece(PieceType.KING, Side.RED));
        board.put(4, 0, new Piece(PieceType.CHARIOT, Side.BLACK));
        // 红方有一个无关的车，它挪动不能解将
        board.put(0, 0, new Piece(PieceType.CHARIOT, Side.RED));
        List<Move> legal = Attacks.legalMoves(board, Side.RED);
        for (Move move : legal) {
            Board probe = board.copy();
            probe.move(move.from(), move.to());
            assertFalse(Attacks.inCheck(probe, Side.RED), "不允许留在被将状态: " + move);
        }
    }

    @Test
    void 开局双方均有合法着法且不被将军() {
        Board board = Board.initial();
        assertFalse(Attacks.inCheck(board, Side.RED));
        assertFalse(Attacks.inCheck(board, Side.BLACK));
        assertEquals(44, Attacks.legalMoves(board, Side.RED).size());
        assertEquals(44, Attacks.legalMoves(board, Side.BLACK).size());
    }
}