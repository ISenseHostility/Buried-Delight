package tech.jarno.buried_delight.recipe;

import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import net.minecraft.core.NonNullList;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.level.Level;
import tech.jarno.buried_delight.ModContent;
import tech.jarno.buried_delight.block.CookingPitBlockEntity;
import tech.jarno.buried_delight.soil.Soil;

/**
 * A shapeless recipe cooked in a buried pit. The result's count is the number of servings.
 *
 * @param soil if present, the recipe only works in this soil, and wins over a plain recipe with the same ingredients
 */
public record PitCookingRecipe(ResourceLocation id, List<Ingredient> ingredients, Optional<ResourceKey<Soil>> soil, ItemStack result, int cookTime,
                               float experience) implements Recipe<PitCookingRecipe.Input> {
    public static final int DEFAULT_COOK_TIME = 1200;

    /** What lies in the pit, and the soil around it. A copy, because recipes only ever look at it. */
    public static class Input extends SimpleContainer {
        private final List<ItemStack> items;
        private final Optional<ResourceKey<Soil>> soil;

        public Input(List<ItemStack> items, Optional<ResourceKey<Soil>> soil) {
            super(items.toArray(ItemStack[]::new));
            this.items = List.copyOf(items);
            this.soil = soil;
        }
    }

    /** The best recipe for these ingredients in this soil. Recipes made for the soil come first. */
    public static Optional<PitCookingRecipe> find(Level level, Input input) {
        return all(level).filter(recipe -> recipe.matches(input, level))
                .max(Comparator.comparing(recipe -> recipe.soil().isPresent()));
    }

    /** Any recipe for these ingredients over lit or cold stones, whatever the soil. Used before the player has picked a cover. */
    public static Optional<PitCookingRecipe> findInAnySoil(Level level, List<ItemStack> items, boolean lit) {
        return all(level).filter(recipe -> recipe.matchesIngredients(items) && recipe.worksWith(level, lit))
                .min(Comparator.comparing(recipe -> recipe.soil().isPresent()));
    }

    /** Most recipes need lit stones. Only the ones for a soil that needs no fire work over cold stones, and only there. */
    public boolean worksWith(Level level, boolean lit) {
        return needsNoFire(level) != lit;
    }

    public boolean needsNoFire(Level level) {
        return this.soil.flatMap(key -> Soil.get(level, key)).filter(Soil::needsNoFire).isPresent();
    }

    public static boolean isIngredient(Level level, ItemStack stack) {
        return all(level).anyMatch(recipe -> recipe.ingredients().stream().anyMatch(ingredient -> ingredient.test(stack)));
    }

    private static Stream<PitCookingRecipe> all(Level level) {
        return level.getRecipeManager().getAllRecipesFor(ModContent.PIT_COOKING.get()).stream();
    }

    @Override
    public boolean matches(Input input, Level level) {
        return (this.soil.isEmpty() || this.soil.equals(input.soil)) && matchesIngredients(input.items);
    }

    private boolean matchesIngredients(List<ItemStack> items) {
        return items.size() == this.ingredients.size() && matchFrom(items, 0, new boolean[items.size()]);
    }

    /** Finds an unused item for every ingredient from {@code next} on, going back when a choice doesn't work out. */
    private boolean matchFrom(List<ItemStack> items, int next, boolean[] used) {
        if (next == this.ingredients.size()) {
            return true;
        }
        for (int i = 0; i < items.size(); i++) {
            if (!used[i] && this.ingredients.get(next).test(items.get(i))) {
                used[i] = true;
                if (matchFrom(items, next + 1, used)) {
                    return true;
                }
                used[i] = false;
            }
        }
        return false;
    }

    @Override
    public ItemStack assemble(Input input, RegistryAccess registries) {
        return this.result.copy();
    }

    @Override
    public ResourceLocation getId() {
        return this.id;
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return width * height >= this.ingredients.size();
    }

    @Override
    public ItemStack getResultItem(RegistryAccess registries) {
        return this.result;
    }

    @Override
    public NonNullList<Ingredient> getIngredients() {
        return NonNullList.of(Ingredient.EMPTY, this.ingredients.toArray(Ingredient[]::new));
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
        @Override
        public PitCookingRecipe fromJson(ResourceLocation id, JsonObject json) {
            List<Ingredient> ingredients = new ArrayList<>();
            GsonHelper.getAsJsonArray(json, "ingredients").forEach(ingredient -> ingredients.add(Ingredient.fromJson(ingredient, false)));
            if (ingredients.isEmpty() || ingredients.size() > CookingPitBlockEntity.MAX_INGREDIENTS) {
                throw new JsonParseException("A pit recipe needs 1 to " + CookingPitBlockEntity.MAX_INGREDIENTS + " ingredients, got " + ingredients.size());
            }
            Optional<ResourceKey<Soil>> soil = json.has("soil")
                    ? Optional.of(ResourceKey.create(Soil.REGISTRY, new ResourceLocation(GsonHelper.getAsString(json, "soil")))) : Optional.empty();
            ItemStack result = ShapedRecipe.itemStackFromJson(GsonHelper.getAsJsonObject(json, "result"));
            int cookTime = GsonHelper.getAsInt(json, "cook_time", DEFAULT_COOK_TIME);
            if (cookTime <= 0) {
                throw new JsonParseException("cook_time must be more than 0, got " + cookTime);
            }
            return new PitCookingRecipe(id, List.copyOf(ingredients), soil, result, cookTime, GsonHelper.getAsFloat(json, "experience", 0.0F));
        }

        @Override
        public PitCookingRecipe fromNetwork(ResourceLocation id, FriendlyByteBuf buffer) {
            List<Ingredient> ingredients = buffer.readList(Ingredient::fromNetwork);
            Optional<ResourceKey<Soil>> soil = buffer.readOptional(in -> in.readResourceKey(Soil.REGISTRY));
            return new PitCookingRecipe(id, ingredients, soil, buffer.readItem(), buffer.readVarInt(), buffer.readFloat());
        }

        @Override
        public void toNetwork(FriendlyByteBuf buffer, PitCookingRecipe recipe) {
            buffer.writeCollection(recipe.ingredients, (out, ingredient) -> ingredient.toNetwork(out));
            buffer.writeOptional(recipe.soil, FriendlyByteBuf::writeResourceKey);
            buffer.writeItem(recipe.result);
            buffer.writeVarInt(recipe.cookTime);
            buffer.writeFloat(recipe.experience);
        }
    }
}
