package tech.jarno.buried_delight.forge.client;

import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.eventbus.api.bus.BusGroup;
import tech.jarno.buried_delight.soil.SoilFood;

/** Only loaded on the client. */
public final class ForgeBuriedDelightClient {
    private ForgeBuriedDelightClient() {
    }

    public static void init(BusGroup modBus) {
        ForgeRenderers.register(modBus);
        ItemTooltipEvent.BUS.addListener(event -> SoilFood.addTooltip(event.getItemStack(), event.getToolTip()));
    }
}
