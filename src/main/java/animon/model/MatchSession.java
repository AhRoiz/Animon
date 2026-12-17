package animon.model;

import animon.battle.BattleEngine;
import animon.battle.HasilAksi;
import animon.data.GameSeeder;
import animon.enums.TargetSkill;
import animon.item.Item;
import animon.kontrak.PenanganInventoryPenuh;
import animon.kontrak.PenanganInventoryPenuh.Keputusan;
import animon.model.BattleStateSnapshot.ItemSnapshot;
import animon.model.BattleStateSnapshot.ReplayStepSnapshot;
import animon.model.BattleStateSnapshot.TrainerSnapshot;
import animon.sistem.Gacha;
import animon.sistem.Shop;
import animon.util.Acak;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Orkestrator alur pertandingan Animon yang 100% headless (bebas import UI).
 * Mengelola seluruh state machine (Setup Opener, Draft Item Awal, Battle, Forced Switch,
 * One More, Kill Reward, Shop tiap 3 ronde, dan Game Over) dengan mendelegasikan
 * seluruh perhitungan tempur ke {@link BattleEngine}.
 */
public final class MatchSession {

    public static final int GOLD_AWAL = 150;
    public static final int SHOP_SETIAP_RONDE = 3;
    public static final int BONUS_GOLD_FASE_TOKO = 40;
    public static final int OPSI_GACHA = 4;
    public static final int PILIH_DRAFT_ITEM = 2;
    public static final int PILIH_KILL_REWARD = 1;
    private static final int MAKS_LOG_LAN = 80;

    /** Hasil pemrosesan satu {@link PlayerAction}. */
    public static final class ActionResult {
        private final boolean accepted;
        private final String message;
        private final boolean turnHandedOff;

        private ActionResult(boolean accepted, String message, boolean turnHandedOff) {
            this.accepted = accepted;
            this.message = message;
            this.turnHandedOff = turnHandedOff;
        }

        public static ActionResult accepted(String message, boolean turnHandedOff) {
            return new ActionResult(true, message, turnHandedOff);
        }

        public static ActionResult rejected(String reason) {
            return new ActionResult(false, reason, false);
        }

        public boolean isAccepted()      { return accepted; }
        public String getMessage()       { return message; }
        public boolean isTurnHandedOff() { return turnHandedOff; }
    }

    private final Gacha gacha;
    private final Shop shop;
    private final Trainer p1;
    private final Trainer p2;
    private final boolean autoAdvanceTurn;

    private BattleEngine engine;
    private MatchPhase phase;
    private PlayerId activeTurnPlayerId;
    private long revision = 1;

    private boolean oneMoreActive;
    private boolean pendingOneMore;
    private int pendingKillRewards;

    private String draftTitle = "";
    private int remainingDraftPicks;
    private final List<Item> currentDraftOptions = new ArrayList<>();

    private boolean shopFirstPlayerDone;
    private PlayerId shopSecondPlayer;
    private String shopMessage = "";

    private String statusMessage = "";
    private String lastActionSummary = "";

    private final List<String> battleLog = new ArrayList<>();
    private final List<String> logPublikGiliran = new ArrayList<>();
    private List<String> logLawan = new ArrayList<>();
    private final List<ReplayStepSnapshot> replaySteps = new ArrayList<>();

    private MatchSession(GameSeeder seeder, Trainer p1, Trainer p2, boolean autoAdvanceTurn) {
        Objects.requireNonNull(seeder, "seeder");
        this.gacha = new Gacha(seeder.getSemuaItem());
        this.shop = new Shop(seeder.getSemuaItem());
        this.p1 = Objects.requireNonNull(p1, "p1");
        this.p2 = Objects.requireNonNull(p2, "p2");
        this.autoAdvanceTurn = autoAdvanceTurn;
    }

