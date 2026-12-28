package tech.jarno.buried_delight.fabric;

import net.fabricmc.fabric.api.registry.CompostableRegistry;
import net.fabricmc.fabric.api.registry.FuelValueEvents;
import tech.jarno.buried_delight.ModContent;
import tech.jarno.buried_delight.Vanilla;

/** What charred leftovers are still good for. Before Minecraft 26.3, each loader has its own way to say so. */
final class FabricLeftovers {
    private FabricLeftovers() {
    }

    static void register() {
        FuelValueEvents.BUILD.register((builder, context) -> builder.add(ModContent.CHARRED_LEFTOVERS.get(), Vanilla.CHARRED_LEFTOVERS_BURN_TIME));
        CompostableRegistry.INSTANCE.add(ModContent.CHARRED_LEFTOVERS.get(), Vanilla.CHARRED_LEFTOVERS_COMPOST_CHANCE);
    }
}
