package xiangqi.game;

import java.util.ArrayList;
import java.util.List;

/**
 * 局面校验：将军判定与合法着法筛选。
 *
 * <p>合法着法的定义是「走完这步后自己的将/帅不被将军」——
 * 顺带覆盖了「帅将照面」与「不能送将」两条。这是所有博弈逻辑的地基。</p>
 */
public final class Attacks {

    private Attacks() {
    }

    /**
     * (col,row) 是否正被 by 方攻击。
     *
     * <p>不要求该方一定有将/帅在场，便于测试构造的局部局面。</p>
     */
    public static boolean isAttacked(Board board, int col, int row, Side by) {
        Position target = new Position(col, row);
        for (int fromRow = 0; fromRow < Board.ROWS; fromRow++) {
            for (int fromCol = 0; fromCol < Board.COLS; fromCol++) {
                Piece piece = board.get(fromCol, fromRow);
                if (piece == null || piece.side() != by) {
                    continue;
                }
                Position from = new Position(fromCol, fromRow);
                if (canAttack(board, from, target)) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * from 上的棋子是否能吃到 to（含将帅直接照面视为攻击）。
     *
     * <p>不能直接用 {@link MoveRules#check}：那会因「不能吃自己的棋子」而拒绝;
     * 这里的目标点可能是空格（例如判断某格是否处于车/炮的攻击线上）。</p>
     */
    private static boolean canAttack(Board board, Position from, Position to) {
        Piece piece = board.get(from);
        if (piece == null) {
            return false;
        }
        Piece atTarget = board.get(to);
        if (atTarget != null && atTarget.side() == piece.side()) {
            return false;
        }
        if (piece.type() == PieceType.KING) {
            // 将帅攻击：正交一步，或同列无阻挡（照面）
            int dc = Math.abs(to.col() - from.col());
            int dr = Math.abs(to.row() - from.row());
            if (dc + dr == 1) {
                return true;
            }
            if (dc == 0 && board.countBetween(from.col(), from.row(), to.col(), to.row()) == 0) {
                return true;
            }
            return false;
        }
        if (piece.type() == PieceType.CANNON) {
            // 炮攻击：同线且中间恰一子
            if (from.col() != to.col() && from.row() != to.row()) {
                return false;
            }
            return board.countBetween(from.col(), from.row(), to.col(), to.row()) == 1;
        }
        return MoveRules.check(board, from, to).isEmpty();
    }

    /** 指定方是否正被将军。 */
    public static boolean inCheck(Board board, Side side) {
        Position king = board.findKing(side);
        if (king == null) {
            return false;
        }
        return isAttacked(board, king.col(), king.row(), side.opposite());
    }

    /**
     * 指定方所有「走完自己不被将军」的合法着法。
     *
     * <p>在同一条路线上逐个试走，靠副本避免污染原棋盘。</p>
     */
    public static List<Move> legalMoves(Board board, Side side) {
        List<Move> result = new ArrayList<>();
        for (Move move : MoveRules.generate(board, side)) {
            if (isLegal(board, move)) {
                result.add(move);
            }
        }
        return result;
    }

    /** 单步是否合法：规则允许，且走完自己的将/帅不被攻击。 */
    public static boolean isLegal(Board board, Move move) {
        Board probe = board.copy();
        probe.move(move.from(), move.to());
        return !inCheck(probe, move.piece().side());
    }
}