package tech.jarno.buried_delight.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.Collections;
import java.util.List;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import tech.jarno.buried_delight.block.CookingPitBlock;
import tech.jarno.buried_delight.block.CookingPitBlockEntity;

/** Draws the food lying in an open pit, or the cover block of a buried one. */
public class CookingPitRenderer implements BlockEntityRenderer<CookingPitBlockEntity> {
    private static final float STONES_TOP = 4.6F / 16.0F;
    private static final float LEAVES_TOP = 5.6F / 16.0F;

    private final BlockRenderDispatcher blocks;
    private final ItemRenderer items;

    public CookingPitRenderer(BlockEntityRendererProvider.Context context) {
        this.blocks = context.getBlockRenderDispatcher();
        this.items = context.getItemRenderer();
    }

    @Override
    public void render(CookingPitBlockEntity pit, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        switch (pit.getBlockState().getValue(CookingPitBlock.STAGE)) {
            case COLD, HOT -> renderRing(pit, pit.ingredients(), STONES_TOP, pose, buffers, light);
            case SERVED -> renderRing(pit, servings(pit.dish()), LEAVES_TOP, pose, buffers, light);
            case COOKING, READY, BURNT -> renderCover(pit, pose, buffers);
            default -> {
            }
        }
    }

    private static List<ItemStack> servings(ItemStack dish) {
        ItemStack one = dish.copyWithCount(1);
        return Collections.nCopies(Math.min(dish.getCount(), CookingPitBlockEntity.MAX_INGREDIENTS), one);
    }

    private void renderRing(CookingPitBlockEntity pit, List<ItemStack> stacks, float height, PoseStack pose, MultiBufferSource buffers, int light) {
        int count = stacks.size();
        float radius = count == 1 ? 0.0F : 0.2F + count * 0.01F;
        for (int i = 0; i < count; i++) {
            pose.pushPose();
            // Each item sits slightly higher than the last so overlapping sprites do not flicker.
            pose.translate(0.5F, height + i * 0.004F, 0.5F);
            pose.mulPose(Axis.YP.rotationDegrees(360.0F * i / count));
            pose.translate(0.0F, 0.0F, radius);
            pose.mulPose(Axis.XP.rotationDegrees(90.0F));
            pose.scale(0.42F, 0.42F, 0.42F);
            this.items.renderStatic(stacks.get(i), ItemDisplayContext.FIXED, light, OverlayTexture.NO_OVERLAY, pose, buffers, pit.getLevel(), i);
            pose.popPose();
        }
    }

    private void renderCover(CookingPitBlockEntity pit, PoseStack pose, MultiBufferSource buffers) {
        Level level = pit.getLevel();
        BlockState cover = pit.cover();
        if (level == null || cover.isAir()) {
            return;
        }
        // Tesselated in place, the way chunks do it, so tint, light and shading match the ground around it.
        this.blocks.renderBatched(cover, pit.getBlockPos(), level, pose,
                buffers.getBuffer(ItemBlockRenderTypes.getMovingBlockRenderType(cover)), true, RandomSource.create());
    }

    @Override
    public int getViewDistance() {
        return 256; // Otherwise a distant buried pit would show up as a hole in the ground.
    }
}
