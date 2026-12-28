package tech.jarno.buried_delight.block;

import java.util.Optional;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.sounds.BlockSoundSet;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockState;

/** The parts of the cooking pit block that differ between Minecraft versions. */
abstract class PitBlockBase extends BaseEntityBlock {
    PitBlockBase(Properties properties) {
        super(properties);
    }

    /** A buried pit sounds like the ground. */
    @Override
    protected Optional<ResourceKey<BlockSoundSet>> getSounds(BlockState state) {
        return state.getValue(CookingPitBlock.STAGE).isBuried() ? Optional.of(BlockSoundSets.GRAVEL) : super.getSounds(state);
    }
}
