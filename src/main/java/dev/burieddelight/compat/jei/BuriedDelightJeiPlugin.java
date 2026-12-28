package dev.burieddelight.compat.jei;

import dev.burieddelight.BuriedDelight;
import dev.burieddelight.ModContent;
import java.util.Objects;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;

@JeiPlugin
public class BuriedDelightJeiPlugin implements IModPlugin {
    @Override
    public ResourceLocation getPluginUid() {
        return BuriedDelight.id("jei");
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        registration.addRecipeCategories(new PitCookingCategory(registration.getJeiHelpers().getGuiHelper()));
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        registration.addRecipes(PitCookingCategory.TYPE,
                Objects.requireNonNull(Minecraft.getInstance().level).getRecipeManager().getAllRecipesFor(ModContent.PIT_COOKING.get()));
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        registration.addRecipeCatalyst(ModContent.FIRE_STONES.get(), PitCookingCategory.TYPE);
    }
}
