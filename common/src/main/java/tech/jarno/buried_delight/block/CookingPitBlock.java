package tech.jarno.buried_delight.block;

import com.mojang.serialization.MapCodec;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import tech.jarno.buried_delight.ModContent;
import tech.jarno.buried_delight.ModTags;
import tech.jarno.buried_delight.PitSounds;
import tech.jarno.buried_delight.Vanilla;
import tech.jarno.buried_delight.recipe.PitCookingRecipe;
import tech.jarno.buried_delight.soil.Soil;

/**
 * Hot stones at the bottom of a hole. The block fills the whole hole, so once buried it sits flush with the
 * ground and takes on the look of whatever it was covered with.
 */
public class CookingPitBlock extends PitBlockBase {
    public static final EnumProperty<PitStage> STAGE = EnumProperty.create("stage", PitStage.class);

    private static final VoxelShape STONES = Block.box(0, 0, 0, 16, 4, 16);

    public CookingPitBlock(Properties properties) {
        super(properties);
        registerDefaultState(this.stateDefinition.any().setValue(STAGE, PitStage.COLD));
    }

    /** Only asked for before Minecraft 26.3, and only by data generators, hence no {@code @Override}. */
    protected MapCodec<CookingPitBlock> codec() {
        return MapCodec.unit(this);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(STAGE);
    }

