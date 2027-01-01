package tech.jarno.buried_delight.neoforge;

import java.lang.reflect.Method;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.ICancellableEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;
import tech.jarno.buried_delight.block.CookingPitBlock;

/**
 * Mining a buried pit digs it up instead. One jar covers Minecraft 26.1 to 26.1.2, and NeoForge moved the event for
 * breaking blocks to a class of its own in between, so this looks up whichever of the two there is.
 */
final class PitMining {
    private static final String NEW_EVENT = "net.neoforged.neoforge.event.level.block.BreakBlockEvent";
    private static final String OLD_EVENT = "net.neoforged.neoforge.event.level.BlockEvent$BreakEvent";

    private PitMining() {
    }

    static void register() {
        try {
            Class<? extends BlockEvent> type = eventType();
            Method getPlayer = type.getMethod("getPlayer");
            // Last, so that a mod that protects the land can say no before the pit is dug up.
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, type, event -> onBreak(event, getPlayer));
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("This version of NeoForge has no event for breaking blocks", e);
        }
    }

    private static Class<? extends BlockEvent> eventType() throws ClassNotFoundException {
        try {
            return Class.forName(NEW_EVENT).asSubclass(BlockEvent.class);
        } catch (ClassNotFoundException e) {
            return Class.forName(OLD_EVENT).asSubclass(BlockEvent.class);
        }
    }

    private static void onBreak(BlockEvent event, Method getPlayer) {
        try {
            Player player = (Player) getPlayer.invoke(event);
            if (CookingPitBlock.digInsteadOfBreaking(event.getLevel(), event.getPos(), event.getState(), player)) {
                ((ICancellableEvent) event).setCanceled(true);
            }
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }
}
