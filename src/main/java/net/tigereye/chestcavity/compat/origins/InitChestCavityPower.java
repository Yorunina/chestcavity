package net.tigereye.chestcavity.compat.origins;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.edwinmindcraft.apoli.api.IDynamicFeatureConfiguration;
import io.github.edwinmindcraft.apoli.api.component.IPowerContainer;
import io.github.edwinmindcraft.apoli.api.power.factory.PowerFactory;
import io.github.edwinmindcraft.origins.api.OriginsAPI;
import io.github.edwinmindcraft.origins.api.event.OriginChangedEvent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.registries.ForgeRegistries;
import net.tigereye.chestcavity.ChestCavity;
import net.tigereye.chestcavity.chestcavities.ChestCavityInventory;
import net.tigereye.chestcavity.chestcavities.instance.ChestCavityInstance;
import net.tigereye.chestcavity.chestcavities.json.ccInvType.InventoryTypeManager;
import net.tigereye.chestcavity.interfaces.ChestCavityEntity;
import net.tigereye.chestcavity.registration.CCItems;
import net.tigereye.chestcavity.ui.ChestCavityScreenHandler;
import net.tigereye.chestcavity.util.ChestCavityUtil;

import java.util.List;

public class InitChestCavityPower extends PowerFactory<InitChestCavityPower.Config> {
    public record Organ(int slot, Item item) {
        static final Codec<Organ> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.intRange(0, Integer.MAX_VALUE).fieldOf("slot").forGetter(Organ::slot),
                ForgeRegistries.ITEMS.getCodec().fieldOf("item").forGetter(Organ::item)
        ).apply(instance, Organ::new));
    }

    public record Config(ResourceLocation inventoryType, List<Organ> organs) implements IDynamicFeatureConfiguration {
        static final Codec<Config> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                ResourceLocation.CODEC.fieldOf("inventory_type").forGetter(Config::inventoryType),
                Organ.CODEC.listOf().fieldOf("organs").forGetter(Config::organs)
        ).apply(instance, Config::new));
    }

    InitChestCavityPower() {
        super(Config.CODEC, false);
    }

    static void onOriginChanged(OriginChangedEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        ResourceLocation source = OriginsAPI.getPowerSource(event.getNewOrigin());
        IPowerContainer.get(player).ifPresent(container -> {
            for (var power : container.getPowers(OriginPowers.INIT.get())) {
                if (container.hasPower(power.unwrapKey().orElseThrow().location(), source)) {
                    initialize(player, power.value().getConfiguration(), event.isFirstPick());
                    return;
                }
            }
        });
    }

    private static void initialize(ServerPlayer player, Config config, boolean firstPick) {
        var type = InventoryTypeManager.InventoryTypeData.get(config.inventoryType());
        if (type == null) {
            ChestCavity.LOGGER.error("Unknown initial chest cavity type {}", config.inventoryType());
            return;
        }
        ChestCavityInventory next = new ChestCavityInventory(type.getSlotSize());
        for (Organ organ : config.organs()) {
            if (organ.slot() >= next.getContainerSize() || !next.getItem(organ.slot()).isEmpty() || organ.item() == Items.AIR) {
                ChestCavity.LOGGER.error("Invalid initial organ {} at slot {} in {}", organ.item(), organ.slot(), type.getId());
                return;
            }
            next.setItem(organ.slot(), new ItemStack(organ.item()));
        }

        ChestCavityEntity entity = (ChestCavityEntity) player;
        ChestCavityInstance cc = entity.getChestCavityInstance();
        boolean untouched = !cc.opened && cc.inventoryType.equals(cc.getChestCavityType().getInventoryType()) && cc.inventory.isEmpty();
        if (player.containerMenu instanceof ChestCavityScreenHandler) player.closeContainer();
        if (!firstPick || !untouched) {
            if (untouched) ChestCavityUtil.generateChestCavityIfOpened(cc);
            if (!saveToBox(player, cc)) return;
        }
        cc.inventory.removeListener(cc);
        cc.oldInventory = cc.inventory;
        cc.oldInventoryType = cc.inventoryType;
        cc.inventoryType = type.getId();
        entity.setInventoryTypeData(cc.inventoryType);
        cc.opened = true;
        next.setInstance(cc);
        cc.inventory = next;
        next.addListener(cc);
        ChestCavityUtil.evaluateChestCavity(cc);
        cc.oldInventory = next.clone();
        cc.oldInventoryType = cc.inventoryType;
    }

    private static boolean saveToBox(ServerPlayer player, ChestCavityInstance cc) {
        ItemStack box = new ItemStack(CCItems.SURGICAL_BOX.get());
        var tag = box.getOrCreateTag();
        tag.putString("InventoryType", cc.inventoryType.toString());
        tag.put("Inventory", cc.inventory.createTag());
        int slot = player.getInventory().getFreeSlot();
        if (slot >= 0) {
            player.getInventory().setItem(slot, box);
            return true;
        }
        ItemEntity drop = new ItemEntity(player.level(), player.getX(), player.getY(), player.getZ(), box);
        drop.setTarget(player.getUUID());
        return player.level().addFreshEntity(drop);
    }
}
