package tech.jarno.buried_delight.forge.client;

import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.bus.BusGroup;
import tech.jarno.buried_delight.ModContent;
import tech.jarno.buried_delight.client.CookingPitRenderer;

final class ForgeRenderers {
    private ForgeRenderers() {
    }

    static void register(BusGroup modBus) {
        EntityRenderersEvent.RegisterRenderers.BUS.addListener(event ->
                event.registerBlockEntityRenderer(ModContent.COOKING_PIT_ENTITY.get(), CookingPitRenderer::new));
    }
}
