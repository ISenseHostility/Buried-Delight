package dev.burieddelight.gametest;

import dev.burieddelight.ModContent;
import dev.burieddelight.block.CookingPitBlock;
import dev.burieddelight.block.CookingPitBlockEntity;
import dev.burieddelight.block.PitStage;
import dev.burieddelight.soil.Soil;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.InteractionHand;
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
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import vectorwing.farmersdelight.common.registry.ModItems;

/** Every test works the pit through the same clicks a player makes. */
@GameTestHolder(GameTestMod.ID)
@PrefixGameTestTemplate(false)
public class CookingPitTests {
    private static final String EMPTY = "empty";
    private static final BlockPos PIT = new BlockPos(2, 2, 2);

    private static final ItemLike[] ROAST = {Items.BEEF, Items.MUTTON, Items.POTATO, Items.CARROT, ModItems.ONION.get()};
    private static final ItemLike[] CHICKEN = {Items.CHICKEN, Items.CHICKEN, Items.BROWN_MUSHROOM, ModItems.RICE.get()};
    private static final ItemLike[] SALMON = {Items.SALMON, Items.SALMON, Items.SWEET_BERRIES, Items.KELP};
    private static final ItemLike[] DOUGH = {ModItems.WHEAT_DOUGH.get(), ModItems.WHEAT_DOUGH.get()};

    // --- Whole cooks, one per soil ---

    @GameTest(template = EMPTY, timeoutTicks = 4000)
    public static void dirtCooksAPlainDish(GameTestHelper helper) {
        Player player = fillAndBury(helper, Blocks.DIRT, Blocks.DIRT, ROAST);
        helper.assertItemEntityCountIs(Items.DIRT, PIT, 3, 0);
        helper.runAfterDelay(2400 + 5, () -> {
            assertStage(helper, PitStage.READY);
            List<ItemStack> servings = digUpAndServe(helper, player, 3);
            for (ItemStack serving : servings) {
                assertIs(helper, serving, ModContent.PIT_ROAST);
                helper.assertFalse(serving.has(ModContent.COOKED_IN), "Dirt should not season the food");
            }
            helper.assertItemEntityCountIs(Items.DIRT, PIT, 3, 1);
            assertStage(helper, PitStage.COLD);
            helper.assertTrue(pit(helper).ingredients().isEmpty(), "Ingredients should be used up");
            helper.succeed();
        });
    }

    @GameTest(template = EMPTY, timeoutTicks = 4000)
    public static void mudMakesBeggarsChickenWithAnExtraServing(GameTestHelper helper) {
        Player player = fillAndBury(helper, Blocks.MUD, Blocks.MUD, CHICKEN);
        helper.runAfterDelay(2400 + 5, () -> {
            for (ItemStack serving : digUpAndServe(helper, player, 3)) {
                assertIs(helper, serving, ModContent.BEGGARS_CHICKEN);
                assertSoil(helper, serving, "mud");
            }
            helper.succeed();
        });
    }

    @GameTest(template = EMPTY, timeoutTicks = 4000)
    public static void sandMakesBreadThatIsQuickToEat(GameTestHelper helper) {
        Player player = fillAndBury(helper, Blocks.SANDSTONE, Blocks.SAND, DOUGH, Blocks.SAND, Blocks.RED_SAND);
        helper.runAfterDelay(900 + 5, () -> {
            for (ItemStack serving : digUpAndServe(helper, player, 3)) {
                assertIs(helper, serving, ModContent.SAND_BAKED_BREAD);
                assertSoil(helper, serving, "sand");
                helper.assertValueEqual(serving.get(DataComponents.FOOD).eatSeconds(), 0.8F, "eating time");
                helper.assertValueEqual(serving.get(DataComponents.FOOD).nutrition(), 8, "nutrition");
            }
            helper.succeed();
        });
    }

