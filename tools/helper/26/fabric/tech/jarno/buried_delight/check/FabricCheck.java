package tech.jarno.buried_delight.check;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import tech.jarno.buried_delight.gametest.CookingPitTests;

public final class FabricCheck implements ModInitializer {
    @Override
    public void onInitialize() {
        CookingPitTests.TESTS.forEach(test -> Registry.register(BuiltInRegistries.TEST_FUNCTION,
                Identifier.fromNamespaceAndPath("buried_delight", test.name()), test.function()));
        ServerTickEvents.END_SERVER_TICK.register(ServerCheck::tick);
    }
}