    /**
     * Membuat sesi LAN penuh (Option A): tim acak dibagikan seimbang untuk kedua pemain,
     * dimulai dari {@link MatchPhase#SETUP_OPENER} lalu Draft Item Awal, Battle, Kill Reward, dan Shop.
     */
    public static MatchSession untukLan(GameSeeder seeder, String namaP1, String namaP2, int ukuranTim) {
        String n1 = (namaP1 == null || namaP1.isBlank()) ? "Host" : namaP1.trim();
        String n2 = (namaP2 == null || namaP2.isBlank()) ? "Client" : namaP2.trim();
        if (n1.equalsIgnoreCase(n2)) n2 = n2 + " (2)";

        List<Hewan> kolam = seeder.buatSemuaHewan();
        Collections.shuffle(kolam, Acak.get());
        int n = Math.max(1, Math.min(ukuranTim, Math.min(Trainer.MAKS_TIM, kolam.size() / 2)));

        Trainer t1 = new Trainer(n1, GOLD_AWAL);
        Trainer t2 = new Trainer(n2, GOLD_AWAL);
        for (int i = 0; i < n; i++) {
            t1.tambahHewan(kolam.get(i * 2));
            t2.tambahHewan(kolam.get(i * 2 + 1));
        }

        MatchSession s = new MatchSession(seeder, t1, t2, true);
        s.phase = MatchPhase.SETUP_OPENER;
        s.activeTurnPlayerId = PlayerId.PLAYER_1;
        s.statusMessage = t1.getNama() + ", pilih Animon pembuka dari timmu.";
        return s;
    }

    /**
     * Membuat sesi offline hotseat mulai dari fase Draft Item Awal (setelah SetupPanel selesai).
     */
    public static MatchSession dariDraftOffline(GameSeeder seeder,
                                                String namaP1, String namaP2,
                                                List<Hewan> tim1, int pembuka1,
                                                List<Hewan> tim2, int pembuka2) {
        Trainer t1 = new Trainer(namaP1, GOLD_AWAL);
        for (Hewan h : tim1) t1.tambahHewan(h);
        if (pembuka1 > 0 && pembuka1 < tim1.size()) t1.switchHewan(pembuka1);

        Trainer t2 = new Trainer(namaP2, GOLD_AWAL);
        for (Hewan h : tim2) t2.tambahHewan(h);
        if (pembuka2 > 0 && pembuka2 < tim2.size()) t2.switchHewan(pembuka2);

        MatchSession s = new MatchSession(seeder, t1, t2, false);
        s.mulaiDraftAwal(PlayerId.PLAYER_1);
        return s;
    }

    /**
     * Memulihkan sesi offline dari berkas simpanan {@code savegame.json}.
     */
    public static MatchSession dariSimpananOffline(GameSeeder seeder, BattleEngine engine,
                                                   List<String> logLawan,
                                                   List<ReplayStepSnapshot> langkahTerekam) {
        Objects.requireNonNull(engine, "engine");
        MatchSession s = new MatchSession(seeder, engine.getPemain(0), engine.getPemain(1), false);
        s.engine = engine;
        s.logLawan = logLawan == null ? new ArrayList<>() : new ArrayList<>(logLawan);
        if (langkahTerekam != null) s.replaySteps.addAll(langkahTerekam);
        s.mulaiGiliranBaru();
        return s;
    }

    // =================================================================== Pemrosesan Aksi

    public ActionResult processAction(PlayerAction action) {
        if (action == null || action.getType() == null || action.getPlayerId() == null) {
            return ActionResult.rejected("Aksi tidak valid.");
        }
        if (phase == MatchPhase.GAME_OVER) {
            return ActionResult.rejected("Pertandingan sudah berakhir.");
        }
        if (action.getPlayerId() != activeTurnPlayerId) {
            return ActionResult.rejected("Bukan giliran " + trainerOf(action.getPlayerId()).getNama() + ".");
        }

        switch (phase) {
            case SETUP_OPENER:
                return prosesSetupOpener(action);
            case DRAFT_INITIAL:
                return prosesDraftAwal(action);
            case BATTLE_FORCED_SWITCH:
                return prosesGantiPaksa(action);
            case BATTLE_ACTION:
                return prosesAksiBattle(action);
            case KILL_REWARD:
                return prosesKillReward(action);
            case BATTLE_TURN_END_CONFIRM:
                return prosesKonfirmasiAkhirGiliran(action);
            case SHOP:
                return prosesShop(action);
            default:
                return ActionResult.rejected("Fase tidak mendukung aksi ini.");
        }
    }

