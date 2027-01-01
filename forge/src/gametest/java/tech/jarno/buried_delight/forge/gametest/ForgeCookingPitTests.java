package tech.jarno.buried_delight.forge.gametest;

import java.util.Collection;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.world.level.block.Rotation;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.gametest.GameTestHolder;
import tech.jarno.buried_delight.BuriedDelight;
import tech.jarno.buried_delight.gametest.CookingPitTests;

/** Registers the shared game tests on Forge. Only part of the gametest source set, so never shipped. */
@GameTestHolder(BuriedDelight.MOD_ID)
public final class ForgeCookingPitTests {
    private ForgeCookingPitTests() {
    }

    @GameTestGenerator
    public static Collection<TestFunction> tests() {
        MinecraftForge.EVENT_BUS.addListener((BlockEvent.BreakEvent event) -> {
            if (CookingPitTests.isProtected(event.getPos())) {
                event.setCanceled(true);
            }
        });
        return CookingPitTests.TESTS.stream().map(test -> new TestFunction("defaultBatch", "buried_delight." + test.name(),
                CookingPitTests.STRUCTURE, Rotation.NONE, test.maxTicks(), 0L, true, test.function())).toList();
    }
}
