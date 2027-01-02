package tech.jarno.buried_delight.gametest;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ComparatorBlock;
import net.minecraft.world.level.block.ComposterBlock;
import net.minecraft.world.level.block.FurnaceBlock;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ComparatorBlockEntity;
import tech.jarno.buried_delight.BuriedDelight;
import tech.jarno.buried_delight.ModContent;
import tech.jarno.buried_delight.block.CookingPitBlock;
import tech.jarno.buried_delight.block.CookingPitBlockEntity;
import tech.jarno.buried_delight.block.PitStage;
import tech.jarno.buried_delight.recipe.PitCookingRecipe;
import tech.jarno.buried_delight.soil.Soil;

/**
 * The game tests, shared by every loader. Every test works the pit through the same clicks a player makes. They run with
 * Farmer's Delight where it exists, and with the vanilla stand-ins where it doesn't.
 */
public final class CookingPitTests {
    /** One test function. The loaders register them under these names, for the files in {@code data/buried_delight/test_instance}. */
    public record TestCase(String name, Consumer<GameTestHelper> function) {
    }

    public static final List<TestCase> TESTS = List.of(
            new TestCase("a_comparator_reads_the_pit", CookingPitTests::aComparatorReadsThePit),
            new TestCase("every_step_has_an_advancement", CookingPitTests::everyStepHasAnAdvancement),
            new TestCase("dirt_cooks_a_plain_dish", CookingPitTests::dirtCooksAPlainDish),
            new TestCase("vanilla_ingredients_are_enough", CookingPitTests::vanillaIngredientsAreEnough),
            new TestCase("mud_makes_beggars_chicken_with_an_extra_serving", CookingPitTests::mudMakesBeggarsChickenWithAnExtraServing),
            new TestCase("sand_makes_bread_that_is_quick_to_eat", CookingPitTests::sandMakesBreadThatIsQuickToEat),
            new TestCase("moss_clears_one_harmful_effect", CookingPitTests::mossClearsOneHarmfulEffect),
            new TestCase("clay_seals_the_pit", CookingPitTests::claySealsThePit),
            new TestCase("soul_soil_makes_strong_but_slow", CookingPitTests::soulSoilMakesStrongButSlow),
            new TestCase("snow_cures_without_fire", CookingPitTests::snowCuresWithoutFire),
            new TestCase("snow_over_lit_stones_is_plain_ground", CookingPitTests::snowOverLitStonesIsPlainGround),
            new TestCase("cold_stones_only_work_in_snow", CookingPitTests::coldStonesOnlyWorkInSnow),
            new TestCase("a_buried_pit_tells_how_it_is_doing", CookingPitTests::aBuriedPitTellsHowItIsDoing),
            new TestCase("the_pit_next_door_counts_as_its_cover", CookingPitTests::thePitNextDoorCountsAsItsCover),
            new TestCase("two_mud_sides_are_not_enough", CookingPitTests::twoMudSidesAreNotEnough),
            new TestCase("soil_seasons_dishes_that_have_no_special_recipe", CookingPitTests::soilSeasonsDishesThatHaveNoSpecialRecipe),
            new TestCase("meals_give_their_effect", CookingPitTests::mealsGiveTheirEffect),
            new TestCase("every_dish_has_a_recipe", CookingPitTests::everyDishHasARecipe),
            new TestCase("charred_leftovers_burn_and_compost", CookingPitTests::charredLeftoversBurnAndCompost),
            new TestCase("forgotten_food_burns", CookingPitTests::forgottenFoodBurns),
            new TestCase("a_missing_wall_pauses_the_cook", CookingPitTests::aMissingWallPausesTheCook),
            new TestCase("digging_too_early_keeps_the_ingredients", CookingPitTests::diggingTooEarlyKeepsTheIngredients),
            new TestCase("steps_out_of_order_are_refused", CookingPitTests::stepsOutOfOrderAreRefused),
            new TestCase("a_pit_without_walls_cannot_be_buried", CookingPitTests::aPitWithoutWallsCannotBeBuried),
            new TestCase("mining_a_buried_pit_only_removes_the_cover", CookingPitTests::miningABuriedPitOnlyRemovesTheCover),
            new TestCase("a_protected_pit_stays_buried", CookingPitTests::aProtectedPitStaysBuried),
            new TestCase("mining_an_open_pit_breaks_it", CookingPitTests::miningAnOpenPitBreaksIt),
            new TestCase("destroying_a_buried_pit_drops_what_is_really_inside", CookingPitTests::destroyingABuriedPitDropsWhatIsReallyInside),
            new TestCase("a_buried_pit_survives_saving_and_loading", CookingPitTests::aBuriedPitSurvivesSavingAndLoading),
            new TestCase("a_pit_from_an_older_version_keeps_its_cover", CookingPitTests::aPitFromAnOlderVersionKeepsItsCover));

    /** Where nobody may mine, like on land that another mod protects. Each loader refuses it in its own event. */
    private static final Set<BlockPos> PROTECTED = ConcurrentHashMap.newKeySet();

    private static final BlockPos PIT = new BlockPos(2, 2, 2);

