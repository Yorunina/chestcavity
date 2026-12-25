package net.tigereye.chestcavity.compat.origins;

import io.github.edwinmindcraft.apoli.api.component.IPowerContainer;
import io.github.edwinmindcraft.apoli.api.power.factory.PowerFactory;
import io.github.edwinmindcraft.apoli.api.registry.ApoliRegistries;
import io.github.edwinmindcraft.apoli.common.power.DummyPower;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;
import net.tigereye.chestcavity.ChestCavity;

public class OriginPowers {
    private static final DeferredRegister<PowerFactory<?>> POWERS = DeferredRegister.create(ApoliRegistries.POWER_FACTORY_KEY, ChestCavity.MODID);
    static final RegistryObject<InitChestCavityPower> INIT = POWERS.register("init_chest_cavity", InitChestCavityPower::new);
    private static final RegistryObject<DummyPower> PREVENT_REPLACEMENT = POWERS.register("prevent_chest_cavity_replacement", DummyPower::new);

    public static void register(IEventBus bus) {
        POWERS.register(bus);
        MinecraftForge.EVENT_BUS.addListener(InitChestCavityPower::onOriginChanged);
    }

    public static boolean preventsReplacement(LivingEntity target) {
        return IPowerContainer.hasPower(target, PREVENT_REPLACEMENT.get());
    }
}