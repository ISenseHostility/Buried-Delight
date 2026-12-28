package tech.jarno.buried_delight.neoforge.client;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import tech.jarno.buried_delight.ModContent;
import tech.jarno.buried_delight.client.CookingPitRenderer;

final class NeoForgeRenderers {
    private NeoForgeRenderers() {
    }

    static void register(IEventBus modBus) {
        modBus.addListener((EntityRenderersEvent.RegisterRenderers event) ->
                event.registerBlockEntityRenderer(ModContent.COOKING_PIT_ENTITY.get(), CookingPitRenderer::new));
    }
}
