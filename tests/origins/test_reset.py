"""Offline JDK 17 check of the actual reset branch and DFU codec, not a Forge world."""
import os
from pathlib import Path
import subprocess
import tempfile
import unittest
from zipfile import ZipFile

ROOT = Path(__file__).resolve().parents[2]
POWER = ROOT / 'src/main/java/net/tigereye/chestcavity/compat/origins/InitChestCavityPower.java'
ORIGINS = ROOT.parent / 'RibCage/mods/origins-forge-1.20.1-1.10.0.9-all.jar'
CACHE = Path(os.getenv('GRADLE_USER_HOME', Path.home() / '.gradle')) / 'caches/modules-2/files-2.1'

# Use the same optional field codecs as CalioCodecHelper, without booting game registries.
PROBE = r'''
import com.google.gson.*;
import com.mojang.serialization.*;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.edwinmindcraft.calio.api.network.*;
import java.util.*;

class Probe {
    static <T> MapCodec<Optional<T>> optionalField(Codec<T> c, String k) {
        return new PropagatingOptionalFieldCodec<>(k, c);
    }
    static <T> MapCodec<T> optionalField(Codec<T> c, String k, T value) {
        return new PropagatingDefaultedOptionalFieldCodec<>(k, c, () -> value);
    }
    interface IDynamicFeatureConfiguration {}
    record ResourceLocation(String id) {
        static final Codec<ResourceLocation> CODEC = Codec.STRING.xmap(ResourceLocation::new, ResourceLocation::id);
    }
    static class Items { static final String AIR = "air"; }
    record Organ(int slot, String item) { static final Codec<Organ> CODEC = Codec.unit(new Organ(0, "start")); }
    record Change(int slot, String item, Optional<Boolean> onlyEmpty, Optional<String> replaceIf) {
        static final Codec<Change> CODEC = Codec.unit(new Change(0, "start", Optional.of(true), Optional.empty()));
    }
    // CONFIG
    static class ItemStack {
        String item, nbt;
        int count;
        ItemStack(String item) { this(item, 1, ""); }
        ItemStack(String item, int count, String nbt) { this.item = item; this.count = count; this.nbt = nbt; }
        boolean isEmpty() { return item.equals(Items.AIR); }
        ItemStack copy() { return new ItemStack(item, count, nbt); }
        static boolean matches(ItemStack a, ItemStack b) {
            return a.item.equals(b.item) && a.count == b.count && a.nbt.equals(b.nbt);
        }
    }
    static class ChestCavityInventory {
        final ItemStack[] slots;
        ChestCavityInventory(int n) { slots = new ItemStack[n]; Arrays.fill(slots, new ItemStack(Items.AIR)); }
        int getContainerSize() { return slots.length; }
        ItemStack getItem(int i) { return slots[i]; }
        void setItem(int i, ItemStack item) { slots[i] = item; }
        boolean isEmpty() { return Arrays.stream(slots).allMatch(ItemStack::isEmpty); }
    }
    static class ChestCavityInstance {
        boolean opened;
        String compatibilityId = "player";
        String inventoryType = "human";
        ChestCavityInventory defaults = new ChestCavityInventory(17), oldInventory = new ChestCavityInventory(17);
        ChestCavityInventory getDefaultChestCavity() { return defaults; }
        static ChestCavityInstance fresh() {
            var cc = new ChestCavityInstance();
            cc.opened = true;
            cc.defaults.setItem(0, new ItemStack("rib"));
            cc.defaults.setItem(16, new ItemStack("muscle"));
            cc.inventory.setItem(0, new ItemStack("rib", 1, "owner:player,name:Alice"));
            cc.inventory.setItem(16, new ItemStack("muscle", 1, "owner:player,name:Alice"));
            return cc;
        }
        ChestCavityInventory inventory = new ChestCavityInventory(17);
        ChestCavityInstance getChestCavityType() { return this; }
        String getInventoryType() { return "human"; }
    }
    static class ChestCavityUtil {
        static void generateChestCavityIfOpened(ChestCavityInstance cc) { cc.opened = true; }
        static String lookupOrgan(ItemStack s, ChestCavityInstance type) { return s.item; }
        static void setOrganCompatibility(ChestCavityInstance cc, ItemStack s) { s.nbt = "owner:" + cc.compatibilityId + ",name:Alice"; }
    }
    record ChestCavityScreenHandler(ChestCavityInventory getChestCavityInventory) {}
    static class ServerPlayer {
        Object containerMenu;
        ServerPlayer server = this;
        List<ServerPlayer> players = new ArrayList<>();
        ServerPlayer getPlayerList() { return this; }
        List<ServerPlayer> getPlayers() { return players; }
        void closeContainer() { containerMenu = null; }
        int boxes;
        List<ItemEntity> drops = new ArrayList<>();
        String getUUID() { return "account"; }
        int getX() { return 2; } int getY() { return 70; } int getZ() { return 4; }
        ServerPlayer level() { return this; }
        int reject = -1;
        boolean addFreshEntity(ItemEntity drop) { return drops.size() != reject && drops.add(drop); }
    }
    static class ItemEntity {
        ItemStack stack;
        ServerPlayer world;
        ItemEntity(ServerPlayer p, int x, int y, int z, ItemStack stack) { this.stack = stack; world = p; }
        void discard() { world.drops.remove(this); }
        void setTarget(String id) {}
        void setDefaultPickUpDelay() {}
    }
    static boolean saveToBox(ServerPlayer player, ChestCavityInstance cc) { player.boxes++; return true; }
    record Migration(ChestCavityInventory inventory, Map<Integer, ItemStack> returns) {}
    static void install(ServerPlayer p, ChestCavityInstance cc, String type, Migration m) { cc.inventory = m.inventory(); }
    record Layout(int getSlotSize, String getId) {}
    static class ChestCavity {
        static final ChestCavity LOGGER = new ChestCavity();
        void error(String message, Object... args) {}
    }
    static void reset(ServerPlayer player, ChestCavityInstance cc, Config config, boolean firstPick) {
        var type = new Layout(15, "new");
        // RESET

    static JsonObject reset() {
        return JsonParser.parseString("{inventory_type:'new', organs:[{}]}").getAsJsonObject();
    }
    static Config parse(JsonObject json) {
        return Config.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow(false, System.err::println);
    }
    static void check(boolean ok, String label) {
        if (!ok) throw new AssertionError(label);
    }
    static void expectReturn(Config drop, boolean first, String label, java.util.function.Consumer<ChestCavityInstance> edit) {
        var cc = ChestCavityInstance.fresh();
        var player = new ServerPlayer();
        edit.accept(cc);
        var stacks = Arrays.stream(cc.inventory.slots).filter(s -> !s.isEmpty()).toList();
        var copies = stacks.stream().map(ItemStack::copy).toList();
        reset(player, cc, drop, first);
        check(player.boxes == 0 && cc.inventory.getContainerSize() == 15 &&
                stacks.equals(player.drops.stream().map(e -> e.stack).toList()), label);
        for (int i = 0; i < stacks.size(); i++) check(ItemStack.matches(stacks.get(i), copies.get(i)), label + " changed NBT");
    }
    public static void main(String[] args) {
        JsonObject json = reset();
        json.addProperty("old_items", "drop");
        JsonObject encoded = Config.CODEC.encodeStart(JsonOps.INSTANCE, parse(json)).result().orElseThrow().getAsJsonObject();
        check(json.get("old_items").equals(encoded.get("old_items")), "reset lost old_items: drop");
        for (String mode : List.of("expand", "merge")) {
            JsonObject move = JsonParser.parseString("{inventory_type:'new',from_inventory_type:'old'}").getAsJsonObject();
            move.addProperty("mode", mode);
            if (mode.equals("merge")) move.add("changes", JsonParser.parseString("[{}]"));
            parse(move);
            for (String policy : List.of("drop", "box")) {
                move.addProperty("old_items", policy);
                check(Config.CODEC.parse(JsonOps.INSTANCE, move).error().isPresent(), mode + " accepted " + policy);
            }
        }
        JsonObject bad = reset();
        bad.addProperty("old_items", "discard");
        check(Config.CODEC.parse(JsonOps.INSTANCE, bad).error().isPresent(), "accepted unknown policy");
        bad.addProperty("old_items", 42);
        check(Config.CODEC.parse(JsonOps.INSTANCE, bad).error().isPresent(), "accepted numeric policy");
        Config drop = parse(json);
        var player = new ServerPlayer();
        var cc = new ChestCavityInstance();
        var head = new ItemStack("stone", 11, "custom");
        var tail = new ItemStack("sword", 1, "Damage:17,probe:{serial:41}");
        cc.inventory.setItem(0, head);
        cc.inventory.setItem(16, tail);
        reset(player, cc, drop, false);
        check(player.boxes == 0 && player.drops.stream().map(e -> e.stack).toList().equals(List.of(head, tail)),
                "reselection must return both original stacks including the tail; no box");
        check(cc.inventory.getContainerSize() == 15 && cc.inventory.getItem(0).item.equals("start"), "reset not installed");
        player = new ServerPlayer();
        cc = ChestCavityInstance.fresh();
        reset(player, cc, drop, true);
        check(player.drops.isEmpty() && player.boxes == 0, "fresh initialized body gave away human organs");
        check(cc.inventory.getContainerSize() == 15 && cc.defaults.getItem(0).nbt.isEmpty(), "reset skipped or template mutated");
        expectReturn(drop, false, "reselected original", c -> {});
        expectReturn(drop, true, "extra data on compatible organ", c -> c.inventory.getItem(16).nbt += ",extra:42");
        expectReturn(drop, true, "other owner", c -> c.inventory.getItem(0).nbt = "owner:other,name:Alice");
        expectReturn(drop, true, "renamed", c -> c.inventory.getItem(0).nbt = "owner:player,name:Bob");
        expectReturn(drop, true, "count", c -> c.inventory.getItem(0).count++);
        expectReturn(drop, true, "moved", c -> Collections.swap(Arrays.asList(c.inventory.slots), 0, 2));
        expectReturn(drop, true, "missing", c -> c.inventory.setItem(0, new ItemStack(Items.AIR)));
        expectReturn(drop, true, "extra", c -> c.inventory.setItem(2, head));
        expectReturn(drop, true, "wrong item", c -> c.inventory.getItem(0).item = "bone");
        expectReturn(drop, true, "other layout", c -> c.inventoryType = "custom");
        expectReturn(drop, true, "unopened with contents", c -> c.opened = false);
        expectReturn(drop, true, "previously loaded or edited", c -> c.oldInventory.setItem(0, c.inventory.getItem(0).copy()));
        expectReturn(drop, true, "different compatibility id", c -> c.compatibilityId = "other");
        cc = ChestCavityInstance.fresh();
        player = new ServerPlayer();
        player.reject = 1;
        var old = cc.inventory;
        reset(player, cc, drop, false);
        check(player.drops.isEmpty() && cc.inventory == old && !old.getItem(16).isEmpty(), "partial drop duplicated items");
        player = new ServerPlayer();
        cc = ChestCavityInstance.fresh();
        var viewer = new ServerPlayer();
        var unrelated = new ServerPlayer();
        viewer.containerMenu = new ChestCavityScreenHandler(cc.inventory);
        unrelated.containerMenu = new ChestCavityScreenHandler(cc.defaults);
        player.players.addAll(List.of(player, viewer, unrelated));
        reset(player, cc, drop, false);
        check(viewer.containerMenu == null && unrelated.containerMenu != null, "detached inventory still accessible");
        for (boolean first : List.of(true, false)) {
            for (String policy : List.of("omitted", "box", "drop")) {
                JsonObject legacy = reset();
                if (!policy.equals("omitted")) legacy.addProperty("old_items", policy);
                Config cfg = parse(legacy);
                player = new ServerPlayer();
                cc = new ChestCavityInstance();
                reset(player, cc, cfg, first);
                boolean generate = !first && !policy.equals("drop");
                check(cc.opened == generate && player.boxes == (generate ? 1 : 0) && player.drops.isEmpty(),
                        "uninitialized: " + policy + " first=" + first);
                if (!policy.equals("drop")) {
                    player = new ServerPlayer();
                    reset(player, ChestCavityInstance.fresh(), cfg, first);
                    check(player.boxes == 1 && player.drops.isEmpty(), "legacy initialized: " + policy);
                }
            }
        }
    }
}
'''


