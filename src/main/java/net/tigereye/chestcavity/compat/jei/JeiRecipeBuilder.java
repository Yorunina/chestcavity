package net.tigereye.chestcavity.compat.jei;

import mezz.jei.api.ingredients.ITypedIngredient;
import mezz.jei.api.recipe.advanced.ISimpleRecipeManagerPlugin;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.registries.ForgeRegistries;
import net.tigereye.chestcavity.chestcavities.ChestCavityInventory;
import net.tigereye.chestcavity.chestcavities.ChestCavityType;
import net.tigereye.chestcavity.chestcavities.json.ChestCavityDataSnapshot;
import net.tigereye.chestcavity.chestcavities.json.ccInvType.InventoryTypeData;
import net.tigereye.chestcavity.client.ClientChestCavityData;
import net.tigereye.chestcavity.compat.jei.recipe.EntityOrgansRecipe;
import net.tigereye.chestcavity.compat.jei.recipe.EntityOrgansRecipe.Source;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class JeiRecipeBuilder implements ISimpleRecipeManagerPlugin<EntityOrgansRecipe> {
    private record Contents(InventoryTypeData layout, ListTag slots) {}
    private record Group(ChestCavityInventory inventory, List<Source> sources) {}

    private ChestCavityDataSnapshot indexed;
    private final Map<Item, List<EntityOrgansRecipe>> inputs = new HashMap<>();
    private final Map<Item, List<EntityOrgansRecipe>> outputs = new HashMap<>();
    private List<EntityOrgansRecipe> recipes = List.of();

    private void refresh() {
        ChestCavityDataSnapshot data = ClientChestCavityData.getSnapshot();
        if (indexed == data) return;
        inputs.clear();
        outputs.clear();
        recipes = data == null ? List.of() : build(data);
        for (EntityOrgansRecipe recipe : recipes) {
            for (Source source : recipe.sources()) {
                if (source.egg() != null) inputs.computeIfAbsent(source.egg(), k -> new ArrayList<>()).add(recipe);
            }
            recipe.organs().stream().filter(stack -> !stack.isEmpty()).map(ItemStack::getItem).distinct()
                    .forEach(item -> outputs.computeIfAbsent(item, k -> new ArrayList<>()).add(recipe));
        }
        indexed = data;
    }

    private static List<EntityOrgansRecipe> build(ChestCavityDataSnapshot data) {
        Map<Contents, Group> groups = new LinkedHashMap<>();
        for (ResourceLocation id : data.getChestCavityAssignments().keySet().stream().sorted().toList()) {
            if (!ForgeRegistries.ENTITY_TYPES.containsKey(id)) continue;
            EntityType<?> entity = ForgeRegistries.ENTITY_TYPES.getValue(id);
            ChestCavityType type = data.getChestCavityTypes().get(data.getChestCavityAssignments().get(id));
            if (entity == null || type == null) continue;
            InventoryTypeData layout = data.getInventoryTypeData().get(type.getInventoryType());
            ChestCavityInventory inventory = type.getDefaultChestCavity();
            if (layout == null || inventory == null || layout.getSlotSize() != inventory.getContainerSize()) continue;

            Contents key = new Contents(layout, inventory.createTag());
            Group group = groups.computeIfAbsent(key, k -> new Group(inventory, new ArrayList<>()));
            group.sources().add(new Source(entity, ForgeSpawnEggItem.fromEntityType(entity)));
        }
        List<EntityOrgansRecipe> result = new ArrayList<>();
        groups.forEach((key, group) -> {
            List<Source> sources = group.sources();
            List<ItemStack> organs = new ArrayList<>();
            for (int i = 0; i < key.layout().getSlotSize(); i++) {
                organs.add(group.inventory().getItem(i).copy());
            }
            for (int start = 0; start < sources.size(); start += EntityOrgansRecipe.PAGE_SIZE) {
                int end = Math.min(start + EntityOrgansRecipe.PAGE_SIZE, sources.size());
                result.add(new EntityOrgansRecipe(key.layout(), List.copyOf(organs), List.copyOf(sources.subList(start, end))));
            }
        });
        return List.copyOf(result);
    }

    @Override
    public boolean isHandledInput(ITypedIngredient<?> ingredient) {
        return !getRecipesForInput(ingredient).isEmpty();
    }

    @Override
    public boolean isHandledOutput(ITypedIngredient<?> ingredient) {
        return !getRecipesForOutput(ingredient).isEmpty();
    }

    @Override
    public List<EntityOrgansRecipe> getRecipesForInput(ITypedIngredient<?> ingredient) {
        refresh();
        return lookup(inputs, ingredient);
    }

    @Override
    public List<EntityOrgansRecipe> getRecipesForOutput(ITypedIngredient<?> ingredient) {
        refresh();
        return lookup(outputs, ingredient);
    }

    private static List<EntityOrgansRecipe> lookup(Map<Item, List<EntityOrgansRecipe>> index, ITypedIngredient<?> ingredient) {
        return ingredient.getItemStack().map(stack -> index.get(stack.getItem())).orElse(List.of());
    }

    @Override
    public List<EntityOrgansRecipe> getAllRecipes() {
        refresh();
        return recipes;
    }
}
