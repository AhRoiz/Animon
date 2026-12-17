package animon.network.protocol;

/** Jenis pesan amplop protokol NDJSON untuk komunikasi Host dan Client. */
public enum MessageType {
    JOIN_REQUEST,
    MATCH_START,
    PLAYER_ACTION,
    STATE_UPDATE,
    GAME_OVER,
    DISCONNECT,
    ERROR
}
