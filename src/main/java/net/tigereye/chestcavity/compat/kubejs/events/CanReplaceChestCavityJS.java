package net.tigereye.chestcavity.compat.kubejs.events;

import dev.latvian.mods.kubejs.entity.LivingEntityEventJS;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.tigereye.chestcavity.chestcavities.instance.ChestCavityInstance;
import net.tigereye.chestcavity.interfaces.ChestCavityEntity;

public class CanReplaceChestCavityJS extends LivingEntityEventJS {
    private final LivingEntity entity;
    private final ItemStack item;

    public CanReplaceChestCavityJS(LivingEntity entity, ItemStack item) {
        this.entity = entity;
        this.item = item;
    }

    @Override
    public LivingEntity getEntity() {
        return entity;
    }

    public ItemStack getItem() {
        return item;
    }

    public ChestCavityInstance getChestCavity() {
        return ((ChestCavityEntity) entity).getChestCavityInstance();
    }
}