package tech.jarno.buried_delight.block;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import tech.jarno.buried_delight.BuriedDelight;
import tech.jarno.buried_delight.ModContent;
import tech.jarno.buried_delight.recipe.PitCookingRecipe;
import tech.jarno.buried_delight.soil.Soil;

public class CookingPitBlockEntity extends BlockEntity {
    public static final int MAX_INGREDIENTS = 6;
    /** How long a finished dish keeps before it burns: five minutes. */
    public static final int BURN_DELAY = 6000;

    private static final int WALL_CHECK_INTERVAL = 20;
    /** For how long an open pit can't be broken after its cover was mined. */
    private static final int MINING_PAUSE = 20;
    /** While a dish is ready, the comparator signal goes up by one every minute. */
    private static final int SIGNAL_INTERVAL = 1200;
    private static final ResourceLocation STEAM = ResourceLocation.fromNamespaceAndPath(BuriedDelight.FARMERS_DELIGHT, "steam");

    private final List<ItemStack> ingredients = new ArrayList<>();
    private ItemStack wrap = ItemStack.EMPTY;
    private ItemStack dish = ItemStack.EMPTY;
    private BlockState cover = Blocks.AIR.defaultBlockState();
    /** Ticks spent in the current stage: cooking, or sitting ready. */
    private int progress;
    private int cookTime;
    private float experience;
    /** Whether the walls were intact at the last check. Not saved, both sides work it out for themselves. */
    private boolean holdsHeat = true;
    /** When the cover was mined, or -1. Not saved, but players get it. */
    private long coverMinedAt = -1;

    public CookingPitBlockEntity(BlockPos pos, BlockState state) {
        super(ModContent.COOKING_PIT_ENTITY.get(), pos, state);
    }

    public List<ItemStack> ingredients() {
        return Collections.unmodifiableList(this.ingredients);
    }

    public ItemStack dish() {
        return this.dish;
    }

    public BlockState cover() {
        return this.cover;
    }

    // --- Filling the pit ---

    void addIngredient(ItemStack stack) {
        this.ingredients.add(stack);
        sync();
    }

    ItemStack takeLastIngredient() {
        ItemStack taken = this.ingredients.isEmpty() ? ItemStack.EMPTY : this.ingredients.removeLast();
        sync();
        return taken;
    }

    void setWrap(ItemStack stack) {
        this.wrap = stack;
        sync();
    }

    ItemStack takeWrap() {
        ItemStack taken = this.wrap;
        this.wrap = ItemStack.EMPTY;
        sync();
        return taken;
    }

    void startCooking(PitCookingRecipe recipe, Optional<ResourceKey<Soil>> soil, BlockState cover) {
        this.dish = recipe.assemble(new PitCookingRecipe.Input(this.ingredients, soil), this.level.registryAccess());
        soil.ifPresent(key -> Soil.get(this.level, key).ifPresent(found -> found.season(key, this.dish)));
        this.cover = cover;
        this.cookTime = recipe.cookTime();
        this.experience = recipe.experience();
        this.progress = 0;
        this.holdsHeat = true;
        sync();
    }

    // --- Cooking ---

