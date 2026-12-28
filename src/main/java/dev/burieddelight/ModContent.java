package dev.burieddelight;

import dev.burieddelight.block.CookingPitBlock;
import dev.burieddelight.block.CookingPitBlockEntity;
import dev.burieddelight.block.PitStage;
import dev.burieddelight.recipe.PitCookingRecipe;
import dev.burieddelight.soil.Soil;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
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
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import vectorwing.farmersdelight.common.FoodValues;
import vectorwing.farmersdelight.common.item.ConsumableItem;
import vectorwing.farmersdelight.common.registry.ModEffects;

public final class ModContent {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(BuriedDelight.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(BuriedDelight.MOD_ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, BuriedDelight.MOD_ID);
    private static final DeferredRegister<RecipeType<?>> RECIPE_TYPES = DeferredRegister.create(Registries.RECIPE_TYPE, BuriedDelight.MOD_ID);
    private static final DeferredRegister<RecipeSerializer<?>> RECIPE_SERIALIZERS = DeferredRegister.create(Registries.RECIPE_SERIALIZER, BuriedDelight.MOD_ID);
    private static final DeferredRegister.DataComponents COMPONENTS = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, BuriedDelight.MOD_ID);
    private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, BuriedDelight.MOD_ID);

    // Blocks
    public static final DeferredBlock<CookingPitBlock> COOKING_PIT = BLOCKS.registerBlock("cooking_pit", CookingPitBlock::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.DIRT)
                    .strength(0.7F)
                    .sound(SoundType.STONE)
                    .noOcclusion()
                    .lightLevel(state -> state.getValue(CookingPitBlock.STAGE) == PitStage.HOT ? 9 : 0)
                    .isSuffocating((state, level, pos) -> false)
                    .isViewBlocking((state, level, pos) -> false));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CookingPitBlockEntity>> COOKING_PIT_ENTITY = BLOCK_ENTITIES.register("cooking_pit",
            () -> BlockEntityType.Builder.of(CookingPitBlockEntity::new, COOKING_PIT.get()).build(null));

    // Items
    public static final DeferredItem<BlockItem> FIRE_STONES = ITEMS.registerItem("fire_stones",
            properties -> new BlockItem(COOKING_PIT.get(), properties) {
                @Override
                public String getDescriptionId() {
                    return getOrCreateDescriptionId();
                }
            });

    public static final DeferredItem<Item> EMBER_ROOTS = dish("ember_roots", 8, 0.6F, ModEffects.NOURISHMENT, FoodValues.SHORT_DURATION);
    public static final DeferredItem<Item> PIT_ROAST = dish("pit_roast", 14, 0.75F, ModEffects.NOURISHMENT, FoodValues.MEDIUM_DURATION);
    public static final DeferredItem<Item> PULLED_PORK_PARCEL = dish("pulled_pork_parcel", 12, 0.8F, ModEffects.NOURISHMENT, FoodValues.MEDIUM_DURATION);
    public static final DeferredItem<Item> LEAF_WRAPPED_SALMON = dish("leaf_wrapped_salmon", 10, 0.7F, ModEffects.COMFORT, FoodValues.MEDIUM_DURATION);
    public static final DeferredItem<Item> MOSS_SMOKED_SALMON = dish("moss_smoked_salmon", 12, 0.8F, ModEffects.COMFORT, FoodValues.LONG_DURATION);
    public static final DeferredItem<Item> PIT_CHICKEN = dish("pit_chicken", 12, 0.75F, ModEffects.NOURISHMENT, FoodValues.MEDIUM_DURATION);
    public static final DeferredItem<Item> BEGGARS_CHICKEN = dish("beggars_chicken", 16, 0.8F, ModEffects.NOURISHMENT, FoodValues.LONG_DURATION);
    public static final DeferredItem<Item> ASH_BREAD = ITEMS.registerItem("ash_bread", Item::new, food(6, 0.6F));
    public static final DeferredItem<Item> SAND_BAKED_BREAD = ITEMS.registerItem("sand_baked_bread", Item::new, food(8, 0.7F));
    public static final DeferredItem<Item> CHARRED_LEFTOVERS = ITEMS.registerItem("charred_leftovers", Item::new, food(2, 0.1F));

    // Recipes
    public static final DeferredHolder<RecipeType<?>, RecipeType<PitCookingRecipe>> PIT_COOKING = RECIPE_TYPES.register("pit_cooking",
            () -> RecipeType.simple(BuriedDelight.id("pit_cooking")));
    public static final DeferredHolder<RecipeSerializer<?>, PitCookingRecipe.Serializer> PIT_COOKING_SERIALIZER = RECIPE_SERIALIZERS.register("pit_cooking",
            PitCookingRecipe.Serializer::new);

    /**
     * The soil a dish was buried in. Stored as a key rather than a holder, so that removing a soil from a
     * datapack costs the food its bonus instead of making the whole stack fail to load.
     */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<ResourceKey<Soil>>> COOKED_IN = COMPONENTS.registerComponentType("cooked_in",
            builder -> builder.persistent(ResourceKey.codec(Soil.REGISTRY)).networkSynchronized(ResourceKey.streamCodec(Soil.REGISTRY)));

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> TAB = TABS.register("main", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.buried_delight"))
            .icon(() -> PIT_ROAST.get().getDefaultInstance())
            .displayItems((parameters, output) -> ITEMS.getEntries().forEach(item -> output.accept(item.get())))
            .build());

    private ModContent() {
    }

    static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        RECIPE_TYPES.register(modBus);
        RECIPE_SERIALIZERS.register(modBus);
        COMPONENTS.register(modBus);
        TABS.register(modBus);
    }

    private static DeferredItem<Item> dish(String name, int nutrition, float saturation, Holder<MobEffect> effect, int duration) {
        // The effect is resolved lazily: Farmer's Delight may not have registered it yet when this class loads.
        FoodProperties food = new FoodProperties.Builder().nutrition(nutrition).saturationModifier(saturation)
                .effect(() -> new MobEffectInstance(effect, duration, 0), 1.0F)
                .build();
        return ITEMS.registerItem(name, properties -> new ConsumableItem(properties, true), new Item.Properties().food(food));
    }

    private static Item.Properties food(int nutrition, float saturation) {
        return new Item.Properties().food(new FoodProperties.Builder().nutrition(nutrition).saturationModifier(saturation).build());
    }
}
