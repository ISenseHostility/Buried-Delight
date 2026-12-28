package tech.jarno.buried_delight.fabric.gametest;

import net.fabricmc.api.ModInitializer;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import tech.jarno.buried_delight.BuriedDelight;
import tech.jarno.buried_delight.gametest.CookingPitTests;

/** Registers the shared game tests on Fabric. Only part of the gametest source set, so never shipped. */
public final class FabricCookingPitTests implements ModInitializer {
    @Override
    public void onInitialize() {
        CookingPitTests.TESTS.forEach(test -> Registry.register(BuiltInRegistries.TEST_FUNCTION, BuriedDelight.id(test.name()), test.function()));
    }
}
