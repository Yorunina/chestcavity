package net.tigereye.chestcavity;

import me.shedaniel.autoconfig.AutoConfig;
import me.shedaniel.autoconfig.serializer.GsonConfigSerializer;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import net.tigereye.chestcavity.compat.ftb.ChestCavityQuestEventHandler;
import net.tigereye.chestcavity.compat.origins.OriginPowers;
import net.tigereye.chestcavity.config.CCConfig;
import net.tigereye.chestcavity.mob_effect.ModPotions;
import net.tigereye.chestcavity.network.ChestCavityNetwork;
import net.tigereye.chestcavity.registration.CCAttributes;
import net.tigereye.chestcavity.registration.CCBlockEntities;
import net.tigereye.chestcavity.registration.CCBlocks;
import net.tigereye.chestcavity.registration.CCEnchantments;
import net.tigereye.chestcavity.registration.CCItems;
import net.tigereye.chestcavity.registration.CCRecipeTypes;
import net.tigereye.chestcavity.registration.CCStatusEffects;
import net.tigereye.chestcavity.ui.ChestCavityItemScreenHandler;
import net.tigereye.chestcavity.ui.ChestCavityScreenHandler;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;


@Mod(ChestCavity.MODID)
public class ChestCavity {
    public static final String MODID = "chestcavity";

    public static final Logger LOGGER = LogManager.getLogger();
    public static CCConfig config;

    public static final String COMPATIBILITY_TAG = MODID + ":organ_compatibility";
    public static boolean KUBEJS_LOADED = false;
    public static boolean ORIGINS_LOADED = false;

    public static final DeferredRegister<CreativeModeTab> CREATIVE_TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MODID);
    public static final RegistryObject<CreativeModeTab> GROUP = CREATIVE_TABS.register("tab", () -> new CreativeModeTab.Builder(CreativeModeTab.Row.TOP, 0)
            .icon(() -> new ItemStack(CCItems.CHEST_OPENER.get()))
            .title(Component.translatable("tabs." + MODID + ".tab"))
            .displayItems((featureFlagSet, tabOutput) -> {
                CCItems.ITEMS_FOR_TAB_LIST.forEach(registryObject -> tabOutput.accept(new ItemStack(registryObject.get())));
                tabOutput.accept(new ItemStack(CCBlocks.CULTURE_VAT_ITEM.get()));
            }).build()
    );

    public static final DeferredRegister<MenuType<?>> MENU_TYPES = DeferredRegister.create(ForgeRegistries.MENU_TYPES, MODID);
    public static final RegistryObject<MenuType<ChestCavityScreenHandler>> CHEST_CAVITY_SCREEN_HANDLER = MENU_TYPES.register("chest_cavity_screen", () -> new MenuType<>(ChestCavityScreenHandler::new, FeatureFlags.VANILLA_SET));
    public static final RegistryObject<MenuType<ChestCavityItemScreenHandler>> CHEST_CAVITY_ITEM_SCREEN_HANDLER = MENU_TYPES.register("chest_cavity_item_screen", () -> new MenuType<>(ChestCavityItemScreenHandler::new, FeatureFlags.VANILLA_SET));

    public ChestCavity() {
        IEventBus eventBus = FMLJavaModLoadingContext.get().getModEventBus();
        AutoConfig.register(CCConfig.class, GsonConfigSerializer::new);
        config = AutoConfig.getConfigHolder(CCConfig.class).getConfig();
        CCItems.ITEMS.register(eventBus);
        CCBlocks.BLOCKS.register(eventBus);
        CCBlocks.ITEMS.register(eventBus);
        CCBlockEntities.BLOCK_ENTITIES.register(eventBus);
        CCRecipeTypes.RECIPE_TYPES.register(eventBus);
        CCRecipeTypes.RECIPE_SERIALIZERS.register(eventBus);
        CREATIVE_TABS.register(eventBus);
        CCEnchantments.ENCHANTMENTS.register(eventBus);
        CCStatusEffects.MOB_EFFECTS.register(eventBus);
        CCAttributes.ATTRIBUTE.register(eventBus);
        FMLJavaModLoadingContext.get().getModEventBus().addListener(CCAttributes::onEntityAttributeModification);
        ModPotions.register(eventBus);
        ChestCavityNetwork.register();
        MENU_TYPES.register(eventBus);

        if (ModList.get().isLoaded("kubejs")) {
            KUBEJS_LOADED = true;
        }
        if (ModList.get().isLoaded("origins")) {
            ORIGINS_LOADED = true;
            OriginPowers.register(eventBus);
        }
        ChestCavityQuestEventHandler.getInstance().init();
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(net.tigereye.chestcavity.recipes.CulturingRecipes::onDatapackSync);
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(net.tigereye.chestcavity.recipes.CulturingRecipes::onReload);
    }
}
