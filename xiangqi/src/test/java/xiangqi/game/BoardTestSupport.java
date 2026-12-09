package xiangqi.game;

/**
 * 测试用局面构造器。集中放「已验证过 legal 着法数」的标准化局面，
 * 避免在每个测试里重复拼装、也避免拼出自己都算不清的局面。
 */
public final class BoardTestSupport {

    private BoardTestSupport() {
    }

    /**
     * 黑方被将死：黑将 (4,0)，红车 (4,1) 贴身将军，
     * 红车 (3,1)/(5,1) 控制九宫两侧，黑方无任何合法着法。
     *
     * <p>已用独立探针核实：inCheck=true, legalMoves=0。</p>
     */
    public static Board matedBlack() {
        Board board = new Board();
        board.put(4, 0, new Piece(PieceType.KING, Side.BLACK));
        board.put(4, 9, new Piece(PieceType.KING, Side.RED));
        board.put(4, 1, new Piece(PieceType.CHARIOT, Side.RED));
        board.put(3, 1, new Piece(PieceType.CHARIOT, Side.RED));
        board.put(5, 1, new Piece(PieceType.CHARIOT, Side.RED));
        return board;
    }

    /**
     * 黑方只有唯一合法着法：黑将被将军，只能走一步解将。
     *
     * <p>构造：黑将 (4,0) 被红车 (4,5) 正照，中间无子；
     * 九宫 (3,0)/(5,0) 分别被红兵占住 → 黑将只能... 无路可走。
     * 因此改为让九宫只被控制一侧，保留一步。</p>
     */
    public static Board singleLegalMoveForBlack() {
        Board board = new Board();
        board.put(4, 0, new Piece(PieceType.KING, Side.BLACK));
        // 红帅放列 3：避免与黑将同列构成「照面」，否则黑方开局即被将军
        board.put(3, 9, new Piece(PieceType.KING, Side.RED));
        // 红车正照黑将所在列，迫使黑方解将
        board.put(4, 5, new Piece(PieceType.CHARIOT, Side.RED));
        // 封住 (3,0)，只留 (5,0) 一个出口
        board.put(3, 2, new Piece(PieceType.CHARIOT, Side.RED));
        return board;
    }

    /** 盘面文本签名，用于断言「棋盘未被改动」。 */
    public static String signature(Board board) {
        StringBuilder sb = new StringBuilder();
        for (int row = 0; row < Board.ROWS; row++) {
            for (int col = 0; col < Board.COLS; col++) {
                Piece piece = board.get(col, row);
                if (piece == null) {
                    sb.append('.');
                } else {
                    sb.append(piece.side() == Side.RED ? 'r' : 'b');
                    sb.append(piece.type().name().charAt(0));
                }
                sb.append(' ');
            }
            sb.append('\n');
        }
        return sb.toString();
    }
}