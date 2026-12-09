package xiangqi.game;

/**
 * 棋盘：9×10 格点上的棋子摆放，以及标准开局摆放。
 *
 * <p>只负责存储与摆放，不判断任何走法规则（那是 {@link MoveRules} 的职责）。</p>
 */
public final class Board {

    /** 棋盘列数。 */
    public static final int COLS = 9;

    /** 棋盘行数。 */
    public static final int ROWS = 10;

    private final Piece[] cells = new Piece[COLS * ROWS];

    /** 标准开局：红在下（行 7..9），黑在上（行 0..2）。 */
    public static Board initial() {
        Board board = new Board();
        board.placeRow0(0, Side.BLACK);
        board.placeCannons(2, Side.BLACK);
        board.placeSoldiers(3, Side.BLACK);

        board.placeSoldiers(6, Side.RED);
        board.placeCannons(7, Side.RED);
        board.placeRow0(9, Side.RED);
        return board;
    }

    /** 底线：车 马 象 士 将 士 象 马 车。 */
    private void placeRow0(int row, Side side) {
        PieceType[] layout = {
                PieceType.CHARIOT, PieceType.HORSE, PieceType.ELEPHANT, PieceType.ADVISOR,
                PieceType.KING, PieceType.ADVISOR, PieceType.ELEPHANT, PieceType.HORSE, PieceType.CHARIOT
        };
        for (int col = 0; col < COLS; col++) {
            put(col, row, new Piece(layout[col], side));
        }
    }

    /** 炮位行：列 1、7 放炮。 */
    private void placeCannons(int row, Side side) {
        put(1, row, new Piece(PieceType.CANNON, side));
        put(7, row, new Piece(PieceType.CANNON, side));
    }

    /** 兵/卒行：列 0、2、4、6、8。 */
    private void placeSoldiers(int row, Side side) {
        for (int col = 0; col < COLS; col += 2) {
            put(col, row, new Piece(PieceType.SOLDIER, side));
        }
    }

    public Piece get(int col, int row) {
        requireInside(col, row);
        return cells[indexOf(col, row)];
    }

    public Piece get(Position position) {
        return get(position.col(), position.row());
    }

    public boolean isEmpty(int col, int row) {
        return get(col, row) == null;
    }

    public boolean isEmpty(Position position) {
        return isEmpty(position.col(), position.row());
    }

    /** 该点是否为指定方的棋子。 */
    public boolean hasPieceOf(Side side, int col, int row) {
        Piece piece = get(col, row);
        return piece != null && piece.side() == side;
    }

    public void put(int col, int row, Piece piece) {
        requireInside(col, row);
        cells[indexOf(col, row)] = piece;
    }

    public void remove(int col, int row) {
        requireInside(col, row);
        cells[indexOf(col, row)] = null;
    }

    public void move(Position from, Position to) {
        Piece piece = get(from);
        if (piece == null) {
            throw new IllegalStateException("起点无棋子: " + from);
        }
        remove(from.col(), from.row());
        put(to.col(), to.row(), piece);
    }

    /** 找到指定方的将/帅；已不在棋盘上时返回 null（正常对局不应发生）。 */
    public Position findKing(Side side) {
        for (int row = 0; row < ROWS; row++) {
            for (int col = 0; col < COLS; col++) {
                Piece piece = cells[indexOf(col, row)];
                if (piece != null && piece.side() == side && piece.type() == PieceType.KING) {
                    return new Position(col, row);
                }
            }
        }
        return null;
    }

    /** 深拷贝。AI 在副本上试算，避免与 EDT 上的真实棋盘并发读写。 */
    public Board copy() {
        Board copy = new Board();
        System.arraycopy(cells, 0, copy.cells, 0, cells.length);
        return copy;
    }

    /** 沿指定方向逐格前进，直到越界或遇到棋子时停止；用于车/炮/将帅照面这类直线扫描。 */
    int countBetween(int fromCol, int fromRow, int toCol, int toRow) {
        int stepCol = Integer.compare(toCol, fromCol);
        int stepRow = Integer.compare(toRow, fromRow);
        int col = fromCol + stepCol;
        int row = fromRow + stepRow;
        int count = 0;
        while (col != toCol || row != toRow) {
            if (cells[indexOf(col, row)] != null) {
                count++;
            }
            col += stepCol;
            row += stepRow;
        }
        return count;
    }

    private int indexOf(int col, int row) {
        return row * COLS + col;
    }

    private void requireInside(int col, int row) {
        if (col < 0 || col >= COLS || row < 0 || row >= ROWS) {
            throw new IllegalArgumentException("坐标越界: (" + col + "," + row + ")");
        }
    }
}