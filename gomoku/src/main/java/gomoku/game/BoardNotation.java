package gomoku.game;

/**
 * 坐标与棋盘标记之间的转换。棋盘标记形如 {@code H8}：列用字母 A 起，行用数字 1 起，
 * 与常见五子棋记谱一致，也方便在日志与状态行里读。
 */
public final class BoardNotation {

    private BoardNotation() {
    }

    public static String of(int col, int row) {
        if (col < 0 || row < 0) {
            throw new IllegalArgumentException("坐标不能为负: col=" + col + ", row=" + row);
        }
        if (col >= 26) {
            throw new IllegalArgumentException("列超出记谱范围: " + col);
        }
        return String.valueOf((char) ('A' + col)) + (row + 1);
    }

    public static BoardPoint parse(String notation) {
        if (notation == null || notation.length() < 2) {
            throw new IllegalArgumentException("非法棋盘标记: " + notation);
        }
        String normalized = notation.trim().toUpperCase();
        char letter = normalized.charAt(0);
        if (letter < 'A' || letter > 'Z') {
            throw new IllegalArgumentException("非法列标: " + notation);
        }
        int row;
        try {
            row = Integer.parseInt(normalized.substring(1));
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("非法行号: " + notation, e);
        }
        if (row < 1) {
            throw new IllegalArgumentException("行号从 1 开始: " + notation);
        }
        return new BoardPoint(letter - 'A', row - 1);
    }
}