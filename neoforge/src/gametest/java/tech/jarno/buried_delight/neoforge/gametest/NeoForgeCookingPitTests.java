package tech.jarno.buried_delight.neoforge.gametest;

import java.util.Collection;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.world.level.block.Rotation;
import net.neoforged.neoforge.gametest.GameTestHolder;
import tech.jarno.buried_delight.BuriedDelight;
import tech.jarno.buried_delight.gametest.CookingPitTests;

/** Registers the shared game tests on NeoForge. Only part of the gametest source set, so never shipped. */
@GameTestHolder(BuriedDelight.MOD_ID)
public final class NeoForgeCookingPitTests {
    private NeoForgeCookingPitTests() {
    }

    @GameTestGenerator
    public static Collection<TestFunction> tests() {
        return CookingPitTests.TESTS.stream().map(test -> new TestFunction("defaultBatch", "buried_delight." + test.name(),
                CookingPitTests.STRUCTURE, Rotation.NONE, test.maxTicks(), 0L, true, test.function())).toList();
    }
}
