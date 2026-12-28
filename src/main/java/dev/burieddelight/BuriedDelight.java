package dev.burieddelight;

import dev.burieddelight.soil.Soil;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.registries.DataPackRegistryEvent;

@Mod(BuriedDelight.MOD_ID)
public class BuriedDelight {
    public static final String MOD_ID = "buried_delight";

    public BuriedDelight(IEventBus modBus) {
        ModContent.register(modBus);
        modBus.addListener(BuriedDelight::registerDatapackRegistries);
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }

    private static void registerDatapackRegistries(DataPackRegistryEvent.NewRegistry event) {
        event.dataPackRegistry(Soil.REGISTRY, Soil.CODEC, Soil.CODEC);
    }
}
