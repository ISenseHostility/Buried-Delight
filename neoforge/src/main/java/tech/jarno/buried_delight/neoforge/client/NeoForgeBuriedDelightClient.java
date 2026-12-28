package tech.jarno.buried_delight.neoforge.client;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import tech.jarno.buried_delight.BuriedDelight;
import tech.jarno.buried_delight.ModContent;
import tech.jarno.buried_delight.client.CookingPitRenderer;
import tech.jarno.buried_delight.soil.SoilFood;

@Mod(value = BuriedDelight.MOD_ID, dist = Dist.CLIENT)
public final class NeoForgeBuriedDelightClient {
    public NeoForgeBuriedDelightClient(IEventBus modBus) {
        modBus.addListener((EntityRenderersEvent.RegisterRenderers event) ->
                event.registerBlockEntityRenderer(ModContent.COOKING_PIT_ENTITY.get(), CookingPitRenderer::new));
        NeoForge.EVENT_BUS.addListener((ItemTooltipEvent event) -> SoilFood.addTooltip(event.getItemStack(), event.getToolTip()));
    }
}