    private static final Item DOUGH = farmersDelight("wheat_dough", Items.WHEAT);
    private static final ItemLike[] ROAST = {Items.BEEF, Items.MUTTON, Items.POTATO, Items.CARROT, farmersDelight("onion", Items.ALLIUM)};
    private static final ItemLike[] CHICKEN = {Items.CHICKEN, Items.CHICKEN, Items.BROWN_MUSHROOM, farmersDelight("rice", Items.WHEAT)};
    private static final ItemLike[] SALMON = {Items.SALMON, Items.SALMON, Items.SWEET_BERRIES, Items.KELP};
    private static final ItemLike[] PORK = {Items.PORKCHOP, Items.PORKCHOP, Items.APPLE, farmersDelight("onion", Items.ALLIUM)};
    private static final ItemLike[] ROOTS = {Items.POTATO, Items.CARROT, Items.BEETROOT};
    private static final ItemLike[] BREAD = {DOUGH, DOUGH};

    private CookingPitTests() {
    }

    public static boolean isProtected(BlockPos pos) {
        return PROTECTED.contains(pos);
    }

    // --- Whole cooks, one per soil ---

    private static void dirtCooksAPlainDish(GameTestHelper helper) {
        Player player = fillAndBury(helper, Blocks.DIRT, Blocks.DIRT, ROAST);
        helper.assertItemEntityCountIs(Items.DIRT, PIT, 3, 0);
        helper.runAfterDelay(2400 + 5, () -> {
            assertStage(helper, PitStage.READY);
            List<ItemStack> servings = digUpAndServe(helper, player, 3);
            for (ItemStack serving : servings) {
                assertIs(helper, serving, ModContent.PIT_ROAST.get());
                helper.assertFalse(serving.has(ModContent.COOKED_IN.get()), "Dirt should not season the food");
            }
            helper.assertItemEntityCountIs(Items.DIRT, PIT, 3, 1);
            assertStage(helper, PitStage.COLD);
            helper.assertTrue(pit(helper).ingredients().isEmpty(), "Ingredients should be used up");
            helper.succeed();
        });
    }

    private static void mudMakesBeggarsChickenWithAnExtraServing(GameTestHelper helper) {
        Player player = fillAndBury(helper, Blocks.MUD, Blocks.MUD, CHICKEN);
        helper.runAfterDelay(2400 + 5, () -> {
            for (ItemStack serving : digUpAndServe(helper, player, 3)) {
                assertIs(helper, serving, ModContent.BEGGARS_CHICKEN.get());
                assertSoil(helper, serving, "mud");
            }
            helper.succeed();
        });
    }

    private static void sandMakesBreadThatIsQuickToEat(GameTestHelper helper) {
        Player player = fillAndBury(helper, Blocks.SANDSTONE, Blocks.SAND, BREAD, Blocks.SAND, Blocks.RED_SAND);
        helper.runAfterDelay(900 + 5, () -> {
            for (ItemStack serving : digUpAndServe(helper, player, 3)) {
                assertIs(helper, serving, ModContent.SAND_BAKED_BREAD.get());
                assertSoil(helper, serving, "sand");
                helper.assertValueEqual(serving.get(DataComponents.CONSUMABLE).consumeSeconds(), 0.8F, "eating time");
                helper.assertValueEqual(serving.get(DataComponents.FOOD).nutrition(), 8, "nutrition");
            }
            helper.succeed();
        });
    }

