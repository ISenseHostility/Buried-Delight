package tech.jarno.buried_delight.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import tech.jarno.buried_delight.block.CookingPitBlock;
import tech.jarno.buried_delight.block.CookingPitBlockEntity;

/** Draws the food lying in an open pit, or the cover block of a buried one. */
public class CookingPitRenderer implements BlockEntityRenderer<CookingPitBlockEntity, CookingPitRenderer.State> {
    private static final float STONES_TOP = 4.6F / 16.0F;
    private static final float LEAVES_TOP = 5.6F / 16.0F;

    private final ItemModelResolver items;

    public CookingPitRenderer(BlockEntityRendererProvider.Context context) {
        this.items = context.itemModelResolver();
    }

    public static class State extends BlockEntityRenderState {
        private final List<ItemStackRenderState> food = new ArrayList<>();
        private float height;
        private CoverRenderState cover;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(CookingPitBlockEntity pit, State state, float partialTicks, Vec3 camera,
                                   ModelFeatureRenderer.CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(pit, state, partialTicks, camera, breakProgress);
        state.food.clear();
        state.cover = null;
        switch (pit.getBlockState().getValue(CookingPitBlock.STAGE)) {
            case COLD, HOT -> extractFood(pit, state, pit.ingredients(), STONES_TOP);
            case SERVED -> extractFood(pit, state, servings(pit.dish()), LEAVES_TOP);
            case COOKING, READY, BURNT -> {
                if (pit.getLevel() instanceof ClientLevel level && !pit.cover().isAir()) {
                    state.cover = new CoverRenderState(level, pit.getBlockPos(), pit.cover());
                }
            }
            default -> {
            }
        }
    }

    private void extractFood(CookingPitBlockEntity pit, State state, List<ItemStack> stacks, float height) {
        state.height = height;
        for (int i = 0; i < stacks.size(); i++) {
            ItemStackRenderState item = new ItemStackRenderState();
            this.items.updateForTopItem(item, stacks.get(i), ItemDisplayContext.FIXED, pit.getLevel(), null, i);
            state.food.add(item);
        }
    }

    private static List<ItemStack> servings(ItemStack dish) {
        ItemStack one = dish.copyWithCount(1);
        return Collections.nCopies(Math.min(dish.getCount(), CookingPitBlockEntity.MAX_INGREDIENTS), one);
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        if (state.cover != null) {
            CoverRendering.submit(collector, pose, state.cover);
        }
        int count = state.food.size();
        float radius = count == 1 ? 0.0F : 0.2F + count * 0.01F;
        for (int i = 0; i < count; i++) {
            pose.pushPose();
            // Each item sits slightly higher than the last so overlapping sprites do not flicker.
            pose.translate(0.5F, state.height + i * 0.004F, 0.5F);
            pose.last().rotate(Axis.YP.rotationDegrees(360.0F * i / count));
            pose.translate(0.0F, 0.0F, radius);
            pose.last().rotate(Axis.XP.rotationDegrees(90.0F));
            pose.scale(0.42F, 0.42F, 0.42F);
            state.food.get(i).submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
            pose.popPose();
        }
    }

    @Override
    public int getViewDistance() {
        return 256; // Otherwise a distant buried pit would show up as a hole in the ground.
    }
}
