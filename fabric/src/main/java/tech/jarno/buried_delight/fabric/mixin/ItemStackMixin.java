package tech.jarno.buried_delight.fabric.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import tech.jarno.buried_delight.soil.SoilFood;

/** Fabric has no events for eating. */
@Mixin(ItemStack.class)
public abstract class ItemStackMixin {
    @WrapMethod(method = "finishUsingItem")
    private ItemStack buried_delight$afterEating(Level level, LivingEntity eater, Operation<ItemStack> original) {
        ItemStack eaten = ((ItemStack) (Object) this).copy();
        ItemStack left = original.call(level, eater);
        SoilFood.finishedEating(eaten, eater);
        return left;
    }

    @ModifyReturnValue(method = "getUseDuration", at = @At("RETURN"))
    private int buried_delight$eatingTime(int duration) {
        return SoilFood.useDuration((ItemStack) (Object) this, duration);
    }
}
