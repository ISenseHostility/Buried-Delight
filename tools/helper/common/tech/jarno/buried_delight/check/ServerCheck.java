package tech.jarno.buried_delight.check;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.BooleanSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Checks a finished jar on a real server, for tools/test_jars.py. The system property {@code buried_delight.check} lists what
 * to do, in order, and every result goes to the log as "[check] ok ..." or "[check] FAILED ...". Everything about the mod is
 * looked up by name, so this also runs next to older releases. What differs between Minecraft versions is in {@code Game}.
 */
public final class ServerCheck {
    private static final Logger LOGGER = LoggerFactory.getLogger("BuriedDelightCheck");
    private static final String MOD = "buried_delight:";
    private static final int Y = -40;
    private static final List<String> SOILS = List.of("dirt", "mud", "sand", "moss_block", "clay", "soul_soil");
    private static final List<String> BREAD = List.of("wheat", "wheat");
    private static final List<String> CURED = List.of("salmon", "salmon", "sweet_berries", "kelp");
    private static final List<String> ROAST = List.of("beef", "mutton", "potato", "carrot", "allium");

    private static final Deque<BooleanSupplier> STEPS = new ArrayDeque<>();
    private static final Set<GameTestInfo> REPORTED = new HashSet<>();
    private static MinecraftServer server;
    private static ServerLevel level;
    private static Player player;
    private static List<GameTestInfo> tests = List.of();
    private static boolean sprinting = true;

    private ServerCheck() {
    }

    /** One pit of the world that has to survive a restart. */
    private record Pit(String name, BlockPos pos) {
    }

    /** Called by each loader at the end of every server tick. */
    public static void tick(MinecraftServer running) {
        if (server == null) {
            server = running;
            level = running.overworld();
            player = Game.player(level);
            for (String step : System.getProperty("buried_delight.check", "").split(",")) {
                switch (step) {
                    case "verify" -> verify();
                    case "datapack" -> datapack();
                    case "tests" -> tests();
                    case "build" -> build();
                    case "speed" -> speed();
                    default -> {
                    }
                }
            }
            STEPS.add(() -> {
                LOGGER.info("[check] done");
                return true;
            });
        }
        try {
            while (!STEPS.isEmpty() && STEPS.peek().getAsBoolean()) {
                STEPS.poll();
            }
            Game.sprint(server, sprinting && !STEPS.isEmpty());
        } catch (RuntimeException e) {
            LOGGER.error("[check] FAILED step crashed", e);
            STEPS.clear();
            STEPS.add(() -> {
                LOGGER.info("[check] done");
                return true;
            });
        }
    }

    // --- The in-game tests ---

    private static void tests() {
        // Before 26.x the tests don't wait until their chunks are ticking, and a pit that starts late isn't ready in time.
        List<BlockPos> chunks = new ArrayList<>();
        for (int x = 0; x < 6; x++) {
            for (int z = 0; z < 4; z++) {
                chunks.add(new BlockPos(x * 16, -59, z * 16));
            }
        }
        STEPS.add(() -> {
            chunks.forEach(ServerCheck::force);
            return true;
        });
        STEPS.add(() -> chunks.stream().allMatch(pos -> Game.isTicking(level, pos)));
        STEPS.add(() -> {
            tests = Game.startTests(server, level);
            return true;
        });
        STEPS.add(() -> {
            Game.tickTests(tests);
            for (GameTestInfo test : tests) {
                if (test.isDone() && REPORTED.add(test)) {
                    report(test.hasSucceeded(), "test " + Game.name(test) + (test.getError() == null ? "" : ": " + test.getError()));
                }
            }
            if (REPORTED.size() < tests.size()) {
                return false;
            }
            LOGGER.info("[check] tests {}", tests.size());
            return true;
        });
    }

    // --- A world with a pit in every stage ---

    private static final List<Pit> PITS = new ArrayList<>();

    private static Pit pit(String name, int row) {
        long inRow = PITS.stream().filter(pit -> pit.pos.getZ() == 200 + row * 4).count();
        Pit pit = new Pit(name, new BlockPos(200 + (int) inRow * 4, Y, 200 + row * 4));
        PITS.add(pit);
        force(pit.pos);
        return pit;
    }

