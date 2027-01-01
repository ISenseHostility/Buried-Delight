package tech.jarno.buried_delight.neoforge.gametest;

import java.util.List;
import net.minecraft.core.registries.Registries;
import net.neoforged.bus.api.ICancellableEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;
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
        event.register(Registries.TEST_FUNCTION, registry -> {
            CookingPitTests.TESTS.forEach(test -> registry.register(BuriedDelight.id(test.name()), test.function()));
            protectPits();
        });
    }

    /** NeoForge moved this event to a class of its own during Minecraft 26.1. */
    private static void protectPits() {
        for (String name : List.of("net.neoforged.neoforge.event.level.block.BreakBlockEvent", "net.neoforged.neoforge.event.level.BlockEvent$BreakEvent")) {
            try {
                NeoForge.EVENT_BUS.addListener(Class.forName(name).asSubclass(BlockEvent.class), event -> {
                    if (CookingPitTests.isProtected(event.getPos())) {
                        ((ICancellableEvent) event).setCanceled(true);
                    }
                });
                return;
            } catch (ClassNotFoundException e) {
                // Then it is the other one
            }
        }
        throw new IllegalStateException("This version of NeoForge has no event for breaking blocks");
    }
}