    private ActionResult prosesSetupOpener(PlayerAction action) {
        if (action.getType() != PlayerAction.ActionType.SELECT_OPENER) {
            return ActionResult.rejected("Pilih Animon pembuka terlebih dahulu.");
        }
        Trainer t = trainerOf(activeTurnPlayerId);
        int idx = action.getTargetIndex();
        if (idx < 0 || idx >= t.getTim().size()) {
            return ActionResult.rejected("Indeks Animon pembuka tidak valid.");
        }
        if (idx != t.getIndexAktif()) {
            HasilAksi sw = t.switchHewan(idx);
            if (!sw.isBerhasil()) return ActionResult.rejected(sw.getAlasanGagal());
        }
        lastActionSummary = "PEMBUKA: " + t.getHewanAktif().getNama();

        if (activeTurnPlayerId == PlayerId.PLAYER_1) {
            activeTurnPlayerId = PlayerId.PLAYER_2;
            statusMessage = p2.getNama() + ", pilih Animon pembuka dari timmu.";
            revision++;
            return ActionResult.accepted(statusMessage, true);
        }

        mulaiDraftAwal(PlayerId.PLAYER_1);
        revision++;
        return ActionResult.accepted(statusMessage, true);
    }

    private void mulaiDraftAwal(PlayerId player) {
        phase = MatchPhase.DRAFT_INITIAL;
        activeTurnPlayerId = player;
        draftTitle = "DRAFT ITEM AWAL";
        currentDraftOptions.clear();
        currentDraftOptions.addAll(gacha.acakOpsi(OPSI_GACHA));
        remainingDraftPicks = Math.min(PILIH_DRAFT_ITEM, currentDraftOptions.size());
        statusMessage = trainerOf(player).getNama() + ", pilih " + remainingDraftPicks + " item awal.";
    }

    private ActionResult prosesDraftAwal(PlayerAction action) {
        if (action.getType() != PlayerAction.ActionType.DRAFT_PICK) {
            return ActionResult.rejected("Pilih item draft terlebih dahulu.");
        }
        Trainer t = trainerOf(activeTurnPlayerId);
        ActionResult pick = terapkanPilihanItem(t, action);
        if (!pick.isAccepted()) return pick;

        remainingDraftPicks--;
        if (remainingDraftPicks > 0 && !currentDraftOptions.isEmpty()) {
            statusMessage = pick.getMessage() + " Pilih " + remainingDraftPicks + " item lagi.";
            revision++;
            return ActionResult.accepted(statusMessage, false);
        }

        currentDraftOptions.clear();
        if (activeTurnPlayerId == PlayerId.PLAYER_1) {
            mulaiDraftAwal(PlayerId.PLAYER_2);
            revision++;
            return ActionResult.accepted(statusMessage, true);
        }

        // Kedua pemain selesai draft awal -> mulai BattleEngine!
        engine = new BattleEngine(p1, p2);
        battleLog.clear();
        logPublikGiliran.clear();
        logLawan = new ArrayList<>();
        replaySteps.clear();
        mulaiGiliranBaru();
        revision++;
        return ActionResult.accepted("Pertarungan dimulai!", true);
    }

    private ActionResult prosesGantiPaksa(PlayerAction action) {
        if (action.getType() != PlayerAction.ActionType.FORCED_SWITCH
                && action.getType() != PlayerAction.ActionType.SWITCH_CREATURE) {
            return ActionResult.rejected("Animon aktif pingsan! Pilih Animon pengganti (gratis).");
        }
        Trainer aktif = engine.getPemainAktif();
        Trainer lawan = engine.getLawan();
        Hewan musuh = lawan.getHewanAktif();
        int hpMusuh = musuh.getHp();

        HasilAksi h = engine.gantiPaksa(action.getTargetIndex());
        if (!h.isBerhasil()) return ActionResult.rejected(h.getAlasanGagal());

        tambahLog(h.getLog());
        Hewan baru = aktif.getHewanAktif();
        lastActionSummary = "GANTI PAKSA -> " + baru.getNama();
        catatLangkah(lastActionSummary,
                aktif, baru, baru.getHp(), baru.getHp(), baru.getMaxHp(),
                lawan, musuh, hpMusuh, musuh.getHp(), musuh.getMaxHp(),
                h.getLog());

        phase = MatchPhase.BATTLE_ACTION;
        statusMessage = baru.getNama() + " siap bertarung! Pilih aksi giliranmu.";
        revision++;
        return ActionResult.accepted(statusMessage, false);
    }