    // --- Using the pit ---

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
                                          BlockHitResult hit) {
        PitStage stage = state.getValue(STAGE);
        if (stack.isEmpty() || !(level.getBlockEntity(pos) instanceof CookingPitBlockEntity pit)) {
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }
        boolean open = stage == PitStage.COLD || stage == PitStage.HOT;
        boolean bury = stage.isWrapped() && stack.is(ModTags.PIT_COVERS) && stack.getItem() instanceof BlockItem;
        boolean dig = stage.isBuried() && stack.is(ItemTags.SHOVELS);
        if (!open && !bury && !dig) {
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }
        if (!(level instanceof ServerLevel serverLevel)) {
            // The client doesn't know the recipes, so it leaves everything to the server, which also swings the hand.
            return InteractionResult.CONSUME;
        }
        if (open) {
            return useOnOpenPit(stack, state, serverLevel, pos, player, hand, pit);
        }
        if (bury) {
            return bury(stack, ((BlockItem) stack.getItem()).getBlock().defaultBlockState(), state, serverLevel, pos, player, pit);
        }
        pit.digUp(player);
        stack.hurtAndBreak(1, player, hand);
        return InteractionResult.SUCCESS_SERVER;
    }

    private static InteractionResult useOnOpenPit(ItemStack stack, BlockState state, ServerLevel level, BlockPos pos, Player player,
                                                  InteractionHand hand, CookingPitBlockEntity pit) {
        boolean hot = state.getValue(STAGE) == PitStage.HOT;

        if (!hot && stack.is(ItemTags.CREEPER_IGNITERS)) {
            level.setBlockAndUpdate(pos, state.setValue(STAGE, PitStage.HOT));
            level.playSound(null, pos, SoundEvents.FLINTANDSTEEL_USE, SoundSource.BLOCKS, 1.0F, 0.9F + level.getRandom().nextFloat() * 0.2F);
            if (stack.isDamageableItem()) {
                stack.hurtAndBreak(1, player, hand);
            } else {
                stack.consume(1, player);
            }
            return InteractionResult.SUCCESS_SERVER;
        }

        if (stack.is(ModTags.LEAF_WRAPS)) {
            Optional<PitCookingRecipe> recipe = PitCookingRecipe.findInAnySoil(level, pit.ingredients(), hot);
            if (!hot && recipe.isEmpty()) {
                return refuse(player, Component.translatable("message.buried_delight.light_first"));
            }
            if (pit.ingredients().isEmpty()) {
                return refuse(player, Component.translatable("message.buried_delight.add_food_first"));
            }
            if (recipe.isEmpty()) {
                return refuse(player, Component.translatable("message.buried_delight.not_a_dish"));
            }
            pit.setWrap(stack.consumeAndReturn(1, player));
            level.setBlockAndUpdate(pos, state.setValue(STAGE, hot ? PitStage.WRAPPED : PitStage.WRAPPED_COLD));
            PitSounds.playLeaves(level, pos);
            if (!hot) {
                player.sendOverlayMessage(onlyIn(recipe.get()));
            }
            return InteractionResult.SUCCESS_SERVER;
        }

        if (PitCookingRecipe.isIngredient(level, stack)) {
            if (pit.ingredients().size() >= CookingPitBlockEntity.MAX_INGREDIENTS) {
                return refuse(player, Component.translatable("message.buried_delight.full"));
            }
            pit.addIngredient(stack.consumeAndReturn(1, player));
            level.playSound(null, pos, SoundEvents.ITEM_FRAME_ADD_ITEM, SoundSource.BLOCKS, 0.7F, 0.9F);
            player.sendOverlayMessage(whatItMakes(level, pit, hot));
            return InteractionResult.SUCCESS_SERVER;
        }

        if (stack.is(ModTags.PIT_COVERS)) {
            // Without this the soil would be placed as a normal block on top of an unfinished pit.
            return refuse(player, Component.translatable(pit.ingredients().isEmpty()
                    ? "message.buried_delight.add_food_first" : "message.buried_delight.wrap_first"));
        }
        return InteractionResult.TRY_WITH_EMPTY_HAND;
    }

    private static Component whatItMakes(ServerLevel level, CookingPitBlockEntity pit, boolean hot) {
        Optional<ResourceKey<Soil>> cures = hot ? Optional.empty()
                : PitCookingRecipe.findInAnySoil(level, pit.ingredients(), false).flatMap(PitCookingRecipe::soil);
        if (cures.isPresent()) {
            return Component.translatable("message.buried_delight.light_or_cure", Soil.name(cures.get()));
        }
        return PitCookingRecipe.findInAnySoil(level, pit.ingredients(), true)
                .map(recipe -> Component.translatable("message.buried_delight.makes", recipe.result().create().getHoverName()))
                .orElseGet(() -> Component.translatable("message.buried_delight.needs_more"));
    }

    /** Without fire, a dish only works out in the soil that its recipe names. */
    private static Component onlyIn(PitCookingRecipe recipe) {
        return Component.translatable("message.buried_delight.only_cures_in", Soil.name(recipe.soil().orElseThrow()), Soil.REQUIRED_SLOTS);
    }

    private static InteractionResult bury(ItemStack stack, BlockState cover, BlockState state, ServerLevel level, BlockPos pos, Player player,
                                          CookingPitBlockEntity pit) {
        boolean hot = state.getValue(STAGE) == PitStage.WRAPPED;
        if (!hasWalls(level, pos)) {
            return refuse(player, Component.translatable(hot ? "message.buried_delight.needs_walls"
                    : "message.buried_delight.cold_escapes"));
        }
        Optional<ResourceKey<Soil>> soil = Soil.around(level, pos, cover, hot);
        Optional<PitCookingRecipe> recipe = PitCookingRecipe.find(level, new PitCookingRecipe.Input(pit.ingredients(), soil));
        if (recipe.isEmpty() || !recipe.get().worksWith(level, hot)) {
            return refuse(player, (hot ? Optional.<PitCookingRecipe>empty() : PitCookingRecipe.findInAnySoil(level, pit.ingredients(), false))
                    .map(CookingPitBlock::onlyIn).orElseGet(() -> Component.translatable("message.buried_delight.wrong_soil")));
        }
        pit.startCooking(recipe.get(), soil, cover);
        BlockState buried = state.setValue(STAGE, PitStage.COOKING);
        level.setBlockAndUpdate(pos, buried);
        Block.pushEntitiesUp(state, buried, level, pos);
        stack.consume(1, player);
        PitSounds.playPlace(level, pos, cover);
        player.sendOverlayMessage(soil.map(key -> Component.translatable("message.buried_delight.buried_in", Soil.name(key), Soil.bonus(key)))
                .orElseGet(() -> Component.translatable("message.buried_delight.buried")));
        return InteractionResult.SUCCESS_SERVER;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        PitStage stage = state.getValue(STAGE);
        if (!(level.getBlockEntity(pos) instanceof CookingPitBlockEntity pit)) {
            return InteractionResult.PASS;
        }
        if (stage.isBuried()) {
            if (!level.isClientSide() && player.getMainHandItem().isEmpty()) {
                player.sendOverlayMessage(pit.status());
            }
            return InteractionResult.PASS; // Whatever is in the other hand can still be used.
        }
        if ((stage == PitStage.COLD || stage == PitStage.HOT) && pit.ingredients().isEmpty()) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide()) {
            ItemStack taken = switch (stage) {
                case WRAPPED, WRAPPED_COLD -> {
                    level.setBlockAndUpdate(pos, state.setValue(STAGE, stage == PitStage.WRAPPED ? PitStage.HOT : PitStage.COLD));
                    yield pit.takeWrap();
                }
                case SERVED -> pit.takeServing();
                default -> pit.takeLastIngredient();
            };
            give(player, taken);
        }
        return InteractionResult.SUCCESS;
    }

    private static void give(Player player, ItemStack stack) {
        if (player.getMainHandItem().isEmpty()) {
            player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        } else if (!player.getInventory().add(stack)) {
            Vanilla.drop(player, stack);
        }
    }

    private static InteractionResult refuse(Player player, Component reason) {
        player.sendOverlayMessage(reason);
        return InteractionResult.CONSUME;
    }

    /** A pit only holds its heat with something solid on all four sides. */
    public static boolean hasWalls(LevelReader level, BlockPos pos) {
        for (Direction side : Direction.Plane.HORIZONTAL) {
            BlockPos wall = pos.relative(side);
            if (!level.getBlockState(wall).isFaceSturdy(level, wall, side.getOpposite())) {
                return false;
            }
        }
        return true;
    }

    // --- Breaking and removal ---

    /**
     * Mining a buried pit digs off the cover instead of destroying the pit. Called by each loader right before a player
     * breaks a block, on the server.
     *
     * @return whether the block has to stay
     */
    public static boolean digInsteadOfBreaking(LevelAccessor level, BlockPos pos, BlockState state, Player player) {
        if (!state.is(ModContent.COOKING_PIT.get()) || !state.getValue(STAGE).isBuried()
                || !(level.getBlockEntity(pos) instanceof CookingPitBlockEntity pit)) {
            return false;
        }
        pit.digUp(player);
        pit.coverMined();
        level.scheduleTick(pos, state.getBlock(), 2);
        return true;
    }

    /**
     * The game of the player who mined the cover thought that the whole block would be gone, and forgot what is in it. It only
     * puts the pit back after it got the contents, so they are sent once more.
     */
    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        level.sendBlockUpdated(pos, state, state, Block.UPDATE_CLIENTS);
    }

    /** Whoever holds the button a moment too long would mine right through the cover and break the pit with dinner in it. */
    @Override
    protected float getDestroyProgress(BlockState state, Player player, BlockGetter level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof CookingPitBlockEntity pit && pit.isCoverJustMined(player.level().getGameTime())
                ? 0.0F : super.getDestroyProgress(state, player, level, pos);
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        BlockPos floor = pos.below();
        return level.getBlockState(floor).isFaceSturdy(level, floor, Direction.UP);
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction,
                                     BlockPos neighborPos, BlockState neighborState, RandomSource random) {
        return direction == Direction.DOWN && !state.canSurvive(level, pos)
                ? Blocks.AIR.defaultBlockState()
                : super.updateShape(state, level, ticks, pos, direction, neighborPos, neighborState, random);
    }

    // --- Shape, sound and heat ---

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.block(); // The whole hole is clickable, not just the stones at the bottom.
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(STAGE).isBuried() ? Shapes.block() : STONES;
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return false;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        // A buried pit is drawn as its cover block by the block entity renderer.
        return state.getValue(STAGE).isBuried() ? RenderShape.INVISIBLE : RenderShape.MODEL;
    }

    @Override
    public void stepOn(Level level, BlockPos pos, BlockState state, Entity entity) {
        if (level instanceof ServerLevel serverLevel && state.getValue(STAGE) == PitStage.HOT && !entity.isSteppingCarefully()
                && entity instanceof LivingEntity) {
            entity.hurtServer(serverLevel, level.damageSources().hotFloor(), 1.0F);
        }
        super.stepOn(level, pos, state, entity);
    }

    // --- Redstone ---

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    /** The walls have to be solid, so a comparator reads the pit through one of them. */
    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, Direction side) {
        return level.getBlockEntity(pos) instanceof CookingPitBlockEntity pit ? pit.signal() : 0;
    }

    // --- Block entity ---

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new CookingPitBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (!state.getValue(STAGE).isBuried()) {
            return null;
        }
        return createTickerHelper(type, ModContent.COOKING_PIT_ENTITY.get(),
                level.isClientSide() ? CookingPitBlockEntity::clientTick : CookingPitBlockEntity::serverTick);
    }
}
