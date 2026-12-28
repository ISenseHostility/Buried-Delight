package tech.jarno.buried_delight;

import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;

/** The sounds of blocks, which come from the blocks' sound types before Minecraft 26.4. */
public final class PitSounds {
    private PitSounds() {
    }

    public static BlockBehaviour.Properties likeStone(BlockBehaviour.Properties properties) {
        return properties.sound(SoundType.STONE);
    }

    public static void playPlace(Level level, BlockPos pos, BlockState state) {
        SoundType sounds = state.getSoundType();
        play(level, pos, sounds, sounds.getPlaceSound());
    }

    public static void playBreak(Level level, BlockPos pos, BlockState state) {
        SoundType sounds = state.getSoundType();
        play(level, pos, sounds, sounds.getBreakSound());
    }

    public static void playLeaves(Level level, BlockPos pos) {
        level.playSound(null, pos, SoundEvents.AZALEA_LEAVES_PLACE, SoundSource.BLOCKS, 1.0F, 1.0F);
    }

    private static void play(Level level, BlockPos pos, SoundType sounds, SoundEvent sound) {
        level.playSound(null, pos, sound, SoundSource.BLOCKS, (sounds.getVolume() + 1.0F) / 2.0F, sounds.getPitch() * 0.8F);
    }
}
