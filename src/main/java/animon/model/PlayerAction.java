package animon.model;

import java.util.Objects;

/**
 * Representasi niat aksi murni dari seorang pemain (bebas UI dan siap diserialisasi Gson).
 * Diproses secara deterministik oleh {@link MatchSession}.
 */
public final class PlayerAction {

    public enum ActionType {
        SELECT_OPENER,
        DRAFT_PICK,
        BASIC_ATTACK,
        USE_SKILL,
        SWITCH_CREATURE,
        FORCED_SWITCH,
        USE_ITEM,
        DEFEND,
        CONFIRM_TURN_END,
        SHOP_BUY,
        SHOP_SELL,
        SHOP_DONE,
        SURRENDER
    }

    private PlayerId playerId;
    private ActionType type;
    private int targetIndex = -1;
    private int itemIndex = -1;
    private int inventorySlot = -1;
    /** Keputusan saat inventory penuh (6/6) pada DRAFT_PICK: "SELL", "DISCARD", atau "REJECT". */
    private String fullInventoryDecision;

    /** Konstruktor tanpa argumen untuk deserialisasi Gson. */
    public PlayerAction() {
    }

    private PlayerAction(PlayerId playerId, ActionType type, int targetIndex, int itemIndex,
                         int inventorySlot, String fullInventoryDecision) {
        this.playerId = Objects.requireNonNull(playerId, "playerId");
        this.type = Objects.requireNonNull(type, "type");
        this.targetIndex = targetIndex;
        this.itemIndex = itemIndex;
        this.inventorySlot = inventorySlot;
        this.fullInventoryDecision = fullInventoryDecision;
    }

    public static PlayerAction selectOpener(PlayerId playerId, int teamIndex) {
        return new PlayerAction(playerId, ActionType.SELECT_OPENER, teamIndex, -1, -1, null);
    }

    public static PlayerAction draftPick(PlayerId playerId, int optionIndex) {
        return new PlayerAction(playerId, ActionType.DRAFT_PICK, -1, optionIndex, -1, null);
    }

    public static PlayerAction draftPick(PlayerId playerId, int optionIndex,
                                         String fullInventoryDecision, int inventorySlot) {
        return new PlayerAction(playerId, ActionType.DRAFT_PICK, -1, optionIndex, inventorySlot, fullInventoryDecision);
    }

    public static PlayerAction basicAttack(PlayerId playerId) {
        return new PlayerAction(playerId, ActionType.BASIC_ATTACK, -1, -1, -1, null);
    }

    public static PlayerAction useSkill(PlayerId playerId, int allyTargetIndex) {
        return new PlayerAction(playerId, ActionType.USE_SKILL, allyTargetIndex, -1, -1, null);
    }

    public static PlayerAction switchCreature(PlayerId playerId, int teamIndex) {
        return new PlayerAction(playerId, ActionType.SWITCH_CREATURE, teamIndex, -1, -1, null);
    }

    public static PlayerAction forcedSwitch(PlayerId playerId, int teamIndex) {
        return new PlayerAction(playerId, ActionType.FORCED_SWITCH, teamIndex, -1, -1, null);
    }

    public static PlayerAction useItem(PlayerId playerId, int inventorySlot, int targetTeamIndex) {
        return new PlayerAction(playerId, ActionType.USE_ITEM, targetTeamIndex, -1, inventorySlot, null);
    }

    public static PlayerAction defend(PlayerId playerId) {
        return new PlayerAction(playerId, ActionType.DEFEND, -1, -1, -1, null);
    }

    public static PlayerAction confirmTurnEnd(PlayerId playerId) {
        return new PlayerAction(playerId, ActionType.CONFIRM_TURN_END, -1, -1, -1, null);
    }

    public static PlayerAction shopBuy(PlayerId playerId, int stockIndex) {
        return new PlayerAction(playerId, ActionType.SHOP_BUY, -1, stockIndex, -1, null);
    }

    public static PlayerAction shopSell(PlayerId playerId, int inventorySlot) {
        return new PlayerAction(playerId, ActionType.SHOP_SELL, -1, -1, inventorySlot, null);
    }

    public static PlayerAction shopDone(PlayerId playerId) {
        return new PlayerAction(playerId, ActionType.SHOP_DONE, -1, -1, -1, null);
    }

    public static PlayerAction surrender(PlayerId playerId) {
        return new PlayerAction(playerId, ActionType.SURRENDER, -1, -1, -1, null);
    }

    public PlayerId getPlayerId()             { return playerId; }
    public ActionType getType()               { return type; }
    public int getTargetIndex()               { return targetIndex; }
    public int getItemIndex()                 { return itemIndex; }
    public int getInventorySlot()             { return inventorySlot; }
    public String getFullInventoryDecision()  { return fullInventoryDecision; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof PlayerAction that)) return false;
        return targetIndex == that.targetIndex
                && itemIndex == that.itemIndex
                && inventorySlot == that.inventorySlot
                && playerId == that.playerId
                && type == that.type
                && Objects.equals(fullInventoryDecision, that.fullInventoryDecision);
    }

    @Override
    public int hashCode() {
        return Objects.hash(playerId, type, targetIndex, itemIndex, inventorySlot, fullInventoryDecision);
    }
}
