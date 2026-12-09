package xiangqi.ai;

import java.util.function.BooleanSupplier;

/**
 * 难度：决定搜索深度、时限与选点随机性。
 *
 * <p>时限是硬边界：到点必须返回「当前已完成深度的最佳着」，
 * 不允许让后台线程长期占着 CPU 让用户以为卡死。</p>
 */
public enum Difficulty {

    /** 浅层搜索 + 明显失误概率，用于新手。 */
    EASY("简单", 2, 400, 0.25),

    /** 中等深度，稳定且不卡。 */
    NORMAL("普通", 3, 2_000, 0.06),

    /** 迭代加深到较深层，允许长时间思考（用户已确认可接受 10 秒）。 */
    HARD("困难", 6, 10_000, 0.0);

    private final String displayName;
    private final int maxDepth;
    private final long timeBudgetMillis;

    /** 从候选着法池中随机取非最优着的概率（模拟失误）。 */
    private final double blunderChance;

    Difficulty(String displayName, int maxDepth, long timeBudgetMillis, double blunderChance) {
        this.displayName = displayName;
        this.maxDepth = maxDepth;
        this.timeBudgetMillis = timeBudgetMillis;
        this.blunderChance = blunderChance;
    }

    public String displayName() {
        return displayName;
    }

    public int maxDepth() {
        return maxDepth;
    }

    public long timeBudgetMillis() {
        return timeBudgetMillis;
    }

    double blunderChance() {
        return blunderChance;
    }

    /** 供搜索线程检查是否已超时。 */
    BooleanSupplier deadline(long startNanos) {
        long budgetNanos = timeBudgetMillis * 1_000_000L;
        return () -> System.nanoTime() - startNanos >= budgetNanos;
    }
}