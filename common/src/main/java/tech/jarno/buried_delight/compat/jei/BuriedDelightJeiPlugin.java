package tech.jarno.buried_delight.compat.jei;

import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import net.minecraft.resources.Identifier;
import tech.jarno.buried_delight.BuriedDelight;
import tech.jarno.buried_delight.ModContent;
import tech.jarno.buried_delight.client.ClientRecipes;

@JeiPlugin
public class BuriedDelightJeiPlugin implements IModPlugin {
    @Override
    public Identifier getPluginUid() {
        return BuriedDelight.id("jei");
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        registration.addRecipeCategories(new PitCookingCategory(registration.getJeiHelpers().getGuiHelper()));
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        registration.addRecipes(PitCookingCategory.TYPE, ClientRecipes.get());
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        registration.addRecipeCatalyst(ModContent.FIRE_STONES.get(), PitCookingCategory.TYPE);
    }
}