    private static void build() {
        List<Pit> burnt = new ArrayList<>();
        List<Pit> ready = new ArrayList<>();
        List<Pit> served = new ArrayList<>();
        List<Pit> chest = new ArrayList<>();
        STEPS.add(() -> {
            for (String soil : SOILS) {
                if (soil.equals("clay")) {
                    continue; // Nothing burns in clay
                }
                Pit pit = pit("burnt in " + soil, 0);
                bury(pit.pos, soil, soil, BREAD);
                burnt.add(pit);
            }
            return true;
        });
        STEPS.add(() -> all(burnt, "burnt"));
        STEPS.add(() -> {
            for (String soil : SOILS) {
                Pit pit = pit("ready in " + soil, 1);
                bury(pit.pos, soil, soil, BREAD);
                ready.add(pit);
                pit = pit("served from " + soil, 2);
                bury(pit.pos, soil, soil, ROAST);
                served.add(pit);
                pit = pit("emptied from " + soil, 3);
                bury(pit.pos, soil, soil, List.of("chicken", "chicken", "brown_mushroom", "wheat"));
                chest.add(pit);
                pit = pit("emptied salmon from " + soil, 3);
                bury(pit.pos, soil, soil, List.of("salmon", "salmon", "sweet_berries", "kelp"));
                chest.add(pit);
                pit = pit("emptied pork from " + soil, 7);
                bury(pit.pos, soil, soil, List.of("porkchop", "porkchop", "apple", "allium"));
                chest.add(pit);
            }
            for (String soil : List.of("dirt", "soul_soil")) { // The chest has no room for more
                Pit pit = pit("emptied roots from " + soil, 8);
                bury(pit.pos, soil, soil, List.of("potato", "carrot", "beetroot"));
                chest.add(pit);
            }
            if (snowCures()) {
                Pit pit = pit("emptied salmon from cold stones", 8);
                cure(pit.pos);
                chest.add(pit);
                pit = pit("ready over cold stones", 9);
                cure(pit.pos);
                ready.add(pit);
            }
            return true;
        });
        STEPS.add(() -> all(ready, "ready") && all(served, "ready") && all(chest, "ready"));
        STEPS.add(() -> {
            force(chestPos());
            level.setBlockAndUpdate(chestPos(), Blocks.CHEST.defaultBlockState());
            Container container = (Container) level.getBlockEntity(chestPos());
            int slot = 0;
            for (Pit pit : served) {
                click(pit.pos, "iron_shovel");
                click(pit.pos, "air");
                container.setItem(slot++, player.getMainHandItem().copy());
            }
            for (Pit pit : chest) {
                click(pit.pos, "iron_shovel");
                click(pit.pos, "air");
                container.setItem(slot++, player.getMainHandItem().copy());
                while (stage(pit.pos).equals("served")) {
                    click(pit.pos, "air");
                }
            }
            for (String cover : List.of("dirt", "grass_block", "mud", "sand", "red_sand", "gravel", "clay", "moss_block", "snow_block", "soul_sand", "soul_soil")) {
                bury(pit("cooking under " + cover, 4).pos, "dirt", cover, ROAST);
            }
            for (String soil : SOILS.subList(1, SOILS.size())) {
                bury(pit("cooking in " + soil, 5).pos, soil, soil, ROAST);
            }
            Pit pit = pit("dug up too early", 6);
            bury(pit.pos, "dirt", "dirt", ROAST);
            click(pit.pos, "iron_shovel");
            pit = pit("hot with food", 6);
            fill(pit.pos, "dirt", ROAST);
            pit = pit("wrapped", 6);
            fill(pit.pos, "dirt", ROAST);
            click(pit.pos, "oak_leaves");
            if (snowCures()) {
                cure(pit("curing in snow", 9).pos);
                pit = pit("wrapped over cold stones", 9);
                surround(pit.pos, "snow_block");
                for (String item : CURED) {
                    click(pit.pos, item);
                }
                click(pit.pos, "oak_leaves");
            }
            return true;
        });
        STEPS.add(() -> {
            sprinting = false; // The manifest and the saved world have to be from about the same moment.
            return true;
        });
        wait(40);
        STEPS.add(() -> {
            List<String> lines = new ArrayList<>();
            for (Pit pit : PITS) {
                lines.add(pit.name + "|" + pit.pos.getX() + "|" + pit.pos.getZ() + "|" + progress(pit.pos) + "|" + describe(pit.pos));
            }
            lines.add("chest|" + describeChest());
            try {
                Files.write(manifest(), lines);
            } catch (IOException e) {
                throw new IllegalStateException(e);
            }
            LOGGER.info("[check] built {} pits", PITS.size());
            return true;
        });
    }

    private static BlockPos chestPos() {
        return new BlockPos(200, Y, 196);
    }

    private static Path manifest() {
        return Path.of(System.getProperty("buried_delight.manifest"));
    }

