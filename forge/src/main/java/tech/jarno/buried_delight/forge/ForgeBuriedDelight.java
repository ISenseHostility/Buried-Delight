package tech.jarno.buried_delight.forge;

import net.minecraft.core.Registry;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.util.Result;
import net.minecraftforge.event.entity.living.LivingEntityUseItemEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.listener.Priority;
import net.minecraftforge.fml.common.Mod;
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
    public ForgeBuriedDelight(FMLJavaModLoadingContext context) {
        RegisterEvent.getBus(context.getModBusGroup()).addListener(event ->
                ModContent.register(event.getRegistryKey(), (id, value) -> register(event, id, value)));
        DataPackRegistryEvent.NewRegistry.BUS.addListener(event -> event.dataPackRegistry(Soil.REGISTRY, Soil.CODEC, Soil.CODEC));
        ForgeLeftovers.register(context.getModBusGroup());

        LivingEntityUseItemEvent.Finish.BUS.addListener(event -> SoilFood.finishedEating(event.getItem(), event.getEntity()));
        // Last, so that a mod that protects the land can say no before the pit is dug up.
        BlockEvent.BreakEvent.BUS.addListener(Priority.LOWEST, (BlockEvent.BreakEvent event) -> {
            boolean dug = !event.getResult().isDenied() && CookingPitBlock.digInsteadOfBreaking(event.getLevel(), event.getPos(), event.getState(), event.getPlayer());
            if (dug) {
                event.setResult(Result.DENY); // Forge only looks at the result. Cancelling just hides the event from other mods.
            }
            return dug;
        });

        if (FMLEnvironment.dist == Dist.CLIENT) {
            ForgeBuriedDelightClient.init(context.getModBusGroup());
        }
    }

    @SuppressWarnings("unchecked")
    private static <T> void register(RegisterEvent event, Identifier id, Object value) {
        event.register((ResourceKey<? extends Registry<T>>) event.getRegistryKey(), id, () -> (T) value);
    }
}
