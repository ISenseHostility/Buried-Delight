package tech.jarno.buried_delight.neoforge.client;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.RecipesReceivedEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import tech.jarno.buried_delight.BuriedDelight;
import tech.jarno.buried_delight.ModContent;
import tech.jarno.buried_delight.client.ClientRecipes;
import tech.jarno.buried_delight.soil.SoilFood;

@Mod(value = BuriedDelight.MOD_ID, dist = Dist.CLIENT)
public final class NeoForgeBuriedDelightClient {
    public NeoForgeBuriedDelightClient(IEventBus modBus) {
        NeoForgeRenderers.register(modBus);
        // JEI makes its pages during this same event, so the recipes have to be there before its turn.
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, (RecipesReceivedEvent event) -> ClientRecipes.set(event.getRecipeMap().byType(ModContent.PIT_COOKING.get())));
        NeoForge.EVENT_BUS.addListener((ItemTooltipEvent event) -> SoilFood.addTooltip(event.getItemStack(), event.getToolTip()));
    }
}
