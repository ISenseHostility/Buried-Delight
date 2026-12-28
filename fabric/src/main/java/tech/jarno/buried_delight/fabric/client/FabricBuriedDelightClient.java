package tech.jarno.buried_delight.fabric.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;
import tech.jarno.buried_delight.ModContent;
import tech.jarno.buried_delight.client.CookingPitRenderer;
import tech.jarno.buried_delight.soil.SoilFood;

public final class FabricBuriedDelightClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        BlockRenderLayerMap.INSTANCE.putBlock(ModContent.COOKING_PIT.get(), RenderType.cutout());
        BlockEntityRenderers.register(ModContent.COOKING_PIT_ENTITY.get(), CookingPitRenderer::new);
        ItemTooltipCallback.EVENT.register((stack, context, flag, lines) -> SoilFood.addTooltip(stack, lines));
    }
}
