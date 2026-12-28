package tech.jarno.buried_delight.fabric.client;

import net.fabricmc.fabric.api.client.rendering.v1.BlockEntityRendererRegistry;
import tech.jarno.buried_delight.ModContent;
import tech.jarno.buried_delight.client.CookingPitRenderer;

final class FabricRenderers {
    private FabricRenderers() {
    }

    static void register() {
        BlockEntityRendererRegistry.register(ModContent.COOKING_PIT_ENTITY.get(), CookingPitRenderer::new);
    }
}
