package net.tigereye.chestcavity.compat.origins;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.edwinmindcraft.apoli.api.ApoliAPI;
import io.github.edwinmindcraft.apoli.api.IDynamicFeatureConfiguration;
import io.github.edwinmindcraft.apoli.api.component.IPowerContainer;
import io.github.edwinmindcraft.apoli.api.power.factory.PowerFactory;
import io.github.edwinmindcraft.origins.api.OriginsAPI;
import io.github.edwinmindcraft.origins.api.capabilities.IOriginContainer;
import io.github.edwinmindcraft.origins.api.event.OriginChangedEvent;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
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
import net.tigereye.chestcavity.registration.CCTags;
import net.tigereye.chestcavity.ui.ChestCavityScreenHandler;
import net.tigereye.chestcavity.util.ChestCavityUtil;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static io.github.edwinmindcraft.calio.api.network.CalioCodecHelper.optionalField;

public class InitChestCavityPower extends PowerFactory<InitChestCavityPower.Config> {
    public record Organ(int slot, Item item) {
        static final Codec<Organ> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.intRange(0, Integer.MAX_VALUE).fieldOf("slot").forGetter(Organ::slot),
                ForgeRegistries.ITEMS.getCodec().fieldOf("item").forGetter(Organ::item)
        ).apply(instance, Organ::new));
    }

    public record Change(int slot, Item item, Optional<Boolean> onlyEmpty, Optional<Either<Item, TagKey<Item>>> replaceIf) {
        static final Codec<Change> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.intRange(0, Integer.MAX_VALUE).fieldOf("slot").forGetter(Change::slot),
                ForgeRegistries.ITEMS.getCodec().fieldOf("item").forGetter(Change::item),
                optionalField(Codec.BOOL, "only_empty").forGetter(Change::onlyEmpty),
                optionalField(Codec.either(ForgeRegistries.ITEMS.getCodec(), TagKey.hashedCodec(Registries.ITEM)), "replace_if")
                        .forGetter(Change::replaceIf)
        ).apply(instance, Change::new));

        boolean matches(ItemStack stack) {
            if (stack.isEmpty()) return onlyEmpty.orElse(false);
            if (stack.is(item) || stack.is(CCTags.CANNOT_REMOVE) || (stack.hasTag() && stack.getTag().getBoolean("cannotRemove")))
                return false;
            return replaceIf.map(filter -> filter.map(stack::is, stack::is)).orElse(false);
        }
    }

    public record Config(ResourceLocation inventoryType, Optional<List<Organ>> initialOrgans, String mode,
                         Optional<ResourceLocation> from, Optional<List<Integer>> slotMap,
                         List<Change> changes, Optional<String> oldItems) implements IDynamicFeatureConfiguration {
        static final Codec<Config> CODEC = RecordCodecBuilder.<Config>mapCodec(instance -> instance.group(
                ResourceLocation.CODEC.fieldOf("inventory_type").forGetter(Config::inventoryType),
                optionalField(Organ.CODEC.listOf(), "organs").forGetter(Config::initialOrgans),
                optionalField(Codec.STRING, "mode", "reset").forGetter(Config::mode),
                optionalField(ResourceLocation.CODEC, "from_inventory_type").forGetter(Config::from),
                optionalField(Codec.intRange(0, Integer.MAX_VALUE).listOf(), "slot_map").forGetter(Config::slotMap),
                optionalField(Change.CODEC.listOf(), "changes", List.of()).forGetter(Config::changes),
                optionalField(Codec.STRING, "old_items").forGetter(Config::oldItems)
        ).apply(instance, Config::new))
                .flatXmap(Config::validate, Config::validate).codec();

        public Config(ResourceLocation inventoryType, List<Organ> organs) {
            this(inventoryType, Optional.of(organs), "reset", Optional.empty(), Optional.empty(), List.of(), Optional.empty());
        }

        public List<Organ> organs() {
            return initialOrgans.orElse(List.of());
        }

        private DataResult<Config> validate() {
            if (mode.equals("merge") && changes.isEmpty())
                return DataResult.error(() -> "merge requires changes");
            if (!mode.equals("merge") && !changes.isEmpty())
                return DataResult.error(() -> "Only merge accepts changes");
            if (mode.equals("reset")) {
                if (oldItems.isPresent() && !oldItems.get().equals("box") && !oldItems.get().equals("drop"))
                    return DataResult.error(() -> "old_items must be box or drop");
                if (initialOrgans.isEmpty() || from.isPresent() || slotMap.isPresent())
                    return DataResult.error(() -> "reset requires organs and cannot migrate a chest cavity");
            } else if (mode.equals("expand") || mode.equals("merge")) {
                if (from.isEmpty() || initialOrgans.isPresent() || oldItems.isPresent())
                    return DataResult.error(() -> "migration requires from_inventory_type and forbids organs and old_items");
            } else return DataResult.error(() -> "Unknown chest cavity mode: " + mode);
            var slots = new HashSet<Integer>();
            for (Change change : changes) {
                if (change.item() == Items.AIR || !slots.add(change.slot())
                        || change.onlyEmpty().isPresent() == change.replaceIf().isPresent() || !change.onlyEmpty().orElse(true))
                    return DataResult.error(() -> "Expected a unique slot and either only_empty: true or replace_if at " + change.slot());
            }
            return DataResult.success(this);
        }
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

    public static boolean tryUpgradeExpansion(ServerPlayer player, ResourceLocation layerId, ResourceLocation sourceId,
                                              ResourceLocation trigger) {
        var container = IOriginContainer.get(player).orElse(null);
        var layers = OriginsAPI.getLayersRegistry(player.server);
        var layer = layers.get(layerId);
        if (container == null || layer == null || !layer.enabled() || !container.hasOrigin(layer)) return false;
        var origins = OriginsAPI.getOriginsRegistry(player.server);
        var source = origins.get(sourceId);
        if (source == null) return false;
        var target = source.findUpgrade(trigger).filter(u -> u.origin().isBound()).flatMap(u -> u.origin().unwrapKey()).orElse(null);
        if (target == null || sourceId.equals(target.location())) return false;
        var current = container.getOrigin(layer);
        boolean retry = target.equals(current);
        if (!retry && !sourceId.equals(current.location())) return false;

        var origin = origins.get(target);
        if (origin == null) return false;
        var powers = origin.getValidPowers().filter(p -> p.isBound() && p.value().getConfiguration() instanceof Config).toList();
        if (powers.size() != 1) return false;
        var power = powers.get(0);
        var config = (Config) power.value().getConfiguration();
        if (!config.mode().equals("expand") || power.unwrapKey().isEmpty()) return false;
        var type = InventoryTypeManager.InventoryTypeData.get(config.inventoryType());
        var cc = ((ChestCavityEntity) player).getChestCavityInstance();
        if (type == null || type.getSlotSize() <= cc.inventory.getContainerSize()) return false;
        Migration preview = prepare(player, config, cc, type.getSlotSize());
        if (preview == null) return false;
        var expected = preview.inventory().createTag().copy();
        if (retry) {
            var id = power.unwrapKey().get().location();
            if (!IPowerContainer.get(player).map(c -> c.hasPower(id, OriginsAPI.getPowerSource(target))).orElse(false)) return false;
            install(player, cc, type.getId(), preview);
        } else {
            var advancement = player.server.getAdvancements().getAdvancement(trigger);
            if (advancement == null || advancement.getCriteria().size() != 1) return false;
            var progress = player.getAdvancements();
            if (progress.getOrStartProgress(advancement).isDone()) {
                container.setOrigin(layers.getResourceKey(layer).orElseThrow(), target);
            } else {
                progress.award(advancement, advancement.getCriteria().keySet().iterator().next());
            }
        }
        return target.equals(container.getOrigin(layer)) && config.inventoryType().equals(cc.inventoryType)
                && cc.inventory.getContainerSize() == type.getSlotSize() && expected.equals(cc.inventory.createTag());
    }

    public static boolean canMigrate(ServerPlayer player, ResourceLocation powerId) {
        var power = ApoliAPI.getPowers(player.server).get(powerId);
        if (power == null || !(power.getConfiguration() instanceof Config config) || config.mode().equals("reset")) return false;
        var type = InventoryTypeManager.InventoryTypeData.get(config.inventoryType());
        return type != null && prepare(player, config, ((ChestCavityEntity) player).getChestCavityInstance(), type.getSlotSize()) != null;
    }

    public static boolean retryExpansion(ServerPlayer player, ResourceLocation powerId) {
        var power = ApoliAPI.getPowers(player.server).get(powerId);
        if (power == null || !(power.getConfiguration() instanceof Config config) || !config.mode().equals("expand")) return false;
        if (!IPowerContainer.get(player).map(container -> container.hasPower(powerId)).orElse(false)) return false;
        var type = InventoryTypeManager.InventoryTypeData.get(config.inventoryType());
        ChestCavityInstance cc = ((ChestCavityEntity) player).getChestCavityInstance();
        if (type == null || type.getSlotSize() <= cc.inventory.getContainerSize()) return false;
        Migration migration = prepare(player, config, cc, type.getSlotSize());
        if (migration == null) return false;
        install(player, cc, type.getId(), migration);
        return true;
    }

    private static void initialize(ServerPlayer player, Config config, boolean firstPick) {
        var type = InventoryTypeManager.InventoryTypeData.get(config.inventoryType());
        if (type == null) {
            ChestCavity.LOGGER.error("Unknown initial chest cavity type {}", config.inventoryType());
            return;
        }
        ChestCavityInstance cc = ((ChestCavityEntity) player).getChestCavityInstance();
        if (!config.mode().equals("reset")) {
            Migration migrated = prepare(player, config, cc, type.getSlotSize());
            if (migrated == null) {
                ChestCavity.LOGGER.warn("Cannot migrate chest cavity {} to {} for {}", cc.inventoryType, type.getId(), player.getUUID());
                return;
            }
            install(player, cc, type.getId(), migrated);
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

        boolean untouched = !cc.opened && cc.inventoryType.equals(cc.getChestCavityType().getInventoryType()) && cc.inventory.isEmpty();
        if (player.containerMenu instanceof ChestCavityScreenHandler) player.closeContainer();
        if (config.oldItems().orElse("box").equals("drop")) {
            for (ServerPlayer viewer : player.server.getPlayerList().getPlayers()) {
                if (viewer.containerMenu instanceof ChestCavityScreenHandler menu && menu.getChestCavityInventory() == cc.inventory)
                    viewer.closeContainer();
            }
            if ((!firstPick || !isInitialBody(cc)) && !dropItems(player, cc.inventory)) return;
        } else if (!firstPick || !untouched) {
            if (untouched) ChestCavityUtil.generateChestCavityIfOpened(cc);
            if (!saveToBox(player, cc)) return;
        }
        install(player, cc, type.getId(), new Migration(next, Map.of()));
    }

    // FoodData can generate the whole cavity before the origin screen closes.
    private static boolean isInitialBody(ChestCavityInstance cc) {
        var type = cc.getChestCavityType();
        // Generation leaves the previous inventory empty; loading or editing snapshots its contents.
        if (!cc.opened || !cc.oldInventory.isEmpty() || !cc.inventoryType.equals(type.getInventoryType())) return false;
        ChestCavityInventory defaults = type.getDefaultChestCavity();
        if (cc.inventory.getContainerSize() != defaults.getContainerSize()) return false;
        for (int i = 0; i < defaults.getContainerSize(); i++) {
            ItemStack expected = defaults.getItem(i).copy();
            if (!expected.isEmpty() && !ChestCavityUtil.lookupOrgan(expected, type).isEmpty())
                ChestCavityUtil.setOrganCompatibility(cc, expected);
            if (!ItemStack.matches(cc.inventory.getItem(i), expected)) return false;
        }
        return true;
    }

    private static boolean dropItems(ServerPlayer player, ChestCavityInventory inventory) {
        List<ItemEntity> spawned = new ArrayList<>();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            if (stack.isEmpty()) continue;
            ItemEntity drop = new ItemEntity(player.level(), player.getX(), player.getY(), player.getZ(), stack);
            drop.setTarget(player.getUUID());
            drop.setDefaultPickUpDelay();
            if (!player.level().addFreshEntity(drop)) {
                spawned.forEach(ItemEntity::discard);
                ChestCavity.LOGGER.error("Cannot drop old chest cavity for {}; keeping original inventory", player.getUUID());
                return false;
            }
            spawned.add(drop);
        }
        return true;
    }

    private record Migration(ChestCavityInventory inventory, Map<Integer, ItemStack> returns) {}

    private static Migration prepare(ServerPlayer player, Config config, ChestCavityInstance cc, int size) {
        var source = InventoryTypeManager.InventoryTypeData.get(cc.inventoryType);
        int count = cc.inventory.getContainerSize();
        if (!cc.opened || !config.from().orElseThrow().equals(cc.inventoryType) || source == null
                || source.getSlotSize() != count || size < count || size == 0) return null;
        if (config.slotMap().isPresent() && config.slotMap().get().size() != count) return null;
        for (ServerPlayer viewer : player.server.getPlayerList().getPlayers()) {
            if (viewer.containerMenu instanceof ChestCavityScreenHandler menu && menu.getChestCavityInventory() == cc.inventory)
                return null;
        }
        ChestCavityInventory next = new ChestCavityInventory(size);
        boolean[] used = new boolean[size];
        for (int i = 0; i < count; i++) {
            int dest = config.slotMap().isPresent() ? config.slotMap().get().get(i) : i;
            ItemStack stack = cc.inventory.getItem(i);
            if (dest >= size || used[dest] || stack.getCount() > next.getMaxStackSize()) return null;
            used[dest] = true;
            next.setItem(dest, stack);
        }
        Map<Integer, ItemStack> returns = new LinkedHashMap<>();
        var bag = player.getInventory().items;
        int free = 0;
        for (Change change : config.changes()) {
            if (change.slot() >= size) return null;
            ItemStack old = next.getItem(change.slot());
            if (!change.matches(old)) continue;
            if (!old.isEmpty()) {
                while (free < bag.size() && !bag.get(free).isEmpty()) free++;
                if (free == bag.size()) return null;
                returns.put(free++, old);
            }
            next.setItem(change.slot(), new ItemStack(change.item()));
        }
        return new Migration(next, returns);
    }

    private static void install(ServerPlayer player, ChestCavityInstance cc, ResourceLocation type, Migration migration) {
        ChestCavityInventory next = migration.inventory();
        cc.inventory.removeListener(cc);
        cc.oldInventory = cc.inventory;
        cc.oldInventoryType = cc.inventoryType;
        cc.inventoryType = type;
        ((ChestCavityEntity) player).setInventoryTypeData(cc.inventoryType);
        cc.opened = true;
        next.setInstance(cc);
        cc.inventory = next;
        next.addListener(cc);
        migration.returns().forEach(player.getInventory()::setItem);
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
