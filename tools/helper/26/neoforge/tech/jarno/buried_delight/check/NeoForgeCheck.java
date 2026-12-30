package tech.jarno.buried_delight.check;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.registries.RegisterEvent;
import tech.jarno.buried_delight.gametest.CookingPitTests;

@Mod("buried_delight_gametest")
public final class NeoForgeCheck {
    public NeoForgeCheck(IEventBus modBus) {
        modBus.addListener((RegisterEvent event) -> event.register(Registries.TEST_FUNCTION, registry ->
                CookingPitTests.TESTS.forEach(test ->
                        registry.register(Identifier.fromNamespaceAndPath("buried_delight", test.name()), test.function()))));
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post event) -> ServerCheck.tick(event.getServer()));
    }
}
