package tech.jarno.buried_delight.check;

import com.mojang.authlib.GameProfile;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestRunner;
import net.minecraft.gametest.framework.GameTestTicker;
import net.minecraft.gizmos.GizmoCollector;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** The parts of the check that differ between Minecraft versions: 26.x. */
final class Game {
    private static int lastTick = Integer.MIN_VALUE;
    private static boolean sprinting;

    private Game() {
    }

    /** Skips the waiting. */
    static void sprint(MinecraftServer server, boolean sprint) {
        if (sprint != sprinting) {
            sprinting = sprint;
            server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), sprint ? "tick sprint 1000000" : "tick sprint stop");
        }
    }

    static List<GameTestInfo> startTests(MinecraftServer server, ServerLevel level) {
        Gizmos.withCollector(GizmoCollector.NOOP); // Like the game test server: the mock players draw their outline
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack(),
                "execute positioned 0 -59 0 run test run buried_delight:*");
        try {
            Field field = GameTestTicker.class.getDeclaredField("runner");
            field.setAccessible(true);
            return List.copyOf(((GameTestRunner) field.get(GameTestTicker.SINGLETON)).getTestInfos());
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Forge and NeoForge only tick the tests on game test servers. The tests count these ticks, so never do it twice. */
    static void tickTests(List<GameTestInfo> tests) {
        if (ticks(tests) == lastTick) {
            GameTestTicker.SINGLETON.tick();
        }
        lastTick = ticks(tests);
    }

    private static int ticks(List<GameTestInfo> tests) {
        try {
            Method getTick = GameTestInfo.class.getDeclaredMethod("getTick"); // Not public on 26.1
            getTick.setAccessible(true);
            int sum = 0;
            for (GameTestInfo test : tests) {
                sum += test.isDone() ? 0 : (int) getTick.invoke(test);
            }
            return sum;
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    /** From 26.x on, the tests wait for their chunks by themselves. */
    static boolean isTicking(ServerLevel level, BlockPos pos) {
        return true;
    }

    static String name(GameTestInfo test) {
        return test.id().getPath();
    }

    static Player player(ServerLevel level) {
        return new Player(level, new GameProfile(UUID.randomUUID(), "check-player")) {
            @Override
            public GameType gameMode() {
                return GameType.SURVIVAL;
            }

            @Override
            public boolean isClientAuthoritative() {
                return false;
            }
        };
    }

    static void click(BlockState state, ServerLevel level, Player player, BlockHitResult hit) {
        InteractionResult result = state.useItemOn(player.getMainHandItem(), level, player, InteractionHand.MAIN_HAND, hit);
        if (result instanceof InteractionResult.TryEmptyHandInteraction) {
            state.useWithoutItem(level, player, hit);
        }
    }

    static Block block(String name) {
        return BuiltInRegistries.BLOCK.getValue(Identifier.parse(name));
    }

    static Item item(String name) {
        return BuiltInRegistries.ITEM.getValue(Identifier.parse(name));
    }

    static CompoundTag save(BlockEntity entity) {
        return entity.saveWithoutMetadata(entity.getLevel().registryAccess());
    }

    static CompoundTag compound(CompoundTag tag, String key) {
        return tag.getCompoundOrEmpty(key);
    }

    static String string(CompoundTag tag, String key, String otherwise) {
        return tag.getStringOr(key, otherwise);
    }

    static int integer(CompoundTag tag, String key) {
        return tag.getIntOr(key, -1);
    }

    static int count(CompoundTag stack) {
        return stack.getIntOr("count", 1);
    }

    static String cookedIn(ItemStack stack) {
        return String.valueOf(stack.get(BuiltInRegistries.DATA_COMPONENT_TYPE.getValue(Identifier.parse("buried_delight:cooked_in"))));
    }
}
