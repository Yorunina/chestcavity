package net.tigereye.chestcavity.chestcavities.json.ccInvType;

import net.minecraft.resources.ResourceLocation;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class InventoryTypeData {
    public ResourceLocation id;
    public List<ChestCavitySlotDefinition> slotDefinitions;
    public ResourceLocation backgroundTexture;
    public SlotDefinition playerInventoryPosition;
    public TitleSlotDefinition titlePosition;
    public SlotDefinition backgroundSize;
    public TitleSlotDefinition inventoryLabelPosition;
    public Map<Integer, Map<Integer, ChestCavitySlotDefinition>> relativeSlotMap = new HashMap<>();

    public ResourceLocation getId() {
        return this.id;
    }

    public void setId(ResourceLocation id) {
        this.id = id;
    }

    public int getSlotSize() {
        return this.slotDefinitions.size();
    }

    public List<ChestCavitySlotDefinition> getSlotDefinitions() {
        return this.slotDefinitions;
    }

    public ChestCavitySlotDefinition getSlotDefinition(int index) {
        return this.slotDefinitions.get(index);
    }

    public String getSlotType(int index) {
        if (this.slotDefinitions.size() <= index) return ChestCavitySlotDefinition.DEFAULT_SLOT_TYPE;
        return this.slotDefinitions.get(index).getType();
    }

    public ResourceLocation getBackgroundTexture() {
        return this.backgroundTexture;
    }

    public SlotDefinition getPlayerInventoryPosition() {
        return this.playerInventoryPosition;
    }

    public void setSlotDefinitions(List<ChestCavitySlotDefinition> slotDefinitions) {
        this.slotDefinitions = slotDefinitions;
        this.relativeSlotMap = new HashMap<>();
        for (ChestCavitySlotDefinition slotDefinition : slotDefinitions) {
            int relativeX = slotDefinition.getRelativeX();
            int relativeY = slotDefinition.getRelativeY();
            if (!relativeSlotMap.containsKey(relativeX)) {
                relativeSlotMap.put(relativeX, new HashMap<>());
            }
            relativeSlotMap.get(relativeX).put(relativeY, slotDefinition);
        }
    }

    public ChestCavitySlotDefinition getRelativeSlotDefinition(int relativeX, int relativeY) {
        var column = relativeSlotMap.get(relativeX);
        return column == null ? null : column.get(relativeY);
    }

    public ChestCavitySlotDefinition getOffsetSlot(int index, int dx, int dy) {
        var origin = getSlotDefinition(index);
        return getRelativeSlotDefinition(origin.getRelativeX() + dx, origin.getRelativeY() + dy);
    }

    public void setBackgroundTexture(ResourceLocation backgroundTexture) {
        this.backgroundTexture = backgroundTexture;
    }

    public void setPlayerInventoryPosition(SlotDefinition playerInventoryPosition) {
        this.playerInventoryPosition = playerInventoryPosition;
    }

    public void setTitlePosition(TitleSlotDefinition titlePosition) {
        this.titlePosition = titlePosition;
    }

    public TitleSlotDefinition getTitlePosition() {
        return this.titlePosition;
    }

    public void setInventoryLabelPosition(TitleSlotDefinition inventoryLabelPosition) {
        this.inventoryLabelPosition = inventoryLabelPosition;
    }

    public TitleSlotDefinition getInventoryLabelPosition() {
        return this.inventoryLabelPosition;
    }

    public void setBackgroundSize(SlotDefinition backgroundSize) {
        this.backgroundSize = backgroundSize;
    }

    public SlotDefinition getBackgroundSize() {
        return this.backgroundSize;
    }

    public InventoryTypeData(ResourceLocation id, ResourceLocation backgroundTexture, List<ChestCavitySlotDefinition> slotDefinitions, SlotDefinition playerInventoryPosition, TitleSlotDefinition titlePosition, TitleSlotDefinition inventoryLabelPosition, SlotDefinition backgroundSize) {
        this.id = id;
        this.backgroundTexture = backgroundTexture;
        this.playerInventoryPosition = playerInventoryPosition;
        this.titlePosition = titlePosition;
        this.inventoryLabelPosition = inventoryLabelPosition;
        this.backgroundSize = backgroundSize;
        this.setSlotDefinitions(slotDefinitions);
    }
}
