package tech.jarno.buried_delight.neoforge.client;

import net.minecraft.client.core.registries.ClientRegistries;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.RegisterEvent;
import tech.jarno.buried_delight.BuriedDelight;
import tech.jarno.buried_delight.block.CookingPitBlockEntity;
import tech.jarno.buried_delight.client.CookingPitRenderer;

/** Minecraft 26.4 and later: block entity renderers are in a registry, under the id of their block entity. */
final class NeoForgeRenderers {
    private NeoForgeRenderers() {
    }

    static void register(IEventBus modBus) {
        BlockEntityRendererProvider<CookingPitBlockEntity, CookingPitRenderer.State> provider = CookingPitRenderer::new;
        modBus.addListener((RegisterEvent event) ->
                event.register(ClientRegistries.BLOCK_ENTITY_RENDERER, BuriedDelight.id("cooking_pit"), () -> provider));
    }
}
