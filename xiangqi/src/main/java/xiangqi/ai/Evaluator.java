package xiangqi.ai;

import xiangqi.game.Board;
import xiangqi.game.Move;
import xiangqi.game.Piece;
import xiangqi.game.PieceType;
import xiangqi.game.Position;
import xiangqi.game.Side;

/**
 * 局面评估：子力 + 位置价值。
 *
 * <p>取分为红方视角，黑方取负。位置价值表让马炮在中路明显强于边路，
 * 这些差值正是搜索能做出「棋理」判断的来源。</p>
 */
public final class Evaluator {

    /** 子力基础价值。将/帅不计入分差（双方都有），设为极大值便于杀局判断。 */
    private static final int KING_VALUE = 100_000;

    private static final int CHARIOT_VALUE = 900;

    private static final int CANNON_VALUE = 450;

    private static final int HORSE_VALUE = 400;

    private static final int ADVISOR_VALUE = 120;

    private static final int ELEPHANT_VALUE = 120;

    private static final int SOLDIER_VALUE = 100;

    /**
     * 兵/卒位置表（9 列 × 10 行），行 0 在最上。
     *
     * <p>未过河价值低、过河后价值提升，越靠近对方九宫越高。
     * 表中数值为红方视角，黑方镜像使用。</p>
     */
    private static final int[][] SOLDIER_TABLE = {
            {0, 0, 0, 0, 0, 0, 0, 0, 0},
            {0, 0, 0, 0, 0, 0, 0, 0, 0},
            {0, 0, 0, 0, 0, 0, 0, 0, 0},
            {0, 0, 0, 0, 0, 0, 0, 0, 0},
            {0, 0, 0, 0, 0, 0, 0, 0, 0},
            {20, 0, 20, 0, 30, 0, 20, 0, 20},
            {25, 0, 30, 0, 40, 0, 30, 0, 25},
            {30, 0, 40, 0, 50, 0, 40, 0, 30},
            {35, 0, 50, 0, 60, 0, 50, 0, 35},
            {40, 0, 60, 0, 70, 0, 60, 0, 40}
    };

    /**
     * 车/马/炮位置表（9 列 × 10 行，红方视角）。
     *
     * <p><b>必须上下不对称。</b>之前的版本第 1 行 = 第 9 行、第 2 行 = 第 8 行，
     * 于是「车在自己底线」与「车在敌方底线」评分完全相同（实测差值 0）。
     * 结果：困难档思考 10 秒、24 万节点，依然看不出「逼向将门」比「在家平移」
     * 更有价值，于是反复走无效长平移，最终被将死。</p>
     *
     * <p>本表的设计：行 0（敌方底线）最高，行 4（河界附近）次之，
     * 行 9（本方底线）最低。列 3~5 是中路，行 0~2 的列 3~5 是敌方九宫，取得最高分。</p>
     */
    /**
     * 车/马/炮位置表（9 列 × 10 行，红方视角）。
     *
     * <p><b>必须上下不对称。</b>旧版第 1 行 = 第 9 行、第 2 行 = 第 8 行，
     * 于是「车在自家底线」与「车在敌方底线」评分完全相同（实测差值 0）。
     * 结果：困难档搜索 10 秒、24 万节点，仍然看不出「逼向将门」比「在家平移」
     * 更有价值，反复走无效长平移，最终被将死。</p>
     *
     * <p><b>量级必须够大。</b>差值小于一个兵（100）时，搜索会把
     * 「向前推进」与「吃一个小子」视为等価，位置表就不起作用了。
     * 因此敌方半场（行 0~4）与敌方九宫（行 0~2 列 3~5）的值拉到 120+，
     * 本方底线压到 0。红车走到敌方底线比留在家里高 120 分。</p>
     */
    private static final int[][] MOBILE_TABLE = {
            {115, 125, 135, 155, 165, 155, 135, 125, 115},
            {105, 115, 125, 145, 155, 145, 125, 115, 105},
            {92, 102, 112, 130, 140, 130, 112, 102, 92},
            {72, 82, 92, 112, 122, 112, 92, 82, 72},
            {50, 58, 70, 94, 104, 94, 70, 58, 50},
            {10, 12, 16, 20, 24, 20, 16, 12, 10},
            {6, 8, 11, 14, 17, 14, 11, 8, 6},
            {2, 3, 5, 7, 9, 7, 5, 3, 2},
            {0, 0, 1, 2, 3, 2, 1, 0, 0},
            {0, 0, 0, 0, 0, 0, 0, 0, 0}
    };

    private Evaluator() {
    }

