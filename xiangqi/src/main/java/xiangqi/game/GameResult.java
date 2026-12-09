package xiangqi.game;

/**
 * 对局状态：进行中 / 红胜 / 黑胜 / 平局，以及胜因。
 */
public final class GameResult {

    public enum Outcome {
        PLAYING, RED_WIN, BLACK_WIN, DRAW
    }

    /** 胜因。 */
    public enum Reason {
        /** 将死。 */
        CHECKMATE("将死"),
        /** 困毙（无合法着法）。 */
        STALEMATE("困毙"),
        /** 自然限着判和。 */
        MOVE_LIMIT("自然限着"),
        /** 双方均无进攻子力等无法成杀的局面。 */
        INSUFFICIENT("无法成杀"),
        /** 进行中。 */
        NONE("");

        private final String displayName;

        Reason(String displayName) {
            this.displayName = displayName;
        }

        public String displayName() {
            return displayName;
        }
    }

    private final Outcome outcome;
    private final Reason reason;

    private GameResult(Outcome outcome, Reason reason) {
        this.outcome = outcome;
        this.reason = reason;
    }

    public static GameResult playing() {
        return new GameResult(Outcome.PLAYING, Reason.NONE);
    }

    public static GameResult win(Side winner, Reason reason) {
        return new GameResult(winner == Side.RED ? Outcome.RED_WIN : Outcome.BLACK_WIN, reason);
    }

    public static GameResult draw(Reason reason) {
        return new GameResult(Outcome.DRAW, reason);
    }

    public Outcome outcome() {
        return outcome;
    }

    public Reason reason() {
        return reason;
    }

    public boolean isOver() {
        return outcome != Outcome.PLAYING;
    }

    /** 胜方；平局或进行中时返回 null。 */
    public Side winner() {
        if (outcome == Outcome.RED_WIN) {
            return Side.RED;
        }
        if (outcome == Outcome.BLACK_WIN) {
            return Side.BLACK;
        }
        return null;
    }

    /** 供状态行直接展示。 */
    public String describe() {
        switch (outcome) {
            case RED_WIN:
            case BLACK_WIN:
                return winner().displayName() + "胜（" + reason.displayName() + "）";
            case DRAW:
                return "平局（" + reason.displayName() + "）";
            default:
                return "对局进行中";
        }
    }
}