    /** Compares the world with what it was when it was saved, and finishes what was cooking. */
    private static void verify() {
        List<BlockPos> cooking = new ArrayList<>();
        List<String> lines = new ArrayList<>();
        STEPS.add(() -> {
            try {
                lines.addAll(Files.readAllLines(manifest()));
            } catch (IOException e) {
                throw new IllegalStateException(e);
            }
            force(chestPos());
            report(lines.size() > 30, "the world has " + lines.size() + " things to check");
            for (String line : lines) {
                String[] parts = line.split("\\|", -1);
                if (parts[0].equals("chest")) {
                    same("dishes in a chest", describeChest(), parts[1]);
                    continue;
                }
                BlockPos pos = new BlockPos(Integer.parseInt(parts[1]), Y, Integer.parseInt(parts[2]));
                force(pos);
                same("pit " + parts[0], describe(pos), parts[4]);
                int before = Integer.parseInt(parts[3]);
                int now = progress(pos);
                // The server doesn't stop right after the manifest was written, so the clock may have moved on a bit.
                report(now >= before && now <= before + 1500, "pit " + parts[0] + " goes on at " + now + ", it was at " + before);
                if (parts[4].contains("stage=cooking")) {
                    cooking.add(pos);
                }
            }
            return true;
        });
        STEPS.add(() -> cooking.stream().allMatch(pos -> !stage(pos).equals("cooking")));
        STEPS.add(() -> {
            for (BlockPos pos : cooking) {
                String soil = blockId(level.getBlockState(pos.north()));
                int servings = soil.equals("minecraft:mud") ? 4 : 3;
                String name = soil.equals("minecraft:snow_block") ? "snow_cured_salmon" : "pit_roast";
                click(pos, "iron_shovel");
                CompoundTag dish = Game.compound(data(pos), "dish");
                report(stage(pos).equals("served") && Game.string(dish, "id", "").equals(MOD + name) && Game.count(dish) == servings,
                        "finished cooking between " + soil + ": " + dish);
            }
            return true;
        });
    }

    // --- Dishes and soils from a datapack, like the examples in the README ---

    private static void datapack() {
        BlockPos dish = new BlockPos(200, Y, 260);
        BlockPos soil = new BlockPos(204, Y, 260);
        BlockPos shared = new BlockPos(208, Y, 260);
        STEPS.add(() -> {
            force(dish);
            force(soil);
            force(shared);
            bury(dish, "mud", "mud", List.of("chicken", "kelp"));
            bury(soil, "blackstone", "dirt", BREAD);
            bury(shared, "red_terracotta", "dirt", BREAD);
            return true;
        });
        STEPS.add(() -> stage(dish).equals("ready") && stage(soil).equals("ready") && stage(shared).equals("ready"));
        STEPS.add(() -> {
            CompoundTag chicken = Game.compound(data(dish), "dish");
            report(Game.string(chicken, "id", "").equals("minecraft:cooked_chicken") && Game.count(chicken) == 3, "datapack dish: " + chicken);
            CompoundTag bread = Game.compound(data(soil), "dish");
            report(Game.string(bread, "id", "").equals(MOD + "ash_bread") && Game.count(bread) == 5
                    && bread.toString().contains("mypack:volcanic"), "datapack soil: " + bread);
            CompoundTag own = Game.compound(data(shared), "dish");
            report(own.toString().contains("mypack:pottery"), "datapack soil with a block that is clay without it: " + own);
            click(soil, "iron_shovel");
            click(soil, "air");
            player.setNoGravity(true); // Nothing holds up this player
            player.startUsingItem(InteractionHand.MAIN_HAND);
            for (int i = 0; i < 200 && player.isUsingItem(); i++) {
                player.tick();
            }
            String effects = player.getActiveEffects().toString();
            report(effects.contains("fire_resistance"), "datapack soil gives its effect: " + effects);
            player.removeAllEffects();
            return true;
        });
    }

    // --- Speed ---

    /** How long a server tick takes next to 100 buried pits, and without them. */
    private static void speed() {
        long[] without = measure();
        STEPS.add(() -> {
            for (int i = 0; i < 100; i++) {
                BlockPos pos = new BlockPos(300 + i % 10 * 3, Y, 300 + i / 10 * 3);
                force(pos);
                bury(pos, "dirt", "dirt", ROAST);
            }
            return true;
        });
        long[] with = measure();
        STEPS.add(() -> {
            LOGGER.info("[check] speed: 100 pits take {} microseconds per tick, the rest of the server {}",
                    (with[0] - without[0]) / 1000 / with[1], without[0] / 1000 / without[1]);
            return true;
        });
    }

    /** The time that 2000 ticks take, after some to warm up. */
    private static long[] measure() {
        long[] result = {0, 2000};
        int[] ticks = {0};
        STEPS.add(() -> {
            if (ticks[0] == 300) {
                result[0] = System.nanoTime();
            }
            if (ticks[0]++ < 300 + result[1]) {
                return false;
            }
            result[0] = System.nanoTime() - result[0];
            return true;
        });
        return result;
    }

