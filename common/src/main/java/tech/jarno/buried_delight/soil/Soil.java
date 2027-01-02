package tech.jarno.buried_delight.soil;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryCodecs;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import tech.jarno.buried_delight.BuriedDelight;
import tech.jarno.buried_delight.block.CookingPitBlockEntity;

/**
 * What a kind of ground does to food cooked in it. Loaded from {@code data/<namespace>/buried_delight/soil/*.json}.
 *
 * @param blocks               the blocks that count as this soil
 * @param extraServings        servings added on top of what the recipe gives
 * @param eatTimeMultiplier    scales how long the food takes to eat
 * @param clearsHarmfulEffect  whether eating the food removes one harmful effect
 * @param preventsBurning      whether a finished dish keeps for as long as it stays in the ground
 * @param needsNoFire          whether it cures food over stones that aren't lit. Then it does nothing over lit ones, and nothing burns
 * @param effects              what eating the food gives, good or bad, on top of the effect of the dish itself
 */
public record Soil(HolderSet<Block> blocks, int extraServings, float eatTimeMultiplier, boolean clearsHarmfulEffect, boolean preventsBurning,
                   boolean needsNoFire, List<Effect> effects) {
    public static final ResourceKey<Registry<Soil>> REGISTRY = ResourceKey.createRegistryKey(BuriedDelight.id("soil"));

    /** How many of the five slots (four walls and the cover) must match for a soil to take hold. */
    public static final int REQUIRED_SLOTS = 3;

    /** An effect that the food gives: for how many ticks, and how strong. An amplifier of 1 is level II. */
    public record Effect(MobEffect effect, int duration, int amplifier) {
        static final Codec<Effect> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                BuiltInRegistries.MOB_EFFECT.byNameCodec().fieldOf("effect").forGetter(Effect::effect),
                ExtraCodecs.POSITIVE_INT.fieldOf("duration").forGetter(Effect::duration),
                Codec.intRange(0, 255).optionalFieldOf("amplifier", 0).forGetter(Effect::amplifier)
        ).apply(instance, Effect::new));

        MobEffectInstance create() {
            return new MobEffectInstance(this.effect, this.duration, this.amplifier);
        }
    }

    private static final Codec<HolderSet<Block>> BLOCKS_CODEC = RegistryCodecs.homogeneousList(Registries.BLOCK);

    public static final Codec<Soil> CODEC = codec(BLOCKS_CODEC);

    /**
     * What players get when they join. They don't know any tags yet at that point, and a tag here would disconnect them, so
     * this lists the blocks one by one.
     */
    public static final Codec<Soil> NETWORK_CODEC = codec(BLOCKS_CODEC.xmap(blocks -> blocks, blocks -> HolderSet.direct(blocks.stream().toList())));

    private static Codec<Soil> codec(Codec<HolderSet<Block>> blocks) {
        return RecordCodecBuilder.create(instance -> instance.group(
                blocks.fieldOf("blocks").forGetter(Soil::blocks),
                ExtraCodecs.NON_NEGATIVE_INT.optionalFieldOf("extra_servings", 0).forGetter(Soil::extraServings),
                ExtraCodecs.POSITIVE_FLOAT.optionalFieldOf("eat_time_multiplier", 1.0F).forGetter(Soil::eatTimeMultiplier),
                Codec.BOOL.optionalFieldOf("clears_harmful_effect", false).forGetter(Soil::clearsHarmfulEffect),
                Codec.BOOL.optionalFieldOf("prevents_burning", false).forGetter(Soil::preventsBurning),
                Codec.BOOL.optionalFieldOf("needs_no_fire", false).forGetter(Soil::needsNoFire),
                Effect.CODEC.listOf().optionalFieldOf("effects", List.of()).forGetter(Soil::effects)
        ).apply(instance, Soil::new));
    }

    /**
     * Finds the soil that dominates a pit, if any does. Plain dirt has no entry, so it gives an empty result. A soil from a
     * datapack wins over one of this mod's own with the same blocks. Over lit stones, soils that need no fire don't count, and
     * over cold ones only those do.
     */
    public static Optional<ResourceKey<Soil>> around(Level level, BlockPos pit, BlockState cover, boolean lit) {
        List<BlockState> slots = new ArrayList<>(5);
        slots.add(cover);
        for (Direction side : Direction.Plane.HORIZONTAL) {
            BlockPos wall = pit.relative(side);
            // Another buried pit is as good as the ground it is covered with.
            slots.add(level.getBlockEntity(wall) instanceof CookingPitBlockEntity next && !next.cover().isAir()
                    ? next.cover() : level.getBlockState(wall));
        }
        return level.registryAccess().registryOrThrow(REGISTRY).holders()
                .filter(soil -> soil.value().needsNoFire() != lit)
                .filter(soil -> slots.stream().filter(slot -> slot.is(soil.value().blocks())).count() >= REQUIRED_SLOTS)
                .min(Comparator.comparing(soil -> soil.key().location().getNamespace().equals(BuriedDelight.MOD_ID)))
                .map(Holder.Reference::key);
    }

    public static Optional<Soil> get(Level level, ResourceKey<Soil> key) {
        return level.registryAccess().registryOrThrow(REGISTRY).getOptional(key);
    }

    public static MutableComponent name(ResourceKey<Soil> key) {
        return Component.translatable(descriptionId(key));
    }

    public static MutableComponent bonus(ResourceKey<Soil> key) {
        return Component.translatable(descriptionId(key) + ".bonus");
    }

    private static String descriptionId(ResourceKey<Soil> key) {
        return Util.makeDescriptionId("soil", key.location());
    }

    /** Marks a dish as cooked in this soil and applies the bonuses that live on the stack itself. */
    public void season(ResourceKey<Soil> key, ItemStack dish) {
        dish.setCount(Math.min(dish.getCount() + this.extraServings, dish.getMaxStackSize()));
        SoilFood.mark(dish, key, this.eatTimeMultiplier);
    }
}
