package tech.jarno.buried_delight.fabric;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.registry.DynamicRegistries;
import net.fabricmc.fabric.api.registry.CompostingChanceRegistry;
import net.fabricmc.fabric.api.registry.FuelRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import tech.jarno.buried_delight.ModContent;
import tech.jarno.buried_delight.block.CookingPitBlock;
import tech.jarno.buried_delight.soil.Soil;

public final class FabricBuriedDelight implements ModInitializer {
    @Override
    public void onInitialize() {
        for (ResourceKey<? extends Registry<?>> key : ModContent.registries()) {
            register(key);
        }
        DynamicRegistries.registerSynced(Soil.REGISTRY, Soil.CODEC, Soil.NETWORK_CODEC);
        FuelRegistry.INSTANCE.add(ModContent.CHARRED_LEFTOVERS.get(), ModContent.CHARRED_LEFTOVERS_BURN_TIME);
        CompostingChanceRegistry.INSTANCE.add(ModContent.CHARRED_LEFTOVERS.get(), ModContent.CHARRED_LEFTOVERS_COMPOST_CHANCE);
        PlayerBlockBreakEvents.BEFORE.register((level, player, pos, state, blockEntity) -> !CookingPitBlock.digInsteadOfBreaking(level, pos, state, player));
    }

    @SuppressWarnings("unchecked")
    private static void register(ResourceKey<? extends Registry<?>> key) {
        Registry<Object> registry = (Registry<Object>) BuiltInRegistries.REGISTRY.get(key.location());
        ModContent.register(key, (id, value) -> Registry.register(registry, id, value));
    }
}
