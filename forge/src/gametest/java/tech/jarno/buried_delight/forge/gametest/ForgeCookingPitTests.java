package tech.jarno.buried_delight.forge.gametest;

import java.util.Collection;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.world.level.block.Rotation;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegisterGameTestsEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.gametest.GameTestPrefix;
import tech.jarno.buried_delight.BuriedDelight;
import tech.jarno.buried_delight.gametest.CookingPitTests;

/** A test-only mod that registers the shared game tests on Forge. Only part of the gametest source set, so never shipped. */
@Mod(ForgeCookingPitTests.MOD_ID)
@GameTestPrefix(BuriedDelight.MOD_ID)
public final class ForgeCookingPitTests {
    public static final String MOD_ID = "buried_delight_gametest";

    public ForgeCookingPitTests(FMLJavaModLoadingContext context) {
        context.getModEventBus().addListener((RegisterGameTestsEvent event) -> event.register(ForgeCookingPitTests.class));
        MinecraftForge.EVENT_BUS.addListener((BlockEvent.BreakEvent event) -> {
            if (CookingPitTests.isProtected(event.getPos())) {
                event.setCanceled(true);
            }
        });
    }

    @GameTestGenerator
    public static Collection<TestFunction> tests() {
        return CookingPitTests.TESTS.stream().map(test -> new TestFunction("defaultBatch", "buried_delight." + test.name(),
                CookingPitTests.STRUCTURE, Rotation.NONE, test.maxTicks(), 0L, true, test.function())).toList();
    }
}
