package tech.jarno.buried_delight.check;

import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import tech.jarno.buried_delight.gametest.CookingPitTests;

@Mod("buried_delight_gametest")
public final class NeoForgeCheck {
    public NeoForgeCheck() {
        NeoForge.EVENT_BUS.addListener((BlockEvent.BreakEvent event) -> {
            if (CookingPitTests.isProtected(event.getPos())) {
                event.setCanceled(true);
            }
        });
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post event) -> ServerCheck.tick(event.getServer()));
    }
}
