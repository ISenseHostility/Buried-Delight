package tech.jarno.buried_delight.check;

import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@Mod("buried_delight_gametest")
public final class NeoForgeCheck {
    public NeoForgeCheck() {
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post event) -> ServerCheck.tick(event.getServer()));
    }
}
