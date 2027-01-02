package tech.jarno.buried_delight.compat.jei;

import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.placement.HorizontalAlignment;
import mezz.jei.api.gui.widgets.IRecipeExtrasBuilder;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.crafting.RecipeHolder;
import tech.jarno.buried_delight.BuriedDelight;
import tech.jarno.buried_delight.ModContent;
import tech.jarno.buried_delight.recipe.PitCookingRecipe;
import tech.jarno.buried_delight.soil.Soil;

public class PitCookingCategory implements IRecipeCategory<RecipeHolder<PitCookingRecipe>> {
    public static final RecipeType<RecipeHolder<PitCookingRecipe>> TYPE = RecipeType.createRecipeHolderType(BuriedDelight.id("pit_cooking"));

    private static final int COLUMNS = 3;
    private static final int SLOT = 18;
    private static final int TEXT_COLOR = 0xFF404040;

    private final IDrawable icon;

    public PitCookingCategory(IGuiHelper gui) {
        this.icon = gui.createDrawableItemLike(ModContent.FIRE_STONES.get());
    }

    @Override
    public RecipeType<RecipeHolder<PitCookingRecipe>> getRecipeType() {
        return TYPE;
    }

    @Override
    public Component getTitle() {
        return Component.translatable("jei.buried_delight.pit_cooking");
    }

    @Override
    public IDrawable getIcon() {
        return this.icon;
    }

    @Override
    public int getWidth() {
        return 140;
    }

    @Override
    public int getHeight() {
        return 52;
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, RecipeHolder<PitCookingRecipe> holder, IFocusGroup focuses) {
        PitCookingRecipe recipe = holder.value();
        for (int i = 0; i < recipe.ingredients().size(); i++) {
            builder.addInputSlot(1 + i % COLUMNS * SLOT, 1 + i / COLUMNS * SLOT)
                    .setStandardSlotBackground()
                    .addIngredients(recipe.ingredients().get(i));
        }
        builder.addOutputSlot(104, 10).setOutputSlotBackground().addItemStack(recipe.result());
        builder.setShapeless(120, 0);
    }

    @Override
    public void createRecipeExtras(IRecipeExtrasBuilder builder, RecipeHolder<PitCookingRecipe> holder, IFocusGroup focuses) {
        PitCookingRecipe recipe = holder.value();
        builder.addRecipeArrowWidget().setPosition(66, 10);
        int seconds = recipe.cookTime() / 20;
        builder.addText(Component.literal(String.format("%d:%02d", seconds / 60, seconds % 60)), 40, 10).setPosition(58, 29)
                .setTextAlignment(HorizontalAlignment.CENTER).setColor(TEXT_COLOR);
        Component soil = recipe.soil()
                .map(key -> Component.translatable(recipe.needsNoFire(Minecraft.getInstance().level)
                        ? "jei.buried_delight.soil_cold" : "jei.buried_delight.soil", Soil.name(key), Soil.REQUIRED_SLOTS))
                .orElseGet(() -> Component.translatable("jei.buried_delight.any_soil"));
        builder.addText(soil, getWidth(), 10).setPosition(0, 42).setColor(TEXT_COLOR);
    }
}
