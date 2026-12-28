package tech.jarno.buried_delight.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.block.MovingBlockRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The cover of a buried pit, drawn like a block that a piston moves. Unlike those it remembers the blocks around it, so
 * tint, light and shading match the ground.
 */
class CoverRenderState extends MovingBlockRenderState {
    private final BlockState[] around = new BlockState[27];

    CoverRenderState(ClientLevel level, BlockPos pos, BlockState cover) {
        this.randomSeedPos = pos;
        this.blockPos = pos;
        this.blockState = cover;
        this.biome = level.getBiome(pos);
        this.cardinalLighting = level.cardinalLighting();
        this.lightEngine = level.getLightEngine();
        for (int i = 0; i < this.around.length; i++) {
            this.around[i] = level.getBlockState(pos.offset(i % 3 - 1, i / 3 % 3 - 1, i / 9 - 1));
        }
    }

    @Override
    public BlockState getBlockState(BlockPos pos) {
        int x = pos.getX() - this.blockPos.getX() + 1;
        int y = pos.getY() - this.blockPos.getY() + 1;
        int z = pos.getZ() - this.blockPos.getZ() + 1;
        boolean near = x >= 0 && x < 3 && y >= 0 && y < 3 && z >= 0 && z < 3;
        return near && !pos.equals(this.blockPos) ? this.around[x + y * 3 + z * 9] : super.getBlockState(pos);
    }
}
