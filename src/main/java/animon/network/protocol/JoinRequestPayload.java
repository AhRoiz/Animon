package animon.network.protocol;

/** Payload untuk pesan {@link MessageType#JOIN_REQUEST} dari Client ke Host. */
public final class JoinRequestPayload {

    private String playerName;

    public JoinRequestPayload() {
    }

    public JoinRequestPayload(String playerName) {
        this.playerName = playerName;
    }

    public String getPlayerName() {
        return playerName;
    }
}
