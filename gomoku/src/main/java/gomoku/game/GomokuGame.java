package gomoku.game;

import java.util.Optional;

/**
 * 一局棋的完整状态：棋盘 + 轮次 + 结果 + 历史。不含任何 UI 依赖，可独立测试。
 *
 * <p>所有变更方法都在 EDT 之外的调用方视角下同步执行，本类不做线程安全承诺：
 * 面板只在 EDT 调用它。</p>
 */
public final class GomokuGame {

    private final Board board = new Board();
    private Stone turn = Stone.BLACK;
    private GameResult result = GameResult.playing(Stone.BLACK);
    private final java.util.List<BoardPoint> history = new java.util.ArrayList<>();

    public Board board() {
        return board;
    }

    public Stone turn() {
        return turn;
    }

    public GameResult result() {
        return result;
    }

    public boolean isOver() {
        return result.isOver();
    }

    /** 已有棋子的历史记录，按落子顺序。 */
    public java.util.List<BoardPoint> history() {
        return java.util.Collections.unmodifiableList(history);
    }

    public int moveCount() {
        return history.size();
    }

    /**
     * 当前轮到的一方在 (col,row) 落子。
     *
     * @throws IllegalStateException    对局已结束时
     * @throws IllegalArgumentException 坐标越界时
     * @throws IllegalStateException    该点已有棋子时
     */
    public GameResult play(int col, int row) {
        if (result.isOver()) {
            throw new IllegalStateException("对局已结束: " + result.describe());
        }
        if (!board.isInside(col, row)) {
            throw new IllegalArgumentException(
                    "坐标越界: (" + col + "," + row + ")，有效范围 0.." + (Board.SIZE - 1));
        }
        if (!board.isEmpty(col, row)) {
            throw new IllegalStateException("该点已有棋子: " + BoardNotation.of(col, row));
        }

        Stone mover = turn;
        board.place(col, row, mover);
        history.add(new BoardPoint(col, row));

        java.util.List<BoardPoint> line = board.winningLine(col, row);
        if (!line.isEmpty()) {
            result = GameResult.win(mover, line);
        } else if (board.isFull()) {
            result = GameResult.draw();
        } else {
            turn = turn.opposite();
            result = GameResult.playing(turn);
        }
        return result;
    }

    /** 撤销最后一手；没有历史时返回空。撤销总是允许，包括撤销到对局未结束状态。 */
    public Optional<BoardPoint> undo() {
        if (history.isEmpty()) {
            return Optional.empty();
        }
        BoardPoint last = history.remove(history.size() - 1);
        Stone removed = board.get(last.col(), last.row());
        board.remove(last.col(), last.row());
        turn = removed;
        result = GameResult.playing(turn);
        return Optional.of(last);
    }

    public void reset() {
        for (BoardPoint point : history) {
            board.remove(point.col(), point.row());
        }
        history.clear();
        turn = Stone.BLACK;
        result = GameResult.playing(turn);
    }
}