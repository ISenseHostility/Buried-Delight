package tech.jarno.buried_delight.fabric.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import tech.jarno.buried_delight.soil.SoilFood;

/** Fabric has no event for finishing a meal. */
@Mixin(ItemStack.class)
public abstract class ItemStackMixin {
    @WrapMethod(method = "finishUsingItem")
    private ItemStack buried_delight$afterEating(Level level, LivingEntity eater, Operation<ItemStack> original) {
        ItemStack eaten = ((ItemStack) (Object) this).copy();
        ItemStack left = original.call(level, eater);
        SoilFood.finishedEating(eaten, eater);
        return left;
    }
}
