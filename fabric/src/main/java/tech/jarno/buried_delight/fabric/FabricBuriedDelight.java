package tech.jarno.buried_delight.fabric;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.registry.DynamicRegistries;
import net.fabricmc.fabric.api.registry.CompostingChanceRegistry;
import net.fabricmc.fabric.api.registry.FuelRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import tech.jarno.buried_delight.BuriedDelight;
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
        // Last, so that a mod that protects the land can say no before the pit is dug up.
        ResourceLocation afterOthers = BuriedDelight.id("after_others");
        PlayerBlockBreakEvents.BEFORE.addPhaseOrdering(Event.DEFAULT_PHASE, afterOthers);
        PlayerBlockBreakEvents.BEFORE.register(afterOthers, (level, player, pos, state, blockEntity) -> !CookingPitBlock.digInsteadOfBreaking(level, pos, state, player));
    }

    @SuppressWarnings("unchecked")
    private static void register(ResourceKey<? extends Registry<?>> key) {
        Registry<Object> registry = (Registry<Object>) BuiltInRegistries.REGISTRY.get(key.location());
        ModContent.register(key, (id, value) -> Registry.register(registry, id, value));
    }
}