    static void serverTick(Level level, BlockPos pos, BlockState state, CookingPitBlockEntity pit) {
        PitStage stage = state.getValue(CookingPitBlock.STAGE);
        if (stage == PitStage.BURNT || !pit.checkHeat(level, pos)) {
            return;
        }
        if (stage == PitStage.READY && pit.progress == 0 && pit.sealedBy().isPresent()) {
            return; // The clock never starts, so it doesn't burn.
        }
        int signal = pit.signal();
        pit.progress++;
        level.blockEntityChanged(pos);
        if (pit.signal() != signal) {
            level.updateNeighbourForOutputSignal(pos, state.getBlock());
        }
        if (stage == PitStage.COOKING && pit.progress >= pit.cookTime) {
            // Buckets, bottles and the like stay behind and come out when the pit is dug up.
            pit.ingredients.replaceAll(CookingPitBlockEntity::leftover);
            pit.ingredients.removeIf(ItemStack::isEmpty);
            pit.wrap = ItemStack.EMPTY;
            pit.progress = 0;
            pit.changeStage(PitStage.READY);
            if (pit.isCuring()) {
                playBreak(level, pos, pit.cover);
            } else {
                level.playSound(null, pos, SoundEvents.CAMPFIRE_CRACKLE, SoundSource.BLOCKS, 1.0F, 0.8F);
            }
        } else if (stage == PitStage.READY && pit.progress >= BURN_DELAY) {
            pit.dish = new ItemStack(ModContent.CHARRED_LEFTOVERS.get(), pit.dish.getCount());
            pit.experience = 0;
            pit.changeStage(PitStage.BURNT);
            level.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.4F, 0.7F);
        }
    }

    static void clientTick(Level level, BlockPos pos, BlockState state, CookingPitBlockEntity pit) {
        if (!pit.checkHeat(level, pos)) {
            return;
        }
        // The steam is the only progress bar: wisps while cooking, a column when ready, black once burnt. Without fire it's
        // snowflakes: a few while curing, a flurry when ready.
        long time = level.getGameTime() + pos.asLong();
        if (pit.isCuring()) {
            boolean ready = state.getValue(CookingPitBlock.STAGE) == PitStage.READY;
            if (Math.floorMod(time, ready ? 2 : 8) == 0) {
                puff(level, pos, ParticleTypes.SNOWFLAKE, ready ? 0.25 : 0.15);
            }
            return;
        }
        switch (state.getValue(CookingPitBlock.STAGE)) {
            case COOKING -> {
                if (Math.floorMod(time, 12) == 0) {
                    puff(level, pos, steam(), 0.01);
                }
            }
            case READY -> {
                if (Math.floorMod(time, 3) == 0) {
                    puff(level, pos, steam(), 0.03);
                }
                if (Math.floorMod(time, 8) == 0) {
                    puff(level, pos, ParticleTypes.CAMPFIRE_COSY_SMOKE, 0.05);
                }
            }
            case BURNT -> {
                if (Math.floorMod(time, 3) == 0) {
                    puff(level, pos, ParticleTypes.LARGE_SMOKE, 0.02);
                }
            }
            default -> {
            }
        }
    }

    /** Farmer's Delight's steam, or small clouds without that mod. */
    private static SimpleParticleType steam() {
        return BuiltInRegistries.PARTICLE_TYPE.get(STEAM) instanceof SimpleParticleType steam ? steam : ParticleTypes.CLOUD;
    }

    private static ItemStack leftover(ItemStack stack) {
        Item leftover = stack.getItem().getCraftingRemainingItem();
        return leftover == null ? ItemStack.EMPTY : new ItemStack(leftover);
    }

    private static void puff(Level level, BlockPos pos, SimpleParticleType particle, double rise) {
        RandomSource random = level.random;
        level.addAlwaysVisibleParticle(particle, true, pos.getX() + 0.2 + random.nextDouble() * 0.6, pos.getY() + 1.05,
                pos.getZ() + 0.2 + random.nextDouble() * 0.6, 0.0, rise, 0.0);
    }

    private boolean checkHeat(Level level, BlockPos pos) {
        if (Math.floorMod(level.getGameTime() + pos.asLong(), WALL_CHECK_INTERVAL) == 0) {
            this.holdsHeat = CookingPitBlock.hasWalls(level, pos);
        }
        return this.holdsHeat;
    }

    /** The soil that keeps the finished dish from burning, if it does. */
    private Optional<ResourceKey<Soil>> sealedBy() {
        return seasonedBy(soil -> soil.preventsBurning() || soil.needsNoFire());
    }

    /** Whether the stones aren't lit, because the soil does all the work. */
    private boolean isCuring() {
        return seasonedBy(Soil::needsNoFire).isPresent();
    }

    private Optional<ResourceKey<Soil>> seasonedBy(Predicate<Soil> kind) {
        return Optional.ofNullable(this.dish.get(ModContent.COOKED_IN.get())).filter(key -> Soil.get(this.level, key).filter(kind).isPresent());
    }

    /** What a buried pit tells someone who asks. */
    public Component status() {
        Component name = this.dish.getHoverName();
        boolean curing = isCuring();
        return switch (getBlockState().getValue(CookingPitBlock.STAGE)) {
            case READY -> sealedBy().map(soil -> Component.translatable("message.buried_delight.ready_sealed", name, Soil.name(soil)))
                    .orElseGet(() -> Component.translatable("message.buried_delight.ready", name));
            case BURNT -> Component.translatable("message.buried_delight.burnt");
            default -> CookingPitBlock.hasWalls(this.level, this.worldPosition)
                    ? Component.translatable(curing ? "message.buried_delight.curing" : "message.buried_delight.cooking", name)
                    : Component.translatable(curing ? "message.buried_delight.cold_escapes" : "message.buried_delight.heat_escapes");
        };
    }

    /** What a comparator reads: 1 to 7 while it cooks, 8 to 12 while it is ready, 15 once it is burnt. An open pit gives nothing. */
    int signal() {
        return switch (getBlockState().getValue(CookingPitBlock.STAGE)) {
            case COOKING -> 1 + Math.min(6, (int) (7L * this.progress / Math.max(1, this.cookTime)));
            case READY -> 8 + Math.min(4, this.progress / SIGNAL_INTERVAL);
            case BURNT -> 15;
            default -> 0;
        };
    }

    // --- Digging up and serving ---

    void digUp(Player player) {
        if (!(this.level instanceof ServerLevel serverLevel)) {
            return;
        }
        PitStage stage = getBlockState().getValue(CookingPitBlock.STAGE);
        boolean curing = isCuring();
        playBreak(this.level, this.worldPosition, this.cover);
        if (player == null || !player.hasInfiniteMaterials()) {
            popAbove(new ItemStack(this.cover.getBlock()));
        }
        this.cover = Blocks.AIR.defaultBlockState();

        if (stage == PitStage.COOKING) {
            // Dug up too soon: everything but the heat can be saved.
            popAbove(takeWrap());
            this.dish = ItemStack.EMPTY;
            changeStage(PitStage.COLD);
            if (player != null) {
                CookingPitBlock.tell(player, Component.translatable(curing ? "message.buried_delight.not_cured" : "message.buried_delight.still_raw"));
            }
            return;
        }
        this.ingredients.forEach(this::popAbove);
        this.ingredients.clear();
        int points = Mth.floor(this.experience);
        if (this.level.random.nextFloat() < Mth.frac(this.experience)) {
            points++;
        }
        ExperienceOrb.award(serverLevel, Vec3.upFromBottomCenterOf(this.worldPosition, 1.0), points);
        this.experience = 0;
        changeStage(PitStage.SERVED);
    }

    private static void playBreak(Level level, BlockPos pos, BlockState state) {
        SoundType sound = state.getSoundType();
        level.playSound(null, pos, sound.getBreakSound(), SoundSource.BLOCKS, (sound.getVolume() + 1.0F) / 2.0F, sound.getPitch() * 0.8F);
    }

    void coverMined() {
        this.coverMinedAt = this.level.getGameTime();
    }

    boolean isCoverJustMined(long time) {
        return this.coverMinedAt >= 0 && time - this.coverMinedAt < MINING_PAUSE;
    }

    ItemStack takeServing() {
        ItemStack serving = this.dish.split(1);
        if (this.dish.isEmpty()) {
            changeStage(PitStage.COLD);
        } else {
            sync();
        }
        return serving;
    }

    void dropContents() {
        PitStage stage = getBlockState().getValue(CookingPitBlock.STAGE);
        this.ingredients.forEach(this::popAbove);
        this.ingredients.clear();
        popAbove(takeWrap());
        if (stage.isBuried()) {
            popAbove(new ItemStack(this.cover.getBlock()));
        }
        // While it cooks, the dish is only a promise: the ingredients above are what is really in there.
        if (stage != PitStage.COOKING) {
            popAbove(this.dish);
        }
        this.dish = ItemStack.EMPTY;
    }

    private void popAbove(ItemStack stack) {
        if (!stack.isEmpty()) {
            Block.popResource(this.level, this.worldPosition.above(), stack);
        }
    }

    private void changeStage(PitStage stage) {
        this.level.setBlockAndUpdate(this.worldPosition, getBlockState().setValue(CookingPitBlock.STAGE, stage));
        sync();
    }

    // --- Saving and syncing ---

    private void sync() {
        setChanged();
        if (this.level != null) {
            this.level.sendBlockUpdated(this.worldPosition, getBlockState(), getBlockState(), Block.UPDATE_ALL);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        ListTag list = new ListTag();
        this.ingredients.forEach(stack -> list.add(stack.save(registries)));
        tag.put("ingredients", list);
        tag.put("wrap", this.wrap.saveOptional(registries));
        tag.put("dish", this.dish.saveOptional(registries));
        tag.put("cover", NbtUtils.writeBlockState(this.cover));
        tag.putInt("progress", this.progress);
        tag.putInt("cook_time", this.cookTime);
        tag.putFloat("experience", this.experience);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        this.ingredients.clear();
        for (Tag entry : tag.getList("ingredients", Tag.TAG_COMPOUND)) {
            ItemStack.parse(registries, entry).ifPresent(this.ingredients::add);
        }
        this.wrap = ItemStack.parseOptional(registries, tag.getCompound("wrap"));
        this.dish = ItemStack.parseOptional(registries, tag.getCompound("dish"));
        this.cover = NbtUtils.readBlockState(registries.lookupOrThrow(Registries.BLOCK), tag.getCompound("cover"));
        this.progress = tag.getInt("progress");
        this.cookTime = tag.getInt("cook_time");
        this.experience = tag.getFloat("experience");
        this.coverMinedAt = tag.contains("cover_mined_at") ? tag.getLong("cover_mined_at") : -1;
        if (this.level != null && this.level.isClientSide) {
            // Mining the cover changes the block twice in a moment, and the game can end up with an old picture of it.
            this.level.sendBlockUpdated(this.worldPosition, getBlockState(), getBlockState(), Block.UPDATE_IMMEDIATE);
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = saveWithoutMetadata(registries);
        tag.putLong("cover_mined_at", this.coverMinedAt); // Players have to know this, but it isn't saved.
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