    private ActionResult prosesAksiBattle(PlayerAction action) {
        if (engine == null || engine.isSelesai()) {
            return ActionResult.rejected("Pertarungan sudah selesai.");
        }
        if (engine.perluGantiPaksa()) {
            phase = MatchPhase.BATTLE_FORCED_SWITCH;
            return ActionResult.rejected("Kirim Animon pengganti terlebih dahulu.");
        }

        Trainer pelaku = engine.getPemainAktif();
        Trainer lawan = engine.getLawan();
        Hewan hPelaku = pelaku.getHewanAktif();
        Hewan hMusuh = lawan.getHewanAktif();
        int hpPelakuAwal = hPelaku.getHp();
        int maxPelakuAwal = hPelaku.getMaxHp();
        int hpMusuhAwal = hMusuh.getHp();
        int maxMusuhAwal = hMusuh.getMaxHp();

        switch (action.getType()) {
            case BASIC_ATTACK: {
                HasilAksi hasil = engine.serang();
                return selesaikanAksiTempur("FIGHT: Serangan Biasa", hasil,
                        pelaku, hPelaku, hpPelakuAwal, maxPelakuAwal,
                        lawan, hMusuh, hpMusuhAwal, maxMusuhAwal);
            }
            case USE_SKILL: {
                Hewan kawan = null;
                if (hPelaku.getSkill().getTarget() == TargetSkill.KAWAN) {
                    int idx = action.getTargetIndex();
                    if (idx < 0 || idx >= pelaku.getTim().size()) {
                        return ActionResult.rejected("Pilih kawan dari tim sendiri.");
                    }
                    kawan = pelaku.getTim().get(idx);
                }
                Hewan targetRekam = kawan != null ? kawan
                        : (hPelaku.getSkill().getTarget() == TargetSkill.DIRI ? hPelaku : hMusuh);
                Trainer pemilikTarget = (kawan != null || targetRekam == hPelaku) ? pelaku : lawan;
                int hpTargetAwal = targetRekam.getHp();
                int maxTargetAwal = targetRekam.getMaxHp();
                String namaSkill = hPelaku.getSkill().getNama();

                HasilAksi hasil = engine.skill(kawan);
                return selesaikanAksiTempur("SKILL: " + namaSkill, hasil,
                        pelaku, hPelaku, hpPelakuAwal, maxPelakuAwal,
                        pemilikTarget, targetRekam, hpTargetAwal, maxTargetAwal);
            }
            case SWITCH_CREATURE: {
                HasilAksi hasil = engine.ganti(action.getTargetIndex());
                if (!hasil.isBerhasil()) return ActionResult.rejected(hasil.getAlasanGagal());
                Hewan baru = pelaku.getHewanAktif();
                return selesaikanAksiTempur("SWITCH -> " + baru.getNama(), hasil,
                        pelaku, baru, baru.getHp(), baru.getMaxHp(),
                        lawan, hMusuh, hpMusuhAwal, maxMusuhAwal);
            }
            case USE_ITEM: {
                int slot = action.getInventorySlot();
                Item item = pelaku.getItem(slot);
                if (item == null) return ActionResult.rejected("Slot item tidak valid.");
                int idx = action.getTargetIndex();
                if (idx < 0 || idx >= pelaku.getTim().size()) {
                    return ActionResult.rejected("Target Animon tidak valid.");
                }
                Hewan target = pelaku.getTim().get(idx);
                int hpTargetAwal = target.getHp();
                int maxTargetAwal = target.getMaxHp();
                HasilAksi hasil = engine.pakaiItem(slot, target);
                return selesaikanAksiTempur("ITEM: " + item.getNama() + " -> " + target.getNama(), hasil,
                        pelaku, hPelaku, hpPelakuAwal, maxPelakuAwal,
                        pelaku, target, hpTargetAwal, maxTargetAwal);
            }
            case DEFEND: {
                HasilAksi hasil = engine.defend();
                return selesaikanAksiTempur("DEFEND", hasil,
                        pelaku, hPelaku, hpPelakuAwal, maxPelakuAwal,
                        lawan, hMusuh, hpMusuhAwal, maxMusuhAwal);
            }
            case SURRENDER: {
                engine.menyerah();
                List<String> baris = List.of(pelaku.getNama() + " menyerah dari pertandingan!");
                tambahLog(baris);
                lastActionSummary = "MENYERAH";
                catatLangkah("MENYERAH",
                        pelaku, hPelaku, hpPelakuAwal, hPelaku.getHp(), maxPelakuAwal,
                        lawan, hMusuh, hpMusuhAwal, hMusuh.getHp(), maxMusuhAwal,
                        baris);
                phase = MatchPhase.GAME_OVER;
                oneMoreActive = false;
                statusMessage = engine.getPemenang().getNama() + " menang (lawan menyerah)!";
                revision++;
                return ActionResult.accepted(statusMessage, false);
            }
            default:
                return ActionResult.rejected("Aksi tidak berlaku pada fase pertarungan.");
        }
    }

