package tech.jarno.buried_delight.check;

import com.mojang.authlib.GameProfile;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.List;
import java.util.UUID;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestRunner;
import net.minecraft.gametest.framework.GameTestTicker;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import tech.jarno.buried_delight.gametest.CookingPitTests;

/** The parts of the check that differ between Minecraft versions: 1.20.1. */
final class Game {
    private Game() {
    }

    /**
     * Skips the waiting. This version has no command for that, but a server that is behind hurries, so this makes it think it is:
     * the fields with the time of the next tick are the ones that hold about the current time.
     */
    static void sprint(MinecraftServer server, boolean sprint) {
        if (!sprint) {
            return;
        }
        long now = Util.getMillis();
        try {
            for (Field field : MinecraftServer.class.getDeclaredFields()) {
                if (field.getType() == long.class && !Modifier.isStatic(field.getModifiers())) {
                    field.setAccessible(true);
                    if (Math.abs(field.getLong(server) - now) < 1900) {
                        field.setLong(server, now - 1000);
                    }
                }
            }
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }

    static List<GameTestInfo> startTests(MinecraftServer server, ServerLevel level) {
        List<TestFunction> tests = CookingPitTests.TESTS.stream().map(test -> new TestFunction("defaultBatch", "buried_delight." + test.name(),
                CookingPitTests.STRUCTURE, Rotation.NONE, test.maxTicks(), 0L, true, test.function())).toList();
        return List.copyOf(GameTestRunner.runTests(tests, new BlockPos(0, -59, 0), Rotation.NONE, level, GameTestTicker.SINGLETON, 8));
    }

    /** Normal servers don't tick the tests. */
    static void tickTests(List<GameTestInfo> tests) {
        GameTestTicker.SINGLETON.tick();
    }

    /** Whether a pit here would cook. That also takes the entities of the chunk, which are read from disk in the background. */
    static boolean isTicking(ServerLevel level, BlockPos pos) {
        return level.isPositionEntityTicking(pos) && level.areEntitiesLoaded(ChunkPos.asLong(pos));
    }

    static String name(GameTestInfo test) {
        return test.getTestName().replace("buried_delight.", "");
    }

    static Player player(ServerLevel level) {
        return new Player(level, BlockPos.ZERO, 0.0F, new GameProfile(UUID.randomUUID(), "check-player")) {
            @Override
            public boolean isSpectator() {
                return false;
            }

            @Override
            public boolean isCreative() {
                return false;
            }
        };
    }

    static void click(BlockState state, ServerLevel level, Player player, BlockHitResult hit) {
        state.use(level, player, InteractionHand.MAIN_HAND, hit);
    }

    static Block block(String name) {
        return BuiltInRegistries.BLOCK.get(new ResourceLocation(name));
    }

    static Item item(String name) {
        return BuiltInRegistries.ITEM.get(new ResourceLocation(name));
    }

    static CompoundTag save(BlockEntity entity) {
        return entity.saveWithoutMetadata();
    }

    static CompoundTag compound(CompoundTag tag, String key) {
        return tag.getCompound(key);
    }

    static String string(CompoundTag tag, String key, String otherwise) {
        return tag.contains(key) ? tag.getString(key) : otherwise;
    }

    static int integer(CompoundTag tag, String key) {
        return tag.contains(key) ? tag.getInt(key) : -1;
    }

    static int count(CompoundTag stack) {
        return stack.contains("Count") ? stack.getInt("Count") : 1;
    }

    static String cookedIn(ItemStack stack) {
        return String.valueOf(stack.getTag());
    }
}
