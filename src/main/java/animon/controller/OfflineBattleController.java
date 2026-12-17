package animon.controller;

import animon.model.BattleStateSnapshot;
import animon.model.MatchSession;
import animon.model.MatchSession.ActionResult;
import animon.model.PlayerAction;
import animon.model.PlayerId;

import java.util.Objects;

/**
 * Implementasi {@link BattleController} untuk mode hotseat offline.
 * Menghubungkan View -> Controller -> {@link MatchSession} (BattleEngine) -> View.
 */
public final class OfflineBattleController implements BattleController {

    private final MatchSession session;
    private BattleViewListener listener;
    private boolean lastActionHandedOff;

    public OfflineBattleController(MatchSession session) {
        this.session = Objects.requireNonNull(session, "session");
    }

    @Override
    public void setListener(BattleViewListener listener) {
        this.listener = listener;
    }

    /** Memicu render awal dari state sesi saat ini. */
    public void publishInitialState() {
        if (listener != null) {
            listener.onStateUpdated(session.toSnapshot(), getLocalPlayerId());
        }
    }

    @Override
    public void submitAction(PlayerAction action) {
        ActionResult res = session.processAction(action);
        this.lastActionHandedOff = res.isTurnHandedOff();
        if (listener == null) return;
        if (!res.isAccepted()) {
            listener.onActionRejected(res.getMessage());
            return;
        }
        listener.onStateUpdated(session.toSnapshot(), getLocalPlayerId());
    }

    @Override
    public BattleStateSnapshot getCurrentSnapshot() {
        return session.toSnapshot();
    }

    @Override
    public PlayerId getLocalPlayerId() {
        return session.getActiveTurnPlayerId();
    }

    @Override
    public boolean isMultiplayer() {
        return false;
    }

    @Override
    public void close() {
        this.listener = null;
    }

    public MatchSession getSession() {
        return session;
    }

    public boolean wasLastActionHandedOff() {
        return lastActionHandedOff;
    }
}
