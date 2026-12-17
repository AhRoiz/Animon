package animon.model;

/**
 * Fase state machine pertandingan Animon penuh yang dikelola oleh {@link MatchSession}.
 * Berlaku seragam untuk mode offline hotseat maupun Host-Authoritative LAN.
 */
public enum MatchPhase {
    /** Pemilihan Animon pembuka dari tim acak (khusus alur LAN sebelum Draft Item). */
    SETUP_OPENER,
    /** Draft Item Awal (4 opsi gacha, pilih 2) untuk P1 lalu P2. */
    DRAFT_INITIAL,
    /** Hewan aktif pingsan di awal giliran; pemain aktif wajib mengirim pengganti (gratis). */
    BATTLE_FORCED_SWITCH,
    /** Pemain aktif memilih aksi tempur (Serang, Skill, Switch, Item, Defend, Menyerah). */
    BATTLE_ACTION,
    /** Pemain aktif baru menumbangkan hewan lawan dan memilih 1 dari 4 item Kill Reward. */
    KILL_REWARD,
    /** Jeda konfirmasi akhir giliran (dipakai offline hotseat sebelum layar transisi tertutup). */
    BATTLE_TURN_END_CONFIRM,
    /** Fase Toko yang terbuka setiap 3 ronde untuk kedua pemain secara bergiliran. */
    SHOP,
    /** Pertandingan selesai dan pemenang telah ditetapkan. */
    GAME_OVER
}
