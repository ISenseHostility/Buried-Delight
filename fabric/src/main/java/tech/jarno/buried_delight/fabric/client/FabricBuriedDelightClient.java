package tech.jarno.buried_delight.fabric.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.client.recipe.v1.sync.ClientRecipeSynchronizedEvent;
import tech.jarno.buried_delight.ModContent;
import tech.jarno.buried_delight.client.ClientRecipes;
import tech.jarno.buried_delight.soil.SoilFood;

public final class FabricBuriedDelightClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        FabricRenderers.register();
        ItemTooltipCallback.EVENT.register((stack, context, flag, lines) -> SoilFood.addTooltip(stack, lines));
        ClientRecipeSynchronizedEvent.EVENT.register((minecraft, recipes) -> ClientRecipes.set(recipes.getAllOfType(ModContent.PIT_COOKING.get())));
    }
}
