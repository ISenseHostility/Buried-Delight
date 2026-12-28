package dev.burieddelight.soil;

import dev.burieddelight.BuriedDelight;
import dev.burieddelight.ModContent;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/** Soil bonuses are applied through events so that they work on any item a pit recipe produces, not only ours. */
@EventBusSubscriber(modid = BuriedDelight.MOD_ID)
public final class SoilFoodEvents {
    private SoilFoodEvents() {
    }

    @SubscribeEvent
    static void onFinishEating(LivingEntityUseItemEvent.Finish event) {
        LivingEntity eater = event.getEntity();
        ResourceKey<Soil> key = event.getItem().get(ModContent.COOKED_IN);
        if (key == null || eater.level().isClientSide) {
            return;
        }
        if (Soil.get(eater.level(), key).filter(Soil::clearsHarmfulEffect).isEmpty()) {
            return;
        }
        List<Holder<MobEffect>> harmful = eater.getActiveEffects().stream()
                .map(MobEffectInstance::getEffect)
                .filter(effect -> effect.value().getCategory() == MobEffectCategory.HARMFUL)
                .toList();
        Util.getRandomSafe(harmful, eater.getRandom()).ifPresent(eater::removeEffect);
    }

    @SubscribeEvent
    static void onTooltip(ItemTooltipEvent event) {
        ResourceKey<Soil> key = event.getItemStack().get(ModContent.COOKED_IN);
        if (key != null) {
            event.getToolTip().add(1, Component.translatable("tooltip.buried_delight.cooked_in", Soil.name(key), Soil.bonus(key))
                    .withStyle(ChatFormatting.GREEN));
        }
    }
}