    private ActionResult selesaikanAksiTempur(String labelAksi, HasilAksi hasil,
                                              Trainer pelaku, Hewan hPelaku, int hpPAwal, int maxP,
                                              Trainer pemilikTarget, Hewan hTarget, int hpTAwal, int maxT) {
        if (!hasil.isBerhasil()) return ActionResult.rejected(hasil.getAlasanGagal());

        lastActionSummary = labelAksi;
        catatLangkah(labelAksi,
                pelaku, hPelaku, hpPAwal, hPelaku.getHp(), maxP,
                pemilikTarget, hTarget, hpTAwal, hTarget.getHp(), maxT,
                hasil.getLog());

        tambahLog(hasil.getLog());

        boolean dapatOneMore = !engine.isSelesai() && engine.ambilOneMore(hasil);
        if (dapatOneMore) {
            String pesanOm = "ONE MORE! " + engine.getHewanAktif().getNama() + " mendapat 1 aksi tambahan!";
            tambahLog(List.of(pesanOm));
        }
        pendingOneMore = dapatOneMore;

        if (engine.isSelesai()) {
            phase = MatchPhase.GAME_OVER;
            oneMoreActive = false;
            pendingOneMore = false;
            statusMessage = "Pertarungan berakhir: " + engine.getPemenang().getNama() + " menang!";
            revision++;
            return ActionResult.accepted(statusMessage, false);
        }

        if (!hasil.getKorban().isEmpty()) {
            pendingKillRewards = hasil.getKorban().size();
            mulaiKillRewardBerikutnya(hasil.getKorban().get(0).getNama());
            revision++;
            return ActionResult.accepted(statusMessage, false);
        }

        boolean handedOff = lanjutSetelahAksi();
        revision++;
        return ActionResult.accepted(statusMessage, handedOff);
    }

    private void mulaiKillRewardBerikutnya(String namaKorban) {
        phase = MatchPhase.KILL_REWARD;
        draftTitle = "KILL REWARD";
        currentDraftOptions.clear();
        currentDraftOptions.addAll(gacha.acakOpsi(OPSI_GACHA));
        remainingDraftPicks = Math.min(PILIH_KILL_REWARD, currentDraftOptions.size());
        String awalan = namaKorban != null ? (namaKorban + " tumbang! +" + BattleEngine.GOLD_PER_KILL + "G. ") : "";
        statusMessage = awalan + "Pilih 1 item Kill Reward.";
    }

    private ActionResult prosesKillReward(PlayerAction action) {
        if (action.getType() != PlayerAction.ActionType.DRAFT_PICK) {
            return ActionResult.rejected("Pilih 1 item Kill Reward terlebih dahulu.");
        }
        Trainer t = trainerOf(activeTurnPlayerId);
        ActionResult pick = terapkanPilihanItem(t, action);
        if (!pick.isAccepted()) return pick;

        pendingKillRewards--;
        if (pendingKillRewards > 0) {
            mulaiKillRewardBerikutnya(null);
            revision++;
            return ActionResult.accepted(statusMessage, false);
        }

        currentDraftOptions.clear();
        remainingDraftPicks = 0;
        boolean handedOff = lanjutSetelahAksi();
        revision++;
        return ActionResult.accepted(statusMessage, handedOff);
    }

