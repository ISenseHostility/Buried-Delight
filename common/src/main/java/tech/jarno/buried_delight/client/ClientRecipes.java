package tech.jarno.buried_delight.client;

import java.util.Collection;
import java.util.List;
import net.minecraft.world.item.crafting.RecipeHolder;
import tech.jarno.buried_delight.recipe.PitCookingRecipe;

/** The pit recipes the server told this client about, for JEI. Minecraft itself no longer sends recipes to clients. */
public final class ClientRecipes {
    private static volatile List<PitCookingRecipe> recipes = List.of();

    private ClientRecipes() {
    }

    public static List<PitCookingRecipe> get() {
        return recipes;
    }

    public static void set(Collection<RecipeHolder<PitCookingRecipe>> received) {
        recipes = received.stream().map(RecipeHolder::value).toList();
    }
}
