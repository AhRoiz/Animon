package animon.controller;

import animon.model.BattleStateSnapshot;
import animon.model.PlayerId;

/**
 * Callback dari {@link BattleController} ke lapisan View (Swing atau test harness).
 */
public interface BattleViewListener {

    void onStateUpdated(BattleStateSnapshot snapshot, PlayerId localPlayerId);

    void onActionRejected(String reason);

    default void onDisconnected(String reason) {
    }
}