    private boolean lanjutSetelahAksi() {
        if (pendingOneMore) {
            pendingOneMore = false;
            oneMoreActive = true;
            phase = MatchPhase.BATTLE_ACTION;
            statusMessage = "ONE MORE AKTIF! Pilih 1 aksi tambahan pada giliran ini.";
            return false;
        }
        oneMoreActive = false;
        if (autoAdvanceTurn) {
            tutupGiliranDanLanjut();
            return true;
        }
        phase = MatchPhase.BATTLE_TURN_END_CONFIRM;
        statusMessage = "Aksi selesai. Periksa log, lalu akhiri giliran.";
        return false;
    }

    private ActionResult prosesKonfirmasiAkhirGiliran(PlayerAction action) {
        if (action.getType() != PlayerAction.ActionType.CONFIRM_TURN_END) {
            return ActionResult.rejected("Konfirmasi akhir giliran terlebih dahulu.");
        }
        tutupGiliranDanLanjut();
        revision++;
        return ActionResult.accepted(statusMessage, true);
    }

    private void tutupGiliranDanLanjut() {
        PlayerId selesai = activeTurnPlayerId;
        List<String> akhir = engine.akhiriGiliran();
        logPublikGiliran.addAll(akhir);
        if (autoAdvanceTurn) {
            battleLog.addAll(akhir);
            pangkasLogLan();
        }
        logLawan = new ArrayList<>(logPublikGiliran);

        PlayerId berikut = idOf(engine.getPemainAktif());
        int rondeSelesai = engine.getRonde() - 1;

        if (engine.isRondeBaru() && rondeSelesai > 0 && rondeSelesai % SHOP_SETIAP_RONDE == 0) {
            shop.restok();
            p1.tambahGold(BONUS_GOLD_FASE_TOKO);
            p2.tambahGold(BONUS_GOLD_FASE_TOKO);
            shopFirstPlayerDone = false;
            shopSecondPlayer = berikut;
            phase = MatchPhase.SHOP;
            activeTurnPlayerId = selesai;
            shopMessage = "Bonus Fase Toko Ronde " + rondeSelesai + ": +" + BONUS_GOLD_FASE_TOKO + "G.";
            statusMessage = trainerOf(selesai).getNama() + " memasuki Fase Toko (Ronde " + rondeSelesai + ").";
            return;
        }

        mulaiGiliranBaru();
    }

    private ActionResult prosesShop(PlayerAction action) {
        Trainer t = trainerOf(activeTurnPlayerId);
        switch (action.getType()) {
            case SHOP_BUY: {
                int idx = action.getItemIndex();
                String alasan = shop.cekBeli(t, idx);
                if (alasan != null) return ActionResult.rejected(alasan);
                Item dibeli = shop.beli(t, idx);
                shopMessage = "Berhasil membeli " + dibeli.getNama() + " (-" + dibeli.getHargaBeli() + "G).";
                statusMessage = shopMessage;
                lastActionSummary = "TOKO: Beli " + dibeli.getNama();
                revision++;
                return ActionResult.accepted(shopMessage, false);
            }
            case SHOP_SELL: {
                int slot = action.getInventorySlot();
                if (slot < 0 || slot >= t.jumlahItem()) {
                    return ActionResult.rejected("Pilih slot inventory yang valid.");
                }
                String nama = t.getItem(slot).getNama();
                int gold = shop.jual(t, slot);
                shopMessage = "Menjual " + nama + " (+" + gold + "G).";
                statusMessage = shopMessage;
                lastActionSummary = "TOKO: Jual " + nama;
                revision++;
                return ActionResult.accepted(shopMessage, false);
            }
            case SHOP_DONE: {
                if (!shopFirstPlayerDone) {
                    shopFirstPlayerDone = true;
                    activeTurnPlayerId = shopSecondPlayer;
                    shopMessage = "Bonus Fase Toko: +" + BONUS_GOLD_FASE_TOKO + "G.";
                    statusMessage = trainerOf(shopSecondPlayer).getNama() + " memasuki Fase Toko.";
                    revision++;
                    return ActionResult.accepted(statusMessage, true);
                }
                mulaiGiliranBaru();
                revision++;
                return ActionResult.accepted(statusMessage, true);
            }
            default:
                return ActionResult.rejected("Gunakan aksi Beli, Jual, atau Keluar di Fase Toko.");
        }
    }

