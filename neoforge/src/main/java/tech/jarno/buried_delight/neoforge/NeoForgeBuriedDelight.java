package tech.jarno.buried_delight.neoforge;

import net.minecraft.core.Registry;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.registries.RegisterEvent;
import tech.jarno.buried_delight.BuriedDelight;
import tech.jarno.buried_delight.ModContent;
import tech.jarno.buried_delight.soil.SoilFood;

@Mod(BuriedDelight.MOD_ID)
public final class NeoForgeBuriedDelight {
    public NeoForgeBuriedDelight(IEventBus modBus) {
        modBus.addListener((RegisterEvent event) -> ModContent.register(event.getRegistryKey(), (id, value) -> register(event, id, value)));
        SoilRegistry.register(modBus);
        PitMining.register();

        NeoForge.EVENT_BUS.addListener((OnDatapackSyncEvent event) -> event.sendRecipes(ModContent.PIT_COOKING.get())); // For JEI
        NeoForge.EVENT_BUS.addListener((LivingEntityUseItemEvent.Finish event) -> SoilFood.finishedEating(event.getItem(), event.getEntity()));
    }

    @SuppressWarnings("unchecked")
    private static <T> void register(RegisterEvent event, Identifier id, Object value) {
        event.register((ResourceKey<? extends Registry<T>>) event.getRegistryKey(), id, () -> (T) value);
    }
}