    /** 全盘评估，返回红方视角的分值（正数表示红方占优）。 */
    public static int evaluate(Board board) {
        int score = 0;
        for (int row = 0; row < Board.ROWS; row++) {
            for (int col = 0; col < Board.COLS; col++) {
                Piece piece = board.get(col, row);
                if (piece == null) {
                    continue;
                }
                score += piece.side() == Side.RED ? pieceValue(piece, col, row) : -pieceValue(piece, col, row);
            }
        }
        score += kingPressure(board, Side.RED);
        score -= kingPressure(board, Side.BLACK);
        // 活动性：仅有子力与位置还不够，搜索需要看见「出子」的价值，
        // 否则容易在家门口左右摇摆（截图对局中的实际失败模式）。
        score += MOBILITY_WEIGHT * (mobility(board, Side.RED) - mobility(board, Side.BLACK));
        return score;
    }

    /** 活动性权重：每多一个行走着法值多少分。 */
    private static final int MOBILITY_WEIGHT = 2;

    /**
     * 活动性：该方可走到的格点总数（去重），用作“出子”的客观度量。
     *
     * <p>用一个大致合理的快速度量：车炮沿线可到格数 + 马的可落格 + 过河兵的前进与横移。
     * 不用 {@link Attacks#legalMoves}：那会逐个试走并做将军判定，
     * 在搜索叶节点（几十万次）上开销不可接受。</p>
     */
    public static int mobility(Board board, Side side) {
        int count = 0;
        for (int row = 0; row < Board.ROWS; row++) {
            for (int col = 0; col < Board.COLS; col++) {
                Piece piece = board.get(col, row);
                if (piece == null || piece.side() != side) {
                    continue;
                }
                switch (piece.type()) {
                    case CHARIOT:
                        count += lineReach(board, col, row);
                        break;
                    case CANNON:
                        count += lineReach(board, col, row);
                        break;
                    case HORSE:
                        count += horseReach(board, col, row, side);
                        break;
                    case SOLDIER:
                        count += soldierReach(board, col, row, side);
                        break;
                    default:
                        break;
                }
            }
        }
        return count;
    }

    /** 四个直线方向上的可走格数（含吃子格），到第一个子为止。 */
    private static int lineReach(Board board, int col, int row) {
        int[][] dirs = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        int count = 0;
        for (int[] d : dirs) {
            int c = col + d[0];
            int r = row + d[1];
            while (c >= 0 && c < Board.COLS && r >= 0 && r < Board.ROWS) {
                count++;
                if (!board.isEmpty(c, r)) {
                    break;
                }
                c += d[0];
                r += d[1];
            }
        }
        return count;
    }

    /** 马的八个可落格（含“马腿被别”判断，但不判断走后是否自曝将帅）。 */
    private static int horseReach(Board board, int col, int row, Side side) {
        int[][] steps = {{1, 2, 0, 1}, {-1, 2, 0, 1}, {1, -2, 0, -1}, {-1, -2, 0, -1},
                         {2, 1, 1, 0}, {2, -1, 1, 0}, {-2, 1, -1, 0}, {-2, -1, -1, 0}};
        int count = 0;
        for (int[] s : steps) {
            int legCol = col + s[2];
            int legRow = row + s[3];
            if (legCol < 0 || legCol >= Board.COLS || legRow < 0 || legRow >= Board.ROWS
                    || !board.isEmpty(legCol, legRow)) {
                continue;
            }
            int c = col + s[0];
            int r = row + s[1];
            if (c < 0 || c >= Board.COLS || r < 0 || r >= Board.ROWS) {
                continue;
            }
            Piece target = board.get(c, r);
            if (target == null || target.side() != side) {
                count++;
            }
        }
        return count;
    }

    /** 兵的可走格：未过河只能前进；过河后可前进与横移。 */
    private static int soldierReach(Board board, int col, int row, Side side) {
        int forward = side == Side.RED ? -1 : 1;
        int count = 0;
        int fr = row + forward;
        if (fr >= 0 && fr < Board.ROWS) {
            Piece p = board.get(col, fr);
            if (p == null || p.side() != side) {
                count++;
            }
        }
        if (new Position(col, row).crossedRiver(side)) {
            for (int dc : new int[]{-1, 1}) {
                int c = col + dc;
                if (c < 0 || c >= Board.COLS) {
                    continue;
                }
                Piece p = board.get(c, row);
                if (p == null || p.side() != side) {
                    count++;
                }
            }
        }
        return count;
    }

