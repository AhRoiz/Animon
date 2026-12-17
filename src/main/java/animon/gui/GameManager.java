package animon.gui;

import animon.battle.BattleEngine;
import animon.battle.DamageCalculator;
import animon.battle.ElemenChart;
import animon.battle.TypeChart;
import animon.controller.BattleController;
import animon.controller.BattleViewListener;
import animon.controller.LanClientController;
import animon.controller.LanHostController;
import animon.controller.OfflineBattleController;
import animon.data.GameSeeder;
import animon.enums.TargetSkill;
import animon.gui.komponen.DialogPixel;
import animon.gui.panel.BattlePanel;
import animon.gui.panel.ShopPanel;
import animon.gui.riwayat.LangkahReplay;
import animon.gui.riwayat.RekamanPertandingan;
import animon.gui.riwayat.RiwayatRepository;
import animon.gui.riwayat.SimpananRepository;
import animon.gui.riwayat.SimpananRepository.SesiTersimpan;
import animon.model.BattleStateSnapshot;
import animon.model.BattleStateSnapshot.BuffSnapshot;
import animon.model.BattleStateSnapshot.CreatureSnapshot;
import animon.model.BattleStateSnapshot.ItemSnapshot;
import animon.model.BattleStateSnapshot.ReplayStepSnapshot;
import animon.model.BattleStateSnapshot.TrainerSnapshot;
import animon.model.Hewan;
import animon.model.MatchPhase;
import animon.model.MatchSession;
import animon.model.PlayerAction;
import animon.model.PlayerId;
import animon.util.Acak;

import javax.swing.SwingUtilities;
import java.io.IOException;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Koordinator Swing GUI yang menghubungkan seluruh layar ke {@link BattleController}
 * (offline hotseat via {@link OfflineBattleController}, maupun LAN pada fase berikutnya).
 */
public final class GameManager implements BattleViewListener {

    private static final DateTimeFormatter FORMAT_WAKTU = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final GameSeeder seeder;
    private final RiwayatRepository riwayatRepo;
    private final SimpananRepository simpananRepo;

    private MainFrame frame;
    private HistoryFrame jendelaRiwayat;

    private BattleController controller;
    private BattleStateSnapshot snapshotAktif;
    private PlayerId localPlayerId;
    private PlayerId lastRenderedActivePlayer;
    private MatchPhase lastRenderedPhase;
    private boolean riwayatTersimpanUntukLaga;

    public GameManager(GameSeeder seeder, Path folderPenyimpanan) {
        this.seeder = Objects.requireNonNull(seeder, "seeder");
        Objects.requireNonNull(folderPenyimpanan, "folderPenyimpanan");
        this.riwayatRepo = new RiwayatRepository(folderPenyimpanan);
        this.simpananRepo = new SimpananRepository(folderPenyimpanan);
    }

    public void pasangFrame(MainFrame mainFrame) {
        this.frame = Objects.requireNonNull(mainFrame);
    }

    public GameSeeder getSeeder() {
        return seeder;
    }

    public int getJumlahKatalogHewan() {
        return seeder.getJumlahHewan();
    }

    public int getJumlahKatalogItem() {
        return seeder.getSemuaItem().size();
    }

    public String getRingkasanSimpanan() {
        return simpananRepo.ringkasanSimpanan();
    }

    public boolean isPertarunganAktif() {
        return controller != null && snapshotAktif != null && snapshotAktif.getPhase() != MatchPhase.GAME_OVER;
    }

    public boolean isMultiplayerAktif() {
        return controller != null && controller.isMultiplayer();
    }

    /** Memasang controller aktif (dipakai untuk mode offline maupun LAN Host/Client). */
    public void pasangController(BattleController baru) {
        tutupControllerAktif();
        this.controller = Objects.requireNonNull(baru, "controller");
        this.snapshotAktif = null;
        this.localPlayerId = baru.getLocalPlayerId();
        this.lastRenderedActivePlayer = null;
        this.lastRenderedPhase = null;
        this.riwayatTersimpanUntukLaga = false;
        if (frame != null) frame.getBattlePanel().resetAnimasi();
        this.controller.setListener(this);
    }

    public void tutupControllerAktif() {
        if (controller != null) {
            try {
                controller.close();
            } catch (Exception ignored) {
            }
            controller = null;
        }
        snapshotAktif = null;
        localPlayerId = null;
        lastRenderedActivePlayer = null;
        lastRenderedPhase = null;
        riwayatTersimpanUntukLaga = false;
    }

