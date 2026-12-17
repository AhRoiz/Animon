# Engine, System, and UI Architecture Class Diagram

This diagram maps the battle calculation engine, economy systems, state persistence repositories, console UI, Swing GUI controllers/panels, and utility classes across `animon`, `animon.game`, `animon.battle`, `animon.sistem`, `animon.ui`, `animon.gui`, and `animon.util`. Internal Swing widget fields (`JButton`, `JLabel`, layout containers) are omitted to focus on architectural flow and system interactions.

```mermaid
classDiagram
    direction TB

    %% =========================================================
    %% ENTRY POINT & CLI CONTROLLER (animon, animon.game)
    %% =========================================================
    class Main {
        +main(String[] args) void$
        -cariFolderData() Path$
    }

    class Permainan {
        +int UKURAN_TIM_BAWAAN$
        +int GOLD_AWAL$
        -GameSeeder seeder
        -Konsol konsol
        -Tampilan ui
        -Gacha gacha
        -Shop shop
        -PenanganInventoryPenuh penanganInventory
        +jalankan() void
        +jalankanSatuPertandingan() void
        -draftHewan(Trainer p1, Trainer p2, int ukuranTim) void
        -draftItemAwal(Trainer t) void
        -menuUtamaGiliran(BattleEngine e, List~String~ log, String pesan) HasilAksi
        -menuFight(BattleEngine e, List~String~ log) HasilAksi
        -menuItem(BattleEngine e, List~String~ log) HasilAksi
        -menuSwitch(BattleEngine e) HasilAksi
        -faseShop(BattleEngine e, List~String~ log) void
        -tanyaPenanganInventoryPenuh(Trainer trainer, Item itemBaru) Keputusan
    }

    %% =========================================================
    %% BATTLE ENGINE (animon.battle)
    %% =========================================================
    class BattleEngine {
        +int GOLD_PER_KILL$
        +int RONDE_BUKA_TOKO$
        -Trainer p1
        -Trainer p2
        -int indexPemainAktif
        -int aksiDalamRonde
        -int ronde
        -boolean sudahOneMore
        -boolean giliranSedangBerjalan
        -List~EfekTertunda~ antrianTertunda
        -Trainer pemenangMenyerah
        +mulaiGiliran() List~String~
        +aksiSerangBiasa() HasilAksi
        +aksiSkill(Hewan target) HasilAksi
        +aksiDefend() HasilAksi
        +aksiItem(int slot, Hewan target) HasilAksi
        +aksiSwitch(int indexTim) HasilAksi
        +akhiriGiliran(boolean triggerOneMore) List~String~
        +ApakahWaktunyaToko() boolean
        +sudahSelesai() boolean
        +getPemenang() Trainer
        +menyerah(Trainer yangMenyerah) void
        +pulihkanState(int indexAktif, int aksiRonde, int ronde, boolean oneMore) void
        +antrekanEfekTertunda(EfekTertunda efek) void
    }

    class DamageCalculator {
        +double MULTIPLIER_WEAK$
        +double MULTIPLIER_RESIST$
        +double MULTIPLIER_CRIT$
        +double MULTIPLIER_DEFEND$
        +hitung(Hewan penyerang, Hewan bertahan, Serangan serangan) HasilSerangan$
    }

    class ElemenChart {
        +cek(Elemen serang, Elemen bertahan) Efektivitas$
        +ringkasan() String$
    }

    class TypeChart {
        -EfekTipe[][] TABEL$
        +cek(Tipe penyerang, Tipe bertahan) EfekTipe$
        +ringkasan() List~String~$
    }

    class Serangan {
        -String nama
        -Elemen elemen
        -double power
        -int bonusCrit
        -int pierce
        +biasa() Serangan$
        +skill(Hewan penyerang) Serangan$
        +denganBonusCrit(int persen) Serangan
        +denganPierce(int persen) Serangan
    }

    class HasilSerangan {
        -List~String~ log
        -boolean kena
        -boolean crit
        -Efektivitas efektivitas
        -int damage
        -int diserapShield
        -int hpHilang
        -boolean targetPingsan
        -boolean oneMore
        +getDamageMasuk() int
    }

    class HasilAksi {
        -List~String~ log
        -List~EfekTertunda~ tertunda
        -List~Hewan~ korban
        -boolean oneMore
        -boolean berhasil
        -String alasanGagal
        +baru() HasilAksi$
        +gagal(String alasan) HasilAksi$
        +dariSerangan(HasilSerangan hs) HasilAksi$
        +log(String baris) HasilAksi
        +tunda(EfekTertunda efek) HasilAksi
    }

    class EfekTipe {
        +EfekTipe NETRAL$
        -int bonusMiss
        -int bonusCrit
        -double multiplier
        -String keterangan
        -String namaDebuff
        -StatType debuffStat
        -int debuffNilai
        -int debuffDurasi
        -int debuffPeluang
        +denganDebuff(String nama, StatType stat, int nilai, int durasi, int peluang) EfekTipe
        +adaDebuff() boolean
        +buatDebuff() Buff
        +ringkasanAngka() String
    }

    class EfekTertunda {
        -Hewan target
        -Buff buff
        -int sisaDelay
        ~kurangiDelay() void
        +isSiap() boolean
    }

    %% =========================================================
    %% ECONOMY & GACHA SYSTEMS (animon.sistem)
    %% =========================================================
    class Gacha {
        -List~Item~ katalog
        +acakOpsi(int jumlah) List~Item~
        -undiBerbobot(List~Item~ kolam) Item$
    }

    class Shop {
        +int JUMLAH_STOK$
        -List~Item~ katalog
        -List~Item~ stok
        +restok() void
        +cekBeli(Trainer trainer, int index) String
        +beli(Trainer trainer, int index) Item
        +jual(Trainer trainer, int slot) int
    }

    %% =========================================================
    %% CONSOLE UI (animon.ui)
    %% =========================================================
    class Konsol {
        -BufferedReader in
        -PrintStream out
        -boolean clearAktif
        +println(String s) void
        +bersihkanLayar() void
        +baca(String prompt) String
        +bacaAngka(String prompt, int min, int max) int
        +bacaTeks(String prompt, String bawaan) String
        +konfirmasi(String prompt) boolean
        +tungguEnter() void
    }

    class Tampilan {
        +int LEBAR$
        +int MAKS_LOG$
        -Konsol k
        +logo() void
        +kartuHewan(Hewan h, boolean lengkap) void
        +tabelHewan(List~Hewan~ daftar) void
        +daftarTim(Trainer t) void
        +daftarItem(List~Item~ items, String kolomHarga) void
        +daftarInventory(Trainer t, String kolomHarga) void
        +layarBattle(BattleEngine e, List~String~ log, String pesan) void
        +layarInfo(BattleEngine e) void
        +prakiraan(Hewan penyerang, Hewan musuh, boolean pakaiElemenHewan) String$
    }

    %% =========================================================
    %% SWING GUI CONTROLLERS & FRAMES (animon.gui)
    %% =========================================================
    class MainFrame {
        +String KARTU_MENU$
        +String KARTU_SETUP$
        +String KARTU_DRAFT$
        +String KARTU_BLIND$
        +String KARTU_BATTLE$
        +String KARTU_SHOP$
        -GameManager manajer
        -RiwayatRepository riwayatRepo
        -SimpananRepository simpananRepo
        -MainMenuPanel menuPanel
        -SetupPanel setupPanel
        -DraftPanel draftPanel
        -BlindTransitionPanel blindPanel
        -BattlePanel battlePanel
        -ShopPanel shopPanel
        +main(String[] args) void$
        +tampilKartu(String namaKartu) void
        +tampilMenuUtama() void
        +mulaiSetupPertandinganBaru() void
        +lanjutkanPertandinganTersimpan() void
        +bukaJendelaRiwayat() void
        +mulaiSesiDraft(String namaP1, String namaP2, int ukuranTim) void
        +masukFasePertarungan() void
        +tampilLayarBlind(String judul, String subjudul, Runnable saatSiap) void
        +bukaFaseToko(Runnable saatSelesaiToko) void
        +kembaliDariTokoKeBattle() void
    }

    class GameManager {
        -GameSeeder seeder
        -Gacha gacha
        -Shop shop
        -Trainer p1
        -Trainer p2
        -int ukuranTim
        -BattleEngine engine
        -List~String~ logPertandingan
        -List~LangkahReplay~ langkahReplay
        -String waktuMulai
        +mulaiPertandinganBaru(String namaP1, String namaP2, int ukuranTim) void
        +buatSemuaHewanSegar() List~Hewan~
        +acakOpsiItem(int jumlah) List~Item~
        +mulaiPertarungan() List~String~
        +catatLangkah(String jenis, String pelaku, String judul, List~String~ detail) void
        +tambahLog(List~String~ baris) void
        +buatRekamanAkhir(String alasanSelesai) RekamanPertandingan
        +buatSesiTersimpan() SesiTersimpan
        +muatSesiTersimpan(SesiTersimpan sesi) void
    }

    class HistoryFrame {
        -RiwayatRepository repo
        -List~RekamanPertandingan~ daftarRekaman
        -RekamanPertandingan rekamanAktif
        -int indexLangkah
        +muatUlangDaftar() void
        -pilihRekaman(int idx) void
        -langkahSebelumnya() void
        -langkahBerikutnya() void
        -toggleAutoPlay() void
        -hapusRekamanTerpilih() void
    }

    %% =========================================================
    %% SWING GUI PANELS & HELPERS (animon.gui.panel, animon.gui.komponen)
    %% =========================================================
    class MainMenuPanel {
        -MainFrame frame
        +segarkanStatusSimpanan() void
        -tampilPanduan() void
    }

    class SetupPanel {
        -MainFrame frame
        +resetForm() void
        -mulaiDraft() void
    }

    class DraftPanel {
        -MainFrame frame
        -List~Hewan~ kolamHewan
        -List~Item~ opsiItemSaatIni
        +mulaiDraftBaru() void
        -konfirmasiPilihanHewan() void
        -konfirmasiPilihanItem() void
    }

    class BlindTransitionPanel {
        +aturPesan(String judul, String subjudul, Runnable aksiLanjut) void
    }

    class BattlePanel {
        -MainFrame frame
        -PenanganInventoryPenuh penanganInventoryGui
        +mulaiPertarunganBaru() void
        +muatDariSimpanan() void
        +kembaliDariToko() void
        +segarkanTampilan() void
        -eksekusiSerangBiasa() void
        -bukaSubmenuSkill() void
        -eksekusiDefend() void
        -bukaSubmenuItem() void
        -bukaSubmenuSwitch(boolean paksaKarenaPingsan) void
        -konfirmasiMenyerah() void
        -simpanDanKeluarKeMenu() void
        -prosesHasilAksi(String jenisAksi, String pelaku, String judulAksi, HasilAksi hasil) void
    }

    class ShopPanel {
        -MainFrame frame
        -Trainer pembeliAktif
        +bukaToko(Runnable saatSelesaiSemua) void
        -beliItemTerpilih() void
        -jualItemSlot(int slot) void
        -lanjutGiliranBelanjaBerikutnya() void
    }

    class InventoryPenuhDialog {
        +tampilkan(Component induk, Trainer trainer, Item itemBaru) Keputusan$
    }

    class DialogPixel {
        +info(Component induk, String judul, String pesan) void$
        +konfirmasi(Component induk, String judul, String pesan) boolean$
        +pilihOpsi(Component induk, String judul, String subjudul, List~String~ opsi, boolean bolehBatal) int$
    }

    class UIKit {
        +buatTombol(String teks, Color bg, Color fg) JButton$
        +buatPanelKotak(Color bg, Color warnaGaris) JPanel$
        +buatKartuHewanRingkas(Hewan h, boolean aktif, boolean tampilkanDetail) JPanel$
    }

    class Tema {
        +Font FONT_JUDUL$
        +Font FONT_SUBJUDUL$
        +Font FONT_TEKS$
        +warnaElemen(Elemen e) Color$
        +warnaRole(Role r) Color$
        +warnaRarity(Rarity r) Color$
        +warnaBarHp(int hp, int maxHp) Color$
    }

    class SpriteLoader {
        -Map~String, BufferedImage~ CACHE$
        +muatSpriteHewan(String idHewan, Elemen elemen, int ukuran) ImageIcon$
        +muatIkonItem(JenisItem jenis, Rarity rarity, int ukuran) ImageIcon$
    }

    %% =========================================================
    %% STATE PERSISTENCE & REPLAY (animon.gui.riwayat)
    %% =========================================================
    class RiwayatRepository {
        -Path fileRiwayat
        +muatSemua() List~RekamanPertandingan~
        +simpanPertandingan(RekamanPertandingan baru) void
        +hapusPertandingan(String id) void
        +hapusSemua() void
    }

    class SimpananRepository {
        -Path fileSimpanan
        +adaSimpanan() boolean
        +simpan(SesiTersimpan sesi) void
        +muat() SesiTersimpan
        +hapus() void
    }

    class RekamanPertandingan {
        -String id
        -String waktu
        -String namaP1
        -String namaP2
        -String pemenang
        -String alasanSelesai
        -int totalRonde
        -List~LangkahReplay~ langkah
        +dariJson(JsonObject o) RekamanPertandingan$
        +toJson() Map~String, Object~
    }

    class LangkahReplay {
        -int nomor
        -int ronde
        -String pelaku
        -String jenis
        -String judul
        -List~String~ detailLog
        -String statusP1
        -String statusP2
        +dariJson(JsonObject o) LangkahReplay$
        +toJson() Map~String, Object~
    }

    class SesiTersimpan {
        -String waktuSimpan
        -int ukuranTim
        -int indexPemainAktif
        -int aksiDalamRonde
        -int ronde
        -boolean sudahOneMore
        -List~String~ logPertandingan
        -List~LangkahReplay~ langkahReplay
        +dariJson(JsonObject o) SesiTersimpan$
        +toJson() Map~String, Object~
    }

    class JsonWriter {
        +toJson(Object nilai) String$
    }

    %% =========================================================
    %% UTILITIES (animon.util)
    %% =========================================================
    class JsonParser {
        -String teks
        -int pos
        +parse(String json) Object$
        +parseObject(String json) JsonObject$
    }

    class JsonObject {
        -Map~String, Object~ data
        +has(String key) boolean
        +getString(String key) String
        +getInt(String key) int
        +getDouble(String key) double
        +getBoolean(String key, boolean def) boolean
        +getObject(String key) JsonObject
        +getObjectList(String key) List~JsonObject~
    }

    class JsonException {
        +JsonException(String pesan)
    }

    class Acak {
        -Random rng$
        +set(Random random) void$
        +get() Random$
        +peluang(int persen) boolean$
        +antara(int min, int max) int$
        +desimal() double$
        +pilih(List~T~ list) T$
    }

    class Teks {
        -boolean warna$
        +setWarna(boolean aktif) void$
        +elemen(Elemen e) String$
        +role(Role r) String$
        +rarity(Rarity r) String$
        +barHp(int hp, int maks, int lebar) String$
        +barMp(int mp, int maks, int lebar) String$
        +pad(String s, int lebar) String$
    }

    class InputHabisException {
        +InputHabisException()
    }

    %% =========================================================
    %% RELATIONSHIPS
    %% =========================================================

    %% Entry & CLI Flow
    Main ..> Permainan : launches CLI
    Main ..> Konsol : initializes
    Main ..> Acak : seeds RNG
    Main ..> Teks : configures ANSI
    Permainan --> Konsol : reads input
    Permainan *-- Tampilan : renders CLI
    Permainan *-- Gacha : drafts and rewards
    Permainan *-- Shop : opens every 4 rounds
    Permainan ..> BattleEngine : runs match loop
    Tampilan --> Konsol : writes output
    Tampilan ..> Teks : formats ANSI
    Tampilan ..> ElemenChart : previews effectiveness
    Tampilan ..> TypeChart : previews type effects
    Konsol ..> InputHabisException : throws on EOF

    %% Battle Engine Architecture
    BattleEngine *-- "0..*" EfekTertunda : antrianTertunda
    BattleEngine ..> HasilAksi : returns per action
    HasilAksi *-- "0..*" EfekTertunda : tertunda
    HasilAksi ..> HasilSerangan : wraps
    DamageCalculator ..> Serangan : evaluates
    DamageCalculator ..> HasilSerangan : produces
    DamageCalculator ..> ElemenChart : checks element
    DamageCalculator ..> TypeChart : checks type advantage
    DamageCalculator ..> Acak : rolls accuracy and crit
    TypeChart *-- EfekTipe : TABEL

    %% Systems & Utilities
    Gacha ..> Acak : weighted roll
    Shop ..> Acak : shuffles stock
    JsonParser ..> JsonObject : creates
    JsonParser ..> JsonException : throws
    JsonObject ..> JsonException : throws

    %% Swing GUI Architecture
    MainFrame *-- GameManager : manajer
    MainFrame *-- RiwayatRepository : riwayatRepo
    MainFrame *-- SimpananRepository : simpananRepo
    MainFrame *-- MainMenuPanel : menuPanel
    MainFrame *-- SetupPanel : setupPanel
    MainFrame *-- DraftPanel : draftPanel
    MainFrame *-- BlindTransitionPanel : blindPanel
    MainFrame *-- BattlePanel : battlePanel
    MainFrame *-- ShopPanel : shopPanel
    MainFrame ..> HistoryFrame : opens modal

    GameManager *-- Gacha : gacha
    GameManager *-- Shop : shop
    GameManager *-- BattleEngine : engine
    GameManager *-- "0..*" LangkahReplay : langkahReplay
    GameManager ..> RekamanPertandingan : builds at match end
    GameManager ..> SesiTersimpan : snapshots/restores state

    BattlePanel ..> InventoryPenuhDialog : resolves full inventory
    BattlePanel ..> DialogPixel : prompts and alerts
    ShopPanel ..> DialogPixel : confirms transactions
    HistoryFrame --> RiwayatRepository : loads/deletes replays
    HistoryFrame o-- "0..*" RekamanPertandingan : displays

    UIKit ..> Tema : uses palette and fonts
    UIKit ..> SpriteLoader : loads sprites

    %% Persistence & Serialization
    RekamanPertandingan *-- "0..*" LangkahReplay : langkah
    SesiTersimpan *-- "0..*" LangkahReplay : langkahReplay
    RiwayatRepository ..> RekamanPertandingan : persists
    RiwayatRepository ..> JsonParser : reads JSON
    RiwayatRepository ..> JsonWriter : writes JSON
    SimpananRepository ..> SesiTersimpan : persists
    SimpananRepository ..> JsonParser : reads JSON
    SimpananRepository ..> JsonWriter : writes JSON
```

