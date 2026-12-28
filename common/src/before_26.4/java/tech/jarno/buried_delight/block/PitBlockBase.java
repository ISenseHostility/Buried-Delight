package tech.jarno.buried_delight.block;

import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;

/** The parts of the cooking pit block that differ between Minecraft versions. */
abstract class PitBlockBase extends BaseEntityBlock {
    PitBlockBase(Properties properties) {
        super(properties);
    }

    /** A buried pit sounds like the ground. */
    @Override
    protected SoundType getSoundType(BlockState state) {
        return state.getValue(CookingPitBlock.STAGE).isBuried() ? SoundType.GRAVEL : super.getSoundType(state);
    }
}
