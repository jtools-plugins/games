package xiangqi.game;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * 一局中国象棋的完整状态：棋盘 + 走子方 + 结果 + 历史。
 *
 * <p>所有变更方法假设调用方在 EDT 上串行调用（与 gomoku 一致），本类不做线程安全承诺。
 * AI 在后台线程只操作 {@link Board#copy()} 的副本。</p>
 */
public final class XiangqiGame {

    /** 自然限着：连续这么多「半步」无吃子即判和，防止死循环。 */
    public static final int MOVE_LIMIT_HALF_MOVES = 120;

    private Board board;
    private Side turn;
    private GameResult result;
    private final List<Record> history = new ArrayList<>();
    private int halfMovesWithoutCapture;

    public XiangqiGame() {
        reset();
    }

    public Board board() {
        return board;
    }

    public Side turn() {
        return turn;
    }

    public GameResult result() {
        return result;
    }

    public boolean isOver() {
        return result.isOver();
    }

    public int halfMoveCount() {
        return history.size();
    }

    public List<Record> history() {
        return java.util.Collections.unmodifiableList(history);
    }

    public void reset() {
        board = Board.initial();
        turn = Side.RED;
        result = GameResult.playing();
        history.clear();
        halfMovesWithoutCapture = 0;
    }

    /**
     * 从指定盘面开始对局，用于残局练习、嵌套测试与 AI 搜索前的局面构造。
     *
     * <p>会清空历史与结果；{@code startSide} 为下一步该走的一方。</p>
     */
    public void setup(Board position, Side startSide) {
        if (position == null || startSide == null) {
            throw new IllegalArgumentException("盘面与走子方均不能为空");
        }
        if (position.findKing(Side.RED) == null) {
            throw new IllegalArgumentException("盘面缺少红方将/帅");
        }
        if (position.findKing(Side.BLACK) == null) {
            throw new IllegalArgumentException("盘面缺少黑方将/帅");
        }
        this.board = position.copy();
        this.turn = startSide;
        this.result = GameResult.playing();
        this.history.clear();
        this.halfMovesWithoutCapture = 0;
    }

    /** 当前走子方的全部合法着法。 */
    public List<Move> legalMoves() {
        return Attacks.legalMoves(board, turn);
    }

    /** 当前走子方是否被将军。 */
    public boolean turnInCheck() {
        return Attacks.inCheck(board, turn);
    }

    /**
     * 按坐标走一步。调用方已保证是当前走子方的棋子。
     *
     * @throws IllegalStateException    对局已结束
     * @throws IllegalArgumentException 坐标越界
     * @throws IllegalStateException    起点无子 / 走对方棋子 / 该着非法
     */
    public GameResult play(Position from, Position to) {
        if (result.isOver()) {
            throw new IllegalStateException("对局已结束: " + result.describe());
        }
        if (!from.isInside() || !to.isInside()) {
            throw new IllegalArgumentException("坐标越界: " + from + " → " + to);
        }
        Piece piece = board.get(from);
        if (piece == null) {
            throw new IllegalStateException("起点没有棋子: " + from);
        }
        if (piece.side() != turn) {
            throw new IllegalStateException("轮到" + turn.displayName() + "行棋，该子是" + piece.displayName());
        }

        String reason = MoveRules.check(board, from, to);
        if (!reason.isEmpty()) {
            throw new IllegalStateException(reason);
        }
        Move move = new Move(from, to, piece, board.get(to));
        if (!Attacks.isLegal(board, move)) {
            throw new IllegalStateException("该着会让自己的将/帅被将军");
        }

        // 记谱必须在落子前生成：同线双子的「前/后」判定依赖走子前的盘面
        String notation = Notation.format(board, move);

        board.move(from, to);
        history.add(new Record(move, notation));
        halfMovesWithoutCapture = move.isCapture() ? 0 : halfMovesWithoutCapture + 1;

        turn = turn.opposite();
        result = judge();
        return result;
    }

    /**
     * 撤销最后一个半步。人机模式下由面板连续调用两次回到玩家回合。
     */
    public Optional<Record> undo() {
        if (history.isEmpty()) {
            return Optional.empty();
        }
        Record last = history.remove(history.size() - 1);
        board.remove(last.move().to().col(), last.move().to().row());
        board.put(last.move().from().col(), last.move().from().row(), last.move().piece());
        if (last.move().captured() != null) {
            board.put(last.move().to().col(), last.move().to().row(), last.move().captured());
        }
        turn = last.move().piece().side();
        result = GameResult.playing();
        halfMovesWithoutCapture = recountHalfMovesWithoutCapture();
        return Optional.of(last);
    }

    private int recountHalfMovesWithoutCapture() {
        int count = 0;
        for (int i = history.size() - 1; i >= 0; i--) {
            if (history.get(i).move().isCapture()) {
                break;
            }
            count++;
        }
        return count;
    }

    /** 走完一步后判定结果。 */
    private GameResult judge() {
        List<Move> replies = Attacks.legalMoves(board, turn);
        if (replies.isEmpty()) {
            // 无合法着法：被将军是将死，否则是困毙。中国象棋两者都判负。
            boolean checked = Attacks.inCheck(board, turn);
            return GameResult.win(turn.opposite(),
                    checked ? GameResult.Reason.CHECKMATE : GameResult.Reason.STALEMATE);
        }
        if (halfMovesWithoutCapture >= MOVE_LIMIT_HALF_MOVES) {
            return GameResult.draw(GameResult.Reason.MOVE_LIMIT);
        }
        if (Attacks.inCheck(board, turn)) {
            // 被将军但仍有解，对局继续；状态行会展示「将军」
            return GameResult.playing();
        }
        return GameResult.playing();
    }

    /** 一步历史：着法 + 记谱。 */
    public static final class Record {

        private final Move move;
        private final String notation;

        private Record(Move move, String notation) {
            this.move = move;
            this.notation = notation;
        }

        public Move move() {
            return move;
        }

        public String notation() {
            return notation;
        }

        public Side mover() {
            return move.piece().side();
        }
    }
}