package tech.jarno.buried_delight.neoforge;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.NewDatapackRegistryEvent;
import tech.jarno.buried_delight.soil.Soil;

/** Lets datapacks add soils, and sends them to the players. */
final class SoilRegistry {
    private SoilRegistry() {
    }

    static void register(IEventBus modBus) {
        modBus.addListener((NewDatapackRegistryEvent event) -> event.worldRegistry(Soil.REGISTRY, Soil.CODEC, Soil.CODEC));
    }
}