    /** Titik masuk event tombol GUI sesuai kontrak arsitektur. */
    public void prosesAksi(String aksi) {
        if (aksi == null || frame == null) return;
        switch (aksi) {
            case "NEW_GAME":
                tutupControllerAktif();
                frame.bukaSetup();
                break;
            case "LOAD_GAME":
                muatPermainanTersimpan();
                break;
            case "LAN_MENU":
                tutupControllerAktif();
                frame.bukaLanLobby();
                break;
            case "HISTORY":
                bukaRiwayat();
                break;
            case "EXIT":
                keluarAplikasi();
                break;
            case "KEMBALI_MENU":
                konfirmasiKeMenuUtama();
                break;
            case "FIGHT":
                if (pastikanBolehAksiBattle()) {
                    frame.getBattlePanel().tampilkanMenuFight(snapshotAktif, localPlayerId);
                }
                break;
            case "SERANG_BIASA":
                if (pastikanBolehAksiBattle()) {
                    kirimAksiBattle(PlayerAction.basicAttack(localPlayerId));
                }
                break;
            case "GUNAKAN_SKILL":
                siapkanSkill();
                break;
            case "SWITCH":
                bukaMenuSwitch();
                break;
            case "ITEM":
                bukaMenuItem();
                break;
            case "DEFEND":
                if (pastikanBolehAksiBattle()) {
                    kirimAksiBattle(PlayerAction.defend(localPlayerId));
                }
                break;
            case "INFO":
                tampilkanInfoPertarungan();
                break;
            case "SIMPAN":
                simpanManual();
                break;
            case "MENYERAH":
                konfirmasiMenyerah();
                break;
            default:
                break;
        }
    }

