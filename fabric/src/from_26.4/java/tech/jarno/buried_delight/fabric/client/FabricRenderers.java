package tech.jarno.buried_delight.fabric.client;

import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Registry;
import tech.jarno.buried_delight.BuriedDelight;
import tech.jarno.buried_delight.block.CookingPitBlockEntity;
import tech.jarno.buried_delight.client.CookingPitRenderer;

/** Minecraft 26.4 and later: block entity renderers are in a registry, under the id of their block entity. */
final class FabricRenderers {
    private FabricRenderers() {
    }

    static void register() {
        BlockEntityRendererProvider<CookingPitBlockEntity, CookingPitRenderer.State> provider = CookingPitRenderer::new;
        Registry.register(BuiltInClientRegistries.BLOCK_ENTITY_RENDERER, BuriedDelight.id("cooking_pit"), provider);
    }
}
