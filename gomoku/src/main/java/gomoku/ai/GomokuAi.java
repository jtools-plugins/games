package gomoku.ai;

import gomoku.game.Board;
import gomoku.game.BoardPoint;
import gomoku.game.Stone;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Random;

/**
 * 启发式电脑对手。搜索深度为 1 层，但保证两条硬规则：
 *
 * <ol>
 *   <li>能立刻五连就立刻五连；</li>
 *   <li>对手下一手能五连就必堵。</li>
 * </ol>
 *
 * 其余局面按「自己成型的收益 + 对手成型威胁的折扣」打分选点。
 * 这是可解释、可测试的启发式引擎，不是搜索型强 AI。
 */
public final class GomokuAi {

    /** 四个扫描方向：横、竖、主对角、副对角。 */
    private static final int[][] DIRECTIONS = {{1, 0}, {0, 1}, {1, 1}, {1, -1}};

    /** 候选点只取已有棋子周围两格内，避免每手都全盘评估 225 点。 */
    private static final int NEIGHBORHOOD = 2;

    private final Random random;

    public GomokuAi() {
        this(new Random());
    }

    /** 注入 Random 以便测试确定性行为。 */
    public GomokuAi(Random random) {
        if (random == null) {
            throw new IllegalArgumentException("random 不能为空");
        }
        this.random = random;
    }

    /**
     * 为 {@code self} 选出下一手坐标。棋盘已满或无合法点时抛 {@link IllegalStateException}。
     */
    public BoardPoint chooseMove(Board board, Stone self, Difficulty difficulty) {
        if (board == null || self == null || difficulty == null) {
            throw new IllegalArgumentException("board/self/difficulty 均不能为空");
        }
        if (board.stoneCount() == 0) {
            return new BoardPoint(Board.SIZE / 2, Board.SIZE / 2);
        }

        List<BoardPoint> candidates = candidates(board);
        if (candidates.isEmpty()) {
            throw new IllegalStateException("没有可落子的点");
        }

        Stone opponent = self.opposite();

        // 规则 1：自己能赢就赢。
        for (BoardPoint point : candidates) {
            if (makesFive(board, point, self)) {
                return point;
            }
        }
        // 规则 2：对手下一手能赢就堵。
        for (BoardPoint point : candidates) {
            if (makesFive(board, point, opponent)) {
                return point;
            }
        }

        List<Scored> scored = new ArrayList<>(candidates.size());
        for (BoardPoint point : candidates) {
            int attack = pointScore(board, point, self);
            int defend = pointScore(board, point, opponent);
            // 防守略低于进攻权重，保证同分时优先自己成型。
            scored.add(new Scored(point, attack * 10 + (int) (defend * 8.5)));
        }
        scored.sort(Comparator.comparingInt(Scored::score).reversed());

        return pick(scored, difficulty).point();
    }

    private Scored pick(List<Scored> sorted, Difficulty difficulty) {
        int pool = Math.min(difficulty.candidatePool(), sorted.size());
        if (pool <= 1 || random.nextDouble() >= difficulty.noise()) {
            return sorted.get(0);
        }
        return sorted.get(random.nextInt(pool));
    }

    /** 收集所有空格中与已有棋子距离在 {@link #NEIGHBORHOOD} 内的点。 */
    private List<BoardPoint> candidates(Board board) {
        List<BoardPoint> points = new ArrayList<>();
        for (int col = 0; col < Board.SIZE; col++) {
            for (int row = 0; row < Board.SIZE; row++) {
                if (board.isEmpty(col, row) && hasStoneNearby(board, col, row)) {
                    points.add(new BoardPoint(col, row));
                }
            }
        }
        return points;
    }

    private boolean hasStoneNearby(Board board, int col, int row) {
        for (int dc = -NEIGHBORHOOD; dc <= NEIGHBORHOOD; dc++) {
            for (int dr = -NEIGHBORHOOD; dr <= NEIGHBORHOOD; dr++) {
                int c = col + dc;
                int r = row + dr;
                if (board.isInside(c, r) && !board.isEmpty(c, r)) {
                    return true;
                }
            }
        }
        return false;
    }

    private boolean makesFive(Board board, BoardPoint point, Stone stone) {
        board.place(point.col(), point.row(), stone);
        try {
            return board.winningLine(point.col(), point.row()).size() >= Board.WIN_LENGTH;
        } finally {
            board.remove(point.col(), point.row());
        }
    }

    /** 假设 {@code stone} 落在该点，四个方向上的成型价值之和。 */
    private int pointScore(Board board, BoardPoint point, Stone stone) {
        board.place(point.col(), point.row(), stone);
        try {
            int total = 0;
            for (int[] direction : DIRECTIONS) {
                total += directionScore(board, point, stone, direction[0], direction[1]);
            }
            return total;
        } finally {
            board.remove(point.col(), point.row());
        }
    }

    private int directionScore(Board board, BoardPoint point, Stone stone, int stepCol, int stepRow) {
        int forward = countSame(board, point.col(), point.row(), stepCol, stepRow, stone);
        int backward = countSame(board, point.col(), point.row(), -stepCol, -stepRow, stone);

        int farCol = point.col() + (forward + 1) * stepCol;
        int farRow = point.row() + (forward + 1) * stepRow;
        int nearCol = point.col() - (backward + 1) * stepCol;
        int nearRow = point.row() - (backward + 1) * stepRow;

        boolean farOpen = board.isInside(farCol, farRow) && board.isEmpty(farCol, farRow);
        boolean nearOpen = board.isInside(nearCol, nearRow) && board.isEmpty(nearCol, nearRow);

        int length = forward + backward + 1;
        return shapeScore(length, farOpen, nearOpen);
    }

    private int countSame(Board board, int col, int row, int stepCol, int stepRow, Stone stone) {
        int count = 0;
        int c = col + stepCol;
        int r = row + stepRow;
        while (board.isInside(c, r) && board.get(c, r) == stone) {
            count++;
            c += stepCol;
            r += stepRow;
        }
        return count;
    }

    /**
     * 按「连子长度 + 两端开放情况」给形态打分。活四/冲四与活三权重最高，
     * 因为它们是唯一能强制对手应对的形态。
     */
    private int shapeScore(int length, boolean farOpen, boolean nearOpen) {
        int openEnds = (farOpen ? 1 : 0) + (nearOpen ? 1 : 0);
        if (length >= Board.WIN_LENGTH) {
            return 10_000_000;
        }
        if (openEnds == 0) {
            return length >= 4 ? 12 : 0;
        }
        switch (length) {
            case 4:
                return openEnds == 2 ? 500_000 : 60_000;
            case 3:
                return openEnds == 2 ? 40_000 : 3_000;
            case 2:
                return openEnds == 2 ? 2_000 : 400;
            default:
                return openEnds == 2 ? 100 : 20;
        }
    }

    private static final class Scored {
        private final BoardPoint point;
        private final int score;

        private Scored(BoardPoint point, int score) {
            this.point = point;
            this.score = score;
        }

        private BoardPoint point() {
            return point;
        }

        private int score() {
            return score;
        }
    }
}