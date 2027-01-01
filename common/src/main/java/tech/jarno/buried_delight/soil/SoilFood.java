package tech.jarno.buried_delight.soil;

import java.util.List;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

/** Soil bonuses hook into every item, so that they work on anything a pit recipe produces, not only this mod's food. */
public final class SoilFood {
    private static final String TAG = "buried_delight";
    private static final String SOIL = "cooked_in";
    private static final String EAT_TIME = "eat_time_multiplier";

    private SoilFood() {
    }

    /**
     * The soil a dish was buried in. Kept as a key, so that removing a soil from a datapack only costs the food its bonus.
     */
    public static Optional<ResourceKey<Soil>> cookedIn(ItemStack stack) {
        CompoundTag tag = stack.getTagElement(TAG);
        return tag == null ? Optional.empty() : Optional.ofNullable(ResourceLocation.tryParse(tag.getString(SOIL)))
                .map(id -> ResourceKey.create(Soil.REGISTRY, id));
    }

    static void mark(ItemStack stack, ResourceKey<Soil> key, float eatTimeMultiplier) {
        CompoundTag tag = stack.getOrCreateTagElement(TAG);
        tag.putString(SOIL, key.location().toString());
        if (eatTimeMultiplier != 1.0F) {
            tag.putFloat(EAT_TIME, eatTimeMultiplier);
        }
    }

    /** Called with the time any item takes to use. */
    public static int useDuration(ItemStack stack, int duration) {
        CompoundTag tag = stack.getTagElement(TAG);
        return tag == null || !tag.contains(EAT_TIME) || !stack.isEdible() ? duration : Math.max(1, Math.round(duration * tag.getFloat(EAT_TIME)));
    }

    /** Called when something is eaten, with the stack as it was before the bite. */
    public static void finishedEating(ItemStack eaten, LivingEntity eater) {
        if (!eater.level().isClientSide) {
            cookedIn(eaten).flatMap(key -> Soil.get(eater.level(), key)).ifPresent(soil -> giveBonus(soil, eater));
        }
    }

    private static void giveBonus(Soil soil, LivingEntity eater) {
        if (soil.clearsHarmfulEffect()) {
            List<MobEffect> harmful = eater.getActiveEffects().stream()
                    .map(MobEffectInstance::getEffect)
                    .filter(effect -> effect.getCategory() == MobEffectCategory.HARMFUL)
                    .toList();
            Util.getRandomSafe(harmful, eater.getRandom()).ifPresent(eater::removeEffect);
        }
        soil.effects().forEach(effect -> eater.addEffect(effect.create()));
    }

    /** Called with the finished tooltip of every item. */
    public static void addTooltip(ItemStack stack, List<Component> tooltip) {
        cookedIn(stack).ifPresent(key -> tooltip.add(Math.min(1, tooltip.size()),
                Component.translatable("tooltip.buried_delight.cooked_in", Soil.name(key), Soil.bonus(key)).withStyle(ChatFormatting.GREEN)));
    }
}
