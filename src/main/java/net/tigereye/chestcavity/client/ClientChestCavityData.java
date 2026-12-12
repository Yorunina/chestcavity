package net.tigereye.chestcavity.client;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.tigereye.chestcavity.ChestCavity;
import net.tigereye.chestcavity.chestcavities.json.ChestCavityDataManager;
import net.tigereye.chestcavity.chestcavities.json.ChestCavityDataSnapshot;

@Mod.EventBusSubscriber(modid = ChestCavity.MODID, value = Dist.CLIENT)
public final class ClientChestCavityData {
    private static volatile ChestCavityDataSnapshot snapshot;

    public static ChestCavityDataSnapshot getSnapshot() {
        return snapshot;
    }

    public static void apply(ChestCavityDataSnapshot data) {
        ChestCavityDataManager.applySnapshot(data);
        snapshot = data;
    }

    @SubscribeEvent
    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        snapshot = null;
    }
}