    private static void mossClearsOneHarmfulEffect(GameTestHelper helper) {
        Player player = fillAndBury(helper, Blocks.MOSS_BLOCK, Blocks.MOSS_BLOCK, SALMON);
        helper.runAfterDelay(1800 + 5, () -> {
            ItemStack serving = digUpAndServe(helper, player, 2).getFirst();
            assertIs(helper, serving, ModContent.MOSS_SMOKED_SALMON.get());
            assertSoil(helper, serving, "moss");

            player.addEffect(new MobEffectInstance(MobEffects.POISON, 1000));
            player.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 1000));
            player.addEffect(new MobEffectInstance(MobEffects.HASTE, 1000));
            eat(player, serving);
            boolean poisoned = player.hasEffect(MobEffects.POISON);
            boolean weak = player.hasEffect(MobEffects.WEAKNESS);
            helper.assertTrue(poisoned != weak, "Exactly one harmful effect should be gone");
            helper.assertTrue(player.hasEffect(MobEffects.HASTE), "Good effects should stay");
            helper.succeed();
        });
    }

    private static void claySealsThePit(GameTestHelper helper) {
        helper.setBlock(PIT.north(2).below(), Blocks.STONE);
        helper.setBlock(PIT.north(2), Blocks.COMPARATOR.defaultBlockState().setValue(ComparatorBlock.FACING, Direction.SOUTH));
        Player player = fillAndBury(helper, Blocks.CLAY, Blocks.CLAY, PORK, Blocks.TERRACOTTA, Blocks.DIRT, Blocks.DIRT);
        helper.runAfterDelay(2400 + 10, () -> {
            assertStage(helper, PitStage.READY);
            assertSignal(helper, 8);
        });
        helper.runAfterDelay(2400 + CookingPitBlockEntity.BURN_DELAY + 200, () -> {
            assertStage(helper, PitStage.READY);
            assertSignal(helper, 8);
            assertStatus(helper, "ready_sealed");
            for (ItemStack serving : digUpAndServe(helper, player, 2)) {
                assertIs(helper, serving, ModContent.CLAY_BAKED_HAM.get());
                assertSoil(helper, serving, "clay");
            }
            helper.succeed();
        });
    }

    /** The same roots as for Ember Roots, in a mix of soul soil and soul sand. */
    private static void soulSoilMakesStrongButSlow(GameTestHelper helper) {
        Player player = fillAndBury(helper, Blocks.DIRT, Blocks.SOUL_SOIL, ROOTS, Blocks.SOUL_SAND, Blocks.SOUL_SAND);
        helper.runAfterDelay(1800 + 5, () -> {
            ItemStack serving = digUpAndServe(helper, player, 2).getFirst();
            assertIs(helper, serving, ModContent.SOULFIRE_ROOTS.get());
            assertSoil(helper, serving, "soul");
            eat(player, serving);
            MobEffectInstance strength = player.getEffect(MobEffects.STRENGTH);
            MobEffectInstance slowness = player.getEffect(MobEffects.SLOWNESS);
            helper.assertTrue(strength != null && slowness != null, "It should make you strong but slow");
            helper.assertValueEqual(strength.getAmplifier(), 1, "strength");
            helper.assertValueEqual(slowness.getAmplifier(), 0, "slowness");
            helper.assertValueEqual(strength.getDuration(), 1200, "duration of strength");
            helper.assertValueEqual(slowness.getDuration(), 1200, "duration of slowness");
            helper.assertValueEqual(player.getActiveEffects().size(), 3, "effects, with the one of the dish");
            helper.succeed();
        });
    }

    /** The stones are never lit. It takes as long as its recipe says, and then it can stay there. */
    private static void snowCuresWithoutFire(GameTestHelper helper) {
        surround(helper, Blocks.DIRT, Blocks.PACKED_ICE, Blocks.BLUE_ICE);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        fillCold(helper, player, SALMON);
        helper.assertTrue(click(helper, player, Blocks.SNOW_BLOCK).isEmpty(), "The snow should be used up");
        assertStage(helper, PitStage.COOKING);
        assertStatus(helper, "curing");
        BlockPos wall = PIT.relative(Direction.Plane.HORIZONTAL.stream().toList().get(3));
        helper.setBlock(wall, Blocks.AIR);
        assertStatus(helper, "cold_escapes");
        helper.setBlock(wall, Blocks.DIRT);
        helper.runAfterDelay(2400 - 20, () -> assertStage(helper, PitStage.COOKING));
        helper.runAfterDelay(2400 + 30, () -> assertStage(helper, PitStage.READY));
        helper.runAfterDelay(2400 + CookingPitBlockEntity.BURN_DELAY + 200, () -> {
            assertStatus(helper, "ready_sealed");
            for (ItemStack serving : digUpAndServe(helper, player, 3)) {
                assertIs(helper, serving, ModContent.SNOW_CURED_SALMON.get());
                assertSoil(helper, serving, "snow");
            }
            assertStage(helper, PitStage.COLD);
            helper.succeed();
        });
    }

    /** Snow was a cover like dirt before it could cure anything, and it still is for whoever lights the stones. */
    private static void snowOverLitStonesIsPlainGround(GameTestHelper helper) {
        Player player = fillAndBury(helper, Blocks.SNOW_BLOCK, Blocks.SNOW_BLOCK, SALMON);
        assertStatus(helper, "cooking");
        helper.runAfterDelay(1200 + 5, () -> {
            assertStatus(helper, "ready");
            ItemStack serving = digUpAndServe(helper, player, 2).getFirst();
            assertIs(helper, serving, ModContent.LEAF_WRAPPED_SALMON.get());
            helper.succeed();
        });
    }

    private static void coldStonesOnlyWorkInSnow(GameTestHelper helper) {
        surround(helper, Blocks.DIRT, Blocks.SNOW_BLOCK);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        for (ItemLike item : ROOTS) {
            click(helper, player, item);
        }
        helper.assertValueEqual(click(helper, player, Items.OAK_LEAVES).getCount(), 1, "leaves over cold stones with food that snow can't cure");
        assertStage(helper, PitStage.COLD);
        for (int i = 0; i < ROOTS.length; i++) {
            click(helper, player, Items.AIR);
        }
        fillCold(helper, player, SALMON);
        helper.assertValueEqual(click(helper, player, Blocks.DIRT).getCount(), 1, "dirt over cold stones");
        helper.assertValueEqual(click(helper, player, Blocks.SNOW_BLOCK).getCount(), 1, "snow for two of the five spots");
        assertStage(helper, PitStage.WRAPPED_COLD);
        // The leaves come off again, and the stones are still cold.
        click(helper, player, Items.AIR);
        assertIs(helper, player.getMainHandItem(), Items.OAK_LEAVES);
        assertStage(helper, PitStage.COLD);
        click(helper, player, Items.OAK_LEAVES);
        helper.setBlock(PIT.north(), Blocks.SNOW_BLOCK);
        helper.setBlock(PIT.south(), Blocks.SNOW_BLOCK);
        click(helper, player, Blocks.SNOW_BLOCK);
        assertStage(helper, PitStage.COOKING);
        // Too early: everything comes back, and nothing more than that.
        click(helper, player, Items.IRON_SHOVEL);
        assertStage(helper, PitStage.COLD);
        helper.assertValueEqual(pit(helper).ingredients().size(), SALMON.length, "ingredients kept");
        helper.assertItemEntityCountIs(Items.SNOW_BLOCK, PIT, 3, 1);
        helper.assertItemEntityCountIs(Items.OAK_LEAVES, PIT, 3, 1);
        helper.succeed();
    }

    /** Two spots of mud, and a wall that is another pit covered with mud. */
    private static void thePitNextDoorCountsAsItsCover(GameTestHelper helper) {
        BlockPos next = PIT.east();
        surround(helper, Blocks.DIRT, Blocks.MUD);
        helper.setBlock(PIT, Blocks.DIRT);
        for (Direction side : Direction.Plane.HORIZONTAL) {
            helper.setBlock(next.relative(side), side == Direction.WEST ? Blocks.DIRT : Blocks.STONE);
        }
        helper.setBlock(next, ModContent.COOKING_PIT.get());
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        for (ItemLike item : new ItemLike[] {Items.FLINT_AND_STEEL, DOUGH, DOUGH, Items.OAK_LEAVES, Blocks.MUD}) {
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item));
            helper.useBlock(next, player);
        }
        helper.assertBlockProperty(next, CookingPitBlock.STAGE, PitStage.COOKING);
        helper.setBlock(PIT, ModContent.COOKING_PIT.get());
        fill(helper, player, BREAD);
        click(helper, player, Blocks.MUD);
        assertStage(helper, PitStage.COOKING);
        assertSoil(helper, pit(helper).dish(), "mud");
        helper.succeed();
    }

    private static void aBuriedPitTellsHowItIsDoing(GameTestHelper helper) {
        fillAndBury(helper, Blocks.DIRT, Blocks.DIRT, BREAD);
        assertStatus(helper, "cooking");
        helper.setBlock(PIT.north(), Blocks.AIR);
        assertStatus(helper, "heat_escapes");
        helper.setBlock(PIT.north(), Blocks.DIRT);
        assertStatus(helper, "cooking");
        // The pit only looks at its walls now and then, so it may take a second longer.
        helper.runAfterDelay(900 + 30, () -> assertStatus(helper, "ready"));
        helper.runAfterDelay(900 + CookingPitBlockEntity.BURN_DELAY + 30, () -> {
            assertStatus(helper, "burnt");
            helper.succeed();
        });
    }

    private static void assertStatus(GameTestHelper helper, String status) {
        String told = pit(helper).status().getContents() instanceof TranslatableContents contents ? contents.getKey() : "";
        helper.assertTrue(told.equals("message.buried_delight." + status), "The pit should say " + status + " but it says " + told);
    }

    private static void twoMudSidesAreNotEnough(GameTestHelper helper) {
        Player player = fillAndBury(helper, Blocks.DIRT, Blocks.DIRT, CHICKEN, Blocks.MUD, Blocks.MUD);
        helper.runAfterDelay(1800 + 5, () -> {
            ItemStack serving = digUpAndServe(helper, player, 2).getFirst();
            assertIs(helper, serving, ModContent.PIT_CHICKEN.get());
            helper.assertFalse(serving.has(ModContent.COOKED_IN.get()), "Two of five sides should not count");
            helper.succeed();
        });
    }

    private static void soilSeasonsDishesThatHaveNoSpecialRecipe(GameTestHelper helper) {
        Player player = fillAndBury(helper, Blocks.MUD, Blocks.DIRT, ROAST);
        helper.runAfterDelay(2400 + 5, () -> {
            ItemStack serving = digUpAndServe(helper, player, 4).getFirst();
            assertIs(helper, serving, ModContent.PIT_ROAST.get());
            assertSoil(helper, serving, "mud");
            helper.succeed();
        });
    }

    /** The recipes that use Farmer's Delight's crops also work without them, on every loader. */
    private static void vanillaIngredientsAreEnough(GameTestHelper helper) {
        Player player = fillAndBury(helper, Blocks.DIRT, Blocks.DIRT, new ItemLike[] {Items.PORKCHOP, Items.PORKCHOP, Items.APPLE, Items.ALLIUM});
        helper.runAfterDelay(2400 + 5, () -> {
            digUpAndServe(helper, player, 2).forEach(serving -> assertIs(helper, serving, ModContent.PULLED_PORK_PARCEL.get()));
            helper.succeed();
        });
    }

    private static void mealsGiveTheirEffect(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        assertEffect(helper, player, ModContent.PIT_ROAST.get(), "nourishment", 3600, MobEffects.ABSORPTION, 3600);
        assertEffect(helper, player, ModContent.MOSS_SMOKED_SALMON.get(), "comfort", 6000, MobEffects.REGENERATION, 500);
        eat(player, new ItemStack(ModContent.ASH_BREAD.get()));
        helper.assertTrue(player.getActiveEffects().isEmpty(), "Bread is not a meal");
        helper.succeed();
    }

    private static void assertEffect(GameTestHelper helper, Player player, Item dish, String farmersDelight, int duration,
                                     Holder<MobEffect> standIn, int standInDuration) {
        Optional<Holder.Reference<MobEffect>> effect = BuiltInRegistries.MOB_EFFECT.get(
                Identifier.fromNamespaceAndPath(BuriedDelight.FARMERS_DELIGHT, farmersDelight));
        eat(player, new ItemStack(dish));
        MobEffectInstance given = player.getEffect(effect.isPresent() ? effect.get() : standIn);
        helper.assertTrue(given != null, dish + " should give " + (effect.isPresent() ? farmersDelight : standIn));
        helper.assertValueEqual(given.getDuration(), effect.isPresent() ? duration : standInDuration, "duration of " + dish);
        player.removeAllEffects();
    }

    private static void everyDishHasARecipe(GameTestHelper helper) {
        Set<Item> cooked = PitCookingRecipe.all(helper.getLevel())
                .map(recipe -> recipe.result().item().value()).collect(Collectors.toSet());
        ModContent.items().filter(item -> item != ModContent.FIRE_STONES.get() && item != ModContent.CHARRED_LEFTOVERS.get())
                .forEach(item -> helper.assertTrue(cooked.contains(item), "No pit recipe makes " + item));
        helper.assertTrue(helper.getLevel().recipeAccess().byKey(ResourceKey.create(Registries.RECIPE, BuriedDelight.id("fire_stones"))).isPresent(), "Fire stones should be craftable");
        helper.succeed();
    }

    /** Every loader has its own way to make something a fuel or compostable, so this goes through a real furnace and composter. */
    private static void charredLeftoversBurnAndCompost(GameTestHelper helper) {
        helper.setBlock(PIT, Blocks.FURNACE);
        AbstractFurnaceBlockEntity furnace = helper.getBlockEntity(PIT, AbstractFurnaceBlockEntity.class);
        furnace.setItem(0, new ItemStack(Items.BEEF));
        furnace.setItem(1, new ItemStack(ModContent.CHARRED_LEFTOVERS.get()));
        BlockPos composter = PIT.east();
        helper.setBlock(composter, Blocks.COMPOSTER);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModContent.CHARRED_LEFTOVERS.get()));
        helper.useBlock(composter, player);
        helper.assertBlockProperty(composter, ComposterBlock.LEVEL, 1); // The first item always raises the level.
        helper.runAfterDelay(5, () -> {
            helper.assertBlockProperty(PIT, FurnaceBlock.LIT, true);
            helper.assertTrue(furnace.saveWithoutMetadata(helper.getLevel().registryAccess()).getIntOr("lit_time_remaining", 0) > 700, "It should burn for 800 ticks");
            helper.succeed();
        });
    }

    // --- Things going wrong ---

    private static void forgottenFoodBurns(GameTestHelper helper) {
        Player player = fillAndBury(helper, Blocks.DIRT, Blocks.DIRT, BREAD);
        helper.runAfterDelay(900 + CookingPitBlockEntity.BURN_DELAY - 20, () -> assertStage(helper, PitStage.READY));
        helper.runAfterDelay(900 + CookingPitBlockEntity.BURN_DELAY + 5, () -> {
            assertStage(helper, PitStage.BURNT);
            digUpAndServe(helper, player, 3).forEach(serving -> assertIs(helper, serving, ModContent.CHARRED_LEFTOVERS.get()));
            helper.succeed();
        });
    }

    private static void aMissingWallPausesTheCook(GameTestHelper helper) {
        fillAndBury(helper, Blocks.DIRT, Blocks.DIRT, BREAD);
        BlockPos wall = PIT.north();
        helper.runAfterDelay(100, () -> helper.setBlock(wall, Blocks.AIR));
        helper.runAfterDelay(1500, () -> {
            assertStage(helper, PitStage.COOKING);
            helper.setBlock(wall, Blocks.DIRT);
        });
        helper.runAfterDelay(1500 + 750, () -> assertStage(helper, PitStage.COOKING));
        helper.runAfterDelay(1500 + 850, () -> {
            assertStage(helper, PitStage.READY);
            helper.succeed();
        });
    }

    private static void diggingTooEarlyKeepsTheIngredients(GameTestHelper helper) {
        Player player = fillAndBury(helper, Blocks.DIRT, Blocks.DIRT, ROAST);
        helper.runAfterDelay(50, () -> {
            click(helper, player, Items.IRON_SHOVEL);
            assertStage(helper, PitStage.COLD);
            helper.assertValueEqual(pit(helper).ingredients().size(), ROAST.length, "ingredients kept");
            helper.assertTrue(pit(helper).dish().isEmpty(), "There should be no dish");
            helper.assertItemEntityCountIs(Items.DIRT, PIT, 3, 1);
            helper.assertItemEntityCountIs(Items.OAK_LEAVES, PIT, 3, 1);
            // It can be relit, wrapped and buried again without adding anything.
            click(helper, player, Items.FLINT_AND_STEEL);
            click(helper, player, Items.OAK_LEAVES);
            click(helper, player, Items.DIRT);
            assertStage(helper, PitStage.COOKING);
            helper.succeed();
        });
    }

    private static void stepsOutOfOrderAreRefused(GameTestHelper helper) {
        surround(helper, Blocks.DIRT);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        BlockPos above = PIT.above();

        ItemStack leaves = click(helper, player, Items.OAK_LEAVES);
        assertStage(helper, PitStage.COLD);
        helper.assertValueEqual(leaves.getCount(), 1, "leaves on cold stones");

        click(helper, player, Items.FLINT_AND_STEEL);
        assertStage(helper, PitStage.HOT);
        click(helper, player, Items.DIRT);
        assertStage(helper, PitStage.HOT);
        helper.assertBlockPresent(Blocks.AIR, above);

        click(helper, player, Items.BEEF);
        helper.assertValueEqual(click(helper, player, Items.OAK_LEAVES).getCount(), 1, "leaves on an incomplete dish");
        assertStage(helper, PitStage.HOT);
        helper.assertValueEqual(click(helper, player, Items.DIRT).getCount(), 1, "dirt on unwrapped food");
        helper.assertBlockPresent(Blocks.AIR, above);
        helper.assertValueEqual(click(helper, player, Items.DIAMOND).getCount(), 1, "a diamond is not food");

        // An empty hand takes the last ingredient back out.
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        helper.useBlock(PIT, player);
        helper.assertTrue(pit(helper).ingredients().isEmpty(), "The beef should be out of the pit");
        helper.assertTrue(player.getInventory().contains(new ItemStack(Items.BEEF)), "The beef should be back with the player");
        helper.succeed();
    }

    private static void aPitWithoutWallsCannotBeBuried(GameTestHelper helper) {
        surround(helper, Blocks.DIRT);
        helper.setBlock(PIT.east(), Blocks.AIR);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        fill(helper, player, BREAD);
        helper.assertValueEqual(click(helper, player, Items.DIRT).getCount(), 1, "dirt should stay in hand");
        assertStage(helper, PitStage.WRAPPED);
        helper.succeed();
    }

    // --- Breaking, drops and saving ---

    private static void miningABuriedPitOnlyRemovesTheCover(GameTestHelper helper) {
        fillAndBury(helper, Blocks.DIRT, Blocks.DIRT, BREAD);
        mine(helper);
        assertStage(helper, PitStage.COLD);
        helper.assertValueEqual(pit(helper).ingredients().size(), BREAD.length, "ingredients kept");
        helper.assertItemEntityCountIs(Items.DIRT, PIT, 3, 1);
        helper.assertItemEntityNotPresent(ModContent.FIRE_STONES.get(), PIT, 3);
        // Holding the button a bit longer doesn't break the pit too.
        helper.assertTrue(miningSpeed(helper) == 0, "The pit should not break right after its cover");
        helper.runAfterDelay(30, () -> {
            helper.assertTrue(miningSpeed(helper) > 0, "The pit should be breakable again");
            helper.succeed();
        });
    }

    /** Another mod that doesn't want the block to be broken gets its way, whichever of the two hears about it first. */
    private static void aProtectedPitStaysBuried(GameTestHelper helper) {
        fillAndBury(helper, Blocks.DIRT, Blocks.DIRT, BREAD);
        BlockPos pos = helper.absolutePos(PIT);
        PROTECTED.add(pos);
        mine(helper);
        PROTECTED.remove(pos);
        assertStage(helper, PitStage.COOKING);
        helper.assertItemEntityNotPresent(Items.DIRT, PIT, 3);
        mine(helper);
        assertStage(helper, PitStage.COLD);
        helper.assertItemEntityCountIs(Items.DIRT, PIT, 3, 1);
        helper.succeed();
    }

    private static float miningSpeed(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        return helper.getBlockState(PIT).getDestroyProgress(player, helper.getLevel(), helper.absolutePos(PIT));
    }

    private static void miningAnOpenPitBreaksIt(GameTestHelper helper) {
        surround(helper, Blocks.DIRT);
        mine(helper);
        helper.assertBlockPresent(Blocks.AIR, PIT);
        helper.assertItemEntityCountIs(ModContent.FIRE_STONES.get(), PIT, 3, 1);
        helper.succeed();
    }

    /** Breaks the pit the way the server does when a player finishes mining. */
    private static void mine(GameTestHelper helper) {
        ServerPlayer miner = helper.makeMockServerPlayerInLevel();
        miner.setGameMode(GameType.SURVIVAL);
        miner.gameMode.destroyBlock(helper.absolutePos(PIT));
        miner.discard();
    }

    private static void destroyingABuriedPitDropsWhatIsReallyInside(GameTestHelper helper) {
        fillAndBury(helper, Blocks.DIRT, Blocks.DIRT, BREAD);
        helper.getLevel().destroyBlock(helper.absolutePos(PIT), true);
        helper.assertItemEntityCountIs(DOUGH, PIT, 3, 2);
        helper.assertItemEntityCountIs(Items.OAK_LEAVES, PIT, 3, 1);
        helper.assertItemEntityCountIs(Items.DIRT, PIT, 3, 1);
        helper.assertItemEntityCountIs(ModContent.FIRE_STONES.get(), PIT, 3, 1);
        helper.assertItemEntityNotPresent(ModContent.ASH_BREAD.get(), PIT, 3);
        helper.succeed();
    }

    private static void aBuriedPitSurvivesSavingAndLoading(GameTestHelper helper) {
        fillAndBury(helper, Blocks.MUD, Blocks.MUD, BREAD);
        helper.runAfterDelay(300, () -> {
            BlockPos pos = helper.absolutePos(PIT);
            var registries = helper.getLevel().registryAccess();
            CompoundTag saved = pit(helper).saveWithFullMetadata(registries);
            BlockEntity loaded = BlockEntity.loadStatic(pos, helper.getBlockState(PIT), saved, registries);
            helper.assertValueEqual(loaded.saveWithFullMetadata(registries), saved, "saved data");
            helper.assertValueEqual(((CookingPitBlockEntity) loaded).cover().getBlock(), Blocks.MUD, "cover");
            helper.assertValueEqual(((CookingPitBlockEntity) loaded).dish().getCount(), 4, "servings");
            helper.getLevel().setBlockEntity(loaded);
        });
        helper.runAfterDelay(905, () -> {
            assertStage(helper, PitStage.READY);
            helper.succeed();
        });
    }

    /** Minecraft 26.3 renamed "Name" to "id" in saved block states. */
    private static void aPitFromAnOlderVersionKeepsItsCover(GameTestHelper helper) {
        fillAndBury(helper, Blocks.MUD, Blocks.MUD, BREAD);
        var registries = helper.getLevel().registryAccess();
        for (String key : List.of("Name", "id")) {
            CompoundTag cover = new CompoundTag();
            cover.putString(key, "minecraft:mud");
            CompoundTag saved = pit(helper).saveWithFullMetadata(registries);
            saved.put("cover", cover);
            BlockEntity loaded = BlockEntity.loadStatic(helper.absolutePos(PIT), helper.getBlockState(PIT), saved, registries);
            helper.assertValueEqual(((CookingPitBlockEntity) loaded).cover().getBlock(), Blocks.MUD, "cover saved with " + key);
        }
        helper.succeed();
    }

    // --- Redstone and advancements ---

    private static void aComparatorReadsThePit(GameTestHelper helper) {
        helper.setBlock(PIT.north(2).below(), Blocks.STONE);
        helper.setBlock(PIT.north(2), Blocks.COMPARATOR.defaultBlockState().setValue(ComparatorBlock.FACING, Direction.SOUTH));
        Player player = fillAndBury(helper, Blocks.DIRT, Blocks.DIRT, BREAD);
        helper.runAfterDelay(10, () -> assertSignal(helper, 1));
        helper.runAfterDelay(450 + 10, () -> assertSignal(helper, 4));
        helper.runAfterDelay(900 - 10, () -> assertSignal(helper, 7));
        helper.runAfterDelay(900 + 10, () -> assertSignal(helper, 8));
        helper.runAfterDelay(900 + 1200 + 10, () -> assertSignal(helper, 9));
        helper.runAfterDelay(900 + CookingPitBlockEntity.BURN_DELAY - 10, () -> assertSignal(helper, 12));
        helper.runAfterDelay(900 + CookingPitBlockEntity.BURN_DELAY + 10, () -> {
            assertSignal(helper, 15);
            click(helper, player, Items.IRON_SHOVEL);
        });
        helper.runAfterDelay(900 + CookingPitBlockEntity.BURN_DELAY + 20, () -> {
            assertSignal(helper, 0);
            helper.succeed();
        });
    }

    private static void assertSignal(GameTestHelper helper, int signal) {
        helper.assertValueEqual(helper.getBlockEntity(PIT.north(2), ComparatorBlockEntity.class).getOutputSignal(), signal, "comparator signal");
    }

    private static void everyStepHasAnAdvancement(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        player.getInventory().clearContent();
        helper.assertFalse(player.getRecipeBook().contains(ResourceKey.create(Registries.RECIPE, BuriedDelight.id("fire_stones"))), "Nobody knows Fire Stones from the start");
        pickUp(player, Items.COBBLESTONE);
        helper.assertTrue(player.getRecipeBook().contains(ResourceKey.create(Registries.RECIPE, BuriedDelight.id("fire_stones"))), "Cobblestone should unlock Fire Stones");
        assertAdvancement(helper, player, "root", false);
        pickUp(player, ModContent.FIRE_STONES.get());
        assertAdvancement(helper, player, "root", true);
        assertAdvancement(helper, player, "first_dish", false);
        pickUp(player, ModContent.EMBER_ROOTS.get());
        assertAdvancement(helper, player, "first_dish", true);
        for (Item item : List.of(ModContent.BEGGARS_CHICKEN.get(), ModContent.SAND_BAKED_BREAD.get(), ModContent.MOSS_SMOKED_SALMON.get(),
                ModContent.CLAY_BAKED_HAM.get(), ModContent.SOULFIRE_ROOTS.get(), ModContent.SNOW_CURED_SALMON.get(), ModContent.CHARRED_LEFTOVERS.get())) {
            String name = BuiltInRegistries.ITEM.getKey(item).getPath();
            assertAdvancement(helper, player, name, false);
            pickUp(player, item);
            assertAdvancement(helper, player, name, true);
        }
        ModContent.items().filter(item -> item != ModContent.FIRE_STONES.get() && item != ModContent.CHARRED_LEFTOVERS.get()).forEach(item -> {
            assertAdvancement(helper, player, "every_dish", false);
            new ItemStack(item).finishUsingItem(helper.getLevel(), player);
        });
        assertAdvancement(helper, player, "every_dish", true);
        player.discard();
        helper.succeed();
    }

    private static void pickUp(ServerPlayer player, Item item) {
        player.getInventory().add(new ItemStack(item));
        player.inventoryMenu.broadcastChanges();
    }

    private static void assertAdvancement(GameTestHelper helper, ServerPlayer player, String name, boolean done) {
        AdvancementHolder advancement = player.level().getServer().getAdvancements().get(BuriedDelight.id(name));
        helper.assertTrue(advancement != null, "There should be an advancement " + name);
        helper.assertTrue(player.getAdvancements().getOrStartProgress(advancement).isDone() == done, name + (done ? " should be done" : " should not be done yet"));
    }

    // --- Helpers ---

    /** Walls and floor of {@code walls}, with the first few walls swapped for {@code replaced}. */
    private static void surround(GameTestHelper helper, Block walls, Block... replaced) {
        helper.setBlock(PIT.below(), Blocks.STONE);
        List<Direction> sides = Direction.Plane.HORIZONTAL.stream().toList();
        for (int i = 0; i < sides.size(); i++) {
            BlockPos wall = PIT.relative(sides.get(i));
            helper.setBlock(wall.below(), Blocks.STONE); // Holds up sand.
            helper.setBlock(wall, i < replaced.length ? replaced[i] : walls);
        }
        helper.setBlock(PIT, ModContent.COOKING_PIT.get());
    }

    private static void fill(GameTestHelper helper, Player player, ItemLike... food) {
        click(helper, player, Items.FLINT_AND_STEEL);
        assertStage(helper, PitStage.HOT);
        for (ItemLike item : food) {
            helper.assertTrue(click(helper, player, item).isEmpty(), "The pit should take " + item);
        }
        helper.assertTrue(click(helper, player, Items.OAK_LEAVES).isEmpty(), "The pit should take the leaves");
        assertStage(helper, PitStage.WRAPPED);
    }

    /** Food under leaves, over stones that nobody lit. */
    private static void fillCold(GameTestHelper helper, Player player, ItemLike... food) {
        for (ItemLike item : food) {
            helper.assertTrue(click(helper, player, item).isEmpty(), "The pit should take " + item);
        }
        helper.assertTrue(click(helper, player, Items.OAK_LEAVES).isEmpty(), "The pit should take the leaves");
        assertStage(helper, PitStage.WRAPPED_COLD);
    }

    private static Player fillAndBury(GameTestHelper helper, Block walls, Block cover, ItemLike[] food, Block... replaced) {
        surround(helper, walls, replaced);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        fill(helper, player, food);
        helper.assertTrue(click(helper, player, cover).isEmpty(), "The cover should be used up");
        assertStage(helper, PitStage.COOKING);
        return player;
    }

    /** Right-clicks the pit holding one of {@code item} and returns what is left in the hand. */
    private static ItemStack click(GameTestHelper helper, Player player, ItemLike item) {
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item));
        helper.useBlock(PIT, player);
        return player.getMainHandItem();
    }

    private static List<ItemStack> digUpAndServe(GameTestHelper helper, Player player, int expected) {
        click(helper, player, Items.IRON_SHOVEL);
        assertStage(helper, PitStage.SERVED);
        helper.assertValueEqual(pit(helper).dish().getCount(), expected, "servings");
        List<ItemStack> servings = new ArrayList<>();
        for (int i = 0; i < expected; i++) {
            player.getInventory().clearContent();
            helper.useBlock(PIT, player);
            servings.add(player.getMainHandItem().copy());
        }
        return servings;
    }

    private static void eat(Player player, ItemStack food) {
        player.setNoGravity(true); // Nothing holds up a mock player.
        player.setItemInHand(InteractionHand.MAIN_HAND, food);
        player.startUsingItem(InteractionHand.MAIN_HAND);
        for (int i = food.getUseDuration(player); i >= 0 && player.isUsingItem(); i--) {
            player.tick();
        }
    }

    private static CookingPitBlockEntity pit(GameTestHelper helper) {
        return helper.getBlockEntity(PIT, CookingPitBlockEntity.class);
    }

    private static void assertStage(GameTestHelper helper, PitStage stage) {
        helper.assertBlockProperty(PIT, CookingPitBlock.STAGE, stage);
    }

    private static void assertIs(GameTestHelper helper, ItemStack stack, ItemLike item) {
        Item expected = item.asItem();
        helper.assertTrue(stack.is(expected), "Expected " + expected + " but got " + stack);
    }

    private static void assertSoil(GameTestHelper helper, ItemStack stack, String soil) {
        ResourceKey<Soil> key = stack.get(ModContent.COOKED_IN.get());
        helper.assertTrue(key != null && key.identifier().getPath().equals(soil), "Expected soil " + soil + " but got " + key);
    }

    private static Item farmersDelight(String name, Item otherwise) {
        return BuiltInRegistries.ITEM.getOptional(Identifier.fromNamespaceAndPath(BuriedDelight.FARMERS_DELIGHT, name)).orElse(otherwise);
    }
}