    /**
     * 将门逼压：对方将/帅防守薄弱时，贴近它的进攻子力额外加分。
     *
     * <p>只有位置表是不够的：位置表知道「去了哪里」，但不知道「对方守得住守不住」。
     * 本条让搜索能看出「士象被吃掉了，车扑上去就是杀」与「士象俱全，扑上去只是送子」
     * 的区别。守备愈少、距离愈近，加分愈大。</p>
     *
     * @param by 发起进攻的一方
     * @return 该方对敌将的逼压分（非负）
     */
    private static int kingPressure(Board board, Side by) {
        Side victim = by.opposite();
        Position king = board.findKing(victim);
        if (king == null) {
            return 0;
        }
        int guards = countGuards(board, victim);
        // 将门完好（双士双象）时基本不鼓励硬扑；随着守备被削弱，逼压价值迅速上升
        int weight = Math.max(0, 4 - guards);
        if (weight == 0) {
            return 0;
        }
        int pressure = 0;
        for (int row = 0; row < Board.ROWS; row++) {
            for (int col = 0; col < Board.COLS; col++) {
                Piece piece = board.get(col, row);
                if (piece == null || piece.side() != by) {
                    continue;
                }
                if (!isAttacker(piece.type())) {
                    continue;
                }
                int distance = Math.abs(col - king.col()) + Math.abs(row - king.row());
                if (distance > 4) {
                    continue;
                }
                // 越近越值钱：距离 1 得 3 倍权重
                pressure += weight * (5 - distance);
            }
        }
        return pressure;
    }

    /** 数该方还剩几个士/象（守备力量）。 */
    private static int countGuards(Board board, Side side) {
        int guards = 0;
        for (int row = 0; row < Board.ROWS; row++) {
            for (int col = 0; col < Board.COLS; col++) {
                Piece piece = board.get(col, row);
                if (piece != null && piece.side() == side
                        && (piece.type() == PieceType.ADVISOR || piece.type() == PieceType.ELEPHANT)) {
                    guards++;
                }
            }
        }
        return guards;
    }

    /** 能对将门形成杀胁的子力：车/马/炮。 */
    private static boolean isAttacker(PieceType type) {
        return type == PieceType.CHARIOT || type == PieceType.HORSE || type == PieceType.CANNON;
    }

    /** 单子对红方的分值贡献（含位置加成）。 */
    private static int pieceValue(Piece piece, int col, int row) {
        switch (piece.type()) {
            case KING:
                return KING_VALUE;
            case CHARIOT:
                return CHARIOT_VALUE + positional(MOBILE_TABLE, col, row, piece.side());
            case CANNON:
                return CANNON_VALUE + positional(MOBILE_TABLE, col, row, piece.side());
            case HORSE:
                return HORSE_VALUE + positional(MOBILE_TABLE, col, row, piece.side());
            case ADVISOR:
                return ADVISOR_VALUE;
            case ELEPHANT:
                return ELEPHANT_VALUE;
            case SOLDIER:
                return SOLDIER_VALUE + positional(SOLDIER_TABLE, col, row, piece.side());
            default:
                throw new IllegalStateException("未知兵种: " + piece.type());
        }
    }

    /**
     * 取位置表数值。黑方镜像：行号翻转后再查表，保证同一棋子在本方视角下取同样的值。
     */
    private static int positional(int[][] table, int col, int row, Side side) {
        int tableRow = side == Side.RED ? row : (Board.ROWS - 1 - row);
        return table[tableRow][col];
    }

    /**
     * 子力顺序数值，用于着法排序（MVV-LVA：优先用小子吃大子）。
     */
    public static int orderValue(Piece piece) {
        switch (piece.type()) {
            case KING:
                return KING_VALUE;
            case CHARIOT:
                return 900;
            case CANNON:
                return 450;
            case HORSE:
                return 400;
            case ADVISOR:
                return 120;
            case ELEPHANT:
                return 120;
            case SOLDIER:
                return 100;
            default:
                return 0;
        }
    }

    /**
     * 归一化到「以指定方视角」的分值，便于搜索层用 max/min 逻辑。
     */
    public static int evaluateFor(Side side, Board board) {
        int score = evaluate(board);
        return side == Side.RED ? score : -score;
    }

    /** 是否存在任何可成杀的进攻子力（车/马/炮/过河兵）。 */
    public static boolean hasAttackingMaterial(Board board, Side side) {
        for (int row = 0; row < Board.ROWS; row++) {
            for (int col = 0; col < Board.COLS; col++) {
                Piece piece = board.get(col, row);
                if (piece == null || piece.side() != side) {
                    continue;
                }
                if (piece.type() == PieceType.CHARIOT
                        || piece.type() == PieceType.HORSE
                        || piece.type() == PieceType.CANNON) {
                    return true;
                }
                if (piece.type() == PieceType.SOLDIER
                        && new Position(col, row).crossedRiver(side)) {
                    return true;
                }
            }
        }
        return false;
    }

    /** 便于调试：输出盘面文本。 */
    public static String describe(Board board, Move move) {
        return move.piece().displayName() + " " + move.from() + "→" + move.to();
    }
}