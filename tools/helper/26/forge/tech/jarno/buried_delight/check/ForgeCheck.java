package tech.jarno.buried_delight.check;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraftforge.common.util.Result;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.RegisterEvent;
import tech.jarno.buried_delight.gametest.CookingPitTests;

@Mod("buried_delight_gametest")
public final class ForgeCheck {
    public ForgeCheck(FMLJavaModLoadingContext context) {
        RegisterEvent.getBus(context.getModBusGroup()).addListener(event -> event.register(Registries.TEST_FUNCTION, registry ->
                CookingPitTests.TESTS.forEach(test ->
                        registry.register(Identifier.fromNamespaceAndPath("buried_delight", test.name()), test.function()))));
        BlockEvent.BreakEvent.BUS.addListener((BlockEvent.BreakEvent event) -> {
            if (CookingPitTests.isProtected(event.getPos())) {
                event.setResult(Result.DENY);
            }
            return false;
        });
        TickEvent.ServerTickEvent.Post.BUS.addListener(event -> ServerCheck.tick(event.server()));
    }
}
