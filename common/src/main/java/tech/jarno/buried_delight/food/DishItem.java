package tech.jarno.buried_delight.food;

import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffectUtil;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/** A proper meal, with an effect that the tooltip shows. */
public class DishItem extends Item {
    private final MealEffect effect;
    private final int duration;

    public DishItem(Properties properties, MealEffect effect, int duration) {
        super(properties);
        this.effect = effect;
        this.duration = duration;
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity eater) {
        if (!level.isClientSide) {
            eater.addEffect(this.effect.create(this.duration));
        }
        return super.finishUsingItem(stack, level, eater);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        MobEffectInstance instance = this.effect.create(this.duration);
        tooltip.add(Component.translatable("potion.withDuration", Component.translatable(instance.getDescriptionId()),
                MobEffectUtil.formatDuration(instance, 1.0F, context.tickRate())).withStyle(instance.getEffect().value().getCategory().getTooltipFormatting()));
    }
}
