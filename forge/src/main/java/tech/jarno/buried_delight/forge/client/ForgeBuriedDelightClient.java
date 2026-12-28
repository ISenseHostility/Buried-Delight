package tech.jarno.buried_delight.forge.client;

import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import tech.jarno.buried_delight.ModContent;
import tech.jarno.buried_delight.client.CookingPitRenderer;
import tech.jarno.buried_delight.soil.SoilFood;

/** Only loaded on the client. */
public final class ForgeBuriedDelightClient {
    private ForgeBuriedDelightClient() {
    }

    public static void init(IEventBus modBus) {
        modBus.addListener((EntityRenderersEvent.RegisterRenderers event) ->
                event.registerBlockEntityRenderer(ModContent.COOKING_PIT_ENTITY.get(), CookingPitRenderer::new));
        MinecraftForge.EVENT_BUS.addListener((ItemTooltipEvent event) -> SoilFood.addTooltip(event.getItemStack(), event.getToolTip()));
    }
}
