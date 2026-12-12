package net.tigereye.chestcavity.compat.jei.recipe;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SpawnEggItem;
import net.tigereye.chestcavity.chestcavities.json.ccInvType.InventoryTypeData;

import java.util.List;

public record EntityOrgansRecipe(InventoryTypeData layout, List<ItemStack> organs, List<Source> sources) {
    public static final int PAGE_SIZE = 36;

    public int sourceX(int index) {
        return layout.getPlayerInventoryPosition().getX() + 8 + index % 9 * 18;
    }

    public int sourceY(int index) {
        return layout.getPlayerInventoryPosition().getY() + (index < 27 ? 84 + index / 9 * 18 : 142);
    }

    public record Source(EntityType<?> entity, SpawnEggItem egg) {}
}
