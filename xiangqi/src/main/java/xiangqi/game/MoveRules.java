package xiangqi.game;

import java.util.ArrayList;
import java.util.List;

/**
 * 走法生成与合法性判定。全部规则集中在此，逐条可单测。
 *
 * <p>本类只回答「这枚棋子能不能从 A 走到 B」，不判断是否被将军、不判断胜负。</p>
 */
public final class MoveRules {

    private MoveRules() {
    }

    /**
     * 判断 from 上的棋子能否走到 to。
     *
     * <p>返回空字符串表示合法；否则返回不合法原因（直接可用于状态行展示）。</p>
     */
    public static String check(Board board, Position from, Position to) {
        if (!from.isInside() || !to.isInside()) {
            return "坐标越界";
        }
        Piece piece = board.get(from);
        if (piece == null) {
            return "起点没有棋子";
        }
        if (from.equals(to)) {
            return "起点与终点相同";
        }
        Piece target = board.get(to);
        if (target != null && target.side() == piece.side()) {
            return "不能吃自己的棋子";
        }

        switch (piece.type()) {
            case KING:
                return checkKing(board, piece, from, to);
            case ADVISOR:
                return checkAdvisor(piece, from, to);
            case ELEPHANT:
                return checkElephant(board, piece, from, to);
            case HORSE:
                return checkHorse(board, from, to);
            case CHARIOT:
                return checkChariot(board, from, to);
            case CANNON:
                return checkCannon(board, from, to);
            case SOLDIER:
                return checkSoldier(piece, from, to);
            default:
                return "未知兵种";
        }
    }

    /** 生成该方所有合法着法（不校验「走后是否被将军」，那由对局层做）。 */
    public static List<Move> generate(Board board, Side side) {
        List<Move> moves = new ArrayList<>();
        for (int row = 0; row < Board.ROWS; row++) {
            for (int col = 0; col < Board.COLS; col++) {
                Piece piece = board.get(col, row);
                if (piece == null || piece.side() != side) {
                    continue;
                }
                Position from = new Position(col, row);
                for (int toRow = 0; toRow < Board.ROWS; toRow++) {
                    for (int toCol = 0; toCol < Board.COLS; toCol++) {
                        Position to = new Position(toCol, toRow);
                        if (check(board, from, to).isEmpty()) {
                            moves.add(new Move(from, to, piece, board.get(toCol, toRow)));
                        }
                    }
                }
            }
        }
        return moves;
    }

    // ---------------------------------------------------------------- 各兵种

    /** 帅/将：九宫内正交一步；另外「照面」规则在 {@link #checkKingFace} 单独校验。 */
    private static String checkKing(Board board, Piece piece, Position from, Position to) {
        if (!to.inPalace(piece.side())) {
            return "帅/将不能离开九宫";
        }
        int dc = Math.abs(to.col() - from.col());
        int dr = Math.abs(to.row() - from.row());
        if (dc + dr != 1) {
            return "帅/将只能走一步";
        }
        return checkKingFace(board, piece.side(), from, to);
    }

    /**
     * 将帅照面：走子后若两帅同列且中间无子，该着非法。
     *
     * <p>先在副本上试走，再判断，避免改动真实棋盘。</p>
     */
    private static String checkKingFace(Board board, Side side, Position from, Position to) {
        Board probe = board.copy();
        probe.move(from, to);
        Position redKing = probe.findKing(Side.RED);
        Position blackKing = probe.findKing(Side.BLACK);
        if (redKing == null || blackKing == null) {
            return "";
        }
        if (redKing.col() != blackKing.col()) {
            return "";
        }
        int lo = Math.min(redKing.row(), blackKing.row());
        int hi = Math.max(redKing.row(), blackKing.row());
        for (int row = lo + 1; row < hi; row++) {
            if (!probe.isEmpty(redKing.col(), row)) {
                return "";
            }
        }
        return "帅将不能照面";
    }

    /** 仕/士：九宫内斜一步。 */
    private static String checkAdvisor(Piece piece, Position from, Position to) {
        if (!to.inPalace(piece.side())) {
            return "士不能离开九宫";
        }
        int dc = Math.abs(to.col() - from.col());
        int dr = Math.abs(to.row() - from.row());
        if (dc != 1 || dr != 1) {
            return "士只能斜走一步";
        }
        return "";
    }

    /** 相/象：斜走「田」字，象眼被占则不可走，且不能过河。 */
    private static String checkElephant(Board board, Piece piece, Position from, Position to) {
        if (to.crossedRiver(piece.side())) {
            return "相/象不能过河";
        }
        int dc = to.col() - from.col();
        int dr = to.row() - from.row();
        if (Math.abs(dc) != 2 || Math.abs(dr) != 2) {
            return "相/象只能斜走两格";
        }
        int eyeCol = from.col() + dc / 2;
        int eyeRow = from.row() + dr / 2;
        if (!board.isEmpty(eyeCol, eyeRow)) {
            return "象眼被塞住";
        }
        return "";
    }

    /** 马：走「日」字，马腿被占则不可走。 */
    private static String checkHorse(Board board, Position from, Position to) {
        int dc = to.col() - from.col();
        int dr = to.row() - from.row();
        int absC = Math.abs(dc);
        int absR = Math.abs(dr);
        if (!((absC == 1 && absR == 2) || (absC == 2 && absR == 1))) {
            return "马只能走日字";
        }
        int legCol = from.col();
        int legRow = from.row();
        if (absR == 2) {
            legRow += dr / 2;
        } else {
            legCol += dc / 2;
        }
        if (!board.isEmpty(legCol, legRow)) {
            return "马腿被别住";
        }
        return "";
    }

    /** 车：直线任意距离，路径上不能有棋子。 */
    private static String checkChariot(Board board, Position from, Position to) {
        if (from.col() != to.col() && from.row() != to.row()) {
            return "车只能走直线";
        }
        if (board.countBetween(from.col(), from.row(), to.col(), to.row()) > 0) {
            return "车路上有棋子挡住";
        }
        return "";
    }

    /** 炮：移动同车；吃子必须隔恰好一个棋子。 */
    private static String checkCannon(Board board, Position from, Position to) {
        if (from.col() != to.col() && from.row() != to.row()) {
            return "炮只能走直线";
        }
        int between = board.countBetween(from.col(), from.row(), to.col(), to.row());
        boolean capturing = !board.isEmpty(to.col(), to.row());
        if (capturing) {
            return between == 1 ? "" : "炮吃子必须隔一个棋子";
        }
        return between == 0 ? "" : "炮移动路径上不能有棋子";
    }

    /** 兵/卒：未过河只能向前一步；过河后可左右一步；永不后退。 */
    private static String checkSoldier(Piece piece, Position from, Position to) {
        Side side = piece.side();
        int forward = side.forwardRowDelta();
        int dc = to.col() - from.col();
        int dr = to.row() - from.row();

        boolean crossed = from.crossedRiver(side);
        if (dr == forward && dc == 0) {
            return "";
        }
        if (crossed && dr == 0 && Math.abs(dc) == 1) {
            return "";
        }
        if (dr == -forward) {
            return "兵/卒不能后退";
        }
        if (!crossed) {
            return "兵/卒过河前只能向前一步";
        }
        return "兵/卒只能走一步";
    }
}