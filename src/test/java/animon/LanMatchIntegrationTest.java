package animon;

import animon.controller.BattleViewListener;
import animon.controller.LanClientController;
import animon.controller.LanHostController;
import animon.data.GameSeeder;
import animon.gui.GameManager;
import animon.gui.MainFrame;
import animon.gui.tema.Tema;
import animon.model.BattleStateSnapshot;
import animon.model.MatchPhase;
import animon.model.PlayerAction;
import animon.model.PlayerId;
import animon.util.Acak;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.swing.SwingUtilities;
import java.awt.GraphicsEnvironment;
import java.nio.file.Path;
import java.util.Random;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LanMatchIntegrationTest {

    private static final int TEST_PORT = 5055;
    private GameSeeder seeder;

    @BeforeEach
    void setUp() throws Exception {
        Acak.set(new Random(99L));
        seeder = GameSeeder.dariClasspath();
    }

    @Test
    void fullOptionALanMatchRunsFromLobbyThroughShopAndKillRewardToGameOverAndRematch() throws Exception {
        // Match #1: Full flow SETUP_OPENER -> DRAFT_INITIAL -> BATTLE -> SHOP -> KILL_REWARD -> GAME_OVER
        runSingleLanMatch(TEST_PORT, true);

        // Match #2: Rematch immediately on the EXACT same port without restarting JVM
        runSingleLanMatch(TEST_PORT, false);
    }

    private void runSingleLanMatch(int port, boolean fullGameToEnd) throws Exception {
        BlockingQueue<BattleStateSnapshot> hostStates = new LinkedBlockingQueue<>();
        BlockingQueue<BattleStateSnapshot> clientStates = new LinkedBlockingQueue<>();
        BlockingQueue<String> clientRejects = new LinkedBlockingQueue<>();
        CountDownLatch hostReady = new CountDownLatch(1);
        CountDownLatch matchStarted = new CountDownLatch(2);

        LanHostController host = new LanHostController(seeder, "HostA", 2, port, Runnable::run);
        LanClientController client = new LanClientController("ClientB", Runnable::run);

        host.setListener(new BattleViewListener() {
            @Override public void onStateUpdated(BattleStateSnapshot s, PlayerId id) { hostStates.add(s); }
            @Override public void onActionRejected(String r) { throw new AssertionError("Host rejected: " + r); }
            @Override public void onDisconnected(String r) { }
        });

        client.setListener(new BattleViewListener() {
            @Override public void onStateUpdated(BattleStateSnapshot s, PlayerId id) { clientStates.add(s); }
            @Override public void onActionRejected(String r) { clientRejects.add(r); }
            @Override public void onDisconnected(String r) { }
        });

        try {
            host.startHosting(new LanHostController.LobbyCallback() {
                @Override public void onWaitingForClient(String lanIp, int p) { hostReady.countDown(); }
                @Override public void onClientJoined(String clientName) { matchStarted.countDown(); }
                @Override public void onLobbyError(String msg) { throw new AssertionError("Host lobby error: " + msg); }
            });
            assertTrue(hostReady.await(5, TimeUnit.SECONDS));

            client.connect("127.0.0.1", port, new LanClientController.LobbyCallback() {
                @Override public void onConnecting(String ip, int p) { }
                @Override public void onConnectedWaitingMatch(String r) { }
                @Override public void onMatchStarted() { matchStarted.countDown(); }
                @Override public void onLobbyError(String msg) { throw new AssertionError("Client lobby error: " + msg); }
            });
            assertTrue(matchStarted.await(5, TimeUnit.SECONDS), "Kedua sisi harus masuk pertandingan");

            BattleStateSnapshot hSnap = hostStates.poll(5, TimeUnit.SECONDS);
            BattleStateSnapshot cSnap = clientStates.poll(5, TimeUnit.SECONDS);
            assertNotNull(hSnap);
            assertNotNull(cSnap);
            assertEquals(MatchPhase.SETUP_OPENER, hSnap.getPhase());
            assertEquals(MatchPhase.SETUP_OPENER, cSnap.getPhase());
            assertEquals(PlayerId.PLAYER_1, hSnap.getActiveTurnPlayerId());

            // Uji validasi otoritatif Host: Client kirim aksi saat giliran Host -> harus ditolak!
            client.submitAction(PlayerAction.selectOpener(PlayerId.PLAYER_2, 0));
            String rejected = clientRejects.poll(5, TimeUnit.SECONDS);
            assertNotNull(rejected, "Aksi Client di luar giliran wajib ditolak oleh Host");

            if (!fullGameToEnd) {
                return;
            }

            boolean sawOpener = false;
            boolean sawDraft = false;
            boolean sawShop = false;
            boolean sawKillReward = false;

            int guard = 0;
            while (hSnap.getPhase() != MatchPhase.GAME_OVER && guard++ < 400) {
                assertEquals(hSnap.getPhase(), cSnap.getPhase(), "Fase Host dan Client harus sinkron");
                assertEquals(hSnap.getActiveTurnPlayerId(), cSnap.getActiveTurnPlayerId(),
                        "Giliran aktif Host dan Client harus sinkron");

                MatchPhase phase = hSnap.getPhase();
                PlayerId active = hSnap.getActiveTurnPlayerId();
                BattleStateSnapshot activeSnap = (active == PlayerId.PLAYER_1) ? hSnap : cSnap;

                PlayerAction nextAction;
                switch (phase) {
                    case SETUP_OPENER:
                        sawOpener = true;
                        nextAction = PlayerAction.selectOpener(active, 0);
                        break;
                    case DRAFT_INITIAL:
                        sawDraft = true;
                        nextAction = PlayerAction.draftPick(active, 0, "REJECT", -1);
                        break;
                    case KILL_REWARD:
                        sawKillReward = true;
                        nextAction = PlayerAction.draftPick(active, 0, "REJECT", -1);
                        break;
                    case BATTLE_FORCED_SWITCH:
                        nextAction = PlayerAction.forcedSwitch(active, firstAliveNonActive(activeSnap, active));
                        break;
                    case BATTLE_ACTION:
                        if (!sawShop && activeSnap.getRound() <= 3) {
                            nextAction = PlayerAction.defend(active);
                        } else {
                            nextAction = PlayerAction.basicAttack(active);
                        }
                        break;
                    case SHOP:
                        sawShop = true;
                        nextAction = PlayerAction.shopDone(active);
                        break;
                    default:
                        throw new IllegalStateException("Fase tak terduga di LAN: " + phase);
                }

                if (active == PlayerId.PLAYER_1) {
                    host.submitAction(nextAction);
                } else {
                    client.submitAction(nextAction);
                }

                hSnap = hostStates.poll(5, TimeUnit.SECONDS);
                cSnap = clientStates.poll(5, TimeUnit.SECONDS);
                assertNotNull(hSnap, "Host harus menerima state update pada langkah " + guard);
                assertNotNull(cSnap, "Client harus menerima state update pada langkah " + guard);
            }

            assertTrue(sawOpener, "Harus melewati fase SETUP_OPENER");
            assertTrue(sawDraft, "Harus melewati fase DRAFT_INITIAL");
            assertTrue(sawShop, "Harus melewati fase SHOP setelah ronde 3");
            assertTrue(sawKillReward, "Harus melewati fase KILL_REWARD saat menjatuhkan Animon lawan");
            assertEquals(MatchPhase.GAME_OVER, hSnap.getPhase());
            assertEquals(MatchPhase.GAME_OVER, cSnap.getPhase());
            assertEquals(hSnap.getWinnerPlayerId(), cSnap.getWinnerPlayerId());
            assertNotNull(hSnap.getWinnerPlayerId());
            assertFalse(cSnap.getReplaySteps().isEmpty(), "Client harus menerima replaySteps di GAME_OVER");
        } finally {
            client.close();
            host.close();
        }
    }

    @Test
    void hostHandlesAbruptMidMatchClientDisconnectCleanly() throws Exception {
        int port = TEST_PORT + 1;
        CountDownLatch hostReady = new CountDownLatch(1);
        CountDownLatch hostGotInitial = new CountDownLatch(1);
        CountDownLatch hostDisconnected = new CountDownLatch(1);
        AtomicReference<String> reasonRef = new AtomicReference<>();

        LanHostController host = new LanHostController(seeder, "HostX", 2, port, Runnable::run);
        LanClientController client = new LanClientController("ClientY", Runnable::run);

        host.setListener(new BattleViewListener() {
            @Override public void onStateUpdated(BattleStateSnapshot s, PlayerId id) { hostGotInitial.countDown(); }
            @Override public void onActionRejected(String r) { }
            @Override public void onDisconnected(String r) {
                reasonRef.set(r);
                hostDisconnected.countDown();
            }
        });
        client.setListener(new BattleViewListener() {
            @Override public void onStateUpdated(BattleStateSnapshot s, PlayerId id) { }
            @Override public void onActionRejected(String r) { }
            @Override public void onDisconnected(String r) { }
        });

        try {
            host.startHosting(new LanHostController.LobbyCallback() {
                @Override public void onWaitingForClient(String lanIp, int p) { hostReady.countDown(); }
                @Override public void onClientJoined(String clientName) { }
                @Override public void onLobbyError(String msg) { }
            });
            assertTrue(hostReady.await(5, TimeUnit.SECONDS));

            // Edge case: port sedang dipakai -> LanHostController wajib melaporkan pesan ramah ke lobby.
            CountDownLatch bindErrLatch = new CountDownLatch(1);
            AtomicReference<String> bindErrMsg = new AtomicReference<>();
            LanHostController duplicateHost = new LanHostController(seeder, "Dup", 2, port, Runnable::run);
            duplicateHost.startHosting(new LanHostController.LobbyCallback() {
                @Override public void onWaitingForClient(String lanIp, int p) { }
                @Override public void onClientJoined(String clientName) { }
                @Override public void onLobbyError(String msg) {
                    bindErrMsg.set(msg);
                    bindErrLatch.countDown();
                }
            });
            assertTrue(bindErrLatch.await(3, TimeUnit.SECONDS), "Harus menerima pesan BindException ramah");
            assertTrue(bindErrMsg.get().contains(String.valueOf(port)));
            duplicateHost.close();

            client.connect("127.0.0.1", port, new LanClientController.LobbyCallback() {
                @Override public void onConnecting(String ip, int p) { }
                @Override public void onConnectedWaitingMatch(String r) { }
                @Override public void onMatchStarted() { }
                @Override public void onLobbyError(String msg) { }
            });
            assertTrue(hostGotInitial.await(5, TimeUnit.SECONDS));

            // Putus Client di tengah laga
            client.close();
            assertTrue(hostDisconnected.await(5, TimeUnit.SECONDS),
                    "Host harus mendapat callback onDisconnected saat Client keluar di tengah laga");
            assertNotNull(reasonRef.get());
        } finally {
            client.close();
            host.close();
        }
    }

    @Test
    void swingLanLobbyOpensAndCancelsWithoutLeakingPort(@TempDir Path tempDir) throws Exception {
        if (GraphicsEnvironment.isHeadless()) return;
        int port = TEST_PORT + 2;
        SwingUtilities.invokeAndWait(() -> {
            Tema.pasang();
            Tema.setAnimasiAktif(false);
            GameManager gm = new GameManager(seeder, tempDir);
            MainFrame mf = new MainFrame(gm);
            gm.pasangFrame(mf);
            try {
                gm.prosesAksi("LAN_MENU");
                gm.mulaiHostLan("HostGui", 2, port);
                // Batal via tombol kembali menu -> harus menutup ServerSocket agar port bisa dipakai lagi.
                gm.konfirmasiKeMenuUtama();
                gm.prosesAksi("LAN_MENU");
                gm.mulaiHostLan("HostGui2", 2, port);
                gm.batalkanLanLobby();
            } finally {
                gm.tutupControllerAktif();
                mf.dispose();
            }
        });
    }

    private static int firstAliveNonActive(BattleStateSnapshot s, PlayerId p) {
        var t = s.getTrainer(p);
        for (int i = 0; i < t.getTeam().size(); i++) {
            if (!t.getTeam().get(i).isFainted() && i != t.getActiveCreatureIndex()) return i;
        }
        return 0;
    }
}