class ResetTest(unittest.TestCase):
    def test_reset(self):
        source = POWER.read_text(encoding='utf-8')
        config = source[source.index('    public record Config'):source.index('    InitChestCavityPower()')]
        jars = [next(CACHE.glob(f'*/*/*/*/{name}.jar')) for name in
                ('datafixerupper-6.0.8', 'gson-2.10', 'guava-31.1-jre', 'fastutil-8.5.9', 'commons-lang3-3.12.0')]
        with tempfile.TemporaryDirectory(dir=ROOT / 'tests/origins') as tmp, ZipFile(ORIGINS) as origins:
            calio = next(n for n in origins.namelist() if n.startswith('META-INF/jarjar/calio-forge-'))
            jars.append(Path(origins.extract(calio, tmp)))
            probe = Path(tmp) / 'Probe.java'
            reset = source[source.index('ChestCavityInventory next ='):source.index('    private record Migration')]
            probe.write_text(PROBE.replace('// CONFIG', config).replace('// RESET', reset), encoding='utf-8')
            result = subprocess.run(['java', '-cp', os.pathsep.join(map(str, jars)), str(probe)],
                                    cwd=tmp, capture_output=True, text=True, errors='replace')
            self.assertEqual(result.returncode, 0, result.stdout + result.stderr)


if __name__ == '__main__':
    unittest.main()
