package tech.jarno.buried_delight.neoforge;

import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;
import tech.jarno.buried_delight.block.CookingPitBlock;

/** Mining a buried pit digs it up instead. */
final class PitMining {
    private PitMining() {
    }

    static void register() {
        // Last, so that a mod that protects the land can say no before the pit is dug up.
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, (BreakBlockEvent event) -> {
            if (CookingPitBlock.digInsteadOfBreaking(event.getLevel(), event.getPos(), event.getState(), event.getPlayer())) {
                event.setCanceled(true);
            }
        });
    }
}
