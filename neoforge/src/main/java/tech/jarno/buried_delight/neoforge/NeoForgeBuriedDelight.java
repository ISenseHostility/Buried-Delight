package tech.jarno.buried_delight.neoforge;

import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.registries.DataPackRegistryEvent;
import net.neoforged.neoforge.registries.RegisterEvent;
import tech.jarno.buried_delight.BuriedDelight;
import tech.jarno.buried_delight.ModContent;
import tech.jarno.buried_delight.block.CookingPitBlock;
import tech.jarno.buried_delight.soil.Soil;
import tech.jarno.buried_delight.soil.SoilFood;

@Mod(BuriedDelight.MOD_ID)
public final class NeoForgeBuriedDelight {
    public NeoForgeBuriedDelight(IEventBus modBus) {
        modBus.addListener((RegisterEvent event) -> ModContent.register(event.getRegistryKey(), (id, value) -> register(event, id, value)));
        modBus.addListener((DataPackRegistryEvent.NewRegistry event) -> event.dataPackRegistry(Soil.REGISTRY, Soil.CODEC, Soil.CODEC));

        NeoForge.EVENT_BUS.addListener((LivingEntityUseItemEvent.Finish event) -> SoilFood.finishedEating(event.getItem(), event.getEntity()));
        // Last, so that a mod that protects the land can say no before the pit is dug up.
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, (BlockEvent.BreakEvent event) -> {
            if (CookingPitBlock.digInsteadOfBreaking(event.getLevel(), event.getPos(), event.getState(), event.getPlayer())) {
                event.setCanceled(true);
            }
        });
    }

    @SuppressWarnings("unchecked")
    private static <T> void register(RegisterEvent event, ResourceLocation id, Object value) {
        event.register((ResourceKey<? extends Registry<T>>) event.getRegistryKey(), id, () -> (T) value);
    }
}
