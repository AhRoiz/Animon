package animon.model;

/**
 * Identitas dua pemain dalam satu pertandingan 1v1.
 * Pada mode LAN, {@link #PLAYER_1} adalah Host dan {@link #PLAYER_2} adalah Client.
 */
public enum PlayerId {
    PLAYER_1(0),
    PLAYER_2(1);

    private final int index;

    PlayerId(int index) {
        this.index = index;
    }

    public int toIndex() {
        return index;
    }

    public PlayerId opponent() {
        return this == PLAYER_1 ? PLAYER_2 : PLAYER_1;
    }

    public static PlayerId fromIndex(int index) {
        if (index == 0) return PLAYER_1;
        if (index == 1) return PLAYER_2;
        throw new IllegalArgumentException("Index pemain harus 0 atau 1, bukan: " + index);
    }
}
