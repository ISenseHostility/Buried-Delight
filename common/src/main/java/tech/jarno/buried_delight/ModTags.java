package tech.jarno.buried_delight;

import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;

public final class ModTags {
    /** Anything that can be laid over the food before it is buried. */
    public static final TagKey<Item> LEAF_WRAPS = TagKey.create(Registries.ITEM, BuriedDelight.id("leaf_wraps"));
    /** Block items that can be shovelled over a wrapped pit. */
    public static final TagKey<Item> PIT_COVERS = TagKey.create(Registries.ITEM, BuriedDelight.id("pit_covers"));

    private ModTags() {
    }
}
