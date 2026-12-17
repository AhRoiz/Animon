package animon.model;

import animon.battle.BattleEngine;
import animon.battle.EfekTertunda;
import animon.item.Item;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Snapshot state pertandingan yang datar, bebas circular reference, dan bebas import UI.
 * Dipakai untuk merender View lokal maupun dikirim lewat JSON (Gson) pada mode LAN.
 */
public final class BattleStateSnapshot {

    private static final Gson GSON = new GsonBuilder().create();

    private long revision;
    private MatchPhase phase;
    private PlayerId activeTurnPlayerId;
    private int round;
    private boolean oneMoreActive;
    private boolean surrendered;
    private PlayerId winnerPlayerId;
    private String statusMessage;
    private String lastActionSummary;

    private TrainerSnapshot player1;
    private TrainerSnapshot player2;
    private List<String> battleLog = new ArrayList<>();

    private String draftTitle;
    private int remainingDraftPicks;
    private List<ItemSnapshot> draftOptions = new ArrayList<>();

    private String shopMessage;
    private List<ItemSnapshot> shopStock = new ArrayList<>();

    private List<ReplayStepSnapshot> replaySteps = new ArrayList<>();

    public BattleStateSnapshot() {
    }

    public static String toJson(BattleStateSnapshot snapshot) {
        return GSON.toJson(snapshot);
    }

    public static BattleStateSnapshot fromJson(String json) {
        return GSON.fromJson(json, BattleStateSnapshot.class);
    }

    public TrainerSnapshot getTrainer(PlayerId id) {
        return id == PlayerId.PLAYER_1 ? player1 : player2;
    }

    public TrainerSnapshot getOpponentOf(PlayerId id) {
        return id == PlayerId.PLAYER_1 ? player2 : player1;
    }

    public long getRevision()                       { return revision; }
    public void setRevision(long revision)          { this.revision = revision; }

    public MatchPhase getPhase()                    { return phase; }
    public void setPhase(MatchPhase phase)          { this.phase = phase; }

    public PlayerId getActiveTurnPlayerId()         { return activeTurnPlayerId; }
    public void setActiveTurnPlayerId(PlayerId id)  { this.activeTurnPlayerId = id; }

    public int getRound()                           { return round; }
    public void setRound(int round)                 { this.round = round; }

    public boolean isOneMoreActive()                { return oneMoreActive; }
    public void setOneMoreActive(boolean b)         { this.oneMoreActive = b; }

    public boolean isSurrendered()                  { return surrendered; }
    public void setSurrendered(boolean b)           { this.surrendered = b; }

    public PlayerId getWinnerPlayerId()             { return winnerPlayerId; }
    public void setWinnerPlayerId(PlayerId id)      { this.winnerPlayerId = id; }

    public String getStatusMessage()                { return statusMessage; }
    public void setStatusMessage(String msg)        { this.statusMessage = msg; }

    public String getLastActionSummary()            { return lastActionSummary; }
    public void setLastActionSummary(String s)      { this.lastActionSummary = s; }

    public TrainerSnapshot getPlayer1()             { return player1; }
    public void setPlayer1(TrainerSnapshot p1)      { this.player1 = p1; }

    public TrainerSnapshot getPlayer2()             { return player2; }
    public void setPlayer2(TrainerSnapshot p2)      { this.player2 = p2; }

    public List<String> getBattleLog()              { return battleLog; }
    public void setBattleLog(List<String> log)      { this.battleLog = log == null ? new ArrayList<>() : new ArrayList<>(log); }

    public String getDraftTitle()                   { return draftTitle; }
    public void setDraftTitle(String draftTitle)    { this.draftTitle = draftTitle; }

    public int getRemainingDraftPicks()             { return remainingDraftPicks; }
    public void setRemainingDraftPicks(int n)       { this.remainingDraftPicks = n; }

