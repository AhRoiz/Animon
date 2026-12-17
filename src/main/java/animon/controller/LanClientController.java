package animon.controller;

import animon.model.BattleStateSnapshot;
import animon.model.MatchPhase;
import animon.model.PlayerAction;
import animon.model.PlayerId;
import animon.network.NetworkListener;
import animon.network.NetworkManager;
import animon.network.protocol.GameOverPayload;
import animon.network.protocol.JoinRequestPayload;
import animon.network.protocol.MatchStartPayload;
import animon.network.protocol.MessageType;
import animon.network.protocol.NetworkMessage;
import animon.network.protocol.StatusPayload;

import java.util.Objects;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

/**
 * Controller sisi Client (Laptop 2 / PLAYER_2).
 * Tidak menjalankan {@link animon.battle.BattleEngine} lokal: hanya mengirim {@link PlayerAction}
 * ke Host dan merender layar berdasarkan {@link BattleStateSnapshot} yang diterima dari Host.
 */
public final class LanClientController implements BattleController, NetworkListener {

    public interface LobbyCallback {
        void onConnecting(String hostIp, int port);
        void onConnectedWaitingMatch(String remoteInfo);
        void onMatchStarted();
        void onLobbyError(String message);
    }

    private final String clientName;
    private final Consumer<Runnable> uiDispatcher;
    private final NetworkManager network = new NetworkManager();
    private final AtomicBoolean closed = new AtomicBoolean(false);

    private volatile BattleViewListener listener;
    private volatile LobbyCallback lobbyCallback;
    private volatile PlayerId assignedPlayerId = PlayerId.PLAYER_2;
    private volatile BattleStateSnapshot latestSnapshot;
    private volatile boolean matchStarted;

    public LanClientController(String clientName, Consumer<Runnable> uiDispatcher) {
        this.clientName = (clientName == null || clientName.isBlank()) ? "Client" : clientName.trim();
        this.uiDispatcher = Objects.requireNonNull(uiDispatcher, "uiDispatcher");
    }

    public void connect(String hostIp, int port, LobbyCallback callback) {
        this.lobbyCallback = callback;
        dispatchUi(() -> {
            if (lobbyCallback != null && !closed.get()) {
                lobbyCallback.onConnecting(hostIp, port);
            }
        });
        network.connectClient(hostIp, port, this);
    }

    @Override
    public void setListener(BattleViewListener listener) {
        this.listener = listener;
    }

    @Override
    public void submitAction(PlayerAction action) {
        if (closed.get() || action == null) return;
        boolean sent = network.send(NetworkMessage.of(
                MessageType.PLAYER_ACTION, assignedPlayerId.name(), action));
        if (!sent) {
            dispatchUi(() -> {
                if (!closed.get() && listener != null) {
                    listener.onDisconnected("Gagal mengirim aksi: koneksi ke Host terputus.");
                }
            });
        }
    }

    @Override
    public BattleStateSnapshot getCurrentSnapshot() {
        return latestSnapshot;
    }

    @Override
    public PlayerId getLocalPlayerId() {
        return assignedPlayerId;
    }

    @Override
    public boolean isMultiplayer() {
        return true;
    }

    @Override
    public void close() {
        if (!closed.compareAndSet(false, true)) return;
        boolean gameOver = latestSnapshot != null && latestSnapshot.getPhase() == MatchPhase.GAME_OVER;
        if (gameOver) {
            network.shutdown();
        } else {
            network.shutdownGracefully("Client keluar dari pertandingan.");
        }
        this.listener = null;
        this.lobbyCallback = null;
    }

    // =================================================================== NetworkListener

    @Override
    public void onConnected(String remoteAddress) {
        if (closed.get()) return;
        network.send(NetworkMessage.of(
                MessageType.JOIN_REQUEST, "CLIENT", new JoinRequestPayload(clientName)));
        dispatchUi(() -> {
            if (lobbyCallback != null && !closed.get()) {
                lobbyCallback.onConnectedWaitingMatch(remoteAddress);
            }
        });
    }

    @Override
    public void onMessageReceived(NetworkMessage message) {
        if (closed.get() || message == null) return;
        switch (message.getType()) {
            case MATCH_START: {
                MatchStartPayload payload = message.payloadAs(MatchStartPayload.class);
                if (payload == null || payload.getInitialSnapshot() == null) return;
                this.assignedPlayerId = payload.getAssignedPlayerId() != null
                        ? payload.getAssignedPlayerId() : PlayerId.PLAYER_2;
                this.latestSnapshot = payload.getInitialSnapshot();
                this.matchStarted = true;
                BattleStateSnapshot snap = this.latestSnapshot;
                PlayerId localId = this.assignedPlayerId;
                dispatchUi(() -> {
                    if (closed.get()) return;
                    if (lobbyCallback != null) lobbyCallback.onMatchStarted();
                    if (listener != null) listener.onStateUpdated(snap, localId);
                });
                break;
            }
            case STATE_UPDATE: {
                BattleStateSnapshot snap = message.payloadAs(BattleStateSnapshot.class);
                if (snap == null) return;
                this.latestSnapshot = snap;
                PlayerId localId = this.assignedPlayerId;
                dispatchUi(() -> {
                    if (!closed.get() && listener != null) {
                        listener.onStateUpdated(snap, localId);
                    }
                });
                break;
            }
            case GAME_OVER: {
                GameOverPayload over = message.payloadAs(GameOverPayload.class);
                if (over == null || over.getFinalSnapshot() == null) return;
                this.latestSnapshot = over.getFinalSnapshot();
                BattleStateSnapshot snap = this.latestSnapshot;
                PlayerId localId = this.assignedPlayerId;
                dispatchUi(() -> {
                    if (!closed.get() && listener != null) {
                        listener.onStateUpdated(snap, localId);
                    }
                });
                break;
            }
            case ERROR: {
                StatusPayload err = message.payloadAs(StatusPayload.class);
                String msg = (err != null && err.getMessage() != null)
                        ? err.getMessage() : "Aksi ditolak oleh Host.";
                dispatchUi(() -> {
                    if (closed.get()) return;
                    if (!matchStarted && lobbyCallback != null) {
                        lobbyCallback.onLobbyError(msg);
                    } else if (listener != null) {
                        listener.onActionRejected(msg);
                    }
                });
                break;
            }
            default:
                break;
        }
    }

    @Override
    public void onDisconnected(String reason) {
        if (closed.get()) return;
        if (latestSnapshot != null && latestSnapshot.getPhase() == MatchPhase.GAME_OVER) {
            network.shutdown();
            return;
        }
        network.shutdown();
        dispatchUi(() -> {
            if (closed.get()) return;
            if (matchStarted && listener != null) {
                listener.onDisconnected(reason);
            } else if (lobbyCallback != null) {
                lobbyCallback.onLobbyError(reason);
            }
        });
    }

    @Override
    public void onError(String message, Throwable cause) {
        if (closed.get()) return;
        dispatchUi(() -> {
            if (closed.get()) return;
            if (!matchStarted && lobbyCallback != null) {
                lobbyCallback.onLobbyError(message);
            } else if (listener != null) {
                listener.onActionRejected(message);
            }
        });
    }

    private void dispatchUi(Runnable task) {
        uiDispatcher.accept(task);
    }
}
