package net.tigereye.chestcavity.compat.jei.category;

import com.mojang.blaze3d.systems.RenderSystem;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.ingredients.IIngredientRenderer;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.tigereye.chestcavity.ChestCavity;
import net.tigereye.chestcavity.chestcavities.json.ccInvType.InventoryTypeData;
import net.tigereye.chestcavity.compat.jei.recipe.EntityOrgansRecipe;

import java.util.List;

public class EntityOrgansCategory implements IRecipeCategory<EntityOrgansRecipe> {
    public static final RecipeType<EntityOrgansRecipe> TYPE = RecipeType.create(ChestCavity.MODID, "entity_organs", EntityOrgansRecipe.class);
    private static final int HEADER = 14;
    private static final int JEI_MARGIN = 128;
    private final IDrawable icon;

    public EntityOrgansCategory(IGuiHelper guiHelper) {
        icon = guiHelper.createDrawableItemStack(new ItemStack(Items.SPAWNER));
    }

    @Override
    public RecipeType<EntityOrgansRecipe> getRecipeType() {
        return TYPE;
    }

    @Override
    public Component getTitle() {
        return Component.translatable("jei.chestcavity.category.entity_organs");
    }

    @Override
    public int getWidth() {
        return widthForHeight(getHeight());
    }

    private static int widthForHeight(int height) {
        return Math.max(176, Math.min(256, height - HEADER));
    }

    @Override
    public int getHeight() {
        int screen = Minecraft.getInstance().getWindow().getGuiScaledHeight();
        return Math.max(112, Math.min(256 + HEADER, screen - JEI_MARGIN));
    }

    @Override
    public IDrawable getIcon() {
        return icon;
    }

    private record View(int left, int top, float scale, int size) {
        int x(int x) { return left + Math.round(x * scale); }
        int y(int y) { return top + Math.round(y * scale); }
    }

    private static View view(InventoryTypeData layout, int recipeWidth, int recipeHeight) {
        int width = layout.getBackgroundSize().getX();
        int height = layout.getBackgroundSize().getY();
        float scale = Math.min(1f, Math.min((float) recipeWidth / width, (float) (recipeHeight - HEADER) / height));
        int left = (recipeWidth - Math.round(width * scale)) / 2;
        int top = HEADER + (recipeHeight - HEADER - Math.round(height * scale)) / 2;
        return new View(left, top, scale, Math.round(16 * scale));
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, EntityOrgansRecipe recipe, IFocusGroup focuses) {
        InventoryTypeData layout = recipe.layout();
        int height = getHeight();
        int width = widthForHeight(height);
        View view = view(layout, width, height);
        ResourceLocation id = layout.getId();
        Component name = Component.translatableWithFallback("tooltips." + id.getNamespace() + ".hover." + id.getPath() + "_type.0",
                Component.translatableWithFallback(id.toLanguageKey("jei.chestcavity.layout"), id.toString()).getString());
        Component title = Component.translatable("jei.chestcavity.entity_organs.title", name, recipe.sources().size());
        builder.addSlot(RecipeIngredientRole.RENDER_ONLY, 0, 0)
                .setBackground(new ChestBackground(recipe, view, width, height, title), 0, 0);
        ScaledItem renderer = new ScaledItem(view.size());
        for (int i = 0; i < recipe.organs().size(); i++) {
            ItemStack stack = recipe.organs().get(i);
            if (stack.isEmpty()) continue;
            var pos = layout.getSlotDefinition(i);
            addSlot(builder, focuses, renderer, RecipeIngredientRole.OUTPUT, stack, view.x(pos.getX()), view.y(pos.getY()));
        }
        Component noEggTooltip = Component.translatable("jei.chestcavity.entity_organs.no_egg");
        for (int i = 0; i < recipe.sources().size(); i++) {
            var source = recipe.sources().get(i);
            int x = view.x(recipe.sourceX(i));
            int y = view.y(recipe.sourceY(i));
            if (source.egg() != null) {
                addSlot(builder, focuses, renderer, RecipeIngredientRole.INPUT, new ItemStack(source.egg()), x, y);
            } else {
                ItemStack nameTag = new ItemStack(Items.NAME_TAG).setHoverName(source.entity().getDescription());
                var slot = builder.addSlot(RecipeIngredientRole.RENDER_ONLY, x, y).addItemStack(nameTag);
                if (renderer.size() != 16) slot.setCustomRenderer(VanillaTypes.ITEM_STACK, renderer);
                slot.addRichTooltipCallback((slotView, tooltip) -> tooltip.add(noEggTooltip));
            }
        }
    }

    private static void addSlot(IRecipeLayoutBuilder builder, IFocusGroup focuses, ScaledItem renderer,
                                RecipeIngredientRole role, ItemStack stack, int x, int y) {
        var slot = builder.addSlot(role, x, y).addItemStack(stack);
        if (renderer.size() != 16) slot.setCustomRenderer(VanillaTypes.ITEM_STACK, renderer);
        if (focuses.getItemStackFocuses(role).anyMatch(f -> f.getTypedValue().getIngredient().is(stack.getItem()))) {
            slot.setOverlay(new Highlight(renderer.size() + 2), -1, -1);
        }
    }

    private record ChestBackground(EntityOrgansRecipe recipe, View view, int width, int height, Component title) implements IDrawable {
        @Override public int getWidth() { return width; }
        @Override public int getHeight() { return height; }

        @Override
        public void draw(GuiGraphics graphics, int x, int y) {
            InventoryTypeData layout = recipe.layout();
            graphics.drawCenteredString(Minecraft.getInstance().font, title, x + width / 2, y + 2, 0xFFFFFF);
            graphics.pose().pushPose();
            graphics.pose().translate(x + view.left(), y + view.top(), 0);
            graphics.pose().scale(view.scale(), view.scale(), 1);
            RenderSystem.enableBlend();
            graphics.blit(layout.getBackgroundTexture(), 0, 0, 0, 0, layout.getBackgroundSize().getX(), layout.getBackgroundSize().getY());
            RenderSystem.disableBlend();
            graphics.pose().popPose();
        }
    }

    private record Highlight(int size) implements IDrawable {
        @Override public int getWidth() { return size; }
        @Override public int getHeight() { return size; }

        @Override
        public void draw(GuiGraphics graphics, int x, int y) {
            graphics.renderOutline(x, y, size, size, 0xFFFFD64A);
        }
    }

    private record ScaledItem(int size) implements IIngredientRenderer<ItemStack> {
        @Override public int getWidth() { return size; }
        @Override public int getHeight() { return size; }

        @Override
        public void render(GuiGraphics graphics, ItemStack stack) {
            graphics.pose().pushPose();
            graphics.pose().scale(size / 16f, size / 16f, 1);
            graphics.renderItem(stack, 0, 0);
            graphics.renderItemDecorations(Minecraft.getInstance().font, stack, 0, 0);
            graphics.pose().popPose();
        }

        @Override
        public List<Component> getTooltip(ItemStack stack, TooltipFlag flag) {
            return stack.getTooltipLines(Minecraft.getInstance().player, flag);
        }
    }
}
