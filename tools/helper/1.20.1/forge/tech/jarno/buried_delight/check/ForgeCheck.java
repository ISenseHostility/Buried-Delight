package tech.jarno.buried_delight.check;

import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.fml.common.Mod;
import tech.jarno.buried_delight.gametest.CookingPitTests;

@Mod("buried_delight_gametest")
public final class ForgeCheck {
    public ForgeCheck() {
        MinecraftForge.EVENT_BUS.addListener((BlockEvent.BreakEvent event) -> {
            if (CookingPitTests.isProtected(event.getPos())) {
                event.setCanceled(true);
            }
        });
        MinecraftForge.EVENT_BUS.addListener((TickEvent.ServerTickEvent event) -> {
            if (event.phase == TickEvent.Phase.END) {
                ServerCheck.tick(event.getServer());
            }
        });
    }
}
