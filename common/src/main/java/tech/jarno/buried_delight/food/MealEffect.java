package tech.jarno.buried_delight.food;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import tech.jarno.buried_delight.BuriedDelight;

/** What a meal does for you: one of Farmer's Delight's two meal effects, or a vanilla stand-in without that mod. */
public enum MealEffect {
    NOURISHMENT("nourishment", MobEffects.ABSORPTION, 1),
    /** Regeneration heals much faster than Comfort, so it lasts a twelfth of the time. */
    COMFORT("comfort", MobEffects.REGENERATION, 12);

    private final ResourceLocation id;
    private final MobEffect standIn;
    private final int standInDivisor;

    MealEffect(String name, MobEffect standIn, int standInDivisor) {
        this.id = new ResourceLocation(BuriedDelight.FARMERS_DELIGHT, name);
        this.standIn = standIn;
        this.standInDivisor = standInDivisor;
    }

    public MobEffectInstance create(int duration) {
        return BuiltInRegistries.MOB_EFFECT.getOptional(this.id)
                .map(effect -> new MobEffectInstance(effect, duration))
                .orElseGet(() -> new MobEffectInstance(this.standIn, duration / this.standInDivisor));
    }
}
