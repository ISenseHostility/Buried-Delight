package tech.jarno.buried_delight.forge;

import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.ComposterBlock;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.living.LivingEntityUseItemEvent;
import net.minecraftforge.event.furnace.FurnaceFuelBurnTimeEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.registries.DataPackRegistryEvent;
import net.minecraftforge.registries.RegisterEvent;
import tech.jarno.buried_delight.BuriedDelight;
import tech.jarno.buried_delight.ModContent;
import tech.jarno.buried_delight.block.CookingPitBlock;
import tech.jarno.buried_delight.forge.client.ForgeBuriedDelightClient;
import tech.jarno.buried_delight.soil.Soil;
import tech.jarno.buried_delight.soil.SoilFood;

@Mod(BuriedDelight.MOD_ID)
public final class ForgeBuriedDelight {
    public ForgeBuriedDelight() {
        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();
        modBus.addListener((RegisterEvent event) -> ModContent.register(event.getRegistryKey(), (id, value) -> register(event, id, value)));
        modBus.addListener((DataPackRegistryEvent.NewRegistry event) -> event.dataPackRegistry(Soil.REGISTRY, Soil.CODEC, Soil.NETWORK_CODEC));
        modBus.addListener((FMLCommonSetupEvent event) -> event.enqueueWork(() ->
                ComposterBlock.COMPOSTABLES.put(ModContent.CHARRED_LEFTOVERS.get(), ModContent.CHARRED_LEFTOVERS_COMPOST_CHANCE)));

        MinecraftForge.EVENT_BUS.addListener((LivingEntityUseItemEvent.Finish event) -> SoilFood.finishedEating(event.getItem(), event.getEntity()));
        MinecraftForge.EVENT_BUS.addListener((LivingEntityUseItemEvent.Start event) ->
                event.setDuration(SoilFood.useDuration(event.getItem(), event.getDuration())));
        // Last, so that a mod that protects the land can say no before the pit is dug up.
        MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST, (BlockEvent.BreakEvent event) -> {
            if (CookingPitBlock.digInsteadOfBreaking(event.getLevel(), event.getPos(), event.getState(), event.getPlayer())) {
                event.setCanceled(true);
            }
        });
        MinecraftForge.EVENT_BUS.addListener((FurnaceFuelBurnTimeEvent event) -> {
            if (event.getItemStack().is(ModContent.CHARRED_LEFTOVERS.get())) {
                event.setBurnTime(ModContent.CHARRED_LEFTOVERS_BURN_TIME);
            }
        });
        if (FMLEnvironment.dist == Dist.CLIENT) {
            ForgeBuriedDelightClient.init(modBus);
        }
    }

    @SuppressWarnings("unchecked")
    private static <T> void register(RegisterEvent event, ResourceLocation id, Object value) {
        event.register((ResourceKey<? extends Registry<T>>) event.getRegistryKey(), id, () -> (T) value);
    }
}