    private void mulaiGiliranBaru() {
        Trainer aktif = engine.getPemainAktif();
        Trainer lawan = engine.getLawan();
        activeTurnPlayerId = idOf(aktif);
        oneMoreActive = false;
        pendingOneMore = false;

        logPublikGiliran.clear();
        if (!autoAdvanceTurn) {
            battleLog.clear();
            if (!logLawan.isEmpty()) {
                battleLog.add("--- Giliran " + lawan.getNama() + " ---");
                battleLog.addAll(logLawan);
            }
        }
        battleLog.add("--- Giliran " + aktif.getNama() + " (Ronde " + engine.getRonde() + ") ---");

        List<String> awal = engine.mulaiGiliran();
        tambahLog(awal);

        if (engine.perluGantiPaksa()) {
            phase = MatchPhase.BATTLE_FORCED_SWITCH;
            statusMessage = aktif.getHewanAktif().getNama() + " pingsan! Pilih Animon pengganti (gratis).";
        } else {
            phase = MatchPhase.BATTLE_ACTION;
            statusMessage = "Giliran " + aktif.getNama() + " memilih aksi.";
        }
    }

    private ActionResult terapkanPilihanItem(Trainer t, PlayerAction action) {
        int idx = action.getItemIndex();
        if (idx < 0 || idx >= currentDraftOptions.size()) {
            return ActionResult.rejected("Nomor opsi item tidak valid.");
        }
        Item item = currentDraftOptions.get(idx);

        Keputusan keputusanPenuh = null;
        if (t.isInventoryPenuh()) {
            String d = action.getFullInventoryDecision();
            if (d == null || d.isBlank()) {
                return ActionResult.rejected("Inventory penuh (6/6). Pilih jual, buang, atau tolak item baru.");
            }
            switch (d.toUpperCase()) {
                case "SELL": {
                    int slot = action.getInventorySlot();
                    if (slot < 0 || slot >= t.jumlahItem()) {
                        return ActionResult.rejected("Slot jual inventory tidak valid.");
                    }
                    keputusanPenuh = Keputusan.jual(slot);
                    break;
                }
                case "DISCARD": {
                    int slot = action.getInventorySlot();
                    if (slot < 0 || slot >= t.jumlahItem()) {
                        return ActionResult.rejected("Slot buang inventory tidak valid.");
                    }
                    keputusanPenuh = Keputusan.buang(slot);
                    break;
                }
                case "REJECT":
                    keputusanPenuh = Keputusan.tolak();
                    break;
                default:
                    return ActionResult.rejected("Keputusan inventory penuh tidak dikenal: " + d);
            }
        }

        currentDraftOptions.remove(idx);
        final Keputusan kFinal = keputusanPenuh;
        PenanganInventoryPenuh penangan = (trainer, baru) -> kFinal != null ? kFinal : Keputusan.tolak();
        boolean masuk = t.tambahItem(item, penangan);
        lastActionSummary = masuk ? ("ITEM DRAFT: " + item.getNama()) : ("ITEM DRAFT: Lewati " + item.getNama());
        String msg = masuk
                ? item.getNama() + " masuk ke tas " + t.getNama() + "."
                : item.getNama() + " tidak diambil.";
        return ActionResult.accepted(msg, false);
    }

    private void tambahLog(List<String> baris) {
        if (baris == null || baris.isEmpty()) return;
        battleLog.addAll(baris);
        logPublikGiliran.addAll(baris);
        if (autoAdvanceTurn) pangkasLogLan();
    }

    private void pangkasLogLan() {
        while (battleLog.size() > MAKS_LOG_LAN) {
            battleLog.remove(0);
        }
    }

    private void catatLangkah(String ringkasan,
                              Trainer pelaku, Hewan hPelaku, int hpPAwal, int hpPAkhir, int maxP,
                              Trainer target, Hewan hTarget, int hpTAwal, int hpTAkhir, int maxT,
                              List<String> log) {
        replaySteps.add(new ReplayStepSnapshot(
                replaySteps.size() + 1,
                engine.getRonde(),
                pelaku.getNama(), hPelaku.getNama(), hpPAwal, hpPAkhir, maxP,
                target.getNama(), hTarget.getNama(), hpTAwal, hpTAkhir, maxT,
                ringkasan, log));
    }

