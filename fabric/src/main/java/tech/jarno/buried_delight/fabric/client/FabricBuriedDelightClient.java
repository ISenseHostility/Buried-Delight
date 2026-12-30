package tech.jarno.buried_delight.fabric.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.client.recipe.v1.sync.ClientRecipeSynchronizedEvent;
import net.fabricmc.fabric.api.event.Event;
import net.minecraft.resources.Identifier;
import tech.jarno.buried_delight.BuriedDelight;
import tech.jarno.buried_delight.ModContent;
import tech.jarno.buried_delight.client.ClientRecipes;
import tech.jarno.buried_delight.soil.SoilFood;

public final class FabricBuriedDelightClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        FabricRenderers.register();
        ItemTooltipCallback.EVENT.register((stack, context, flag, lines) -> SoilFood.addTooltip(stack, lines));
        // JEI makes its pages during this same event, so the recipes have to be there before its turn.
        Identifier beforeJei = BuriedDelight.id("before_jei");
        ClientRecipeSynchronizedEvent.EVENT.addPhaseOrdering(beforeJei, Event.DEFAULT_PHASE);
        ClientRecipeSynchronizedEvent.EVENT.register(beforeJei, (minecraft, recipes) -> ClientRecipes.set(recipes.getAllOfType(ModContent.PIT_COOKING.get())));
    }
}
