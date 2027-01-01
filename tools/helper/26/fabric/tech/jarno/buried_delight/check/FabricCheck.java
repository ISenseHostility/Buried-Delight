package tech.jarno.buried_delight.check;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import tech.jarno.buried_delight.gametest.CookingPitTests;

public final class FabricCheck implements ModInitializer {
    @Override
    public void onInitialize() {
        CookingPitTests.TESTS.forEach(test -> Registry.register(BuiltInRegistries.TEST_FUNCTION,
                Identifier.fromNamespaceAndPath("buried_delight", test.name()), test.function()));
        // Once every mod is there, so that this is the last one in line
        ServerLifecycleEvents.SERVER_STARTING.register(server ->
                PlayerBlockBreakEvents.BEFORE.register((level, player, pos, state, blockEntity) -> !CookingPitTests.isProtected(pos)));
        ServerTickEvents.END_SERVER_TICK.register(ServerCheck::tick);
    }
}
