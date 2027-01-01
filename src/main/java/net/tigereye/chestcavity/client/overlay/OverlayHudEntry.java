package net.tigereye.chestcavity.client.overlay;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;

import javax.annotation.Nullable;
import java.util.List;
import java.util.function.Consumer;

public final class OverlayHudEntry {
    private final ResourceLocation id;
    private final List<TagKey<Item>> tags;
    private final Consumer<OverlayHudLineJS> renderer;

    private OverlayHudEntry(
            ResourceLocation id,
            List<TagKey<Item>> tags,
            Consumer<OverlayHudLineJS> renderer
    ) {
        this.id = id;
        this.tags = List.copyOf(tags);
        this.renderer = renderer;
    }

    public static OverlayHudEntry score(ResourceLocation id, Consumer<OverlayHudLineJS> renderer) {
        return new OverlayHudEntry(id, List.of(), renderer);
    }

    public static OverlayHudEntry tag(ResourceLocation id, Consumer<OverlayHudLineJS> renderer) {
        return new OverlayHudEntry(id, List.of(TagKey.create(Registries.ITEM, id)), renderer);
    }

    public static OverlayHudEntry tagCombo(
            ResourceLocation id,
            List<TagKey<Item>> tags,
            Consumer<OverlayHudLineJS> renderer
    ) {
        return new OverlayHudEntry(id, tags, renderer);
    }

    public ResourceLocation getId() {
        return id;
    }

    @Nullable
    public TagKey<Item> getTag() {
        return tags.isEmpty() ? null : tags.get(0);
    }

    public List<TagKey<Item>> getTags() {
        return tags;
    }

    public boolean isComboTag() {
        return tags.size() > 1;
    }

    public Consumer<OverlayHudLineJS> getRenderer() {
        return renderer;
    }
}
