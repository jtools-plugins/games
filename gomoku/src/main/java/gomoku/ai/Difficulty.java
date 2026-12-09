package gomoku.ai;

/**
 * 电脑棋力。数值只影响搜索噪声与候选范围，不改变规则。
 */
public enum Difficulty {

    EASY("简单", 3, 0.45),
    NORMAL("普通", 2, 0.12),
    HARD("困难", 1, 0.0);

    private final String displayName;

    /** 允许从评分前 N 名里随机挑选，1 表示永远取最优。 */
    private final int candidatePool;

    /** 从候选池里随机挑选的概率。 */
    private final double noise;

    Difficulty(String displayName, int candidatePool, double noise) {
        this.displayName = displayName;
        this.candidatePool = candidatePool;
        this.noise = noise;
    }

    public String displayName() {
        return displayName;
    }

    int candidatePool() {
        return candidatePool;
    }

    double noise() {
        return noise;
    }
}