    @GameTest(template = EMPTY, timeoutTicks = 4000)
    public static void mossClearsOneHarmfulEffect(GameTestHelper helper) {
        Player player = fillAndBury(helper, Blocks.MOSS_BLOCK, Blocks.MOSS_BLOCK, SALMON);
        helper.runAfterDelay(1800 + 5, () -> {
            ItemStack serving = digUpAndServe(helper, player, 2).getFirst();
            assertIs(helper, serving, ModContent.MOSS_SMOKED_SALMON);
            assertSoil(helper, serving, "moss");

            player.addEffect(new MobEffectInstance(MobEffects.POISON, 1000));
            player.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 1000));
            player.addEffect(new MobEffectInstance(MobEffects.DIG_SPEED, 1000));
            eat(player, serving);
            boolean poisoned = player.hasEffect(MobEffects.POISON);
            boolean weak = player.hasEffect(MobEffects.WEAKNESS);
            helper.assertTrue(poisoned != weak, "Exactly one harmful effect should be gone");
            helper.assertTrue(player.hasEffect(MobEffects.DIG_SPEED), "Good effects should stay");
            helper.succeed();
        });
    }

    @GameTest(template = EMPTY, timeoutTicks = 4000)
    public static void twoMudSidesAreNotEnough(GameTestHelper helper) {
        Player player = fillAndBury(helper, Blocks.DIRT, Blocks.DIRT, CHICKEN, Blocks.MUD, Blocks.MUD);
        helper.runAfterDelay(1800 + 5, () -> {
            ItemStack serving = digUpAndServe(helper, player, 2).getFirst();
            assertIs(helper, serving, ModContent.PIT_CHICKEN);
            helper.assertFalse(serving.has(ModContent.COOKED_IN), "Two of five sides should not count");
            helper.succeed();
        });
    }

    @GameTest(template = EMPTY, timeoutTicks = 4000)
    public static void soilSeasonsDishesThatHaveNoSpecialRecipe(GameTestHelper helper) {
        Player player = fillAndBury(helper, Blocks.MUD, Blocks.DIRT, ROAST);
        helper.runAfterDelay(2400 + 5, () -> {
            ItemStack serving = digUpAndServe(helper, player, 4).getFirst();
            assertIs(helper, serving, ModContent.PIT_ROAST);
            assertSoil(helper, serving, "mud");
            helper.succeed();
        });
    }

    // --- Things going wrong ---

    @GameTest(template = EMPTY, timeoutTicks = 9000)
    public static void forgottenFoodBurns(GameTestHelper helper) {
        Player player = fillAndBury(helper, Blocks.DIRT, Blocks.DIRT, DOUGH);
        helper.runAfterDelay(900 + CookingPitBlockEntity.BURN_DELAY - 20, () -> assertStage(helper, PitStage.READY));
        helper.runAfterDelay(900 + CookingPitBlockEntity.BURN_DELAY + 5, () -> {
            assertStage(helper, PitStage.BURNT);
            digUpAndServe(helper, player, 3).forEach(serving -> assertIs(helper, serving, ModContent.CHARRED_LEFTOVERS));
            helper.succeed();
        });
    }

    @GameTest(template = EMPTY, timeoutTicks = 4000)
    public static void aMissingWallPausesTheCook(GameTestHelper helper) {
        fillAndBury(helper, Blocks.DIRT, Blocks.DIRT, DOUGH);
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

    @GameTest(template = EMPTY)
    public static void diggingTooEarlyKeepsTheIngredients(GameTestHelper helper) {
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

    @GameTest(template = EMPTY)
    public static void stepsOutOfOrderAreRefused(GameTestHelper helper) {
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

    @GameTest(template = EMPTY)
    public static void aPitWithoutWallsCannotBeBuried(GameTestHelper helper) {
        surround(helper, Blocks.DIRT);
        helper.setBlock(PIT.east(), Blocks.AIR);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        fill(helper, player, DOUGH);
        helper.assertValueEqual(click(helper, player, Items.DIRT).getCount(), 1, "dirt should stay in hand");
        assertStage(helper, PitStage.WRAPPED);
        helper.succeed();
    }

    // --- Breaking, drops and saving ---

    @GameTest(template = EMPTY)
    public static void miningABuriedPitOnlyRemovesTheCover(GameTestHelper helper) {
        Player player = fillAndBury(helper, Blocks.DIRT, Blocks.DIRT, DOUGH);
        BlockPos pos = helper.absolutePos(PIT);
        var state = helper.getBlockState(PIT);
        helper.assertFalse(state.onDestroyedByPlayer(helper.getLevel(), pos, player, true, state.getFluidState()), "The pit should survive");
        assertStage(helper, PitStage.COLD);
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void destroyingABuriedPitDropsWhatIsReallyInside(GameTestHelper helper) {
        fillAndBury(helper, Blocks.DIRT, Blocks.DIRT, DOUGH);
        helper.getLevel().destroyBlock(helper.absolutePos(PIT), true);
        helper.assertItemEntityCountIs(ModItems.WHEAT_DOUGH.get(), PIT, 3, 2);
        helper.assertItemEntityCountIs(Items.OAK_LEAVES, PIT, 3, 1);
        helper.assertItemEntityCountIs(Items.DIRT, PIT, 3, 1);
        helper.assertItemEntityCountIs(ModContent.FIRE_STONES.get(), PIT, 3, 1);
        helper.assertItemEntityNotPresent(ModContent.ASH_BREAD.get(), PIT, 3);
        helper.succeed();
    }

    @GameTest(template = EMPTY, timeoutTicks = 4000)
    public static void aBuriedPitSurvivesSavingAndLoading(GameTestHelper helper) {
        fillAndBury(helper, Blocks.MUD, Blocks.MUD, DOUGH);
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
        player.setItemInHand(InteractionHand.MAIN_HAND, food);
        player.startUsingItem(InteractionHand.MAIN_HAND);
        ItemStack before = food.copy();
        ItemStack result = food.finishUsingItem(player.level(), player);
        EventHooks.onItemUseFinish(player, before, 0, result);
    }

    private static CookingPitBlockEntity pit(GameTestHelper helper) {
        return helper.getBlockEntity(PIT);
    }

    private static void assertStage(GameTestHelper helper, PitStage stage) {
        helper.assertBlockProperty(PIT, CookingPitBlock.STAGE, stage);
    }

    private static void assertIs(GameTestHelper helper, ItemStack stack, ItemLike item) {
        Item expected = item.asItem();
        helper.assertTrue(stack.is(expected), "Expected " + expected + " but got " + stack);
    }

    private static void assertSoil(GameTestHelper helper, ItemStack stack, String soil) {
        ResourceKey<Soil> key = stack.get(ModContent.COOKED_IN);
        helper.assertTrue(key != null && key.location().getPath().equals(soil), "Expected soil " + soil + " but got " + key);
    }
}
