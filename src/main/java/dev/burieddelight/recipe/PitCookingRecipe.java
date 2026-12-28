package dev.burieddelight.recipe;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.burieddelight.ModContent;
import dev.burieddelight.block.CookingPitBlockEntity;
import dev.burieddelight.soil.Soil;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.util.RecipeMatcher;

/**
 * A shapeless recipe cooked in a buried pit. The result's count is the number of servings.
 *
 * @param soil if present, the recipe only works in this soil, and wins over a plain recipe with the same ingredients
 */
public record PitCookingRecipe(NonNullList<Ingredient> ingredients, Optional<ResourceKey<Soil>> soil, ItemStack result, int cookTime,
                               float experience) implements Recipe<PitCookingRecipe.Input> {
    public static final int DEFAULT_COOK_TIME = 1200;

    public record Input(List<ItemStack> items, Optional<ResourceKey<Soil>> soil) implements RecipeInput {
        @Override
        public ItemStack getItem(int index) {
            return this.items.get(index);
        }

        @Override
        public int size() {
            return this.items.size();
        }
    }

    /** The best recipe for these ingredients in this soil. Recipes made for the soil come first. */
    public static Optional<PitCookingRecipe> find(Level level, Input input) {
        return all(level).filter(recipe -> recipe.matches(input, level))
                .max(Comparator.comparing(recipe -> recipe.soil().isPresent()));
    }

    /** Any recipe for these ingredients, whatever the soil. Used before the player has picked a cover. */
    public static Optional<PitCookingRecipe> findInAnySoil(Level level, List<ItemStack> items) {
        return all(level).filter(recipe -> recipe.matchesIngredients(items))
                .min(Comparator.comparing(recipe -> recipe.soil().isPresent()));
    }

    public static boolean isIngredient(Level level, ItemStack stack) {
        return all(level).anyMatch(recipe -> recipe.ingredients().stream().anyMatch(ingredient -> ingredient.test(stack)));
    }

    private static Stream<PitCookingRecipe> all(Level level) {
        return level.getRecipeManager().getAllRecipesFor(ModContent.PIT_COOKING.get()).stream().map(RecipeHolder::value);
    }

    @Override
    public boolean matches(Input input, Level level) {
        return (this.soil.isEmpty() || this.soil.equals(input.soil())) && matchesIngredients(input.items());
    }

    private boolean matchesIngredients(List<ItemStack> items) {
        return items.size() == this.ingredients.size() && RecipeMatcher.findMatches(items, this.ingredients) != null;
    }

    @Override
    public ItemStack assemble(Input input, HolderLookup.Provider registries) {
        return this.result.copy();
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return width * height >= this.ingredients.size();
    }

    @Override
    public ItemStack getResultItem(HolderLookup.Provider registries) {
        return this.result;
    }

    @Override
    public NonNullList<Ingredient> getIngredients() {
        return this.ingredients;
    }

    @Override
    public boolean isSpecial() {
        return true; // Keeps it out of the vanilla recipe book, which has no category for it.
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return ModContent.PIT_COOKING_SERIALIZER.get();
    }

    @Override
    public RecipeType<?> getType() {
        return ModContent.PIT_COOKING.get();
    }

    public static class Serializer implements RecipeSerializer<PitCookingRecipe> {
        private static final MapCodec<PitCookingRecipe> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                NonNullList.codecOf(Ingredient.CODEC_NONEMPTY).validate(CookingPitBlockEntity::checkIngredientCount)
                        .fieldOf("ingredients").forGetter(PitCookingRecipe::ingredients),
                ResourceKey.codec(Soil.REGISTRY).optionalFieldOf("soil").forGetter(PitCookingRecipe::soil),
                ItemStack.STRICT_CODEC.fieldOf("result").forGetter(PitCookingRecipe::result),
                ExtraCodecs.POSITIVE_INT.optionalFieldOf("cook_time", DEFAULT_COOK_TIME).forGetter(PitCookingRecipe::cookTime),
                Codec.FLOAT.optionalFieldOf("experience", 0.0F).forGetter(PitCookingRecipe::experience)
        ).apply(instance, PitCookingRecipe::new));

        private static final StreamCodec<RegistryFriendlyByteBuf, PitCookingRecipe> STREAM_CODEC = StreamCodec.composite(
                Ingredient.CONTENTS_STREAM_CODEC.apply(ByteBufCodecs.collection(NonNullList::createWithCapacity)), PitCookingRecipe::ingredients,
                ByteBufCodecs.optional(ResourceKey.streamCodec(Soil.REGISTRY)), PitCookingRecipe::soil,
                ItemStack.STREAM_CODEC, PitCookingRecipe::result,
                ByteBufCodecs.VAR_INT, PitCookingRecipe::cookTime,
                ByteBufCodecs.FLOAT, PitCookingRecipe::experience,
                PitCookingRecipe::new);

        @Override
        public MapCodec<PitCookingRecipe> codec() {
            return CODEC;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, PitCookingRecipe> streamCodec() {
            return STREAM_CODEC;
        }
    }
}
