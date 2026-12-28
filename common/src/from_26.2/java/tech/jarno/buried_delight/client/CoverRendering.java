package tech.jarno.buried_delight.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.MovingBlockRenderState;

/** Draws the block that covers a pit. */
final class CoverRendering {
    private CoverRendering() {
    }

    static void submit(SubmitNodeCollector collector, PoseStack pose, MovingBlockRenderState cover) {
        collector.submitMovingBlock(pose, cover, 0);
    }
}
