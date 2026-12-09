package xiangqi.game;

import java.util.ArrayList;
import java.util.List;

/**
 * 中国式记谱（纵线记法）。
 *
 * <p>规则要点，逐条落实现与测试：</p>
 * <ul>
 *   <li>列号按「纵线」从本方视角由右向左编号 1..9：红方 col 8 → 1，col 0 → 9；
 *       黑方 col 0 → 1，col 8 → 9。</li>
 *   <li>进/退/平：前进与后退以本方视向为准，红方「进」是行号减小，黑方「进」是行号增大。</li>
 *   <li>直线子（车/炮/兵/将）进退时写的数字是「走几格」，平写「目标纵线」。</li>
 *   <li>斜线子（马/相/仕）进退时写的数字是「目标纵线」。</li>
 *   <li>同一条纵线上有两个同兵种同名棋子时，用「前/后」替代纵线号；
 *       三个及以上按「前/中/后」或「一二三」（本实现只处理两子与三子情形，超过三子报错）。</li>
 * </ul>
 */
public final class Notation {

    private Notation() {
    }

    /** 列号转纵线号 1..9（按指定方视角）。 */
    public static int fileNumber(int col, Side side) {
        return side == Side.RED ? (9 - col) : (col + 1);
    }

    /** 纵线号转列号 0..8。 */
    public static int columnOf(int fileNumber, Side side) {
        if (fileNumber < 1 || fileNumber > 9) {
            throw new IllegalArgumentException("纵线号必须在 1..9: " + fileNumber);
        }
        return side == Side.RED ? (9 - fileNumber) : (fileNumber - 1);
    }

    /**
     * 生成一步的记谱文本，如「炮二平五」。
     *
     * @param board 走这步之前的棋盘（用于判断同线双子）
     */
    public static String format(Board board, Move move) {
        if (move == null) {
            throw new IllegalArgumentException("着法不能为空");
        }
        Piece piece = move.piece();
        Side side = piece.side();
        String name = piece.typeName();

        String prefix = disambiguate(board, move, side, name);

        int fromCol = move.from().col();
        int fromRow = move.from().row();
        int toCol = move.to().col();
        int toRow = move.to().row();

        String action;
        String number;
        if (fromRow == toRow) {
            action = "平";
            number = fileNumberOf(toCol, side);
        } else {
            boolean forward = isForward(side, fromRow, toRow);
            action = forward ? "进" : "退";
            number = isStraightLine(piece.type())
                    ? chinese(Math.abs(toRow - fromRow))
                    : fileNumberOf(toCol, side);
        }
        return prefix + action + number;
    }

    /**
     * 前缀：正常情况下是「兵种 + 起纵线号」；
     * 同纵线存在同兵种同名棋子时改用「前/中/后 + 兵种」。
     */
    private static String disambiguate(Board board, Move move, Side side, String name) {
        int col = move.from().col();
        List<Integer> rows = new ArrayList<>();
        for (int row = 0; row < Board.ROWS; row++) {
            Piece piece = board.get(col, row);
            if (piece != null && piece.side() == side && piece.typeName().equals(name)) {
                rows.add(row);
            }
        }
        if (rows.size() <= 1) {
            return name + fileNumberOf(col, side);
        }
        if (rows.size() > 3) {
            throw new IllegalStateException(
                    "同线同兵种超过三个，当前记谱实现不支持: " + name + " @ col " + col);
        }
        // 按「前」到「后」排序：前 = 更靠近对方 = 红方行号更小、黑方行号更大
        rows.sort(side == Side.RED ? Integer::compare : (a, b) -> Integer.compare(b, a));
        int index = rows.indexOf(move.from().row());
        String position = rows.size() == 2
                ? (index == 0 ? "前" : "后")
                : (index == 0 ? "前" : index == 1 ? "中" : "后");
        return position + name;
    }

    private static final String[] CHINESE_DIGITS = {"一", "二", "三", "四", "五", "六", "七", "八", "九"};

    /** 数字转中文记谱数字 1..9。 */
    static String chinese(int number) {
        if (number < 1 || number > 9) {
            throw new IllegalArgumentException("记谱数字必须在 1..9: " + number);
        }
        return CHINESE_DIGITS[number - 1];
    }

    private static String fileNumberOf(int col, Side side) {
        return chinese(fileNumber(col, side));
    }

    /** 红方「进」= 行号减小；黑方「进」= 行号增大。 */
    private static boolean isForward(Side side, int fromRow, int toRow) {
        return side == Side.RED ? toRow < fromRow : toRow > fromRow;
    }

    /** 直线子：车、炮、兵/卒、帅/将。 */
    private static boolean isStraightLine(PieceType type) {
        return type == PieceType.CHARIOT
                || type == PieceType.CANNON
                || type == PieceType.SOLDIER
                || type == PieceType.KING;
    }
}