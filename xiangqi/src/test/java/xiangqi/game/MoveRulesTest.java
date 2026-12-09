package xiangqi.game;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 走法规则逐条验证：马腿、象眼、象不过河、士帅九宫、兵卒过河、炮架、车挡子、帅将照面。
 */
class MoveRulesTest {

    private static boolean ok(Board board, int fromCol, int fromRow, int toCol, int toRow) {
        return MoveRules.check(board, new Position(fromCol, fromRow),
                new Position(toCol, toRow)).isEmpty();
    }

    private static String why(Board board, int fromCol, int fromRow, int toCol, int toRow) {
        return MoveRules.check(board, new Position(fromCol, fromRow),
                new Position(toCol, toRow));
    }

    // ------------------------------------------------------------------ 马

    @Test
    void 马走日字且无阻挡时八个方向均可走() {
        Board board = new Board();
        board.put(4, 4, new Piece(PieceType.HORSE, Side.RED));
        int[][] targets = {{5, 2}, {6, 3}, {6, 5}, {5, 6}, {3, 6}, {2, 5}, {2, 3}, {3, 2}};
        for (int[] t : targets) {
            assertTrue(ok(board, 4, 4, t[0], t[1]), "马应能走到 " + t[0] + "," + t[1]);
        }
    }

    @Test
    void 马腿被别住时该方向不可走() {
        Board board = new Board();
        board.put(4, 4, new Piece(PieceType.HORSE, Side.RED));
        // 别住向上的马腿 (4,3)，则 (3,2) 与 (5,2) 均不可走
        board.put(4, 3, new Piece(PieceType.SOLDIER, Side.BLACK));
        assertFalse(ok(board, 4, 4, 3, 2), "马腿被别，左上应不可走");
        assertFalse(ok(board, 4, 4, 5, 2), "马腿被别，右上应不可走");
        // 其他方向不受影响
        assertTrue(ok(board, 4, 4, 3, 6), "下方不受影响");
        assertTrue(ok(board, 4, 4, 6, 3), "右侧不受影响");
    }

    @Test
    void 马不能走非日字() {
        Board board = new Board();
        board.put(4, 4, new Piece(PieceType.HORSE, Side.RED));
        assertFalse(ok(board, 4, 4, 4, 6));
        assertFalse(ok(board, 4, 4, 6, 6));
        assertFalse(ok(board, 4, 4, 4, 5));
    }

    // ------------------------------------------------------------------ 象

    @Test
    void 象走田字且象眼被塞时不可走() {
        Board board = new Board();
        board.put(4, 9, new Piece(PieceType.ELEPHANT, Side.RED));
        assertTrue(ok(board, 4, 9, 2, 7));
        assertTrue(ok(board, 4, 9, 6, 7));

        board.put(3, 8, new Piece(PieceType.SOLDIER, Side.RED));
        assertFalse(ok(board, 4, 9, 2, 7), "象眼被塞，应不可走");
        assertTrue(ok(board, 4, 9, 6, 7), "另一方向不受影响");
    }

    @Test
    void 象不能过河() {
        Board board = new Board();
        board.put(4, 5, new Piece(PieceType.ELEPHANT, Side.RED));
        assertFalse(ok(board, 4, 5, 2, 3), "红象不能过河");
        assertTrue(ok(board, 4, 5, 2, 7), "回本方河界内可以");
    }

    // ------------------------------------------------------------------ 士

    @Test
    void 士只能九宫内斜走一步() {
        Board board = new Board();
        board.put(4, 8, new Piece(PieceType.ADVISOR, Side.RED));
        assertTrue(ok(board, 4, 8, 3, 9));
        assertTrue(ok(board, 4, 8, 5, 7));
        assertFalse(ok(board, 4, 8, 4, 7), "士不能直走");
        assertFalse(ok(board, 4, 8, 2, 6), "士不能出九宫");
    }

    // ------------------------------------------------------------------ 帅

    @Test
    void 帅只能在九宫内走一步() {
        Board board = new Board();
        board.put(4, 9, new Piece(PieceType.KING, Side.RED));
        assertTrue(ok(board, 4, 9, 4, 8));
        assertTrue(ok(board, 4, 9, 3, 9));
        assertFalse(ok(board, 4, 9, 4, 7), "帅不能走两步");
        assertFalse(ok(board, 4, 9, 2, 9), "帅不能出九宫");
        assertFalse(ok(board, 4, 9, 4, 10), "越界");
    }

    @Test
    void 帅将同列无子时该着非法() {
        Board board = new Board();
        board.put(4, 9, new Piece(PieceType.KING, Side.RED));
        board.put(4, 0, new Piece(PieceType.KING, Side.BLACK));
        // 红帅移到 (4,8) 仍与黑将同列且中间无子 → 非法（照面）
        assertFalse(ok(board, 4, 9, 4, 8), "同列无遮挡，帅将照面应非法");
        assertEquals("帅将不能照面", why(board, 4, 9, 4, 8));
    }

    @Test
    void 帅将同列但有子隔断时合法() {
        Board board = new Board();
        board.put(4, 9, new Piece(PieceType.KING, Side.RED));
        board.put(4, 0, new Piece(PieceType.KING, Side.BLACK));
        board.put(4, 5, new Piece(PieceType.SOLDIER, Side.BLACK));
        assertTrue(ok(board, 4, 9, 4, 8), "有子隔断时可以移动");
    }

