package tech.jarno.buried_delight;

import net.minecraft.resources.ResourceLocation;

public final class BuriedDelight {
    public static final String MOD_ID = "buried_delight";
    /** Optional: the mod looks its items and effects up by name, and has stand-ins for when it isn't installed. */
    public static final String FARMERS_DELIGHT = "farmersdelight";

    private BuriedDelight() {
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }
}
