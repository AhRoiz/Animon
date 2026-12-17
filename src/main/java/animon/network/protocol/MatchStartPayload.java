package animon.network.protocol;

import animon.model.BattleStateSnapshot;
import animon.model.PlayerId;

/** Payload untuk pesan {@link MessageType#MATCH_START} dari Host ke Client. */
public final class MatchStartPayload {

    private PlayerId assignedPlayerId;
    private String hostName;
    private String clientName;
    private int teamSize;
    private BattleStateSnapshot initialSnapshot;

    public MatchStartPayload() {
    }

    public MatchStartPayload(PlayerId assignedPlayerId, String hostName, String clientName,
                             int teamSize, BattleStateSnapshot initialSnapshot) {
        this.assignedPlayerId = assignedPlayerId;
        this.hostName = hostName;
        this.clientName = clientName;
        this.teamSize = teamSize;
        this.initialSnapshot = initialSnapshot;
    }

    public PlayerId getAssignedPlayerId()         { return assignedPlayerId; }
    public String getHostName()                   { return hostName; }
    public String getClientName()                 { return clientName; }
    public int getTeamSize()                      { return teamSize; }
    public BattleStateSnapshot getInitialSnapshot(){ return initialSnapshot; }
}
