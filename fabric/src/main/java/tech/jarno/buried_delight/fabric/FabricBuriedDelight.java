package tech.jarno.buried_delight.fabric;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.registry.DynamicRegistries;
import net.fabricmc.fabric.api.recipe.v1.sync.RecipeSynchronization;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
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
        FabricLeftovers.register();
        DynamicRegistries.registerSynced(Soil.REGISTRY, Soil.CODEC);
        RecipeSynchronization.synchronizeRecipeSerializer(ModContent.PIT_COOKING_SERIALIZER.get()); // For JEI
        // Last, so that a mod that protects the land can say no before the pit is dug up.
        Identifier afterOthers = BuriedDelight.id("after_others");
        PlayerBlockBreakEvents.BEFORE.addPhaseOrdering(Event.DEFAULT_PHASE, afterOthers);
        PlayerBlockBreakEvents.BEFORE.register(afterOthers, (level, player, pos, state, blockEntity) -> !CookingPitBlock.digInsteadOfBreaking(level, pos, state, player));
    }

    @SuppressWarnings("unchecked")
    private static void register(ResourceKey<? extends Registry<?>> key) {
        Registry<Object> registry = (Registry<Object>) BuiltInRegistries.REGISTRY.getValue(key.identifier());
        ModContent.register(key, (id, value) -> Registry.register(registry, id, value));
    }
}
