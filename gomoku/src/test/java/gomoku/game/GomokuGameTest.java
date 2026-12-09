package gomoku.game;

import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GomokuGameTest {

    @Test
    void 黑先行且轮次交替() {
        GomokuGame game = new GomokuGame();
        assertSame(Stone.BLACK, game.turn());
        game.play(7, 7);
        assertSame(Stone.WHITE, game.turn());
        game.play(8, 8);
        assertSame(Stone.BLACK, game.turn());
        assertEquals(2, game.moveCount());
    }

    @Test
    void 五连获胜并给完整连线() {
        GomokuGame game = new GomokuGame();
        // 黑：(7,7)(8,7)(9,7)(10,7)(11,7)，白在别处应付
        game.play(7, 7);
        game.play(0, 0);
        game.play(8, 7);
        game.play(0, 1);
        game.play(9, 7);
        game.play(0, 2);
        game.play(10, 7);
        game.play(0, 3);
        GameResult result = game.play(11, 7);

        assertTrue(result.isWin());
        assertSame(Stone.BLACK, result.winner());
        assertEquals(5, result.winningLine().size());
        assertTrue(game.isOver());
        assertTrue(result.describe().contains("黑棋"));
    }

    @Test
    void 对局结束后不能再落子() {
        GomokuGame game = new GomokuGame();
        for (int col = 0; col < 5; col++) {
            game.play(col, 0);
            if (col < 4) {
                game.play(col, 1);
            }
        }
        assertTrue(game.isOver());
        assertThrows(IllegalStateException.class, () -> game.play(10, 10));
    }

    @Test
    void 已有棋子处落子被拒绝且不改变状态() {
        GomokuGame game = new GomokuGame();
        game.play(3, 3);
        assertThrows(IllegalStateException.class, () -> game.play(3, 3));
        assertEquals(1, game.moveCount());
        assertSame(Stone.WHITE, game.turn());
    }

    @Test
    void 坐标越界被拒绝() {
        GomokuGame game = new GomokuGame();
        assertThrows(IllegalArgumentException.class, () -> game.play(-1, 0));
        assertThrows(IllegalArgumentException.class, () -> game.play(0, 15));
        assertEquals(0, game.moveCount());
    }

    @Test
    void 悔棋恢复落子方并清掉棋子() {
        GomokuGame game = new GomokuGame();
        game.play(7, 7);
        game.play(8, 8);
        Optional<BoardPoint> undone = game.undo();

        assertTrue(undone.isPresent());
        assertEquals(new BoardPoint(8, 8), undone.get());
        assertTrue(game.board().isEmpty(8, 8));
        assertSame(Stone.WHITE, game.turn());
        assertEquals(1, game.moveCount());
    }

    @Test
    void 悔棋回到空盘时黑棋重新先行() {
        GomokuGame game = new GomokuGame();
        game.play(7, 7);
        game.undo();
        assertSame(Stone.BLACK, game.turn());
        assertEquals(0, game.moveCount());
    }

    @Test
    void 空盘悔棋返回空() {
        assertFalse(new GomokuGame().undo().isPresent());
    }

    @Test
    void 悔棋可撤销已结束的对局() {
        GomokuGame game = new GomokuGame();
        for (int col = 0; col < 5; col++) {
            game.play(col, 0);
            if (col < 4) {
                game.play(col, 1);
            }
        }
        assertTrue(game.isOver());
        game.undo();
        assertFalse(game.isOver());
        assertTrue(game.result().winningLine().isEmpty());
    }

    @Test
    void 重开清空所有棋子与历史() {
        GomokuGame game = new GomokuGame();
        game.play(7, 7);
        game.play(8, 8);
        game.reset();

        assertEquals(0, game.moveCount());
        assertEquals(0, game.board().stoneCount());
        assertSame(Stone.BLACK, game.turn());
        assertFalse(game.isOver());
        assertTrue(game.board().isEmpty(7, 7));
        assertTrue(game.board().isEmpty(8, 8));
    }

    @Test
    void 满盘无五连时判平局() {
        GomokuGame game = new GomokuGame();
        // 染色规则：((col + 2*row) % 4) < 2 为黑。四个方向上同色段最长都是 2，
        // 所以无论按什么顺序落子都不可能出现五连；黑格 113、白格 112 正好匹配黑先行。
        java.util.List<BoardPoint> blackCells = new java.util.ArrayList<>();
        java.util.List<BoardPoint> whiteCells = new java.util.ArrayList<>();
        for (int row = 0; row < Board.SIZE; row++) {
            for (int col = 0; col < Board.SIZE; col++) {
                boolean isBlack = ((col + 2 * row) % 4) < 2;
                if (isBlack) {
                    blackCells.add(new BoardPoint(col, row));
                } else {
                    whiteCells.add(new BoardPoint(col, row));
                }
            }
        }
        assertEquals(113, blackCells.size());
        assertEquals(112, whiteCells.size());

        GameResult last = null;
        for (int i = 0; i < whiteCells.size(); i++) {
            BoardPoint black = blackCells.get(i);
            last = game.play(black.col(), black.row());
            assertFalse(last.isOver(), "黑方第 " + (i + 1) + " 手不应结束对局: " + last.describe());

            BoardPoint white = whiteCells.get(i);
            last = game.play(white.col(), white.row());
            assertFalse(last.isOver(), "白方第 " + (i + 1) + " 手不应结束对局: " + last.describe());
        }
        BoardPoint finalBlack = blackCells.get(blackCells.size() - 1);
        last = game.play(finalBlack.col(), finalBlack.row());

        assertNotNull(last);
        assertTrue(last.isOver());
        assertEquals(GameResult.Outcome.DRAW, last.outcome(), "实际结果: " + last.describe());
        assertTrue(game.board().isFull());
        assertEquals(225, game.moveCount());
        assertTrue(last.describe().contains("平局"));
    }
}