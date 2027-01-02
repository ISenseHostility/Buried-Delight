package tech.jarno.buried_delight.block;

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
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SoundType;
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
import tech.jarno.buried_delight.recipe.PitCookingRecipe;
import tech.jarno.buried_delight.soil.Soil;

/**
 * Hot stones at the bottom of a hole. The block fills the whole hole, so once buried it sits flush with the
 * ground and takes on the look of whatever it was covered with.
 */
public class CookingPitBlock extends BaseEntityBlock {
    public static final EnumProperty<PitStage> STAGE = EnumProperty.create("stage", PitStage.class);

    private static final VoxelShape STONES = Block.box(0, 0, 0, 16, 4, 16);

    public CookingPitBlock(Properties properties) {
        super(properties);
        registerDefaultState(this.stateDefinition.any().setValue(STAGE, PitStage.COLD));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(STAGE);
    }

    // --- Using the pit ---

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        InteractionResult result = useItem(player.getItemInHand(hand), state, level, pos, player, hand);
        if (result == InteractionResult.PASS && hand == InteractionHand.MAIN_HAND) {
            result = takeOut(state, level, pos, player);
        }
        return result;
    }

    private static InteractionResult useItem(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand) {
        if (!(level.getBlockEntity(pos) instanceof CookingPitBlockEntity pit)) {
            return InteractionResult.PASS;
        }
        return switch (state.getValue(STAGE)) {
            case COLD, HOT -> useOnOpenPit(stack, state, level, pos, player, hand, pit);
            case WRAPPED, WRAPPED_COLD -> stack.is(ModTags.PIT_COVERS) && stack.getItem() instanceof BlockItem item
                    ? bury(stack, item.getBlock().defaultBlockState(), state, level, pos, player, pit)
                    : InteractionResult.PASS;
            case COOKING, READY, BURNT -> {
                if (!stack.is(ItemTags.SHOVELS)) {
                    yield InteractionResult.PASS;
                }
                if (!level.isClientSide) {
                    pit.digUp(player);
                    stack.hurtAndBreak(1, player, broken -> broken.broadcastBreakEvent(hand));
                }
                yield InteractionResult.sidedSuccess(level.isClientSide);
            }
            case SERVED -> InteractionResult.PASS;
        };
    }

    private static InteractionResult useOnOpenPit(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                                      InteractionHand hand, CookingPitBlockEntity pit) {
        boolean hot = state.getValue(STAGE) == PitStage.HOT;

        if (!hot && stack.is(ItemTags.CREEPER_IGNITERS)) {
            if (!level.isClientSide) {
                level.setBlockAndUpdate(pos, state.setValue(STAGE, PitStage.HOT));
                level.playSound(null, pos, SoundEvents.FLINTANDSTEEL_USE, SoundSource.BLOCKS, 1.0F, 0.9F + level.random.nextFloat() * 0.2F);
                if (stack.isDamageableItem()) {
                    stack.hurtAndBreak(1, player, broken -> broken.broadcastBreakEvent(hand));
                } else {
                    takeOne(stack, player);
                }
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        if (stack.is(ModTags.LEAF_WRAPS)) {
            Optional<PitCookingRecipe> recipe = PitCookingRecipe.findInAnySoil(level, pit.ingredients(), hot);
            if (!hot && recipe.isEmpty()) {
                return refuse(level, player, Component.translatable("message.buried_delight.light_first"));
            }
            if (pit.ingredients().isEmpty()) {
                return refuse(level, player, Component.translatable("message.buried_delight.add_food_first"));
            }
            if (recipe.isEmpty()) {
                return refuse(level, player, Component.translatable("message.buried_delight.not_a_dish"));
            }
            if (!level.isClientSide) {
                pit.setWrap(takeOne(stack, player));
                level.setBlockAndUpdate(pos, state.setValue(STAGE, hot ? PitStage.WRAPPED : PitStage.WRAPPED_COLD));
                level.playSound(null, pos, SoundEvents.AZALEA_LEAVES_PLACE, SoundSource.BLOCKS, 1.0F, 1.0F);
                if (!hot) {
                    tell(player, onlyIn(recipe.get()));
                }
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        if (PitCookingRecipe.isIngredient(level, stack)) {
            if (pit.ingredients().size() >= CookingPitBlockEntity.MAX_INGREDIENTS) {
                return refuse(level, player, Component.translatable("message.buried_delight.full"));
            }
            if (!level.isClientSide) {
                pit.addIngredient(takeOne(stack, player));
                level.playSound(null, pos, SoundEvents.ITEM_FRAME_ADD_ITEM, SoundSource.BLOCKS, 0.7F, 0.9F);
                tell(player, whatItMakes(level, pit, hot));
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        if (stack.is(ModTags.PIT_COVERS)) {
            // Without this the soil would be placed as a normal block on top of an unfinished pit.
            return refuse(level, player, Component.translatable(pit.ingredients().isEmpty()
                    ? "message.buried_delight.add_food_first" : "message.buried_delight.wrap_first"));
        }
        return InteractionResult.PASS;
    }

    private static Component whatItMakes(Level level, CookingPitBlockEntity pit, boolean hot) {
        Optional<ResourceKey<Soil>> cures = hot ? Optional.empty()
                : PitCookingRecipe.findInAnySoil(level, pit.ingredients(), false).flatMap(PitCookingRecipe::soil);
        if (cures.isPresent()) {
            return Component.translatable("message.buried_delight.light_or_cure", Soil.name(cures.get()));
        }
        return PitCookingRecipe.findInAnySoil(level, pit.ingredients(), true)
                .map(recipe -> Component.translatable("message.buried_delight.makes", recipe.result().getHoverName()))
                .orElseGet(() -> Component.translatable("message.buried_delight.needs_more"));
    }

    /** Without fire, a dish only works out in the soil that its recipe names. */
    private static Component onlyIn(PitCookingRecipe recipe) {
        return Component.translatable("message.buried_delight.only_cures_in", Soil.name(recipe.soil().orElseThrow()), Soil.REQUIRED_SLOTS);
    }

    private static InteractionResult bury(ItemStack stack, BlockState cover, BlockState state, Level level, BlockPos pos, Player player,
                                              CookingPitBlockEntity pit) {
        boolean hot = state.getValue(STAGE) == PitStage.WRAPPED;
        if (!hasWalls(level, pos)) {
            return refuse(level, player, Component.translatable(hot ? "message.buried_delight.needs_walls"
                    : "message.buried_delight.cold_escapes"));
        }
        Optional<ResourceKey<Soil>> soil = Soil.around(level, pos, cover, hot);
        Optional<PitCookingRecipe> recipe = PitCookingRecipe.find(level, new PitCookingRecipe.Input(pit.ingredients(), soil));
        if (recipe.isEmpty() || !recipe.get().worksWith(level, hot)) {
            return refuse(level, player, (hot ? Optional.<PitCookingRecipe>empty() : PitCookingRecipe.findInAnySoil(level, pit.ingredients(), false))
                    .map(CookingPitBlock::onlyIn).orElseGet(() -> Component.translatable("message.buried_delight.wrong_soil")));
        }
        if (!level.isClientSide) {
            pit.startCooking(recipe.get(), soil, cover);
            BlockState buried = state.setValue(STAGE, PitStage.COOKING);
            level.setBlockAndUpdate(pos, buried);
            Block.pushEntitiesUp(state, buried, level, pos);
            takeOne(stack, player);
            SoundType sound = cover.getSoundType();
            level.playSound(null, pos, sound.getPlaceSound(), SoundSource.BLOCKS, (sound.getVolume() + 1.0F) / 2.0F, sound.getPitch() * 0.8F);
            tell(player, soil.map(key -> Component.translatable("message.buried_delight.buried_in", Soil.name(key), Soil.bonus(key)))
                    .orElseGet(() -> Component.translatable("message.buried_delight.buried")));
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    private static InteractionResult takeOut(BlockState state, Level level, BlockPos pos, Player player) {
        PitStage stage = state.getValue(STAGE);
        if (!(level.getBlockEntity(pos) instanceof CookingPitBlockEntity pit)) {
            return InteractionResult.PASS;
        }
        if (stage.isBuried()) {
            if (!level.isClientSide && player.getMainHandItem().isEmpty()) {
                tell(player, pit.status());
            }
            return InteractionResult.PASS; // Whatever is in the other hand can still be used.
        }
        if ((stage == PitStage.COLD || stage == PitStage.HOT) && pit.ingredients().isEmpty()) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide) {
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
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /** Splits one item off the stack, which creative players keep. */
    private static ItemStack takeOne(ItemStack stack, Player player) {
        ItemStack one = stack.copyWithCount(1);
        if (!player.getAbilities().instabuild) {
            stack.shrink(1);
        }
        return one;
    }

    private static void give(Player player, ItemStack stack) {
        if (player.getMainHandItem().isEmpty()) {
            player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        } else if (!player.getInventory().add(stack)) {
            player.drop(stack, false);
        }
    }

    private static InteractionResult refuse(Level level, Player player, Component reason) {
        if (!level.isClientSide) {
            tell(player, reason);
        }
        return InteractionResult.CONSUME;
    }

    static void tell(Player player, Component message) {
        player.displayClientMessage(message, true);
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
    public void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        level.sendBlockUpdated(pos, state, state, Block.UPDATE_CLIENTS);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof CookingPitBlockEntity pit) {
            pit.dropContents();
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    /** Whoever holds the button a moment too long would mine right through the cover and break the pit with dinner in it. */
    @Override
    public float getDestroyProgress(BlockState state, Player player, BlockGetter level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof CookingPitBlockEntity pit && pit.isCoverJustMined(player.level().getGameTime())
                ? 0.0F : super.getDestroyProgress(state, player, level, pos);
    }

    @Override
    public boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        BlockPos floor = pos.below();
        return level.getBlockState(floor).isFaceSturdy(level, floor, Direction.UP);
    }

    @Override
    public BlockState updateShape(BlockState state, Direction direction, BlockState neighborState, LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        return direction == Direction.DOWN && !state.canSurvive(level, pos)
                ? Blocks.AIR.defaultBlockState()
                : super.updateShape(state, direction, neighborState, level, pos, neighborPos);
    }

    // --- Shape, sound and heat ---

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.block(); // The whole hole is clickable, not just the stones at the bottom.
    }

    @Override
    public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(STAGE).isBuried() ? Shapes.block() : STONES;
    }

    @Override
    public boolean isPathfindable(BlockState state, BlockGetter level, BlockPos pos, PathComputationType type) {
        return false;
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        // A buried pit is drawn as its cover block by the block entity renderer.
        return state.getValue(STAGE).isBuried() ? RenderShape.ENTITYBLOCK_ANIMATED : RenderShape.MODEL;
    }

    @Override
    public SoundType getSoundType(BlockState state) {
        return state.getValue(STAGE).isBuried() ? SoundType.GRAVEL : super.getSoundType(state);
    }

    @Override
    public void stepOn(Level level, BlockPos pos, BlockState state, Entity entity) {
        if (state.getValue(STAGE) == PitStage.HOT && !entity.isSteppingCarefully() && entity instanceof LivingEntity) {
            entity.hurt(level.damageSources().hotFloor(), 1.0F);
        }
        super.stepOn(level, pos, state, entity);
    }

    // --- Redstone ---

    @Override
    public boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    /** The walls have to be solid, so a comparator reads the pit through one of them. */
    @Override
    public int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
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
                level.isClientSide ? CookingPitBlockEntity::clientTick : CookingPitBlockEntity::serverTick);
    }
}
