package tech.jarno.buried_delight.soil;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.Util;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import tech.jarno.buried_delight.ModContent;

/** Soil bonuses hook into every item, so that they work on anything a pit recipe produces, not only this mod's food. */
public final class SoilFood {
    private SoilFood() {
    }

    /** Called when something is eaten, with the stack as it was before the bite. */
    public static void finishedEating(ItemStack eaten, LivingEntity eater) {
        ResourceKey<Soil> key = eaten.get(ModContent.COOKED_IN.get());
        if (key != null && !eater.level().isClientSide()) {
            Soil.get(eater.level(), key).ifPresent(soil -> giveBonus(soil, eater));
        }
    }

    private static void giveBonus(Soil soil, LivingEntity eater) {
        if (soil.clearsHarmfulEffect()) {
            List<Holder<MobEffect>> harmful = eater.getActiveEffects().stream()
                    .map(MobEffectInstance::getEffect)
                    .filter(effect -> effect.value().getCategory() == MobEffectCategory.HARMFUL)
                    .toList();
            Util.getRandomSafe(harmful, eater.getRandom()).ifPresent(eater::removeEffect);
        }
        soil.effects().forEach(effect -> eater.addEffect(effect.create()));
    }

    /** Called with the finished tooltip of every item. */
    public static void addTooltip(ItemStack stack, List<Component> tooltip) {
        ResourceKey<Soil> key = stack.get(ModContent.COOKED_IN.get());
        if (key != null) {
            tooltip.add(Math.min(1, tooltip.size()), Component.translatable("tooltip.buried_delight.cooked_in", Soil.name(key), Soil.bonus(key))
                    .withStyle(ChatFormatting.GREEN));
        }
    }
}
