package tech.jarno.buried_delight.neoforge.gametest;

import net.minecraft.core.registries.Registries;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.registries.RegisterEvent;
import tech.jarno.buried_delight.BuriedDelight;
import tech.jarno.buried_delight.gametest.CookingPitTests;

/** Registers the shared game tests on NeoForge. Only part of the gametest source set, so never shipped. */
@EventBusSubscriber(modid = BuriedDelight.MOD_ID)
public final class NeoForgeCookingPitTests {
    private NeoForgeCookingPitTests() {
    }

    @SubscribeEvent
    public static void registerTestFunctions(RegisterEvent event) {
        event.register(Registries.TEST_FUNCTION, registry ->
                CookingPitTests.TESTS.forEach(test -> registry.register(BuriedDelight.id(test.name()), test.function())));
    }
}
