package animon;

import animon.controller.BattleViewListener;
import animon.controller.OfflineBattleController;
import animon.data.GameSeeder;
import animon.model.BattleStateSnapshot;
import animon.model.MatchPhase;
import animon.model.MatchSession;
import animon.model.PlayerAction;
import animon.model.PlayerId;
import animon.util.Acak;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Random;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MatchSessionSnapshotTest {

    private GameSeeder seeder;

    @BeforeEach
    void setUp() throws Exception {
        Acak.set(new Random(42L));
        seeder = GameSeeder.dariClasspath();
    }

    @Test
    void modelBattleAndControllerPackagesHaveNoUiImports() throws Exception {
        Path root = Path.of("src/main/java/animon");
        for (String pkg : new String[] {"model", "battle", "controller"}) {
            try (Stream<Path> files = Files.walk(root.resolve(pkg))) {
                for (Path f : files.filter(p -> p.toString().endsWith(".java")).toList()) {
                    String content = Files.readString(f);
                    assertFalse(content.contains("import javax.swing"), "Dilarang import Swing di " + f);
                    assertFalse(content.contains("import java.awt"), "Dilarang import AWT di " + f);
                    assertFalse(content.contains("import javafx"), "Dilarang import JavaFX di " + f);
                }
            }
        }
    }

    @Test
    void battleStateSnapshotRoundTripsIdenticallyViaGson() {
        MatchSession session = MatchSession.untukLan(seeder, "Alpha", "Beta", 2);
        assertGsonRoundTrip(session.toSnapshot());

        // Setup opener P1 -> P2 -> Draft Initial P1
        assertTrue(session.processAction(PlayerAction.selectOpener(PlayerId.PLAYER_1, 0)).isAccepted());
        assertTrue(session.processAction(PlayerAction.selectOpener(PlayerId.PLAYER_2, 1)).isAccepted());
        assertEquals(MatchPhase.DRAFT_INITIAL, session.getPhase());
        assertGsonRoundTrip(session.toSnapshot());

        // Reject out-of-turn action
        assertFalse(session.processAction(PlayerAction.draftPick(PlayerId.PLAYER_2, 0)).isAccepted());

        // Draft 2 items each -> enters Battle
        assertTrue(session.processAction(PlayerAction.draftPick(PlayerId.PLAYER_1, 0)).isAccepted());
        assertTrue(session.processAction(PlayerAction.draftPick(PlayerId.PLAYER_1, 0)).isAccepted());
        assertTrue(session.processAction(PlayerAction.draftPick(PlayerId.PLAYER_2, 0)).isAccepted());
        assertTrue(session.processAction(PlayerAction.draftPick(PlayerId.PLAYER_2, 0)).isAccepted());
        assertEquals(MatchPhase.BATTLE_ACTION, session.getPhase());
        assertGsonRoundTrip(session.toSnapshot());

        // Perform combat action and verify snapshot round-trip again
        PlayerId active = session.getActiveTurnPlayerId();
        assertTrue(session.processAction(PlayerAction.basicAttack(active)).isAccepted());
        assertGsonRoundTrip(session.toSnapshot());
    }

    @Test
    void offlineControllerRunsFullMatchThroughShopToGameOver() {
        MatchSession session = MatchSession.dariDraftOffline(
                seeder,
                "Player 1", "Player 2",
                seeder.buatSemuaHewan().subList(0, 2), 0,
                seeder.buatSemuaHewan().subList(2, 4), 0
        );
        OfflineBattleController ctrl = new OfflineBattleController(session);
        AtomicReference<BattleStateSnapshot> latest = new AtomicReference<>();
        ctrl.setListener(new BattleViewListener() {
            @Override
            public void onStateUpdated(BattleStateSnapshot snapshot, PlayerId localPlayerId) {
                latest.set(snapshot);
            }

            @Override
            public void onActionRejected(String reason) {
                throw new AssertionError("Aksi tidak seharusnya ditolak: " + reason);
            }
        });
        ctrl.publishInitialState();

        boolean sawShop = false;
        int guard = 0;
        while (latest.get().getPhase() != MatchPhase.GAME_OVER && guard++ < 400) {
            BattleStateSnapshot s = latest.get();
            PlayerId p = s.getActiveTurnPlayerId();
            switch (s.getPhase()) {
                case DRAFT_INITIAL:
                case KILL_REWARD:
                    ctrl.submitAction(PlayerAction.draftPick(p, 0, "REJECT", -1));
                    break;
                case BATTLE_FORCED_SWITCH: {
                    int aliveIdx = firstAliveNonActive(s, p);
                    ctrl.submitAction(PlayerAction.forcedSwitch(p, aliveIdx));
                    break;
                }
                case BATTLE_ACTION:
                    if (!sawShop && s.getRound() <= 3) {
                        ctrl.submitAction(PlayerAction.defend(p));
                    } else {
                        ctrl.submitAction(PlayerAction.basicAttack(p));
                    }
                    break;
                case BATTLE_TURN_END_CONFIRM:
                    ctrl.submitAction(PlayerAction.confirmTurnEnd(p));
                    break;
                case SHOP:
                    sawShop = true;
                    assertGsonRoundTrip(s);
                    ctrl.submitAction(PlayerAction.shopDone(p));
                    break;
                default:
                    throw new IllegalStateException("Fase tak terduga: " + s.getPhase());
            }
        }

        BattleStateSnapshot end = latest.get();
        assertTrue(sawShop, "Fase Toko harus terpicu setelah Ronde 3");
        assertEquals(MatchPhase.GAME_OVER, end.getPhase(), "Laga harus selesai dengan GAME_OVER");
        assertNotNull(end.getWinnerPlayerId());
        assertFalse(end.getReplaySteps().isEmpty());
        assertGsonRoundTrip(end);
    }

    private static int firstAliveNonActive(BattleStateSnapshot s, PlayerId p) {
        var t = s.getTrainer(p);
        for (int i = 0; i < t.getTeam().size(); i++) {
            if (!t.getTeam().get(i).isFainted() && i != t.getActiveCreatureIndex()) return i;
        }
        return 0;
    }

    private static void assertGsonRoundTrip(BattleStateSnapshot original) {
        String json = BattleStateSnapshot.toJson(original);
        assertFalse(json.contains("\n"), "Snapshot JSON harus single-line untuk NDJSON");
        BattleStateSnapshot restored = BattleStateSnapshot.fromJson(json);
        assertEquals(original, restored, "Snapshot setelah round-trip Gson harus identik");
    }
}
