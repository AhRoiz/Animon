package animon.controller;

import animon.data.GameSeeder;
import animon.model.BattleStateSnapshot;
import animon.model.MatchPhase;
import animon.model.MatchSession;
import animon.model.MatchSession.ActionResult;
import animon.model.PlayerAction;
import animon.model.PlayerId;
import animon.network.NetworkListener;
import animon.network.NetworkManager;
import animon.network.NetworkUtils;
import animon.network.protocol.GameOverPayload;
import animon.network.protocol.JoinRequestPayload;
import animon.network.protocol.MatchStartPayload;
import animon.network.protocol.MessageType;
import animon.network.protocol.NetworkMessage;
import animon.network.protocol.StatusPayload;

import java.io.IOException;
import java.net.BindException;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

/**
 * Controller Host-Authoritative untuk Laptop 1 (PLAYER_1).
 * Hanya Host yang memiliki {@link MatchSession} dan {@link animon.battle.BattleEngine};
 * setiap aksi dari Host maupun Client divalidasi ulang gilirannya sebelum hasil state
 * disiarkan ke Client lewat {@link MessageType#STATE_UPDATE} atau {@link MessageType#GAME_OVER}.
 */
public final class LanHostController implements BattleController, NetworkListener {

    public interface LobbyCallback {
        void onWaitingForClient(String lanIp, int port);
        void onClientJoined(String clientName);
        void onLobbyError(String message);
    }

    private final GameSeeder seeder;
    private final String hostName;
    private final int teamSize;
    private final int port;
    private final Consumer<Runnable> uiDispatcher;
    private final NetworkManager network = new NetworkManager();
    private final Object stateLock = new Object();
    private final AtomicBoolean closed = new AtomicBoolean(false);

    private volatile BattleViewListener listener;
    private volatile LobbyCallback lobbyCallback;
    private MatchSession session;

    public LanHostController(GameSeeder seeder, String hostName, int teamSize, int port,
                             Consumer<Runnable> uiDispatcher) {
        this.seeder = Objects.requireNonNull(seeder, "seeder");
        this.hostName = (hostName == null || hostName.isBlank()) ? "Host" : hostName.trim();
        this.teamSize = teamSize;
        this.port = port;
        this.uiDispatcher = Objects.requireNonNull(uiDispatcher, "uiDispatcher");
    }

    public void startHosting(LobbyCallback callback) {
        this.lobbyCallback = callback;
        try {
            network.startHost(port, this);
            String ip = NetworkUtils.detectLanIpv4();
            dispatchUi(() -> {
                if (lobbyCallback != null && !closed.get()) {
                    lobbyCallback.onWaitingForClient(ip, port);
                }
            });
        } catch (BindException ex) {
            String msg = "Port " + port + " sudah dipakai aplikasi lain. Ganti nomor port atau tutup aplikasi tersebut.";
            dispatchUi(() -> {
                if (lobbyCallback != null) lobbyCallback.onLobbyError(msg);
            });
        } catch (IOException | IllegalArgumentException ex) {
            String msg = "Gagal membuka room Host di port " + port + ": " + ex.getMessage();
            dispatchUi(() -> {
                if (lobbyCallback != null) lobbyCallback.onLobbyError(msg);
            });
        }
    }

    @Override
    public void setListener(BattleViewListener listener) {
        this.listener = listener;
    }

    @Override
    public void submitAction(PlayerAction action) {
        if (closed.get() || action == null) return;
        synchronized (stateLock) {
            if (session == null) {
                notifyRejectedUi("Pertandingan belum dimulai.");
                return;
            }
            if (action.getPlayerId() != PlayerId.PLAYER_1) {
                notifyRejectedUi("Identitas pemain Host tidak sesuai.");
                return;
            }
            if (session.getActiveTurnPlayerId() != PlayerId.PLAYER_1) {
                notifyRejectedUi("Bukan giliranmu saat ini.");
                return;
            }
            ActionResult res = session.processAction(action);
            if (!res.isAccepted()) {
                notifyRejectedUi(res.getMessage());
                return;
            }
            broadcastStateLocked();
        }
    }

    @Override
    public BattleStateSnapshot getCurrentSnapshot() {
        synchronized (stateLock) {
            return session == null ? null : session.toSnapshotFor(PlayerId.PLAYER_1);
        }
    }

    @Override
    public PlayerId getLocalPlayerId() {
        return PlayerId.PLAYER_1;
    }

    @Override
    public boolean isMultiplayer() {
        return true;
    }

    @Override
    public void close() {
        if (!closed.compareAndSet(false, true)) return;
        boolean gameOver;
        synchronized (stateLock) {
            gameOver = session != null && session.getPhase() == MatchPhase.GAME_OVER;
        }
        if (gameOver) {
            network.shutdown();
        } else {
            network.shutdownGracefully("Host menutup pertandingan.");
        }
        this.listener = null;
        this.lobbyCallback = null;
    }

    // =================================================================== NetworkListener

    @Override
    public void onConnected(String remoteAddress) {
        // Menunggu JOIN_REQUEST dari Client untuk mendapatkan nama trainer Client.
    }

