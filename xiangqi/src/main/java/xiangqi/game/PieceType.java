package xiangqi.game;

/**
 * 兵种。值名称同时用于棋谱与状态行展示。
 */
public enum PieceType {

    /** 帅/将。 */
    KING("帅", "将"),

    /** 仕/士。 */
    ADVISOR("仕", "士"),

    /** 相/象。 */
    ELEPHANT("相", "象"),

    /** 车。红黑同名。 */
    CHARIOT("车", "车"),

    /** 马。 */
    HORSE("马", "马"),

    /** 炮。 */
    CANNON("炮", "炮"),

    /** 兵/卒。 */
    SOLDIER("兵", "卒");

    private final String redName;
    private final String blackName;

    PieceType(String redName, String blackName) {
        this.redName = redName;
        this.blackName = blackName;
    }

    public String nameOf(Side side) {
        return side == Side.RED ? redName : blackName;
    }
}