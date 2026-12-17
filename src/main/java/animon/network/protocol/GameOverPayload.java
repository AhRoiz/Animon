package animon.network.protocol;

import animon.model.BattleStateSnapshot;
import animon.model.PlayerId;

/** Payload untuk pesan {@link MessageType#GAME_OVER} dari Host ke Client. */
public final class GameOverPayload {

    private PlayerId winnerPlayerId;
    private String winnerName;
    private boolean surrendered;
    private String reason;
    private BattleStateSnapshot finalSnapshot;

    public GameOverPayload() {
    }

    public GameOverPayload(PlayerId winnerPlayerId, String winnerName, boolean surrendered,
                           String reason, BattleStateSnapshot finalSnapshot) {
        this.winnerPlayerId = winnerPlayerId;
        this.winnerName = winnerName;
        this.surrendered = surrendered;
        this.reason = reason;
        this.finalSnapshot = finalSnapshot;
    }

    public PlayerId getWinnerPlayerId()         { return winnerPlayerId; }
    public String getWinnerName()               { return winnerName; }
    public boolean isSurrendered()              { return surrendered; }
    public String getReason()                   { return reason; }
    public BattleStateSnapshot getFinalSnapshot(){ return finalSnapshot; }
}
