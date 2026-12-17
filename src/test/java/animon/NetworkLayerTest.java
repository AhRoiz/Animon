package animon;

import animon.data.GameSeeder;
import animon.model.BattleStateSnapshot;
import animon.model.MatchSession;
import animon.model.PlayerAction;
import animon.model.PlayerId;
import animon.network.GameClient;
import animon.network.HostServer;
import animon.network.NetworkListener;
import animon.network.NetworkUtils;
import animon.network.protocol.JoinRequestPayload;
import animon.network.protocol.MatchStartPayload;
import animon.network.protocol.MessageType;
import animon.network.protocol.NetworkMessage;
import org.junit.jupiter.api.Test;

import java.net.BindException;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NetworkLayerTest {

    @Test
    void exchangesNdjsonMessagesOverLocalhostAndHandlesAbruptDisconnect() throws Exception {
        GameSeeder seeder = GameSeeder.dariClasspath();
        MatchSession session = MatchSession.untukLan(seeder, "HostUser", "ClientUser", 2);

        BlockingQueue<NetworkMessage> hostInbox = new LinkedBlockingQueue<>();
        BlockingQueue<NetworkMessage> clientInbox = new LinkedBlockingQueue<>();
        CountDownLatch hostConnected = new CountDownLatch(1);
        CountDownLatch clientConnected = new CountDownLatch(1);
        CountDownLatch hostDisconnected = new CountDownLatch(1);
        AtomicReference<String> disconnectReason = new AtomicReference<>();

        HostServer host = new HostServer(NetworkUtils.DEFAULT_PORT, new NetworkListener() {
            @Override
            public void onConnected(String remoteAddress) { hostConnected.countDown(); }

            @Override
            public void onMessageReceived(NetworkMessage message) { hostInbox.add(message); }

            @Override
            public void onDisconnected(String reason) {
                disconnectReason.set(reason);
                hostDisconnected.countDown();
            }

            @Override
            public void onError(String message, Throwable cause) {
                throw new AssertionError("Host error: " + message, cause);
            }
        });

        GameClient client = new GameClient(new NetworkListener() {
            @Override
            public void onConnected(String remoteAddress) { clientConnected.countDown(); }

            @Override
            public void onMessageReceived(NetworkMessage message) { clientInbox.add(message); }

            @Override
            public void onDisconnected(String reason) { }

            @Override
            public void onError(String message, Throwable cause) {
                throw new AssertionError("Client error: " + message, cause);
            }
        });

        try {
            host.start();

            // Pastikan BindException dilempar bila port 5000 sudah dipakai.
            HostServer duplicate = new HostServer(NetworkUtils.DEFAULT_PORT, new NetworkListener() {
                @Override public void onConnected(String r) {}
                @Override public void onMessageReceived(NetworkMessage m) {}
                @Override public void onDisconnected(String r) {}
                @Override public void onError(String m, Throwable c) {}
            });
            assertThrows(BindException.class, duplicate::start);

            client.connect("127.0.0.1", NetworkUtils.DEFAULT_PORT);
            assertTrue(hostConnected.await(5, TimeUnit.SECONDS), "Host harus menerima koneksi Client");
            assertTrue(clientConnected.await(5, TimeUnit.SECONDS), "Client harus tersambung ke Host");

            // 1. Client kirim JOIN_REQUEST
            NetworkMessage joinMsg = NetworkMessage.of(
                    MessageType.JOIN_REQUEST, "CLIENT", new JoinRequestPayload("ClientUser"));
            assertFalse(joinMsg.toNdjson().contains("\n"));
            assertTrue(client.send(joinMsg));

            NetworkMessage receivedJoin = hostInbox.poll(5, TimeUnit.SECONDS);
            assertNotNull(receivedJoin);
            assertEquals(MessageType.JOIN_REQUEST, receivedJoin.getType());
            assertEquals("ClientUser", receivedJoin.payloadAs(JoinRequestPayload.class).getPlayerName());

            // 2. Host kirim MATCH_START dengan snapshot awal
            BattleStateSnapshot initialSnap = session.toSnapshotFor(PlayerId.PLAYER_2);
            MatchStartPayload startPayload = new MatchStartPayload(
                    PlayerId.PLAYER_2, "HostUser", "ClientUser", 2, initialSnap);
            assertTrue(host.send(NetworkMessage.of(MessageType.MATCH_START, "PLAYER_1", startPayload)));

            NetworkMessage receivedStart = clientInbox.poll(5, TimeUnit.SECONDS);
            assertNotNull(receivedStart);
            assertEquals(MessageType.MATCH_START, receivedStart.getType());
            MatchStartPayload parsedStart = receivedStart.payloadAs(MatchStartPayload.class);
            assertEquals(PlayerId.PLAYER_2, parsedStart.getAssignedPlayerId());
            assertEquals(initialSnap, parsedStart.getInitialSnapshot());

            // 3. Host proses aksi pembuka P1, kirim STATE_UPDATE, lalu Client kirim PLAYER_ACTION
            assertTrue(session.processAction(PlayerAction.selectOpener(PlayerId.PLAYER_1, 0)).isAccepted());
            BattleStateSnapshot afterP1 = session.toSnapshotFor(PlayerId.PLAYER_2);
            assertTrue(host.send(NetworkMessage.of(MessageType.STATE_UPDATE, "PLAYER_1", afterP1)));

            NetworkMessage receivedUpdate = clientInbox.poll(5, TimeUnit.SECONDS);
            assertNotNull(receivedUpdate);
            assertEquals(MessageType.STATE_UPDATE, receivedUpdate.getType());
            assertEquals(afterP1, receivedUpdate.payloadAs(BattleStateSnapshot.class));

            PlayerAction clientAction = PlayerAction.selectOpener(PlayerId.PLAYER_2, 1);
            assertTrue(client.send(NetworkMessage.of(MessageType.PLAYER_ACTION, "PLAYER_2", clientAction)));

            NetworkMessage receivedAction = hostInbox.poll(5, TimeUnit.SECONDS);
            assertNotNull(receivedAction);
            assertEquals(MessageType.PLAYER_ACTION, receivedAction.getType());
            assertEquals(clientAction, receivedAction.payloadAs(PlayerAction.class));

            // 4. Uji putus koneksi mendadak oleh Client (tanpa mengirim DISCONNECT)
            client.disconnect();
            assertTrue(hostDisconnected.await(5, TimeUnit.SECONDS),
                    "Host harus mendeteksi putus koneksi Client secara bersih");
            assertNotNull(disconnectReason.get());
        } finally {
            client.disconnect();
            host.disconnect();
        }
    }

    @Test
    void detectsValidIpv4String() {
        String ip = NetworkUtils.detectLanIpv4();
        assertNotNull(ip);
        assertTrue(ip.matches("\\d+\\.\\d+\\.\\d+\\.\\d+"), "Harus format IPv4 valid: " + ip);
    }
}
