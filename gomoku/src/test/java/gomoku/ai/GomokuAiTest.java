package gomoku.ai;

import gomoku.game.Board;
import gomoku.game.BoardPoint;
import gomoku.game.Stone;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GomokuAiTest {

    private final GomokuAi ai = new GomokuAi(new Random(20240101L));

    @Test
    void 空盘落在天元() {
        BoardPoint move = ai.chooseMove(new Board(), Stone.BLACK, Difficulty.NORMAL);
        assertEquals(Board.SIZE / 2, move.col());
        assertEquals(Board.SIZE / 2, move.row());
    }

    @Test
    void 能直接五连时立刻成五() {
        Board board = new Board();
        for (int col = 3; col <= 6; col++) {
            board.place(col, 7, Stone.WHITE);
        }
        BoardPoint move = ai.chooseMove(board, Stone.WHITE, Difficulty.HARD);
        // 两端任一补上都成五连
        assertTrue(move.equals(new BoardPoint(2, 7)) || move.equals(new BoardPoint(7, 7)),
                "应补成五连，实际选择 " + move);
    }

    @Test
    void 优先选择能赢的一手而不是防守() {
        Board board = new Board();
        // 自己有活四
        for (int col = 3; col <= 6; col++) {
            board.place(col, 7, Stone.WHITE);
        }
        // 对手也有活四
        for (int col = 3; col <= 6; col++) {
            board.place(col, 9, Stone.BLACK);
        }
        BoardPoint move = ai.chooseMove(board, Stone.WHITE, Difficulty.HARD);
        assertEquals(7, move.row(), "应优先自己成五，实际 " + move);
    }

    @Test
    void 对手活四时必须封堵() {
        Board board = new Board();
        for (int col = 4; col <= 7; col++) {
            board.place(col, 5, Stone.BLACK);
        }
        board.place(0, 0, Stone.WHITE);
        BoardPoint move = ai.chooseMove(board, Stone.WHITE, Difficulty.HARD);
        assertTrue(move.equals(new BoardPoint(3, 5)) || move.equals(new BoardPoint(8, 5)),
                "应封堵对手四连的一端，实际选择 " + move);
    }

    @Test
    void 落点必须是空位() {
        Board board = new Board();
        board.place(7, 7, Stone.BLACK);
        board.place(8, 8, Stone.WHITE);
        BoardPoint move = ai.chooseMove(board, Stone.BLACK, Difficulty.HARD);
        assertTrue(board.isEmpty(move.col(), move.row()));
    }

    @Test
    void 落点必定在已有棋子附近() {
        Board board = new Board();
        board.place(0, 0, Stone.BLACK);
        BoardPoint move = ai.chooseMove(board, Stone.WHITE, Difficulty.HARD);
        assertTrue(Math.abs(move.col() - 0) <= 2 && Math.abs(move.row() - 0) <= 2,
                "应在 (0,0) 附近落子，实际 " + move);
    }

    @Test
    void 拒绝空参数() {
        GomokuAi engine = new GomokuAi();
        assertThrows(IllegalArgumentException.class,
                () -> engine.chooseMove(null, Stone.BLACK, Difficulty.EASY));
        assertThrows(IllegalArgumentException.class,
                () -> engine.chooseMove(new Board(), null, Difficulty.EASY));
        assertThrows(IllegalArgumentException.class,
                () -> engine.chooseMove(new Board(), Stone.BLACK, null));
        assertThrows(IllegalArgumentException.class, () -> new GomokuAi(null));
    }

    @Test
    void 满盘无空位时报错() {
        Board board = new Board();
        for (int col = 0; col < Board.SIZE; col++) {
            for (int row = 0; row < Board.SIZE; row++) {
                board.place(col, row, (col + row) % 2 == 0 ? Stone.BLACK : Stone.WHITE);
            }
        }
        assertThrows(IllegalStateException.class,
                () -> ai.chooseMove(board, Stone.BLACK, Difficulty.HARD));
    }

    @Test
    void 简单难度有随机性且始终合法() {
        Set<BoardPoint> distinct = new HashSet<>();
        GomokuAi randomAi = new GomokuAi(new Random(7L));
        for (int i = 0; i < 40; i++) {
            Board board = new Board();
            board.place(7, 7, Stone.BLACK);
            board.place(7, 8, Stone.WHITE);
            BoardPoint move = randomAi.chooseMove(board, Stone.BLACK, Difficulty.EASY);
            assertNotNull(move);
            assertTrue(board.isEmpty(move.col(), move.row()));
            distinct.add(move);
        }
        assertTrue(distinct.size() > 1, "简单难度应在候选池内产生不同选择，实际只有 " + distinct);
    }

    @Test
    void 困难难度在同一局面下选择稳定() {
        Board board = new Board();
        board.place(7, 7, Stone.BLACK);
        board.place(8, 8, Stone.WHITE);
        BoardPoint first = ai.chooseMove(board, Stone.BLACK, Difficulty.HARD);
        for (int i = 0; i < 10; i++) {
            assertEquals(first, ai.chooseMove(board, Stone.BLACK, Difficulty.HARD));
        }
        assertNotEquals(null, first);
    }

    @Test
    void 电脑能撑满一盘对局并产生合法终局() {
        Board board = new Board();
        Stone turn = Stone.BLACK;
        GomokuAi engine = new GomokuAi(new Random(99L));
        int guard = 0;
        while (!board.isFull() && guard++ < Board.SIZE * Board.SIZE) {
            BoardPoint move;
            try {
                move = engine.chooseMove(board, turn, Difficulty.HARD);
            } catch (IllegalStateException e) {
                break;
            }
            if (!board.isEmpty(move.col(), move.row())) {
                throw new AssertionError("AI 选择了已占用点: " + move);
            }
            board.place(move.col(), move.row(), turn);
            if (board.winningLine(move.col(), move.row()).size() >= Board.WIN_LENGTH) {
                break;
            }
            turn = turn.opposite();
        }
        assertTrue(board.stoneCount() > 4, "对局应真实推进，实际只落了 " + board.stoneCount() + " 子");
    }
}