    @Override
    public void onMessageReceived(NetworkMessage message) {
        if (closed.get() || message == null) return;
        synchronized (stateLock) {
            if (message.getType() == MessageType.JOIN_REQUEST) {
                handleJoinRequestLocked(message);
                return;
            }
            if (message.getType() == MessageType.PLAYER_ACTION) {
                handleClientActionLocked(message);
            }
        }
    }

    private void handleJoinRequestLocked(NetworkMessage message) {
        if (session != null) {
            sendErrorToClient("MATCH_ALREADY_STARTED", "Pertandingan sudah dimulai.");
            return;
        }
        JoinRequestPayload req = message.payloadAs(JoinRequestPayload.class);
        String clientName = (req != null && req.getPlayerName() != null && !req.getPlayerName().isBlank())
                ? req.getPlayerName().trim() : "Client";

        this.session = MatchSession.untukLan(seeder, hostName, clientName, teamSize);
        BattleStateSnapshot snapForClient = session.toSnapshotFor(PlayerId.PLAYER_2);
        BattleStateSnapshot snapForHost = session.toSnapshotFor(PlayerId.PLAYER_1);

        MatchStartPayload start = new MatchStartPayload(
                PlayerId.PLAYER_2,
                session.trainerOf(PlayerId.PLAYER_1).getNama(),
                session.trainerOf(PlayerId.PLAYER_2).getNama(),
                session.trainerOf(PlayerId.PLAYER_1).getTim().size(),
                snapForClient);
        network.send(NetworkMessage.of(MessageType.MATCH_START, PlayerId.PLAYER_1.name(), start));

        dispatchUi(() -> {
            if (closed.get()) return;
            if (lobbyCallback != null) lobbyCallback.onClientJoined(clientName);
            if (listener != null) listener.onStateUpdated(snapForHost, PlayerId.PLAYER_1);
        });
    }

    private void handleClientActionLocked(NetworkMessage message) {
        if (session == null) {
            sendErrorToClient("NO_MATCH", "Pertandingan belum dimulai.");
            return;
        }
        PlayerAction action = message.payloadAs(PlayerAction.class);
        if (action == null || action.getType() == null || action.getPlayerId() == null) {
            sendErrorToClient("INVALID_ACTION", "Format aksi tidak valid.");
            return;
        }
        // Validasi otoritatif Host: Client hanya boleh mengirim aksi atas nama PLAYER_2 saat gilirannya.
        if (!PlayerId.PLAYER_2.name().equals(message.getSenderId()) || action.getPlayerId() != PlayerId.PLAYER_2) {
            sendErrorToClient("INVALID_SENDER", "Sender aksi tidak sah.");
            return;
        }
        if (session.getActiveTurnPlayerId() != PlayerId.PLAYER_2) {
            sendErrorToClient("OUT_OF_TURN", "Bukan giliranmu. Menunggu aksi Host.");
            return;
        }

        ActionResult res = session.processAction(action);
        if (!res.isAccepted()) {
            sendErrorToClient("ACTION_REJECTED", res.getMessage());
            return;
        }
        broadcastStateLocked();
    }

    private void broadcastStateLocked() {
        BattleStateSnapshot snapForHost = session.toSnapshotFor(PlayerId.PLAYER_1);
        BattleStateSnapshot snapForClient = session.toSnapshotFor(PlayerId.PLAYER_2);

        if (session.getPhase() == MatchPhase.GAME_OVER) {
            PlayerId winnerId = snapForClient.getWinnerPlayerId();
            String winnerName = winnerId != null ? snapForClient.getTrainer(winnerId).getName() : "-";
            GameOverPayload over = new GameOverPayload(
                    winnerId, winnerName, snapForClient.isSurrendered(),
                    snapForClient.getStatusMessage(), snapForClient);
            network.send(NetworkMessage.of(MessageType.GAME_OVER, PlayerId.PLAYER_1.name(), over));
        } else {
            network.send(NetworkMessage.of(MessageType.STATE_UPDATE, PlayerId.PLAYER_1.name(), snapForClient));
        }

        dispatchUi(() -> {
            if (!closed.get() && listener != null) {
                listener.onStateUpdated(snapForHost, PlayerId.PLAYER_1);
            }
        });
    }

    private void sendErrorToClient(String code, String message) {
        network.send(NetworkMessage.of(MessageType.ERROR, PlayerId.PLAYER_1.name(),
                new StatusPayload(code, message)));
    }

    @Override
    public void onDisconnected(String reason) {
        if (closed.get()) return;
        boolean matchStarted;
        boolean alreadyOver;
        synchronized (stateLock) {
            matchStarted = session != null;
            alreadyOver = session != null && session.getPhase() == MatchPhase.GAME_OVER;
        }
        if (alreadyOver) return;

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
        boolean matchStarted;
        synchronized (stateLock) {
            matchStarted = session != null;
        }
        dispatchUi(() -> {
            if (closed.get()) return;
            if (!matchStarted && lobbyCallback != null) {
                lobbyCallback.onLobbyError(message);
            } else if (listener != null) {
                listener.onActionRejected(message);
            }
        });
    }

    private void notifyRejectedUi(String reason) {
        dispatchUi(() -> {
            if (!closed.get() && listener != null) {
                listener.onActionRejected(reason);
            }
        });
    }

    private void dispatchUi(Runnable task) {
        uiDispatcher.accept(task);
    }
}