    // =================================================================== Snapshot & Accessors

    /** Snapshot lengkap (tanpa menyembunyikan tas/draft; dipakai offline & pengujian). */
    public BattleStateSnapshot toSnapshot() {
        return buildSnapshot(null);
    }

    /**
     * Snapshot terfilter untuk pemain tertentu di mode LAN:
     * menyembunyikan isi tas & delayed buff milik lawan (kecuali saat GAME_OVER),
     * serta menyembunyikan opsi draft pribadi saat lawan sedang drafting.
     */
    public BattleStateSnapshot toSnapshotFor(PlayerId viewer) {
        return buildSnapshot(viewer);
    }

    private BattleStateSnapshot buildSnapshot(PlayerId viewer) {
        BattleStateSnapshot s = new BattleStateSnapshot();
        s.setRevision(revision);
        s.setPhase(phase);
        s.setActiveTurnPlayerId(activeTurnPlayerId);
        s.setRound(engine != null ? engine.getRonde() : 0);
        s.setOneMoreActive(oneMoreActive);
        s.setSurrendered(engine != null && engine.isMenyerah());
        if (engine != null && engine.getPemenang() != null) {
            s.setWinnerPlayerId(idOf(engine.getPemenang()));
        }
        s.setStatusMessage(statusMessage);
        s.setLastActionSummary(lastActionSummary);

        boolean hideP1Private = viewer != null && viewer != PlayerId.PLAYER_1 && phase != MatchPhase.GAME_OVER;
        boolean hideP2Private = viewer != null && viewer != PlayerId.PLAYER_2 && phase != MatchPhase.GAME_OVER;
        s.setPlayer1(TrainerSnapshot.from(PlayerId.PLAYER_1, p1, engine, hideP1Private));
        s.setPlayer2(TrainerSnapshot.from(PlayerId.PLAYER_2, p2, engine, hideP2Private));
        s.setBattleLog(battleLog);

        boolean tampilDraft = (phase == MatchPhase.DRAFT_INITIAL || phase == MatchPhase.KILL_REWARD)
                && (viewer == null || viewer == activeTurnPlayerId);
        s.setDraftTitle(draftTitle);
        s.setRemainingDraftPicks(remainingDraftPicks);
        if (tampilDraft) {
            List<ItemSnapshot> opts = new ArrayList<>();
            for (Item it : currentDraftOptions) opts.add(ItemSnapshot.from(it));
            s.setDraftOptions(opts);
        }

        if (phase == MatchPhase.SHOP) {
            s.setShopMessage(shopMessage);
            List<ItemSnapshot> stock = new ArrayList<>();
            for (Item it : shop.getStok()) stock.add(ItemSnapshot.from(it));
            s.setShopStock(stock);
        }

        if (phase == MatchPhase.GAME_OVER || viewer == null) {
            s.setReplaySteps(replaySteps);
        }
        return s;
    }

    public Trainer trainerOf(PlayerId id) {
        return id == PlayerId.PLAYER_1 ? p1 : p2;
    }

    public PlayerId idOf(Trainer t) {
        return t == p1 ? PlayerId.PLAYER_1 : PlayerId.PLAYER_2;
    }

    public BattleEngine getEngine()                       { return engine; }
    public Shop getShop()                                 { return shop; }
    public MatchPhase getPhase()                          { return phase; }
    public PlayerId getActiveTurnPlayerId()               { return activeTurnPlayerId; }
    public boolean isAutoAdvanceTurn()                    { return autoAdvanceTurn; }
    public List<String> getBattleLog()                    { return Collections.unmodifiableList(battleLog); }
    public List<String> getLogLawan()                     { return Collections.unmodifiableList(logLawan); }
    public List<Item> getCurrentDraftOptions()            { return Collections.unmodifiableList(currentDraftOptions); }
    public int getRemainingDraftPicks()                   { return remainingDraftPicks; }
    public String getDraftTitle()                         { return draftTitle; }
    public String getShopMessage()                        { return shopMessage; }
    public String getStatusMessage()                      { return statusMessage; }
    public List<ReplayStepSnapshot> getReplaySteps()      { return Collections.unmodifiableList(replaySteps); }
}
