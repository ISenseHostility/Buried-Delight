package tech.jarno.buried_delight.check;

import java.util.List;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.neoforged.bus.api.ICancellableEvent;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.registries.RegisterEvent;
import tech.jarno.buried_delight.gametest.CookingPitTests;

@Mod("buried_delight_gametest")
public final class NeoForgeCheck {
    public NeoForgeCheck(IEventBus modBus) {
        modBus.addListener((RegisterEvent event) -> event.register(Registries.TEST_FUNCTION, registry ->
                CookingPitTests.TESTS.forEach(test ->
                        registry.register(Identifier.fromNamespaceAndPath("buried_delight", test.name()), test.function()))));
        protectPits();
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post event) -> ServerCheck.tick(event.getServer()));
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
