package xiangqi.ai;

import xiangqi.game.Attacks;
import xiangqi.game.Board;
import xiangqi.game.GameResult;
import xiangqi.game.Move;
import xiangqi.game.Position;
import xiangqi.game.Side;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.BooleanSupplier;

/**
 * alpha-beta 搜索（negamax 形式）+ 迭代加深。
 *
 * <p>关键约定，全部落测试：</p>
 * <ul>
 *   <li>返回的着法一定是合法的（在调用方给的局面上通过 {@link Attacks#isLegal}）；</li>
 *   <li>任何一次时限到达都必须能拿到「已完成深度的最佳着」，不允许返回 null；</li>
 *   <li>搜索始终在传入的 {@code Board} 副本上进行，不改动调用方棋盘。</li>
 * </ul>
 */
public final class Search {

    /** 被将死的分值：足够大以便优先于任何子力得失。 */
    private static final int MATE_SCORE = 1_000_000;

    private final Board board;
    private final Side self;

    private BooleanSupplier outOfTime = () -> false;
    private boolean aborted;
    private int nodes;

    public Search(Board board, Side self) {
        if (board == null || self == null) {
            throw new IllegalArgumentException("盘面与走子方均不能为空");
        }
        this.board = board.copy();
        this.self = self;
    }

    /** 已访问的节点数，供状态行展示思考强度。 */
    public int nodes() {
        return nodes;
    }

    /** 最近一次搜索是否因超时被截断。 */
    public boolean aborted() {
        return aborted;
    }

    /**
     * 迭代加深求最佳着。
     *
     * @throws IllegalStateException 无任何合法着法（已被将死或困毙）
     */
    public Move bestMove(Difficulty difficulty) {
        if (difficulty == null) {
            throw new IllegalArgumentException("难度不能为空");
        }
        this.outOfTime = difficulty.deadline(System.nanoTime());
        this.aborted = false;
        this.nodes = 0;

        List<Move> rootMoves = Attacks.legalMoves(board, self);
        if (rootMoves.isEmpty()) {
            throw new IllegalStateException("当前无任何合法着法");
        }
        if (rootMoves.size() == 1) {
            return rootMoves.get(0);
        }

        Move best = rootMoves.get(0);
        for (int depth = 1; depth <= difficulty.maxDepth(); depth++) {
            Move candidate = searchRoot(rootMoves, depth);
            if (aborted) {
                // 本层未完成，沿用上一层已确认的最佳着
                break;
            }
            best = candidate;
        }
        return best;
    }

    /** 根节点单独一层，便于记录「本层最佳着」。 */
    private Move searchRoot(List<Move> rootMoves, int depth) {
        order(rootMoves, board);
        Move best = rootMoves.get(0);
        int alpha = -MATE_SCORE;
        int beta = MATE_SCORE;

        for (Move move : rootMoves) {
            if (checkDeadline()) {
                return best;
            }
            Board next = board.copy();
            next.move(move.from(), move.to());

            int score = -negamax(next, depth - 1, -beta, -alpha, self.opposite());
            if (aborted) {
                return best;
            }
            if (score > alpha) {
                alpha = score;
                best = move;
            }
        }
        return best;
    }

    /** negamax：返回「当前走子方」视角的分值。 */
    private int negamax(Board position, int depth, int alpha, int beta, Side turn) {
        if (checkDeadline()) {
            return 0;
        }
        nodes++;

        List<Move> moves = Attacks.legalMoves(position, turn);
        if (moves.isEmpty()) {
            // 无着可走：被将军是将死，否则困毙；两种在中国象棋里都判负
            return -MATE_SCORE - depth;
        }
        if (depth <= 0) {
            return Evaluator.evaluateFor(turn, position);
        }

        order(moves, position);
        int best = -MATE_SCORE;
        for (Move move : moves) {
            Board next = position.copy();
            next.move(move.from(), move.to());
            int score = -negamax(next, depth - 1, -beta, -alpha, turn.opposite());
            if (aborted) {
                return best;
            }
            if (score > best) {
                best = score;
            }
            if (score > alpha) {
                alpha = score;
            }
            if (alpha >= beta) {
                break;
            }
        }
        return best;
    }

    /**
     * 着法排序：吃子优先、被吃子价值越高越靠前，同分时用走子本身价值升序（小子吃大子优先）。
     * 好的排序能把 alpha-beta 的实际节点数压到很低。
     */
    private void order(List<Move> moves, Board position) {
        moves.sort(Comparator
                .comparingInt((Move move) -> captureScore(move)).reversed()
                .thenComparingInt(move -> Evaluator.orderValue(move.piece())));
    }

    private int captureScore(Move move) {
        if (!move.isCapture()) {
            return 0;
        }
        int victim = Evaluator.orderValue(move.captured());
        int attacker = Evaluator.orderValue(move.piece());
        return victim * 10 - attacker;
    }

    private boolean checkDeadline() {
        if (aborted) {
            return true;
        }
        if (outOfTime.getAsBoolean()) {
            aborted = true;
            return true;
        }
        return false;
    }

    /** 便捷方法：判断某方是否已无合法着法（用于终局判定与测试）。 */
    public static boolean hasNoLegalMove(Board board, Side side) {
        return Attacks.legalMoves(board, side).isEmpty();
    }

    /** 便捷方法：该方是否被将军。 */
    public static boolean inCheck(Board board, Side side) {
        return Attacks.inCheck(board, side);
    }

    /** 局面是否已被此方将死。 */
    public static boolean isCheckmated(Board board, Side side) {
        return Attacks.inCheck(board, side) && Attacks.legalMoves(board, side).isEmpty();
    }

    /** 便捷：由坐标直接构造着法对象（测试与 UI 共用）。 */
    public static Move moveOf(Board board, Position from, Position to) {
        return new Move(from, to, board.get(from), board.get(to));
    }

    /** 便捷：结果类型，避免 UI 层重复拼装。 */
    public static GameResult stalledResult(Board board, Side side) {
        return Attacks.inCheck(board, side)
                ? GameResult.win(side.opposite(), GameResult.Reason.CHECKMATE)
                : GameResult.win(side.opposite(), GameResult.Reason.STALEMATE);
    }

    /** 空列表占位，避免调用方拿到 null。 */
    public static List<Move> noMoves() {
        return new ArrayList<>();
    }
}