    // --- Helpers ---

    private static void report(boolean ok, String what) {
        LOGGER.info("[check] {} {}", ok ? "ok" : "FAILED", what);
    }

    private static void same(String what, String now, String before) {
        report(now.equals(before), now.equals(before) ? what : what + " is now " + now + ", it was " + before);
    }

    private static void wait(int ticks) {
        int[] left = {ticks};
        STEPS.add(() -> left[0]-- <= 0);
    }

    private static void force(BlockPos pos) {
        level.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, true);
        level.getChunk(pos);
    }

    private static boolean all(List<Pit> pits, String stage) {
        return pits.stream().allMatch(pit -> stage(pit.pos).equals(stage));
    }

    private static Block block(String name) {
        return Game.block(name);
    }

    private static String blockId(BlockState state) {
        return BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString();
    }

    private static String stage(BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        for (Property<?> property : state.getProperties()) {
            if (property.getName().equals("stage")) {
                return state.getValue(property).toString().toLowerCase(java.util.Locale.ROOT);
            }
        }
        return blockId(state);
    }

    private static CompoundTag data(BlockPos pos) {
        BlockEntity entity = level.getBlockEntity(pos);
        return entity == null ? new CompoundTag() : Game.save(entity);
    }

    private static int progress(BlockPos pos) {
        return Game.integer(data(pos), "progress");
    }

    /** Everything in a pit except its clock, written the same way on every Minecraft version. */
    private static String describe(BlockPos pos) {
        CompoundTag data = data(pos);
        String cover = Game.string(data, "cover", "");
        if (cover.isEmpty()) {
            CompoundTag state = Game.compound(data, "cover");
            cover = Game.string(state, "id", Game.string(state, "Name", "none"));
        }
        return "stage=" + stage(pos) + " cover=" + cover
                + " cook_time=" + Game.integer(data, "cook_time") + " ingredients=" + data.get("ingredients")
                + " wrap=" + Game.compound(data, "wrap") + " dish=" + Game.compound(data, "dish");
    }

    private static String describeChest() {
        if (!(level.getBlockEntity(chestPos()) instanceof Container container)) {
            return "gone";
        }
        List<String> dishes = new ArrayList<>();
        for (int i = 0; i < container.getContainerSize(); i++) {
            ItemStack stack = container.getItem(i);
            if (!stack.isEmpty()) {
                dishes.add(stack + " " + Game.cookedIn(stack));
            }
        }
        return String.join(", ", dishes);
    }

    private static void fill(BlockPos pos, String walls, List<String> food) {
        surround(pos, walls);
        click(pos, "flint_and_steel");
        food.forEach(item -> click(pos, item));
    }

    /** Salmon in snow, over stones that nobody lit. */
    private static void cure(BlockPos pos) {
        surround(pos, "snow_block");
        CURED.forEach(item -> click(pos, item));
        click(pos, "oak_leaves");
        click(pos, "snow_block");
        if (!stage(pos).equals("cooking")) {
            report(false, "burying salmon over cold stones, the pit is " + stage(pos));
        }
    }

    /** Releases before 6 can't do that. */
    private static boolean snowCures() {
        return BuiltInRegistries.ITEM.keySet().stream().anyMatch(id -> id.toString().equals(MOD + "snow_cured_salmon"));
    }

    /** A new pit with cold stones and walls. */
    private static void surround(BlockPos pos, String walls) {
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                level.setBlockAndUpdate(pos.offset(x, -1, z), Blocks.STONE.defaultBlockState());
                level.setBlockAndUpdate(pos.offset(x, 0, z), Blocks.DIRT.defaultBlockState());
            }
        }
        for (Direction side : Direction.Plane.HORIZONTAL) {
            level.setBlockAndUpdate(pos.relative(side), block(walls).defaultBlockState());
        }
        level.setBlockAndUpdate(pos, block(MOD + "cooking_pit").defaultBlockState());
    }

    private static void bury(BlockPos pos, String walls, String cover, List<String> food) {
        fill(pos, walls, food);
        click(pos, "oak_leaves");
        click(pos, cover);
        if (!stage(pos).equals("cooking")) {
            report(false, "burying " + food + " between " + walls + " under " + cover + ", the pit is " + stage(pos));
        }
    }

    /** Right-clicks with one item, like a player does. */
    private static void click(BlockPos pos, String item) {
        player.getInventory().clearContent();
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Game.item(item)));
        BlockState state = level.getBlockState(pos);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
        Game.click(state, level, player, hit);
    }
}
