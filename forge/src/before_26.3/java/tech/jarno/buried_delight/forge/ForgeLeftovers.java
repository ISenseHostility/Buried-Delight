package tech.jarno.buried_delight.forge;

import net.minecraft.world.level.block.ComposterBlock;
import net.minecraftforge.event.furnace.FurnaceFuelBurnTimeEvent;
import net.minecraftforge.eventbus.api.bus.BusGroup;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import tech.jarno.buried_delight.ModContent;
import tech.jarno.buried_delight.Vanilla;

/** What charred leftovers are still good for. Before Minecraft 26.3, each loader has its own way to say so. */
final class ForgeLeftovers {
    private ForgeLeftovers() {
    }

    static void register(BusGroup modBus) {
        FurnaceFuelBurnTimeEvent.BUS.addListener((FurnaceFuelBurnTimeEvent event) -> {
            if (event.getItemStack().is(ModContent.CHARRED_LEFTOVERS.get())) {
                event.setBurnTime(Vanilla.CHARRED_LEFTOVERS_BURN_TIME);
            }
        });
        FMLCommonSetupEvent.getBus(modBus).addListener(event -> event.enqueueWork(() ->
                ComposterBlock.COMPOSTABLES.put(ModContent.CHARRED_LEFTOVERS.get(), Vanilla.CHARRED_LEFTOVERS_COMPOST_CHANCE)));
    }
}