    public List<ItemSnapshot> getDraftOptions()     { return draftOptions; }
    public void setDraftOptions(List<ItemSnapshot> o) { this.draftOptions = o == null ? new ArrayList<>() : new ArrayList<>(o); }

    public String getShopMessage()                  { return shopMessage; }
    public void setShopMessage(String shopMessage)  { this.shopMessage = shopMessage; }

    public List<ItemSnapshot> getShopStock()        { return shopStock; }
    public void setShopStock(List<ItemSnapshot> s)  { this.shopStock = s == null ? new ArrayList<>() : new ArrayList<>(s); }

    public List<ReplayStepSnapshot> getReplaySteps() { return replaySteps; }
    public void setReplaySteps(List<ReplayStepSnapshot> r) { this.replaySteps = r == null ? new ArrayList<>() : new ArrayList<>(r); }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof BattleStateSnapshot that)) return false;
        return revision == that.revision
                && round == that.round
                && oneMoreActive == that.oneMoreActive
                && surrendered == that.surrendered
                && remainingDraftPicks == that.remainingDraftPicks
                && phase == that.phase
                && activeTurnPlayerId == that.activeTurnPlayerId
                && winnerPlayerId == that.winnerPlayerId
                && Objects.equals(statusMessage, that.statusMessage)
                && Objects.equals(lastActionSummary, that.lastActionSummary)
                && Objects.equals(player1, that.player1)
                && Objects.equals(player2, that.player2)
                && Objects.equals(battleLog, that.battleLog)
                && Objects.equals(draftTitle, that.draftTitle)
                && Objects.equals(draftOptions, that.draftOptions)
                && Objects.equals(shopMessage, that.shopMessage)
                && Objects.equals(shopStock, that.shopStock)
                && Objects.equals(replaySteps, that.replaySteps);
    }

    @Override
    public int hashCode() {
        return Objects.hash(revision, phase, activeTurnPlayerId, round, oneMoreActive, surrendered,
                winnerPlayerId, statusMessage, lastActionSummary, player1, player2, battleLog,
                draftTitle, remainingDraftPicks, draftOptions, shopMessage, shopStock, replaySteps);
    }

    // =================================================================== Nested DTOs

    public static final class TrainerSnapshot {
        private PlayerId playerId;
        private String name;
        private int gold;
        private int kills;
        private int activeCreatureIndex;
        private int inventoryCount;
        private List<CreatureSnapshot> team = new ArrayList<>();
        private List<ItemSnapshot> inventory = new ArrayList<>();
        private List<DelayedEffectSnapshot> delayedEffects = new ArrayList<>();

        public TrainerSnapshot() {
        }

        public static TrainerSnapshot from(PlayerId id, Trainer t, BattleEngine engine, boolean hidePrivate) {
            TrainerSnapshot s = new TrainerSnapshot();
            s.playerId = id;
            s.name = t.getNama();
            s.gold = t.getGold();
            s.kills = t.getJumlahKill();
            s.activeCreatureIndex = t.getIndexAktif();
            s.inventoryCount = t.jumlahItem();

            for (Hewan h : t.getTim()) {
                s.team.add(CreatureSnapshot.from(h));
            }
            if (!hidePrivate) {
                for (int i = 0; i < t.jumlahItem(); i++) {
                    Item it = t.getItem(i);
                    if (it != null) s.inventory.add(ItemSnapshot.from(it));
                }
                if (engine != null) {
                    for (EfekTertunda ef : engine.getAntrianUntuk(t)) {
                        s.delayedEffects.add(DelayedEffectSnapshot.from(ef));
                    }
                }
            }
            return s;
        }

        public CreatureSnapshot getActiveCreature() {
            if (team == null || team.isEmpty()) return null;
            int idx = Math.max(0, Math.min(activeCreatureIndex, team.size() - 1));
            return team.get(idx);
        }

        public int getAliveCount() {
            int n = 0;
            for (CreatureSnapshot c : team) if (!c.isFainted()) n++;
            return n;
        }

        public PlayerId getPlayerId()                     { return playerId; }
        public String getName()                           { return name; }
        public int getGold()                              { return gold; }
        public int getKills()                             { return kills; }
        public int getActiveCreatureIndex()               { return activeCreatureIndex; }
        public int getInventoryCount()                    { return inventoryCount; }
        public List<CreatureSnapshot> getTeam()           { return team; }
        public List<ItemSnapshot> getInventory()          { return inventory; }
        public List<DelayedEffectSnapshot> getDelayedEffects() { return delayedEffects; }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof TrainerSnapshot that)) return false;
            return gold == that.gold
                    && kills == that.kills
                    && activeCreatureIndex == that.activeCreatureIndex
                    && inventoryCount == that.inventoryCount
                    && playerId == that.playerId
                    && Objects.equals(name, that.name)
                    && Objects.equals(team, that.team)
                    && Objects.equals(inventory, that.inventory)
                    && Objects.equals(delayedEffects, that.delayedEffects);
        }

        @Override
        public int hashCode() {
            return Objects.hash(playerId, name, gold, kills, activeCreatureIndex, inventoryCount,
                    team, inventory, delayedEffects);
        }
    }

    public static final class CreatureSnapshot {
        private String id;
        private String name;
        private String role;
        private String roleLabel;
        private String tipe;
        private String tipeLabel;
        private String elemen;
        private String elemenLabel;
        private int level;
        private int hp;
        private int maxHp;
        private int mana;
        private int maxMana;
        private int attack;
        private int defense;
        private int speed;
        private int evasion;
        private int critChance;
        private int shield;
        private boolean defending;
        private boolean fainted;
        private boolean taunted;
        private String passiveDescription;
        private SkillSnapshot skill;
        private List<BuffSnapshot> buffs = new ArrayList<>();

        public CreatureSnapshot() {
        }

        public static CreatureSnapshot from(Hewan h) {
            CreatureSnapshot c = new CreatureSnapshot();
            c.id = h.getId();
            c.name = h.getNama();
            c.role = h.getRole().name();
            c.roleLabel = h.getRole().getLabel();
            c.tipe = h.getTipe().name();
            c.tipeLabel = h.getTipe().getLabel();
            c.elemen = h.getElemen().name();
            c.elemenLabel = h.getElemen().getLabel();
            c.level = h.getLevel();
            c.hp = h.getHp();
            c.maxHp = h.getMaxHp();
            c.mana = h.getMana();
            c.maxMana = h.getMaxMana();
            c.attack = h.getAttackEfektif();
            c.defense = h.getDefenseEfektif();
            c.speed = h.getSpeedEfektif();
            c.evasion = h.getEvasionEfektif();
            c.critChance = h.getCritChance();
            c.shield = h.getShield();
            c.defending = h.isDefending();
            c.fainted = h.isFainted();
            c.taunted = h.isTaunted();
            c.passiveDescription = h.getDeskripsiPasif();
            c.skill = SkillSnapshot.from(h.getSkill(), h.cekSkill());
            for (Buff b : h.getBuffs()) {
                c.buffs.add(BuffSnapshot.from(b));
            }
            return c;
        }

        public String getId()                 { return id; }
        public String getName()               { return name; }
        public String getRole()               { return role; }
        public String getRoleLabel()          { return roleLabel; }
        public String getTipe()               { return tipe; }
        public String getTipeLabel()          { return tipeLabel; }
        public String getElemen()             { return elemen; }
        public String getElemenLabel()        { return elemenLabel; }
        public int getLevel()                 { return level; }
        public int getHp()                    { return hp; }
        public int getMaxHp()                 { return maxHp; }
        public int getMana()                  { return mana; }
        public int getMaxMana()               { return maxMana; }
        public int getAttack()                { return attack; }
        public int getDefense()               { return defense; }
        public int getSpeed()                 { return speed; }
        public int getEvasion()               { return evasion; }
        public int getCritChance()            { return critChance; }
        public int getShield()                { return shield; }
        public boolean isDefending()          { return defending; }
        public boolean isFainted()            { return fainted; }
        public boolean isTaunted()            { return taunted; }
        public String getPassiveDescription() { return passiveDescription; }
        public SkillSnapshot getSkill()       { return skill; }
        public List<BuffSnapshot> getBuffs()  { return buffs; }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof CreatureSnapshot that)) return false;
            return level == that.level && hp == that.hp && maxHp == that.maxHp
                    && mana == that.mana && maxMana == that.maxMana
                    && attack == that.attack && defense == that.defense
                    && speed == that.speed && evasion == that.evasion
                    && critChance == that.critChance && shield == that.shield
                    && defending == that.defending && fainted == that.fainted
                    && taunted == that.taunted
                    && Objects.equals(id, that.id)
                    && Objects.equals(name, that.name)
                    && Objects.equals(role, that.role)
                    && Objects.equals(roleLabel, that.roleLabel)
                    && Objects.equals(tipe, that.tipe)
                    && Objects.equals(tipeLabel, that.tipeLabel)
                    && Objects.equals(elemen, that.elemen)
                    && Objects.equals(elemenLabel, that.elemenLabel)
                    && Objects.equals(passiveDescription, that.passiveDescription)
                    && Objects.equals(skill, that.skill)
                    && Objects.equals(buffs, that.buffs);
        }

        @Override
        public int hashCode() {
            return Objects.hash(id, name, role, tipe, elemen, level, hp, maxHp, mana, maxMana,
                    attack, defense, speed, evasion, critChance, shield, defending, fainted,
                    taunted, passiveDescription, skill, buffs);
        }
    }

    public static final class SkillSnapshot {
        private String name;
        private String mode;
        private String target;
        private int manaCost;
        private String summary;
        private String description;
        private String disabledReason;

        public SkillSnapshot() {
        }

        public static SkillSnapshot from(Skill s, String disabledReason) {
            SkillSnapshot ss = new SkillSnapshot();
            ss.name = s.getNama();
            ss.mode = s.getMode().name();
            ss.target = s.getTarget().name();
            ss.manaCost = s.getManaCost();
            ss.summary = s.getRingkasan();
            ss.description = s.getDeskripsi();
            ss.disabledReason = disabledReason;
            return ss;
        }

        public String getName()           { return name; }
        public String getMode()           { return mode; }
        public String getTarget()         { return target; }
        public int getManaCost()          { return manaCost; }
        public String getSummary()        { return summary; }
        public String getDescription()    { return description; }
        public String getDisabledReason() { return disabledReason; }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof SkillSnapshot that)) return false;
            return manaCost == that.manaCost
                    && Objects.equals(name, that.name)
                    && Objects.equals(mode, that.mode)
                    && Objects.equals(target, that.target)
                    && Objects.equals(summary, that.summary)
                    && Objects.equals(description, that.description)
                    && Objects.equals(disabledReason, that.disabledReason);
        }

        @Override
        public int hashCode() {
            return Objects.hash(name, mode, target, manaCost, summary, description, disabledReason);
        }
    }

    public static final class BuffSnapshot {
        private String source;
        private String stat;
        private int value;
        private int remainingDuration;
        private boolean debuff;
        private String label;

        public BuffSnapshot() {
        }

        public static BuffSnapshot from(Buff b) {
            BuffSnapshot bs = new BuffSnapshot();
            bs.source = b.getSumber();
            bs.stat = b.getStat().name();
            bs.value = b.getNilai();
            bs.remainingDuration = b.getSisaDurasi();
            bs.debuff = b.isDebuff();
            bs.label = b.getLabel();
            return bs;
        }

        public String getSource()        { return source; }
        public String getStat()          { return stat; }
        public int getValue()            { return value; }
        public int getRemainingDuration(){ return remainingDuration; }
        public boolean isDebuff()        { return debuff; }
        public String getLabel()         { return label; }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof BuffSnapshot that)) return false;
            return value == that.value && remainingDuration == that.remainingDuration
                    && debuff == that.debuff
                    && Objects.equals(source, that.source)
                    && Objects.equals(stat, that.stat)
                    && Objects.equals(label, that.label);
        }

        @Override
        public int hashCode() {
            return Objects.hash(source, stat, value, remainingDuration, debuff, label);
        }
    }

    public static final class DelayedEffectSnapshot {
        private String targetName;
        private String source;
        private String buffLabel;
        private int remainingDelay;

        public DelayedEffectSnapshot() {
        }

        public static DelayedEffectSnapshot from(EfekTertunda ef) {
            DelayedEffectSnapshot d = new DelayedEffectSnapshot();
            d.targetName = ef.getTarget().getNama();
            d.source = ef.getBuff().getSumber();
            d.buffLabel = ef.getBuff().getLabel();
            d.remainingDelay = ef.getSisaDelay();
            return d;
        }

        public String getTargetName()    { return targetName; }
        public String getSource()        { return source; }
        public String getBuffLabel()     { return buffLabel; }
        public int getRemainingDelay()   { return remainingDelay; }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof DelayedEffectSnapshot that)) return false;
            return remainingDelay == that.remainingDelay
                    && Objects.equals(targetName, that.targetName)
                    && Objects.equals(source, that.source)
                    && Objects.equals(buffLabel, that.buffLabel);
        }

        @Override
        public int hashCode() {
            return Objects.hash(targetName, source, buffLabel, remainingDelay);
        }
    }

    public static final class ItemSnapshot {
        private String id;
        private String name;
        private String jenis;
        private String jenisLabel;
        private String rarity;
        private String rarityLabel;
        private int buyPrice;
        private int sellPrice;
        private String summary;
        private String description;
        private boolean forFainted;

        public ItemSnapshot() {
        }

        public static ItemSnapshot from(Item it) {
            ItemSnapshot s = new ItemSnapshot();
            s.id = it.getId();
            s.name = it.getNama();
            s.jenis = it.getJenis().name();
            s.jenisLabel = it.getJenis().getLabel();
            s.rarity = it.getRarity().name();
            s.rarityLabel = it.getRarity().getLabel();
            s.buyPrice = it.getHargaBeli();
            s.sellPrice = it.getHargaJual();
            s.summary = it.getRingkasan();
            s.description = it.getDeskripsi();
            s.forFainted = it.untukHewanPingsan();
            return s;
        }

        public String getId()          { return id; }
        public String getName()        { return name; }
        public String getJenis()       { return jenis; }
        public String getJenisLabel()  { return jenisLabel; }
        public String getRarity()      { return rarity; }
        public String getRarityLabel() { return rarityLabel; }
        public int getBuyPrice()       { return buyPrice; }
        public int getSellPrice()      { return sellPrice; }
        public String getSummary()     { return summary; }
        public String getDescription() { return description; }
        public boolean isForFainted()  { return forFainted; }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof ItemSnapshot that)) return false;
            return buyPrice == that.buyPrice && sellPrice == that.sellPrice
                    && forFainted == that.forFainted
                    && Objects.equals(id, that.id)
                    && Objects.equals(name, that.name)
                    && Objects.equals(jenis, that.jenis)
                    && Objects.equals(jenisLabel, that.jenisLabel)
                    && Objects.equals(rarity, that.rarity)
                    && Objects.equals(rarityLabel, that.rarityLabel)
                    && Objects.equals(summary, that.summary)
                    && Objects.equals(description, that.description);
        }

        @Override
        public int hashCode() {
            return Objects.hash(id, name, jenis, rarity, buyPrice, sellPrice, summary, description, forFainted);
        }
    }

    public static final class ReplayStepSnapshot {
        private int nomorLangkah;
        private int ronde;
        private String pelakuTrainer;
        private String pelakuHewan;
        private int hpPelakuSebelum;
        private int hpPelakuSesudah;
        private int maxHpPelaku;
        private String targetTrainer;
        private String targetHewan;
        private int hpTargetSebelum;
        private int hpTargetSesudah;
        private int maxHpTarget;
        private String ringkasanAksi;
        private List<String> log = new ArrayList<>();

        public ReplayStepSnapshot() {
        }

        public ReplayStepSnapshot(int nomorLangkah, int ronde,
                                  String pelakuTrainer, String pelakuHewan,
                                  int hpPelakuSebelum, int hpPelakuSesudah, int maxHpPelaku,
                                  String targetTrainer, String targetHewan,
                                  int hpTargetSebelum, int hpTargetSesudah, int maxHpTarget,
                                  String ringkasanAksi, List<String> log) {
            this.nomorLangkah = nomorLangkah;
            this.ronde = ronde;
            this.pelakuTrainer = pelakuTrainer;
            this.pelakuHewan = pelakuHewan;
            this.hpPelakuSebelum = hpPelakuSebelum;
            this.hpPelakuSesudah = hpPelakuSesudah;
            this.maxHpPelaku = maxHpPelaku;
            this.targetTrainer = targetTrainer;
            this.targetHewan = targetHewan;
            this.hpTargetSebelum = hpTargetSebelum;
            this.hpTargetSesudah = hpTargetSesudah;
            this.maxHpTarget = maxHpTarget;
            this.ringkasanAksi = ringkasanAksi;
            this.log = log == null ? new ArrayList<>() : new ArrayList<>(log);
        }

        public int getNomorLangkah()      { return nomorLangkah; }
        public int getRonde()             { return ronde; }
        public String getPelakuTrainer()  { return pelakuTrainer; }
        public String getPelakuHewan()    { return pelakuHewan; }
        public int getHpPelakuSebelum()   { return hpPelakuSebelum; }
        public int getHpPelakuSesudah()   { return hpPelakuSesudah; }
        public int getMaxHpPelaku()       { return maxHpPelaku; }
        public String getTargetTrainer()  { return targetTrainer; }
        public String getTargetHewan()    { return targetHewan; }
        public int getHpTargetSebelum()   { return hpTargetSebelum; }
        public int getHpTargetSesudah()   { return hpTargetSesudah; }
        public int getMaxHpTarget()       { return maxHpTarget; }
        public String getRingkasanAksi()  { return ringkasanAksi; }
        public List<String> getLog()      { return log; }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof ReplayStepSnapshot that)) return false;
            return nomorLangkah == that.nomorLangkah && ronde == that.ronde
                    && hpPelakuSebelum == that.hpPelakuSebelum
                    && hpPelakuSesudah == that.hpPelakuSesudah
                    && maxHpPelaku == that.maxHpPelaku
                    && hpTargetSebelum == that.hpTargetSebelum
                    && hpTargetSesudah == that.hpTargetSesudah
                    && maxHpTarget == that.maxHpTarget
                    && Objects.equals(pelakuTrainer, that.pelakuTrainer)
                    && Objects.equals(pelakuHewan, that.pelakuHewan)
                    && Objects.equals(targetTrainer, that.targetTrainer)
                    && Objects.equals(targetHewan, that.targetHewan)
                    && Objects.equals(ringkasanAksi, that.ringkasanAksi)
                    && Objects.equals(log, that.log);
        }

        @Override
        public int hashCode() {
            return Objects.hash(nomorLangkah, ronde, pelakuTrainer, pelakuHewan,
                    hpPelakuSebelum, hpPelakuSesudah, maxHpPelaku,
                    targetTrainer, targetHewan, hpTargetSebelum, hpTargetSesudah, maxHpTarget,
                    ringkasanAksi, log);
        }
    }
}
