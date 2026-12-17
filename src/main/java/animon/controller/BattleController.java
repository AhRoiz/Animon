package animon.controller;

import animon.model.BattleStateSnapshot;
import animon.model.PlayerAction;
import animon.model.PlayerId;

/**
 * Kontrak Controller MVC antara View dan mesin permainan (offline lokal maupun LAN).
 */
public interface BattleController {

    void setListener(BattleViewListener listener);

    void submitAction(PlayerAction action);

    BattleStateSnapshot getCurrentSnapshot();

    PlayerId getLocalPlayerId();

    boolean isMultiplayer();

    void close();
}
