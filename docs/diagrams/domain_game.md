# Domain and Data Model Class Diagram

This diagram maps the object-oriented domain architecture across `animon.kontrak`, `animon.model`, `animon.item`, `animon.data`, and `animon.enums`. Standard getters and setters are omitted to highlight domain state, contracts, polymorphism, and business methods.

```mermaid
classDiagram
    direction TB

    %% =========================================================
    %% KONTRAK (animon.kontrak)
    %% =========================================================
    class IPetarung {
        <<interface>>
        +terimaDamage(int damage) int
        +pulihkanHp(int jumlah) int
        +pulihkanMana(int jumlah) int
        +isFainted() boolean
    }

    class IUsable {
        <<interface>>
        +gunakan(Hewan target) HasilAksi
        +cekPenggunaan(Hewan target) String
        +bisaDigunakanPada(Hewan target) boolean
    }

    class PenanganInventoryPenuh {
        <<interface>>
        +pilihTindakan(Trainer trainer, Item itemBaru) Keputusan
    }

    class Keputusan {
        -Aksi aksi
        -int slot
        +jualSlot(int slot) Keputusan$
        +buangSlot(int slot) Keputusan$
        +tolakItemBaru() Keputusan$
    }

    class Aksi {
        <<enumeration>>
        JUAL
        BUANG
        TOLAK
    }

    %% =========================================================
    %% MODEL (animon.model)
    %% =========================================================
    class Trainer {
        +int MAKS_TIM$
        +int MAKS_INVENTORY$
        -String nama
        -List~Hewan~ tim
        -Item[] inventory
        -int gold
        -int indexAktif
        -int jumlahKill
        +tambahHewan(Hewan h) void
        +switchHewan(int index) Hewan
        +paksaPilihHewanHidupPertama() Hewan
        +masihPunyaHewan() boolean
        +jumlahHewanHidup() int
        +isInventoryPenuh() boolean
        +tambahItem(Item itemBaru, PenanganInventoryPenuh penangan) String
        +hapusItem(int slot) Item
        +jualItem(int slot) int
        +gunakanItem(int slot, Hewan target) HasilAksi
        +tambahGold(int jumlah) void
        +bayar(int jumlah) void
        +catatKill() void
    }

    class Hewan {
        <<abstract>>
        +int CRIT_DASAR$
        +int REGEN_MANA_NORMAL$
        +int MAKS_EVASION$
        -String id
        -String nama
        -String deskripsi
        -Skill skill
        -Tipe tipe
        -Elemen elemen
        -int level
        -int hp
        -int maxHp
        -int mana
        -int maxMana
        -int attack
        -int defense
        -int speed
        -int evasion
        -int shield
        -boolean isDefending
        -List~Buff~ buffs
        +getRole() Role*
        +gunakanSkill(Hewan target) HasilAksi*
        +getDeskripsiPasif() String*
        #bonusCritPasif() int
        #modifierDamageDiberikan() double
        #modifierDamageDiterima() double
        #hitungRegenMana() int
        +seranganBiasa(Hewan musuh) HasilAksi
        +cekSkill() String
        +bisaPakaiSkill() boolean
        +isTaunted() boolean
        +mulaiDefend() void
        +resetDefend() void
        +terimaDamage(int damage) int
        +pulihkanHp(int jumlah) int
        +pulihkanMana(int jumlah) int
        +regenManaGiliran() int
        +isFainted() boolean
        +bangkit(int persenHp) void
        +pasangShield(int nilai) void
        +tambahBuff(Buff baru) void
        +hapusDebuff() int
        +tickBuff() List~String~
        +ubahElemen(Elemen elemenBaru) void
        +ubahTipe(Tipe tipeBaru) void
        +naikLevel(int jumlah) void
        +tambahMaxHp(int n) void
        +tambahAttack(int n) void
        +tambahDefense(int n) void
        +tambahSpeed(int n) void
    }

    class HewanDPS {
        +int BONUS_CRIT$
        +double BONUS_DAMAGE$
        +getRole() Role
        #bonusCritPasif() int
        #modifierDamageDiberikan() double
        +getDeskripsiPasif() String
        +gunakanSkill(Hewan target) HasilAksi
    }

    class HewanSupport {
        +int REGEN_MANA_SUPPORT$
        +getRole() Role
        #hitungRegenMana() int
        +getDeskripsiPasif() String
        +gunakanSkill(Hewan target) HasilAksi
        -lifesteal(Hewan musuh) HasilAksi
        -heal(Hewan target) HasilAksi
    }

    class HewanTank {
        +double REDUKSI_DAMAGE$
        +getRole() Role
        #modifierDamageDiterima() double
        +getDeskripsiPasif() String
        +gunakanSkill(Hewan target) HasilAksi
        -shield() HasilAksi
        -taunt(Hewan musuh) HasilAksi
    }

    class Stat {
        -int maxHp
        -int maxMana
        -int attack
        -int defense
        -int speed
        -int evasion
    }

    class Skill {
        -String nama
        -SkillMode mode
        -int manaCost
        -double power
        -int nilai
        -String deskripsi
        +getTarget() TargetSkill
        +getRingkasan() String
    }

    class Buff {
        -String sumber
        -StatType stat
        -int nilai
        -int sisaDurasi
        +taunt(String sumber, int durasi) Buff$
        +isDebuff() boolean
        +isPersen() boolean
        +kurangiDurasi() void
        +isHabis() boolean
    }

    %% =========================================================
    %% ITEM (animon.item)
    %% =========================================================
    class Item {
        <<abstract>>
        +int PERSEN_HARGA_JUAL$
        -String id
        -String nama
        -int hargaBeli
        -int hargaJual
        -String deskripsi
        +gunakan(Hewan target) HasilAksi*
        +cekPenggunaan(Hewan target) String*
        +getJenis() JenisItem*
        +getRingkasan() String*
        +untukHewanPingsan() boolean
        #cekTargetHidup(Hewan target) String
        #awalLog(Hewan target) HasilAksi
        +getRarity() Rarity
    }

    class ItemHeal {
        -int hp
        -int mana
        -boolean revive
        -int revivePersen
        +getJenis() JenisItem
        +untukHewanPingsan() boolean
        +cekPenggunaan(Hewan target) String
        +gunakan(Hewan target) HasilAksi
        +getRingkasan() String
    }

    class ItemBuff {
        -StatType stat
        -int nilai
        -int durasi
        -int delayTurn
        +getJenis() JenisItem
        +cekPenggunaan(Hewan target) String
        +gunakan(Hewan target) HasilAksi
        +getRingkasan() String
        -buatBuff() Buff
    }

    class ItemEvolusi {
        -Elemen elemenBaru
        -Tipe tipeBaru
        -int naikLevel
        -int bonusMaxHp
        -int bonusAtk
        -int bonusDef
        -int bonusSpeed
        +getJenis() JenisItem
        +cekPenggunaan(Hewan target) String
        +gunakan(Hewan target) HasilAksi
        +getRingkasan() String
    }

    %% =========================================================
    %% DATA FACTORY (animon.data)
    %% =========================================================
    class GameSeeder {
        +String FILE_HEWAN$
        +String FILE_ITEM$
        +int MIN_HEWAN$
        -Map~String, JsonObject~ cetakanHewan
        -Map~String, Item~ katalogItem
        +dariFolder(Path folder) GameSeeder$
        +parseHewan(JsonObject o) Hewan$
        +parseItem(JsonObject o) Item$
        -muatHewan(String json) void
        -muatItem(String json) void
        +buatHewan(String id) Hewan
        +buatSemuaHewan() List~Hewan~
        +getItem(String id) Item
        +getSemuaItem() List~Item~
    }

    %% =========================================================
    %% ENUMS (animon.enums)
    %% =========================================================
    class Role {
        <<enumeration>>
        DPS
        SUPPORT
        TANK
        -String label
        -String deskripsi
        +fromString(String teks) Role$
    }

    class Tipe {
        <<enumeration>>
        DARAT
        TERBANG
        AIR
        NAGA
        ROBOT
        -String label
        +fromString(String teks) Tipe$
    }

    class Elemen {
        <<enumeration>>
        API
        AIR
        EARTH
        ICE
        NORMAL
        -String label
        +fromString(String teks) Elemen$
    }

    class SkillMode {
        <<enumeration>>
        BURST
        PIERCE
        LIFESTEAL
        HEAL
        SHIELD
        TAUNT
        -Role role
        +fromString(String teks) SkillMode$
    }

    class TargetSkill {
        <<enumeration>>
        MUSUH
        KAWAN
        DIRI
    }

    class StatType {
        <<enumeration>>
        ATTACK
        DEFENSE
        SPEED
        EVASION
        CRIT
        TAUNT
        -String label
        +fromString(String teks) StatType$
    }

    class JenisItem {
        <<enumeration>>
        HEAL
        BUFF
        EVOLUSI
        -String label
        +fromString(String teks) JenisItem$
    }

    class Rarity {
        <<enumeration>>
        COMMON
        RARE
        EPIC
        -String label
        -int bobot
        +dariHarga(int hargaBeli) Rarity$
    }

    class Efektivitas {
        <<enumeration>>
        LEMAH
        NETRAL
        RESIST
    }

    %% =========================================================
    %% RELATIONSHIPS
    %% =========================================================

    %% Interfaces and Contracts
    IPetarung <|.. Hewan : implements
    IUsable <|.. Item : implements
    PenanganInventoryPenuh *-- Keputusan : nested
    PenanganInventoryPenuh *-- Aksi : nested
    Keputusan --> Aksi : uses
    Trainer ..> PenanganInventoryPenuh : callback on full inventory

    %% Inheritance
    Hewan <|-- HewanDPS : extends
    Hewan <|-- HewanSupport : extends
    Hewan <|-- HewanTank : extends
    Item <|-- ItemHeal : extends
    Item <|-- ItemBuff : extends
    Item <|-- ItemEvolusi : extends

    %% Trainer Composition & Aggregation
    Trainer *-- "1..6" Hewan : tim
    Trainer o-- "0..6" Item : inventory

    %% Hewan Composition & Dependencies
    Hewan *-- "1" Skill : skill
    Hewan *-- "0..*" Buff : buffs
    Hewan ..> Stat : initialized from
    Hewan --> Tipe : tipe
    Hewan --> Elemen : elemen
    Hewan ..> Role : getRole()

    %% Skill & Buff Enum Links
    Skill --> SkillMode : mode
    Skill ..> TargetSkill : getTarget()
    SkillMode --> Role : role
    Buff --> StatType : stat

    %% Item Relationships
    Item ..> JenisItem : getJenis()
    Item ..> Rarity : getRarity()
    Item ..> Hewan : targets
    ItemBuff --> StatType : stat
    ItemBuff ..> Buff : creates
    ItemEvolusi --> Elemen : elemenBaru
    ItemEvolusi --> Tipe : tipeBaru

    %% GameSeeder Factory Relationships
    GameSeeder *-- "1..*" Item : katalogItem
    GameSeeder ..> HewanDPS : instantiates
    GameSeeder ..> HewanSupport : instantiates
    GameSeeder ..> HewanTank : instantiates
    GameSeeder ..> Stat : instantiates
    GameSeeder ..> Skill : instantiates
    GameSeeder ..> ItemHeal : instantiates
    GameSeeder ..> ItemBuff : instantiates
    GameSeeder ..> ItemEvolusi : instantiates
    GameSeeder ..> Role : parses
    GameSeeder ..> JenisItem : parses
```

