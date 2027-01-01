package tech.jarno.buried_delight.fabric.gametest;

import java.util.Collection;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.world.level.block.Rotation;
import tech.jarno.buried_delight.gametest.CookingPitTests;

/** Registers the shared game tests on Fabric. Only part of the gametest source set, so never shipped. */
public final class FabricCookingPitTests {
    @GameTestGenerator
    public Collection<TestFunction> tests() {
        // Once every mod is there, so that this is the last one in line
        ServerLifecycleEvents.SERVER_STARTING.register(server ->
                PlayerBlockBreakEvents.BEFORE.register((level, player, pos, state, blockEntity) -> !CookingPitTests.isProtected(pos)));
        return CookingPitTests.TESTS.stream().map(test -> new TestFunction("defaultBatch", "buried_delight." + test.name(),
                CookingPitTests.STRUCTURE, Rotation.NONE, test.maxTicks(), 0L, true, test.function())).toList();
    }
}