    public List<List<Hewan>> buatPasanganTimAcak(int ukuran) {
        List<Hewan> kolam = seeder.buatSemuaHewan();
        Collections.shuffle(kolam, Acak.get());
        int n = Math.max(1, Math.min(ukuran, kolam.size() / 2));
        List<Hewan> tim1 = new ArrayList<>();
        List<Hewan> tim2 = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            tim1.add(kolam.get(i * 2));
            tim2.add(kolam.get(i * 2 + 1));
        }
        return List.of(tim1, tim2);
    }

    public void mulaiHostLan(String namaHost, int ukuranTim, int port) {
        LanHostController host = new LanHostController(
                seeder, namaHost, ukuranTim, port, SwingUtilities::invokeLater);
        pasangController(host);
        host.startHosting(new LanHostController.LobbyCallback() {
            @Override
            public void onWaitingForClient(String lanIp, int boundPort) {
                frame.getLanLobbyPanel().setModeMenungguHost(lanIp, boundPort);
            }

            @Override
            public void onClientJoined(String clientName) {
                frame.getLanLobbyPanel().setStatus("Lawan bergabung (" + clientName + ")! Memulai pertandingan...");
            }

            @Override
            public void onLobbyError(String message) {
                tutupControllerAktif();
                frame.getLanLobbyPanel().setModeIdle("ERROR: " + message);
            }
        });
    }

    public void mulaiJoinLan(String namaClient, String hostIp, int port) {
        LanClientController client = new LanClientController(namaClient, SwingUtilities::invokeLater);
        pasangController(client);
        client.connect(hostIp, port, new LanClientController.LobbyCallback() {
            @Override
            public void onConnecting(String ip, int p) {
                frame.getLanLobbyPanel().setModeMenghubungkanClient(ip, p);
            }

            @Override
            public void onConnectedWaitingMatch(String remoteInfo) {
                frame.getLanLobbyPanel().setStatus("Terhubung ke " + remoteInfo + "! Menunggu Host memulai...");
            }

            @Override
            public void onMatchStarted() {
                frame.getLanLobbyPanel().setStatus("Pertandingan LAN dimulai!");
            }

            @Override
            public void onLobbyError(String message) {
                tutupControllerAktif();
                frame.getLanLobbyPanel().setModeIdle("ERROR: " + message);
            }
        });
    }

    public void batalkanLanLobby() {
        tutupControllerAktif();
    }

    public void mulaiDraftAwal(String nama1, String nama2,
                               List<Hewan> tim1, int pembuka1,
                               List<Hewan> tim2, int pembuka2) {
        MatchSession session = MatchSession.dariDraftOffline(seeder, nama1, nama2, tim1, pembuka1, tim2, pembuka2);
        OfflineBattleController ctrl = new OfflineBattleController(session);
        pasangController(ctrl);

        TrainerSnapshot p1 = session.toSnapshot().getPlayer1();
        TrainerSnapshot p2 = session.toSnapshot().getPlayer2();
        frame.tampilkanTransisi(
                "PERSIAPAN " + p1.getName().toUpperCase(),
                "Serahkan perangkat kepada " + p1.getName() + ". " + p2.getName() + " jangan mengintip.",
                "Fase: Draft Item Awal (4 opsi pilih 2)",
                () -> {
                    lastRenderedActivePlayer = PlayerId.PLAYER_1;
                    lastRenderedPhase = MatchPhase.DRAFT_INITIAL;
                    ctrl.publishInitialState();
                });
    }

    private void muatPermainanTersimpan() {
        if (!simpananRepo.adaSimpanan()) {
            DialogPixel.info(frame, "BELUM ADA SIMPANAN",
                    "Belum ada pertarungan yang tersimpan.\n\n"
                            + "Mulai laga lewat NEW GAME. Progres tersimpan otomatis di awal tiap giliran "
                            + "atau kapan saja lewat tombol SIMPAN di layar Battle.");
            return;
        }
        try {
            SesiTersimpan sesi = simpananRepo.muat(seeder);
            List<ReplayStepSnapshot> replay = new ArrayList<>();
            for (LangkahReplay l : sesi.getLangkahTerekam()) {
                replay.add(new ReplayStepSnapshot(
                        l.getNomorLangkah(), l.getRonde(),
                        l.getPelakuTrainer(), l.getPelakuHewan(),
                        l.getHpPelakuSebelum(), l.getHpPelakuSesudah(), l.getMaxHpPelaku(),
                        l.getTargetTrainer(), l.getTargetHewan(),
                        l.getHpTargetSebelum(), l.getHpTargetSesudah(), l.getMaxHpTarget(),
                        l.getRingkasanAksi(), l.getLog()));
            }
            MatchSession session = MatchSession.dariSimpananOffline(
                    seeder, sesi.getEngine(), sesi.getLogLawan(), replay);
            OfflineBattleController ctrl = new OfflineBattleController(session);
            pasangController(ctrl);

            BattleStateSnapshot snap = ctrl.getCurrentSnapshot();
            TrainerSnapshot aktif = snap.getTrainer(snap.getActiveTurnPlayerId());
            frame.tampilkanTransisi(
                    "SESI PERTANDINGAN DIMUAT",
                    "Serahkan perangkat kepada " + aktif.getName() + ".",
                    "Ronde " + snap.getRound() + " · Disimpan pada " + sesi.getWaktuSimpan(),
                    () -> {
                        lastRenderedActivePlayer = snap.getActiveTurnPlayerId();
                        lastRenderedPhase = snap.getPhase();
                        ctrl.publishInitialState();
                    });
        } catch (IOException | RuntimeException ex) {
            DialogPixel.info(frame, "GAGAL MEMUAT SIMPANAN",
                    "Berkas simpanan tidak dapat dibaca: " + ex.getMessage()
                            + "\nMulai NEW GAME untuk membuat sesi baru.");
        }
    }

    // =================================================================== BattleViewListener

    @Override
    public void onStateUpdated(BattleStateSnapshot snapshot, PlayerId viewerId) {
        if (frame == null || snapshot == null) return;
        PlayerId prevActive = this.lastRenderedActivePlayer;
        MatchPhase prevPhase = this.lastRenderedPhase;
        this.snapshotAktif = snapshot;
        this.localPlayerId = viewerId;

        boolean multi = isMultiplayerAktif();

        // Pada mode offline hotseat, sisipkan layar transisi gelap saat perpindahan giliran antar pemain.
        if (!multi && prevActive != null && snapshot.getPhase() != MatchPhase.GAME_OVER) {
            boolean gantiPemain = snapshot.getActiveTurnPlayerId() != prevActive;
            boolean baruMasukBattleDariDraft = prevPhase == MatchPhase.DRAFT_INITIAL
                    && (snapshot.getPhase() == MatchPhase.BATTLE_ACTION
                        || snapshot.getPhase() == MatchPhase.BATTLE_FORCED_SWITCH);
            boolean baruSelesaiToko = prevPhase == MatchPhase.SHOP
                    && (snapshot.getPhase() == MatchPhase.BATTLE_ACTION
                        || snapshot.getPhase() == MatchPhase.BATTLE_FORCED_SWITCH);
            if (gantiPemain || baruMasukBattleDariDraft) {
                TrainerSnapshot lama = snapshot.getTrainer(prevActive);
                TrainerSnapshot baru = snapshot.getTrainer(snapshot.getActiveTurnPlayerId());
                String judul;
                String konteks;
                if (snapshot.getPhase() == MatchPhase.DRAFT_INITIAL) {
                    judul = "PERSIAPAN " + lama.getName().toUpperCase() + " SELESAI.";
                    konteks = "Fase: Draft Item Awal (4 opsi pilih 2)";
                } else if (baruMasukBattleDariDraft) {
                    judul = "PERSIAPAN SELESAI!";
                    konteks = baru.getName() + " bergerak lebih dulu ("
                            + baru.getActiveCreature().getName() + " unggul Speed).";
                } else if (snapshot.getPhase() == MatchPhase.SHOP) {
                    judul = "BELANJA " + lama.getName().toUpperCase() + " SELESAI.";
                    konteks = "Fase Toko dibuka untuk " + baru.getName() + " sebelum bertarung.";
                } else {
                    judul = "GILIRAN " + lama.getName().toUpperCase() + " SELESAI.";
                    konteks = "Selanjutnya: Ronde " + snapshot.getRound();
                }
                if (!baruSelesaiToko || gantiPemain) {
                    frame.tampilkanTransisi(
                            judul,
                            "Serahkan perangkat kepada " + baru.getName() + ". Pemain lain jangan mengintip.",
                            konteks,
                            () -> renderSnapshotLangsung(snapshot, viewerId, false));
                    return;
                }
            }
        }

        renderSnapshotLangsung(snapshot, viewerId, multi);
    }

    private void renderSnapshotLangsung(BattleStateSnapshot snapshot, PlayerId viewerId, boolean multi) {
        this.lastRenderedActivePlayer = snapshot.getActiveTurnPlayerId();
        this.lastRenderedPhase = snapshot.getPhase();

        if (!multi && (snapshot.getPhase() == MatchPhase.BATTLE_ACTION
                || snapshot.getPhase() == MatchPhase.BATTLE_FORCED_SWITCH)) {
            simpanOtomatis();
        }

        switch (snapshot.getPhase()) {
            case SETUP_OPENER:
                frame.getLanOpenerPanel().segarkan(snapshot, viewerId,
                        idx -> controller.submitAction(PlayerAction.selectOpener(viewerId, idx)));
                frame.tampilkanLayar(MainFrame.LAYAR_OPENER);
                break;

            case DRAFT_INITIAL:
            case KILL_REWARD:
                frame.getDraftPanel().segarkan(snapshot, viewerId, multi,
                        (optIdx, decision, slot) -> controller.submitAction(
                                PlayerAction.draftPick(viewerId, optIdx, decision, slot)));
                frame.tampilkanLayar(MainFrame.LAYAR_DRAFT);
                break;

            case SHOP:
                frame.getShopPanel().segarkan(snapshot, viewerId, multi, new ShopPanel.ShopHandler() {
                    @Override
                    public void onBuy(int stockIndex) {
                        controller.submitAction(PlayerAction.shopBuy(viewerId, stockIndex));
                    }

                    @Override
                    public void onSell(int inventorySlot) {
                        controller.submitAction(PlayerAction.shopSell(viewerId, inventorySlot));
                    }

                    @Override
                    public void onDone() {
                        controller.submitAction(PlayerAction.shopDone(viewerId));
                    }
                });
                frame.tampilkanLayar(MainFrame.LAYAR_SHOP);
                break;

            case BATTLE_FORCED_SWITCH:
            case BATTLE_ACTION:
            case BATTLE_TURN_END_CONFIRM:
                renderLayarBattle(snapshot, viewerId, multi);
                break;

            case GAME_OVER:
                renderLayarGameOver(snapshot, viewerId, multi);
                break;

            default:
                break;
        }
    }

    private void renderLayarBattle(BattleStateSnapshot snapshot, PlayerId viewerId, boolean multi) {
        BattlePanel bp = frame.getBattlePanel();
        frame.tampilkanLayar(MainFrame.LAYAR_BATTLE);
        bp.segarkanDariSnapshot(snapshot, viewerId, multi);

        boolean giliranSaya = snapshot.getActiveTurnPlayerId() == viewerId;
        TrainerSnapshot aktif = snapshot.getTrainer(snapshot.getActiveTurnPlayerId());

        if (!giliranSaya) {
            bp.tampilkanMenunggu("<b>MENUNGGU GILIRAN " + aktif.getName().toUpperCase() + "</b><br><br>"
                    + "Lawan sedang menentukan aksi.<br>Kontrol aktif otomatis saat giliranmu tiba.");
            return;
        }

        if (snapshot.getPhase() == MatchPhase.BATTLE_FORCED_SWITCH) {
            TrainerSnapshot saya = snapshot.getTrainer(viewerId);
            bp.setPesan(saya.getActiveCreature().getName() + " pingsan! Pilih Animon pengganti (gratis).");
            bp.tampilkanPemilihHewan("WAJIB GANTI ANIMON PINGSAN (GRATIS)", saya, true,
                    idx -> kirimAksiBattle(PlayerAction.forcedSwitch(viewerId, idx)));
        } else if (snapshot.getPhase() == MatchPhase.BATTLE_TURN_END_CONFIRM) {
            TrainerSnapshot berikut = snapshot.getOpponentOf(viewerId);
            bp.tampilkanPascaAksi(
                    "Aksi giliran <b>" + aktif.getName() + "</b> selesai.",
                    "SELESAIKAN GILIRAN", "Serahkan ke " + berikut.getName(),
                    () -> controller.submitAction(PlayerAction.confirmTurnEnd(viewerId)));
        } else {
            bp.tampilkanMenuUtama();
        }
    }

    private void renderLayarGameOver(BattleStateSnapshot snapshot, PlayerId viewerId, boolean multi) {
        rekamAkhirPertandingan(snapshot, multi);
        BattlePanel bp = frame.getBattlePanel();
        frame.tampilkanLayar(MainFrame.LAYAR_BATTLE);
        bp.segarkanDariSnapshot(snapshot, viewerId, multi);

        TrainerSnapshot menang = snapshot.getWinnerPlayerId() != null
                ? snapshot.getTrainer(snapshot.getWinnerPlayerId()) : null;
        String namaMenang = menang != null ? menang.getName() : "-";
        bp.setPesan("Pertarungan berakhir: " + namaMenang + " menang!");
        bp.tampilkanPascaAksi(
                (snapshot.isSurrendered() ? "Lawan menyerah! " : "Semua Animon lawan tumbang! ")
                        + "<b>" + namaMenang + "</b> memenangkan laga.",
                "LIHAT HASIL LAGA", "Buka ringkasan akhir pertandingan",
                () -> tampilkanDialogAkhir(snapshot, multi));
    }

    @Override
    public void onActionRejected(String reason) {
        if (frame == null || snapshotAktif == null) return;
        switch (snapshotAktif.getPhase()) {
            case SETUP_OPENER:
                frame.getLanOpenerPanel().setPesan(reason);
                break;
            case DRAFT_INITIAL:
            case KILL_REWARD:
                frame.getDraftPanel().segarkan(snapshotAktif, localPlayerId, isMultiplayerAktif(),
                        (optIdx, decision, slot) -> controller.submitAction(
                                PlayerAction.draftPick(localPlayerId, optIdx, decision, slot)));
                frame.getDraftPanel().setPesan(reason);
                break;
            case SHOP:
                frame.getShopPanel().setPesan(reason);
                break;
            case BATTLE_FORCED_SWITCH:
                renderLayarBattle(snapshotAktif, localPlayerId, isMultiplayerAktif());
                frame.getBattlePanel().setPesan(reason);
                break;
            default:
                frame.getBattlePanel().setPesan(reason);
                if (snapshotAktif.getActiveTurnPlayerId() == localPlayerId
                        && snapshotAktif.getPhase() == MatchPhase.BATTLE_ACTION) {
                    frame.getBattlePanel().tampilkanMenuUtama();
                }
                break;
        }
    }

    @Override
    public void onDisconnected(String reason) {
        tutupControllerAktif();
        if (frame != null) {
            DialogPixel.info(frame, "KONEKSI TERPUTUS",
                    (reason == null || reason.isBlank())
                            ? "Koneksi LAN terputus. Kembali ke Menu Utama."
                            : reason + "\n\nKembali ke Menu Utama.");
            frame.kembaliKeMenuUtama();
        }
    }

    // =================================================================== Aksi Battle dari View

    private boolean pastikanBolehAksiBattle() {
        if (controller == null || snapshotAktif == null || localPlayerId == null) return false;
        if (snapshotAktif.getPhase() == MatchPhase.GAME_OVER) return false;
        if (snapshotAktif.getActiveTurnPlayerId() != localPlayerId) return false;
        return snapshotAktif.getPhase() == MatchPhase.BATTLE_ACTION;
    }

    private void kirimAksiBattle(PlayerAction action) {
        if (isMultiplayerAktif()) {
            frame.getBattlePanel().kunciInputMenunggu("<b>MENGIRIM AKSI...</b><br><br>Menunggu konfirmasi dari Host.");
        }
        controller.submitAction(action);
    }

    private void siapkanSkill() {
        if (!pastikanBolehAksiBattle()) return;
        TrainerSnapshot saya = snapshotAktif.getTrainer(localPlayerId);
        CreatureSnapshot aktif = saya.getActiveCreature();
        String alasan = aktif.getSkill().getDisabledReason();
        BattlePanel bp = frame.getBattlePanel();
        if (alasan != null) {
            bp.setPesan(alasan);
            return;
        }
        if (TargetSkill.KAWAN.name().equals(aktif.getSkill().getTarget())) {
            bp.tampilkanPemilihHewan("PILIH KAWAN UNTUK " + aktif.getSkill().getName().toUpperCase(),
                    saya, false, idx -> kirimAksiBattle(PlayerAction.useSkill(localPlayerId, idx)));
        } else {
            kirimAksiBattle(PlayerAction.useSkill(localPlayerId, -1));
        }
    }

    private void bukaMenuSwitch() {
        if (!pastikanBolehAksiBattle()) return;
        TrainerSnapshot saya = snapshotAktif.getTrainer(localPlayerId);
        BattlePanel bp = frame.getBattlePanel();
        if (saya.getAliveCount() <= 1) {
            bp.setPesan("Tidak ada Animon lain yang masih bisa bertarung.");
            return;
        }
        bp.tampilkanPemilihHewan("SWITCH ANIMON (MEMAKAN GILIRAN)", saya, false,
                idx -> kirimAksiBattle(PlayerAction.switchCreature(localPlayerId, idx)));
    }

    private void bukaMenuItem() {
        if (!pastikanBolehAksiBattle()) return;
        TrainerSnapshot saya = snapshotAktif.getTrainer(localPlayerId);
        BattlePanel bp = frame.getBattlePanel();
        if (saya.getInventory().isEmpty()) {
            bp.setPesan("Tas kosong (0/6). Dapatkan item dari Kill Reward atau Fase Toko.");
            return;
        }
        bp.tampilkanPemilihItem(saya);
    }

    public void pilihSlotItemBattle(int slot) {
        if (!pastikanBolehAksiBattle()) return;
        TrainerSnapshot saya = snapshotAktif.getTrainer(localPlayerId);
        if (slot < 0 || slot >= saya.getInventory().size()) return;
        ItemSnapshot item = saya.getInventory().get(slot);

        if (saya.getTeam().size() == 1) {
            kirimAksiBattle(PlayerAction.useItem(localPlayerId, slot, 0));
        } else {
            String judul = "TARGET " + item.getName().toUpperCase()
                    + (item.isForFainted() ? " (KHUSUS PINGSAN)" : "");
            frame.getBattlePanel().tampilkanPemilihHewan(judul, saya, false,
                    idx -> kirimAksiBattle(PlayerAction.useItem(localPlayerId, slot, idx)));
        }
    }

    private void konfirmasiMenyerah() {
        if (!pastikanBolehAksiBattle()) return;
        TrainerSnapshot saya = snapshotAktif.getTrainer(localPlayerId);
        if (!DialogPixel.konfirmasi(frame, "KONFIRMASI MENYERAH",
                saya.getName() + ", yakin ingin menyerah? Lawan langsung dinyatakan menang.")) {
            return;
        }
        kirimAksiBattle(PlayerAction.surrender(localPlayerId));
    }

    // =================================================================== Simpanan & Riwayat

    private MatchSession sesiOffline() {
        if (controller instanceof OfflineBattleController off) {
            return off.getSession();
        }
        return null;
    }

    private void simpanOtomatis() {
        MatchSession sesi = sesiOffline();
        if (sesi == null || sesi.getEngine() == null || sesi.getEngine().isSelesai()) return;
        try {
            simpananRepo.simpan(LocalDateTime.now().format(FORMAT_WAKTU),
                    sesi.getEngine(), sesi.getLogLawan(), konversiReplay(sesi.getReplaySteps()));
        } catch (IOException ignored) {
        }
    }

    private void simpanManual() {
        if (isMultiplayerAktif()) {
            frame.getBattlePanel().setPesan("Simpan/Muat tidak tersedia pada mode LAN Multiplayer.");
            return;
        }
        MatchSession sesi = sesiOffline();
        if (sesi == null || sesi.getEngine() == null || sesi.getEngine().isSelesai()) return;
        try {
            String waktu = LocalDateTime.now().format(FORMAT_WAKTU);
            simpananRepo.simpan(waktu, sesi.getEngine(), sesi.getLogLawan(),
                    konversiReplay(sesi.getReplaySteps()));
            frame.getBattlePanel().setPesan("Pertarungan disimpan (" + waktu + "). Dapat dilanjutkan via LOAD GAME.");
        } catch (IOException ex) {
            DialogPixel.info(frame, "GAGAL MENYIMPAN", "Tidak dapat menulis berkas simpanan: " + ex.getMessage());
        }
    }

    private void rekamAkhirPertandingan(BattleStateSnapshot snapshot, boolean multi) {
        if (riwayatTersimpanUntukLaga) return;
        riwayatTersimpanUntukLaga = true;
        if (!multi) simpananRepo.hapus();

        TrainerSnapshot t1 = snapshot.getPlayer1();
        TrainerSnapshot t2 = snapshot.getPlayer2();
        TrainerSnapshot menang = snapshot.getWinnerPlayerId() != null
                ? snapshot.getTrainer(snapshot.getWinnerPlayerId()) : null;

        RekamanPertandingan rekaman = new RekamanPertandingan(
                0L,
                LocalDateTime.now().format(FORMAT_WAKTU),
                t1.getName(),
                t2.getName(),
                menang != null ? menang.getName() : "-",
                snapshot.isSurrendered(),
                snapshot.getRound(),
                ringkasTim(t1),
                ringkasTim(t2),
                konversiReplay(snapshot.getReplaySteps()));
        riwayatRepo.simpan(rekaman);
    }

    private static List<LangkahReplay> konversiReplay(List<ReplayStepSnapshot> sumber) {
        List<LangkahReplay> hasil = new ArrayList<>();
        if (sumber == null) return hasil;
        for (ReplayStepSnapshot r : sumber) {
            hasil.add(new LangkahReplay(
                    r.getNomorLangkah(), r.getRonde(),
                    r.getPelakuTrainer(), r.getPelakuHewan(),
                    r.getHpPelakuSebelum(), r.getHpPelakuSesudah(), r.getMaxHpPelaku(),
                    r.getTargetTrainer(), r.getTargetHewan(),
                    r.getHpTargetSebelum(), r.getHpTargetSesudah(), r.getMaxHpTarget(),
                    r.getRingkasanAksi(), r.getLog()));
        }
        return hasil;
    }

    private static String ringkasTim(TrainerSnapshot t) {
        List<String> nama = new ArrayList<>();
        for (CreatureSnapshot h : t.getTeam()) {
            nama.add(h.getName() + "(" + h.getHp() + "/" + h.getMaxHp() + ")");
        }
        return String.join(", ", nama);
    }

    private void tampilkanDialogAkhir(BattleStateSnapshot snapshot, boolean multi) {
        TrainerSnapshot t1 = snapshot.getPlayer1();
        TrainerSnapshot t2 = snapshot.getPlayer2();
        TrainerSnapshot menang = snapshot.getWinnerPlayerId() != null
                ? snapshot.getTrainer(snapshot.getWinnerPlayerId()) : null;

        StringBuilder sb = new StringBuilder();
        sb.append("PEMENANG: ").append(menang != null ? menang.getName().toUpperCase() : "-");
        if (snapshot.isSurrendered()) sb.append(" (lawan menyerah)");
        sb.append("\nTotal ronde: ").append(snapshot.getRound())
          .append("  |  Langkah terekam: ").append(snapshot.getReplaySteps().size()).append("\n\n");

        for (TrainerSnapshot t : new TrainerSnapshot[] {t1, t2}) {
            sb.append(t.getName()).append(t == menang ? " [MENANG]" : "").append('\n');
            sb.append("  Kill: ").append(t.getKills())
              .append("  |  Animon hidup: ").append(t.getAliveCount()).append('/').append(t.getTeam().size())
              .append("  |  Gold: ").append(t.getGold()).append("G\n");
            sb.append("  Tim: ").append(ringkasTim(t)).append("\n\n");
        }
        sb.append("Pertandingan telah disimpan ke Riwayat & Replay.");

        int p = DialogPixel.pilih(frame, "PERTANDINGAN SELESAI", sb.toString(),
                "BUKA REPLAY", multi ? "LOBBY LAN" : "MAIN LAGI", "MENU UTAMA");
        tutupControllerAktif();
        if (p == 0) {
            frame.kembaliKeMenuUtama();
            bukaRiwayat();
        } else if (p == 1) {
            if (multi) frame.bukaLanLobby();
            else frame.bukaSetup();
        } else {
            frame.kembaliKeMenuUtama();
        }
    }

    private void tampilkanInfoPertarungan() {
        if (snapshotAktif == null || localPlayerId == null) return;
        TrainerSnapshot aku = snapshotAktif.getTrainer(localPlayerId);
        TrainerSnapshot lawan = snapshotAktif.getOpponentOf(localPlayerId);
        StringBuilder sb = new StringBuilder();
        sb.append("SIKLUS ELEMEN\n  ").append(ElemenChart.ringkasan()).append("  (Normal netral)\n")
          .append("  Mengenai kelemahan = damage x2 + ONE MORE.\n")
          .append("  Serangan Biasa berelemen Normal; Skill memakai elemen Animon.\n\n");

        sb.append("INTERAKSI TIPE FISIK\n");
        for (String s : TypeChart.ringkasan()) sb.append("  ").append(s).append('\n');

        sb.append("\nATURAN TEMPUR\n")
          .append("  DEFEND: damage diterima x").append(DamageCalculator.MULT_DEFEND).append(" sampai giliranmu berikutnya.\n")
          .append("  CRITICAL: damage x").append(DamageCalculator.MULT_CRIT).append(" + ONE MORE (maks 1x per giliran).\n")
          .append("  KILL: +").append(BattleEngine.GOLD_PER_KILL).append("G + pilih 1 item Kill Reward.\n")
          .append("  TOKO: terbuka tiap ").append(MatchSession.SHOP_SETIAP_RONDE)
          .append(" ronde (+").append(MatchSession.BONUS_GOLD_FASE_TOKO).append("G).\n\n");

        sb.append("TIM KAMU: ").append(aku.getName()).append('\n');
        for (int i = 0; i < aku.getTeam().size(); i++) {
            CreatureSnapshot h = aku.getTeam().get(i);
            sb.append("  - ").append(h.getName()).append(" Lv").append(h.getLevel())
              .append(" [").append(h.getRoleLabel()).append(" · ")
              .append(h.getTipeLabel()).append('/').append(h.getElemenLabel()).append("]")
              .append(i == aku.getActiveCreatureIndex() ? " (AKTIF)" : "").append('\n');
            sb.append(String.format("    HP %d/%d  MP %d/%d  ATK %d  DEF %d  SPD %d  EVA %d%%  CRIT %d%%%n",
                    h.getHp(), h.getMaxHp(), h.getMana(), h.getMaxMana(),
                    h.getAttack(), h.getDefense(), h.getSpeed(),
                    h.getEvasion(), h.getCritChance()));
            sb.append("    Skill: ").append(h.getSkill().getName()).append(" (")
              .append(h.getSkill().getManaCost()).append(" MP) - ").append(h.getSkill().getSummary()).append('\n');
            sb.append("    Pasif: ").append(h.getPassiveDescription()).append('\n');
            if (!h.getBuffs().isEmpty()) {
                List<String> bf = new ArrayList<>();
                for (BuffSnapshot b : h.getBuffs()) bf.add(b.getLabel());
                sb.append("    Buff: ").append(String.join(", ", bf)).append('\n');
            }
        }

        CreatureSnapshot musuh = lawan.getActiveCreature();
        sb.append("\nANIMON LAWAN DI ARENA (").append(lawan.getName()).append(")\n");
        sb.append("  ").append(musuh.getName()).append(" Lv").append(musuh.getLevel())
          .append(" [").append(musuh.getRoleLabel()).append(" · ")
          .append(musuh.getTipeLabel()).append('/').append(musuh.getElemenLabel()).append("]\n");
        sb.append("  HP ").append(musuh.getHp()).append('/').append(musuh.getMaxHp())
          .append("  |  Pasif: ").append(musuh.getPassiveDescription()).append('\n');

        DialogPixel.teksPanjang(frame, "PANDUAN & DETAIL TIM", sb.toString());
    }

    public void bukaRiwayat() {
        if (jendelaRiwayat != null && jendelaRiwayat.isDisplayable()) {
            jendelaRiwayat.muatData();
            jendelaRiwayat.toFront();
            jendelaRiwayat.requestFocus();
            return;
        }
        jendelaRiwayat = new HistoryFrame(frame, riwayatRepo);
        jendelaRiwayat.setVisible(true);
    }

    public void konfirmasiKeMenuUtama() {
        if (isPertarunganAktif()) {
            String pesan = isMultiplayerAktif()
                    ? "Keluar sekarang akan memutus koneksi LAN dan mengakhiri laga.\nKembali ke Menu Utama?"
                    : "Pertarungan yang sedang berjalan sudah disimpan otomatis.\nKembali ke Menu Utama sekarang?";
            if (!isMultiplayerAktif()) simpanOtomatis();
            if (!DialogPixel.konfirmasi(frame, "KEMBALI KE MENU UTAMA", pesan)) {
                return;
            }
        }
        tutupControllerAktif();
        frame.kembaliKeMenuUtama();
    }

    private void keluarAplikasi() {
        if (DialogPixel.konfirmasi(frame, "KELUAR PERMAINAN", "Tutup aplikasi ANIMON: Elemental Clash?")) {
            tutupControllerAktif();
            if (jendelaRiwayat != null) jendelaRiwayat.dispose();
            frame.dispose();
        }
    }
}
