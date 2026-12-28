package tech.jarno.buried_delight;

import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.sounds.BlockSoundSet;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;

/** The sounds of blocks, which come from the blocks' sound sets (a registry) from Minecraft 26.4 on. */
public final class PitSounds {
    private PitSounds() {
    }

    public static BlockBehaviour.Properties likeStone(BlockBehaviour.Properties properties) {
        return properties.sound(BlockSoundSets.STONE);
    }

    public static void playPlace(Level level, BlockPos pos, BlockState state) {
        BlockSoundSet sounds = state.getSounds(level);
        play(level, pos, sounds, sounds.placeSound());
    }

    public static void playBreak(Level level, BlockPos pos, BlockState state) {
        BlockSoundSet sounds = state.getSounds(level);
        play(level, pos, sounds, sounds.breakSound());
    }

    public static void playLeaves(Level level, BlockPos pos) {
        SoundEvents.AZALEA_LEAVES.placeSound().ifPresent(sound -> level.playSound(null, pos, sound.value(), SoundSource.BLOCKS, 1.0F, 1.0F));
    }

    private static void play(Level level, BlockPos pos, BlockSoundSet sounds, Optional<Holder<SoundEvent>> sound) {
        sound.ifPresent(event -> level.playSound(null, pos, event.value(), SoundSource.BLOCKS, (sounds.volume() + 1.0F) / 2.0F,
                sounds.pitch() * 0.8F));
    }
}
