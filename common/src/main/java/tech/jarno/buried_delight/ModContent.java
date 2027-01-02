package tech.jarno.buried_delight;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;
import java.util.stream.Stream;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import tech.jarno.buried_delight.block.CookingPitBlock;
import tech.jarno.buried_delight.block.CookingPitBlockEntity;
import tech.jarno.buried_delight.block.PitStage;
import tech.jarno.buried_delight.food.DishItem;
import tech.jarno.buried_delight.food.MealEffect;
import tech.jarno.buried_delight.platform.Platform;
import tech.jarno.buried_delight.recipe.PitCookingRecipe;
import tech.jarno.buried_delight.soil.Soil;

/** Everything the mod registers. Each loader hands the entries to the game in its own way, see {@link #register}. */
public final class ModContent {
    private static final List<Entry<?>> ENTRIES = new ArrayList<>();

    // How long a meal's effect lasts, the same steps as in Farmer's Delight
    private static final int SHORT = 1200;
    private static final int MEDIUM = 3600;
    private static final int LONG = 6000;

    // Blocks
    public static final Entry<CookingPitBlock> COOKING_PIT = add(Registries.BLOCK, "cooking_pit", () -> new CookingPitBlock(
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.DIRT)
                    .strength(0.7F)
                    .sound(SoundType.STONE)
                    .noOcclusion()
                    .lightLevel(state -> state.getValue(CookingPitBlock.STAGE) == PitStage.HOT ? 9 : 0)
                    .isSuffocating((state, level, pos) -> false)
                    .isViewBlocking((state, level, pos) -> false)));
    public static final Entry<BlockEntityType<CookingPitBlockEntity>> COOKING_PIT_ENTITY = add(Registries.BLOCK_ENTITY_TYPE, "cooking_pit",
            () -> Platform.INSTANCE.blockEntityType(CookingPitBlockEntity::new, COOKING_PIT.get()));

    // Items
    public static final Entry<Item> FIRE_STONES = item("fire_stones", () -> new BlockItem(COOKING_PIT.get(), new Item.Properties()) {
        @Override
        public String getDescriptionId() {
            return getOrCreateDescriptionId();
        }
    });

    public static final Entry<Item> EMBER_ROOTS = meal("ember_roots", 8, 0.6F, MealEffect.NOURISHMENT, SHORT);
    public static final Entry<Item> SOULFIRE_ROOTS = meal("soulfire_roots", 10, 0.7F, MealEffect.NOURISHMENT, MEDIUM);
    public static final Entry<Item> PIT_ROAST = meal("pit_roast", 14, 0.75F, MealEffect.NOURISHMENT, MEDIUM);
    public static final Entry<Item> PULLED_PORK_PARCEL = meal("pulled_pork_parcel", 12, 0.8F, MealEffect.NOURISHMENT, MEDIUM);
    public static final Entry<Item> CLAY_BAKED_HAM = meal("clay_baked_ham", 14, 0.8F, MealEffect.NOURISHMENT, LONG);
    public static final Entry<Item> LEAF_WRAPPED_SALMON = meal("leaf_wrapped_salmon", 10, 0.7F, MealEffect.COMFORT, MEDIUM);
    public static final Entry<Item> MOSS_SMOKED_SALMON = meal("moss_smoked_salmon", 12, 0.8F, MealEffect.COMFORT, LONG);
    public static final Entry<Item> SNOW_CURED_SALMON = meal("snow_cured_salmon", 8, 0.7F, MealEffect.COMFORT, MEDIUM);
    public static final Entry<Item> PIT_CHICKEN = meal("pit_chicken", 12, 0.75F, MealEffect.NOURISHMENT, MEDIUM);
    public static final Entry<Item> BEGGARS_CHICKEN = meal("beggars_chicken", 16, 0.8F, MealEffect.NOURISHMENT, LONG);
    public static final Entry<Item> ASH_BREAD = item("ash_bread", () -> new Item(food(6, 0.6F)));
    public static final Entry<Item> SAND_BAKED_BREAD = item("sand_baked_bread", () -> new Item(food(8, 0.7F)));
    public static final Entry<Item> CHARRED_LEFTOVERS = item("charred_leftovers", () -> new Item(food(2, 0.1F)));

    /** Charred leftovers are good for something: they burn half as long as coal, and compost like a crop. */
    public static final int CHARRED_LEFTOVERS_BURN_TIME = 800;
    public static final float CHARRED_LEFTOVERS_COMPOST_CHANCE = 0.65F;

    // Recipes
    public static final Entry<RecipeType<PitCookingRecipe>> PIT_COOKING = add(Registries.RECIPE_TYPE, "pit_cooking", () -> new RecipeType<>() {
        @Override
        public String toString() {
            return BuriedDelight.id("pit_cooking").toString();
        }
    });
    public static final Entry<RecipeSerializer<PitCookingRecipe>> PIT_COOKING_SERIALIZER = add(Registries.RECIPE_SERIALIZER, "pit_cooking",
            PitCookingRecipe.Serializer::new);

    /**
     * The soil a dish was buried in. Stored as a key rather than a holder, so that removing a soil from a
     * datapack costs the food its bonus instead of making the whole stack fail to load.
     */
    public static final Entry<DataComponentType<ResourceKey<Soil>>> COOKED_IN = add(Registries.DATA_COMPONENT_TYPE, "cooked_in",
            () -> DataComponentType.<ResourceKey<Soil>>builder()
                    .persistent(ResourceKey.codec(Soil.REGISTRY))
                    .networkSynchronized(ResourceKey.streamCodec(Soil.REGISTRY))
                    .build());

    public static final Entry<CreativeModeTab> TAB = add(Registries.CREATIVE_MODE_TAB, "main", () -> Platform.INSTANCE.creativeTab()
            .title(Component.translatable("itemGroup.buried_delight"))
            .icon(() -> PIT_ROAST.get().getDefaultInstance())
            .displayItems((parameters, output) -> items().forEach(output::accept))
            .build());

    private ModContent() {
    }

    /** The registries this mod adds to, in the order they have to be filled. */
    public static Set<ResourceKey<? extends Registry<?>>> registries() {
        Set<ResourceKey<? extends Registry<?>>> registries = new LinkedHashSet<>();
        ENTRIES.forEach(entry -> registries.add(entry.registry));
        return registries;
    }

    /** Creates everything that belongs in the given registry and passes it to the sink. */
    public static void register(ResourceKey<? extends Registry<?>> registry, Sink sink) {
        for (Entry<?> entry : ENTRIES) {
            if (entry.registry.equals(registry)) {
                sink.register(entry.id, entry.create());
            }
        }
    }

    /** All items, in the order of the creative tab. */
    public static Stream<Item> items() {
        return ENTRIES.stream().filter(entry -> entry.registry.equals(Registries.ITEM)).map(entry -> (Item) entry.get());
    }

    private static Entry<Item> meal(String name, int nutrition, float saturation, MealEffect effect, int duration) {
        return item(name, () -> new DishItem(food(nutrition, saturation), effect, duration));
    }

    private static Item.Properties food(int nutrition, float saturation) {
        return new Item.Properties().food(new FoodProperties.Builder().nutrition(nutrition).saturationModifier(saturation).build());
    }

    private static Entry<Item> item(String name, Supplier<Item> factory) {
        return add(Registries.ITEM, name, factory);
    }

    private static <R, T extends R> Entry<T> add(ResourceKey<Registry<R>> registry, String name, Supplier<T> factory) {
        Entry<T> entry = new Entry<>(registry, BuriedDelight.id(name), factory);
        ENTRIES.add(entry);
        return entry;
    }

    @FunctionalInterface
    public interface Sink {
        void register(ResourceLocation id, Object value);
    }

    /** Something to register. It only exists once its registry is being filled. */
    public static final class Entry<T> implements Supplier<T> {
        private final ResourceKey<? extends Registry<?>> registry;
        private final ResourceLocation id;
        private final Supplier<T> factory;
        private T value;

        private Entry(ResourceKey<? extends Registry<?>> registry, ResourceLocation id, Supplier<T> factory) {
            this.registry = registry;
            this.id = id;
            this.factory = factory;
        }

        private T create() {
            this.value = this.factory.get();
            return this.value;
        }

        @Override
        public T get() {
            if (this.value == null) {
                throw new IllegalStateException(this.id + " is not registered yet");
            }
            return this.value;
        }
    }
}
