package tech.jarno.buried_delight.forge.client;

import net.minecraft.client.core.registries.ClientRegistries;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraftforge.eventbus.api.bus.BusGroup;
import net.minecraftforge.registries.RegisterEvent;
import tech.jarno.buried_delight.BuriedDelight;
import tech.jarno.buried_delight.block.CookingPitBlockEntity;
import tech.jarno.buried_delight.client.CookingPitRenderer;

/** Minecraft 26.4 and later: block entity renderers are in a registry, under the id of their block entity. */
final class ForgeRenderers {
    private ForgeRenderers() {
    }

    static void register(BusGroup modBus) {
        BlockEntityRendererProvider<CookingPitBlockEntity, CookingPitRenderer.State> provider = CookingPitRenderer::new;
        RegisterEvent.getBus(modBus).addListener(event ->
                event.register(ClientRegistries.BLOCK_ENTITY_RENDERER, BuriedDelight.id("cooking_pit"), () -> provider));
    }
}
