package net.tigereye.chestcavity.compat.jei;

import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.registration.IAdvancedRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.tigereye.chestcavity.ChestCavity;
import net.tigereye.chestcavity.compat.jei.category.CulturingCategory;
import net.tigereye.chestcavity.compat.jei.category.EntityOrgansCategory;
import net.tigereye.chestcavity.recipes.CulturingRecipe;
import net.tigereye.chestcavity.registration.CCRecipeTypes;

import java.util.ArrayList;
import java.util.List;

@JeiPlugin
public class CCJeiPlugin implements IModPlugin {
    private static final ResourceLocation PLUGIN_ID = new ResourceLocation(ChestCavity.MODID, "jei_plugin");

    @Override
    public ResourceLocation getPluginUid() {
        return PLUGIN_ID;
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        registration.addRecipeCategories(new EntityOrgansCategory(registration.getJeiHelpers().getGuiHelper()));
        registration.addRecipeCategories(new CulturingCategory(registration.getJeiHelpers().getGuiHelper()));
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        registration.addRecipes(CulturingCategory.TYPE, buildCulturingRecipes());
    }

    private List<CulturingRecipe> buildCulturingRecipes() {
        if (Minecraft.getInstance().level == null) {
            return List.of();
        }
        return new ArrayList<>(Minecraft.getInstance().level.getRecipeManager()
                .getAllRecipesFor(CCRecipeTypes.CULTURING.get()));
    }

    @Override
    public void registerAdvanced(IAdvancedRegistration registration) {
        registration.addTypedRecipeManagerPlugin(EntityOrgansCategory.TYPE, new JeiRecipeBuilder());
    }
}