    // ------------------------------------------------------------------ 车

    @Test
    void 车走直线且路径不能有子() {
        Board board = new Board();
        board.put(0, 0, new Piece(PieceType.CHARIOT, Side.RED));
        assertTrue(ok(board, 0, 0, 0, 5));
        assertFalse(ok(board, 0, 0, 5, 5), "车不能斜走");

        board.put(0, 3, new Piece(PieceType.SOLDIER, Side.BLACK));
        assertFalse(ok(board, 0, 0, 0, 5), "路径被挡");
        assertTrue(ok(board, 0, 0, 0, 3), "可以吃掉挡路的子");
        assertFalse(ok(board, 0, 0, 0, 9), "更远处不可越过");
    }

    // ------------------------------------------------------------------ 炮

    @Test
    void 炮移动时路径必须无子() {
        Board board = new Board();
        board.put(1, 2, new Piece(PieceType.CANNON, Side.RED));
        assertTrue(ok(board, 1, 2, 1, 9));
        board.put(1, 6, new Piece(PieceType.SOLDIER, Side.RED));
        assertFalse(ok(board, 1, 2, 1, 9), "炮移动路径上有子");
    }

    @Test
    void 炮吃子必须隔恰好一个炮架() {
        Board board = new Board();
        board.put(1, 2, new Piece(PieceType.CANNON, Side.RED));
        board.put(1, 9, new Piece(PieceType.CHARIOT, Side.BLACK));
        assertFalse(ok(board, 1, 2, 1, 9), "无炮架不能吃");

        board.put(1, 5, new Piece(PieceType.SOLDIER, Side.RED));
        assertTrue(ok(board, 1, 2, 1, 9), "恰一炮架可以吃");

        board.put(1, 3, new Piece(PieceType.SOLDIER, Side.RED));
        assertFalse(ok(board, 1, 2, 1, 9), "两炮架不能吃");
    }

    // ------------------------------------------------------------------ 兵

    @Test
    void 红兵过河前只能前进() {
        Board board = new Board();
        board.put(4, 6, new Piece(PieceType.SOLDIER, Side.RED));
        assertTrue(ok(board, 4, 6, 4, 5), "红兵前进（行号减小）");
        assertFalse(ok(board, 4, 6, 4, 7), "红兵不能后退");
        assertFalse(ok(board, 4, 6, 5, 6), "过河前不能横走");
    }

    @Test
    void 红兵过河后可横走但仍不能后退() {
        Board board = new Board();
        board.put(4, 4, new Piece(PieceType.SOLDIER, Side.RED));
        assertTrue(ok(board, 4, 4, 4, 3), "继续前进");
        assertTrue(ok(board, 4, 4, 3, 4), "过河后左横走");
        assertTrue(ok(board, 4, 4, 5, 4), "过河后右横走");
        assertFalse(ok(board, 4, 4, 4, 5), "仍不能后退");
        assertFalse(ok(board, 4, 4, 3, 3), "不能斜走");
    }

    @Test
    void 黑卒方向与红兵相反() {
        Board board = new Board();
        board.put(4, 3, new Piece(PieceType.SOLDIER, Side.BLACK));
        assertTrue(ok(board, 4, 3, 4, 4), "黑卒前进（行号增大）");
        assertFalse(ok(board, 4, 3, 4, 2), "黑卒不能后退");

        board.put(4, 6, new Piece(PieceType.SOLDIER, Side.BLACK));
        assertTrue(ok(board, 4, 6, 3, 6), "过河黑卒可横走");
    }

    // ------------------------------------------------------------------ 通用

    @Test
    void 不能吃自己的棋子() {
        Board board = new Board();
        board.put(4, 4, new Piece(PieceType.CHARIOT, Side.RED));
        board.put(4, 7, new Piece(PieceType.SOLDIER, Side.RED));
        assertFalse(ok(board, 4, 4, 4, 7));
    }

    @Test
    void 可以吃对方棋子() {
        Board board = new Board();
        board.put(4, 4, new Piece(PieceType.CHARIOT, Side.RED));
        board.put(4, 7, new Piece(PieceType.SOLDIER, Side.BLACK));
        assertTrue(ok(board, 4, 4, 4, 7));
    }

    @Test
    void 起点终点相同时非法() {
        Board board = new Board();
        board.put(4, 4, new Piece(PieceType.CHARIOT, Side.RED));
        assertFalse(ok(board, 4, 4, 4, 4));
    }

    @Test
    void 起点为空时非法() {
        Board board = new Board();
        assertFalse(ok(board, 4, 4, 4, 5));
        assertEquals("起点没有棋子", why(board, 4, 4, 4, 5));
    }

    @Test
    void 越界坐标非法() {
        Board board = new Board();
        board.put(0, 0, new Piece(PieceType.CHARIOT, Side.RED));
        assertFalse(ok(board, 0, 0, -1, 0));
        assertFalse(ok(board, 0, 0, 0, 10));
    }

    // ------------------------------------------------------------------ 生成

    @Test
    void 开局红方合法着法是四十四个() {
        // 标准中国象棋开局，红方合法着法数为 44
        int count = MoveRules.generate(Board.initial(), Side.RED).size();
        assertEquals(44, count, "开局红方应有 44 种规则走法");
    }
}