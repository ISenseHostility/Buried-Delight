package tech.jarno.buried_delight.fabric.gametest;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import tech.jarno.buried_delight.BuriedDelight;
import tech.jarno.buried_delight.gametest.CookingPitTests;

/** Registers the shared game tests on Fabric. Only part of the gametest source set, so never shipped. */
public final class FabricCookingPitTests implements ModInitializer {
    @Override
    public void onInitialize() {
        // Once every mod is there, so that this is the last one in line
        ServerLifecycleEvents.SERVER_STARTING.register(server ->
                PlayerBlockBreakEvents.BEFORE.register((level, player, pos, state, blockEntity) -> !CookingPitTests.isProtected(pos)));
        CookingPitTests.TESTS.forEach(test -> Registry.register(BuiltInRegistries.TEST_FUNCTION, BuriedDelight.id(test.name()), test.function()));
    }
}
