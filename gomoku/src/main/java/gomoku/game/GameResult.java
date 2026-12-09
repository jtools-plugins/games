package gomoku.game;

import java.util.Collections;
import java.util.List;

/**
 * 对局结果：进行中 / 某方五连 / 平局。五连时带上完整连线，供界面高亮。
 */
public final class GameResult {

    public enum Outcome {
        PLAYING, WIN, DRAW
    }

    private final Outcome outcome;
    private final Stone winner;
    private final List<BoardPoint> winningLine;

    private GameResult(Outcome outcome, Stone winner, List<BoardPoint> winningLine) {
        this.outcome = outcome;
        this.winner = winner;
        this.winningLine = winningLine;
    }

    public static GameResult playing(Stone turn) {
        return new GameResult(Outcome.PLAYING, null, Collections.emptyList());
    }

    public static GameResult win(Stone winner, List<BoardPoint> line) {
        if (winner == null) {
            throw new IllegalArgumentException("胜方不能为空");
        }
        if (line == null || line.size() < Board.WIN_LENGTH) {
            throw new IllegalArgumentException("连线不足五子: " + line);
        }
        return new GameResult(Outcome.WIN, winner, List.copyOf(line));
    }

    public static GameResult draw() {
        return new GameResult(Outcome.DRAW, null, Collections.emptyList());
    }

    public Outcome outcome() {
        return outcome;
    }

    public boolean isOver() {
        return outcome != Outcome.PLAYING;
    }

    public boolean isWin() {
        return outcome == Outcome.WIN;
    }

    /** 进行中时为 null。 */
    public Stone winner() {
        return winner;
    }

    public List<BoardPoint> winningLine() {
        return winningLine;
    }

    /** 供状态行直接展示的一句话。 */
    public String describe() {
        switch (outcome) {
            case WIN:
                return winner.displayName() + "五连获胜（" + winningLine.size() + " 子连线）";
            case DRAW:
                return "棋盘已满，平局";
            default:
                return "对局进行中";
        }
    }
}