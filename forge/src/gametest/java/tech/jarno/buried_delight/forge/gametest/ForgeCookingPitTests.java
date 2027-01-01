package tech.jarno.buried_delight.forge.gametest;

import net.minecraft.core.registries.Registries;
import net.minecraftforge.common.util.Result;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.RegisterEvent;
import tech.jarno.buried_delight.BuriedDelight;
import tech.jarno.buried_delight.gametest.CookingPitTests;

/** A test-only mod that registers the shared game tests on Forge. Only part of the gametest source set, so never shipped. */
@Mod(ForgeCookingPitTests.MOD_ID)
public final class ForgeCookingPitTests {
    public static final String MOD_ID = "buried_delight_gametest";

    public ForgeCookingPitTests(FMLJavaModLoadingContext context) {
        RegisterEvent.getBus(context.getModBusGroup()).addListener(event -> event.register(Registries.TEST_FUNCTION, registry ->
                CookingPitTests.TESTS.forEach(test -> registry.register(BuriedDelight.id(test.name()), test.function()))));
        BlockEvent.BreakEvent.BUS.addListener((BlockEvent.BreakEvent event) -> {
            if (CookingPitTests.isProtected(event.getPos())) {
                event.setResult(Result.DENY);
            }
            return false;
        });
    }
}
