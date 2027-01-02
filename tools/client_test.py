#!/usr/bin/env python3
"""Plays the real game: starts a server and a client from Gradle, and works a pit with the mouse and the keyboard.

    python3 tools/client_test.py --accept-eula --only fabric-26.2    one jar's build, see --list for the names
    python3 tools/client_test.py --accept-eula                       all of them, one after the other
    python3 tools/client_test.py --accept-eula --only fabric-26.4 --with sodium    with another mod from Modrinth in the game

It needs no screen, only Xvfb, xdotool and ImageMagick. Every check is printed as "ok" or "FAILED". The screenshots in
build/test/client/<name>/screenshots still have to be looked at: every stage and soil, the steam, the items, the tooltips,
the messages above the hotbar and the recipes in JEI (not on Forge 26.x, which JEI doesn't support).
"""
import argparse
import os
import re
import select
import shutil
import socket
import struct
import subprocess
import sys
import time

from common import FOLDERS, MOD, ROOT, WORK, Server, builds, folder, java_home, loaders, remove, say, server_properties
from test_jars import modrinth, problems

START = 900  # Seconds the server and the game each get to start, also when Gradle still has to compile
Y = -61  # The top layer of the flat world
PLAYER = "@a[limit=1]"
STAGES = ["cold", "hot", "wrapped", "cooking", "ready", "burnt", "served", "wrapped_cold"]
COVERS = ["dirt", "grass_block", "mud", "sand", "moss_block", "gravel", "clay", "snow_block", "soul_sand", "soul_soil"]
DISHES = ["ember_roots", "soulfire_roots", "ash_bread", "sand_baked_bread", "leaf_wrapped_salmon", "moss_smoked_salmon", "snow_cured_salmon", "pit_chicken", "beggars_chicken",
          "pulled_pork_parcel", "clay_baked_ham", "pit_roast", "charred_leftovers", "fire_stones"]


SALMON = ("salmon", "salmon", "sweet_berries", "kelp")


class Rcon:
    """The server's remote console, which answers every command."""

    def __init__(self, port):
        self.socket = socket.create_connection(("127.0.0.1", port), 30)
        self.number = 0
        self._packet(3, "test")

    def _packet(self, kind, text):
        self.number += 1
        body = struct.pack("<ii", self.number, kind) + text.encode() + b"\0\0"
        self.socket.sendall(struct.pack("<i", len(body)) + body)
        while True:
            # Forge for 26.x sends nothing back when a command has nothing to say
            if not select.select([self.socket], [], [], 15)[0]:
                return ""
            answer = self._read(struct.unpack("<i", self._read(4))[0])
            if struct.unpack("<i", answer[:4])[0] >= self.number:
                return answer[8:-2].decode("utf-8", "replace")

    def _read(self, size):
        data = b""
        while len(data) < size:
            part = self.socket.recv(size - len(data))
            if not part:
                raise RuntimeError("The server closed its console")
            data += part
        return data

    def __call__(self, command):
        return self._packet(2, command)


class Game:
    """One build of the mod in the real game."""

    def __init__(self, build, loader, number, mods=()):
        self.build, self.loader, self.name = build, loader, f"{loader}-{build}"
        self.mods = mods
        self.where = WORK / "client" / "-".join([self.name, *mods])
        self.port, self.rcon_port, self.display = 25700 + number, 25800 + number, f":{90 + number}"
        self.failed = 0
        self.old = build in FOLDERS

    # --- Starting and stopping ---

    def start(self):
        remove(self.where)
        shots = self.where / "screenshots"
        shots.mkdir(parents=True)
        server_properties(self.where / "server", self.port, **{"enable-rcon": "true", "rcon.password": "test", "rcon.port": str(self.rcon_port)})
        client = self.where / "client"
        client.mkdir()
        for mod in self.mods:
            file = modrinth(mod, builds()[self.build][-1], self.loader)
            if not file:
                raise RuntimeError(f"There is no {mod} for {self.name}")
            (client / "mods").mkdir(exist_ok=True)
            shutil.copy(file, client / "mods")
        (client / "options.txt").write_text("".join(f"{line}\n" for line in (
            "pauseOnLostFocus:false", "onboardAccessibility:false", "tutorialStep:none", "joinedFirstServer:true",
            "skipMultiplayerWarning:true", "guiScale:2", "overrideWidth:1280", "overrideHeight:720", "renderDistance:4", "simulationDistance:5", "maxFps:30", "soundCategory_master:0.0",
            "renderClouds:\"false\"", "enableVsync:false", "autoJump:false", "narrator:0")))
        runtime = self.where / "runtime"
        runtime.mkdir(mode=0o700)
        self.screen = subprocess.Popen(["Xvfb", self.display, "-screen", "0", "1280x720x24"], stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
        self.environment = {**os.environ, "JAVA_HOME": str(java_home("25")), "DISPLAY": self.display, "LIBGL_ALWAYS_SOFTWARE": "1",
                            "SDL_VIDEO_FORCE_EGL": "1", "SDL_VIDEO_X11_FORCE_EGL": "1", "XDG_RUNTIME_DIR": str(runtime)}
        self.server = self.gradle("runServer")
        if not self.server.wait(r"RCON running on", START):
            raise RuntimeError(f"The server didn't start, see {self.server.log}")
        self.command = Rcon(self.rcon_port)
        self.scene()
        self.client = self.gradle("runClient")
        if "joined the game" not in (self.server.wait(r"joined the game|lost connection", START) or ""):
            self.shot("not-joined")
            raise RuntimeError(f"The game didn't join, see {self.client.log}")
        self.command(f"gamemode survival {PLAYER}")
        time.sleep(15)  # The chunks have to be drawn first
        if "There are 1 of" not in self.command("list"):
            self.shot("disconnected")
            why = next((line for line in self.client.lines if "DecoderException" in line or "disconnected with reason" in line), "no reason in its log")
            raise RuntimeError(f"The game was disconnected right after joining: {why}")

    def gradle(self, task):
        version = [] if self.old else [f"-Pmc={self.build}"]
        return Server(["./gradlew", "-I", str(ROOT / "tools/client.gradle"), f":{self.loader}:{task}", f"-PtestRuns={self.where}",
                       f"-PtestServer=127.0.0.1:{self.port}", *version], folder(self.build), self.where / f"{task}.log", self.environment)

    def stop(self):
        for run in ("client", "server"):
            if hasattr(self, run):
                getattr(self, run).kill()
        if hasattr(self, "screen"):
            self.screen.terminate()

    # --- The world ---

    def stack(self, item, count=1):
        key = "Count" if self.build == "1.20.1" else "count"
        return f'{{id:"{item if ":" in item else "minecraft:" + item}",{key}:{count}{"b" if key == "Count" else ""}}}'

    def dish(self, dish, count, soil):
        """A dish with its soil, the way each version saves it."""
        text = self.stack(f"{MOD}:{dish}", count)[:-1]
        if soil == "dirt":
            return text + "}"
        return text + (f',tag:{{{MOD}:{{cooked_in:"{MOD}:{soil}"}}}}}}' if self.build == "1.20.1" else f',components:{{"{MOD}:cooked_in":"{MOD}:{soil}"}}}}')

    def given(self, dish, soil=None):
        """An item for the /item and /give commands."""
        if not soil:
            return f"{MOD}:{dish}"
        return f'{MOD}:{dish}{{{MOD}:{{cooked_in:"{MOD}:{soil}"}}}}' if self.build == "1.20.1" else f'{MOD}:{dish}[{MOD}:cooked_in="{MOD}:{soil}"]'

    def put_pit(self, x, z, stage, walls="dirt", cover="dirt", food=("beef", "mutton", "potato", "carrot", "allium"), dish="pit_roast", soil="dirt"):
        self.command(f"fill {x - 1} {Y} {z - 1} {x + 1} {Y} {z + 1} {walls}")
        buried = stage in ("cooking", "ready", "burnt")
        name = "id" if self.build in ("26.3", "26.4") else "Name"
        # A dish that is ready would burn before its picture is taken, so its clock starts far below zero
        progress = -20000 if stage == "ready" and soil not in ("clay", "snow") else 0
        data = [f"cook_time:24000,progress:{progress},experience:0.0f"]
        if stage in ("hot", "wrapped", "wrapped_cold", "cooking"):
            data.append("ingredients:[" + ",".join(self.stack(item) for item in food) + "]")
        if stage in ("wrapped", "wrapped_cold", "cooking"):
            data.append("wrap:" + self.stack("oak_leaves"))
        if buried:
            data.append(f'cover:{{{name}:"minecraft:{cover}"}}')
        if buried or stage == "served":
            data.append("dish:" + self.dish(dish, 3, soil))
        answer = self.command(f"setblock {x} {Y} {z} {MOD}:cooking_pit[stage={stage}]{{{','.join(data)}}}")
        if "Changed" not in answer:
            raise RuntimeError(f"Couldn't place a pit: {answer}")

    def scene(self):
        """Everything the pictures need, built before the game joins."""
        for command in ("time set noon", "weather clear", "setworldspawn 0 -60 4"):
            self.command(command)
        # These rules have other names on newer versions, which don't know the old ones
        for rule in ("doDaylightCycle", "advance_time", "doWeatherCycle", "advance_weather", "doMobSpawning", "spawn_mobs"):
            self.command(f"gamerule {rule} false")
        for rule in ("randomTickSpeed", "random_tick_speed"):  # Grass would grow over the dirt
            self.command(f"gamerule {rule} 0")
        self.command("forceload add -32 -32 95 47")
        time.sleep(3)
        self.command(f"setblock 0 {Y} 0 {MOD}:cooking_pit")
        for index, stage in enumerate(STAGES):
            self.put_pit(20 + index * 3, 0, stage)
        for index, cover in enumerate(COVERS):
            self.put_pit(50 + index * 3, 0, "cooking", cover, cover)
        self.put_pit(83, 0, "ready", "clay", "clay", dish="clay_baked_ham", soil="clay")
        for index, stage in enumerate(("cooking", "ready")):
            self.put_pit(86 + index * 3, 0, stage, "snow_block", "snow_block", food=SALMON, dish="snow_cured_salmon", soil="snow")

    def look(self, x, y, z, yaw, pitch):
        self.command(f"tp {PLAYER} {x} {y} {z} {yaw} {pitch}")
        time.sleep(2)

    # --- Mouse, keyboard and pictures ---

    def xdotool(self, *arguments):
        subprocess.run(["xdotool", *map(str, arguments)], env=self.environment, check=True, stdout=subprocess.DEVNULL)

    def key(self, key):
        self.xdotool("key", "--delay", 150, key)
        time.sleep(0.5)

    def click(self, button=3):
        self.xdotool("mousedown", button)
        time.sleep(0.12)
        self.xdotool("mouseup", button)

    def shot(self, name):
        time.sleep(0.8)  # The server knows it before the picture shows it
        subprocess.run(["import", "-window", "root", str(self.where / "screenshots" / f"{name}.png")], env=self.environment, check=False)

    # --- Checks ---

    def check(self, what, test, limit=60, retry=None):
        """Waits until the test holds. A click can get lost while the game is busy, so it may be repeated if nothing happened."""
        end = time.monotonic() + limit
        again = time.monotonic() + 12
        while not test():
            if time.monotonic() > end:
                self.failed += 1
                say(f"  FAILED {self.name}: {what}")
                self.shot(f"failed-{self.failed}")
                return False
            if retry and time.monotonic() > again:
                retry()
                again = time.monotonic() + 12
            time.sleep(0.3)
        say(f"  ok {self.name}: {what}")
        return True

    def stage(self, stage):
        return "passed" in self.command(f"execute if block 0 {Y} 0 {MOD}:cooking_pit[stage={stage}]")

    def pit(self, path):
        return self.command(f"data get block 0 {Y} 0 {path}")

    def ingredients(self):
        """How many ingredients are in the pit."""
        return self.pit("ingredients").count("id:")

    def holding(self):
        return self.command(f"data get entity {PLAYER} SelectedItem")

    def effects(self):
        return self.command(f"data get entity {PLAYER} {'ActiveEffects' if self.build == '1.20.1' else 'active_effects'}")

    def food_level(self):
        match = re.search(r"(\d+)\s*$", self.command(f"data get entity {PLAYER} foodLevel"))
        return int(match.group(1)) if match else 20

    def use(self, slot, what, test):
        """Picks a hotbar slot and right-clicks the pit."""
        self.key(slot)
        self.click()
        return self.check(what, test, retry=self.click)

    def message(self):
        """Whether there is text above the hotbar: white pixels with their dark shadow two pixels further."""
        size = self.window()
        width, height = 800, 24
        left, top = size["X"] + (size["WIDTH"] - width) // 2, size["Y"] + size["HEIGHT"] - 150
        data = self.colors(width, height, left, top)
        found = 0
        for y in range(height - 2):
            for x in range(width - 2):
                at, shadow = 3 * (y * width + x), 3 * ((y + 2) * width + x + 2)
                found += min(data[at:at + 3]) > 235 and all(40 < value < 85 for value in data[shadow:shadow + 3])
        return found > 100

    def dinner(self):
        """Whether there is a dish on the leaves in the pit, seen from where a dinner is played."""
        size = self.window()
        scale = size["HEIGHT"] / 720
        width, height = int(120 * scale), int(26 * scale)
        data = self.colors(width, height, size["X"] + (size["WIDTH"] - width) // 2, size["Y"] + int(422 * scale))
        spots = [data[at:at + 3] for at in range(0, len(data), 3)]
        leaves = sum(green > red * 1.35 and green > blue * 1.35 for red, green, blue in spots) / len(spots)
        food = sum(red > green * 1.3 and red > 90 for red, green, blue in spots) / len(spots)
        return leaves > 0.1 and food > 0.04

    def window(self):
        """Where the game's window is. Older versions of Forge open a smaller one, in the middle of the screen."""
        place = subprocess.run(["xdotool", "search", "--onlyvisible", "--name", "--class", ".", "getwindowgeometry", "--shell"],
                               env=self.environment, capture_output=True, text=True, check=True).stdout
        return {key: int(value) for key, value in re.findall(r"(\w+)=(-?\d+)", place)}

    def colors(self, width, height, left, top):
        return subprocess.run(["import", "-window", "root", "-crop", f"{width}x{height}+{left}+{top}", "+repage", "-depth", "8", "rgb:-"],
                              env=self.environment, capture_output=True, check=True).stdout

    def asks(self, what, name):
        """Uses a buried pit with an empty hand, which makes it say how it is doing."""
        self.check("the last message is gone", lambda: not self.message())
        self.click()
        self.check(f"a pit that {what} says so", self.message, retry=self.click)
        self.shot(f"message-{name}")

    def play(self):
        """A whole dinner, in survival."""
        self.look(0.5, -60, 2.2, 180, 44)
        food = ["beef", "mutton", "potato", "carrot", "allium"]
        self.command(f"clear {PLAYER}")
        for slot, item in enumerate(["flint_and_steel", *food, "oak_leaves", "dirt"]):
            self.command(f"item replace entity {PLAYER} hotbar.{slot} with {item} {1 if slot == 0 else 8}")
        self.key(8)
        self.click()
        time.sleep(1)
        self.shot("message-no-food")
        self.use(1, "flint and steel lights the stones", lambda: self.stage("hot"))
        self.use(2, "the pit takes food", lambda: self.ingredients() == 1)
        self.shot("message-not-a-dish-yet")
        self.use(9, "an empty hand takes the food out again", lambda: self.ingredients() == 0)
        self.command(f"item replace entity {PLAYER} hotbar.8 with air")
        for index in range(len(food)):
            self.use(index + 2, f"{index + 1} ingredients are in the pit", lambda: self.ingredients() == index + 1)
        self.shot("message-makes-a-dish")
        self.use(7, "leaves wrap the food", lambda: self.stage("wrapped"))
        self.shot("wrapped")
        self.use(8, "dirt buries the pit", lambda: self.stage("cooking"))
        self.shot("message-buried")
        self.key(9)
        self.asks("cooks", "cooking")
        self.command(f"setblock 1 {Y} 0 air")
        self.asks("loses its heat", "heat-escapes")
        self.command(f"setblock 1 {Y} 0 dirt")
        self.command(f"item replace entity {PLAYER} hotbar.8 with iron_shovel")
        self.use(9, "a shovel digs it up too early", lambda: self.stage("cold"))
        self.shot("message-still-raw")
        self.check("the food is still there", lambda: self.ingredients() == len(food))
        self.use(1, "the stones light again", lambda: self.stage("hot"))
        self.use(7, "leaves wrap it again", lambda: self.stage("wrapped"))
        self.use(8, "dirt buries it again", lambda: self.stage("cooking"))
        self.command(f"data merge block 0 {Y} 0 {{progress:2390}}")
        self.check("the food gets ready", lambda: self.stage("ready"))
        time.sleep(4)
        self.shot("ready")
        self.command(f"item replace entity {PLAYER} hotbar.8 with air")
        self.key(9)
        self.asks("is ready", "ready")
        self.command(f"item replace entity {PLAYER} hotbar.8 with iron_shovel")
        self.xdotool("mousedown", 1)
        self.check("mining the cover digs it up", lambda: self.stage("served"))
        time.sleep(0.5)  # Nobody lets go right away
        self.xdotool("mouseup", 1)
        self.command("kill @e[type=item]")
        self.check("the dishes are in the pit for everyone to see", self.dinner)
        self.shot("served")
        self.command(f"item replace entity {PLAYER} hotbar.8 with air")
        self.command(f"kill @e[type=item]")
        self.click()
        self.check("an empty hand takes a serving", lambda: f"{MOD}:pit_roast" in self.holding(), retry=self.click)
        time.sleep(1)
        self.shot("dish-in-hand")
        self.key(9)
        self.command(f"item replace entity {PLAYER} hotbar.7 with air")
        self.key(8)
        self.look(83.5, -60, 2.2, 180, 44)
        self.asks("is sealed in clay", "sealed")
        self.look(0.5, -60, 2.2, 180, 44)
        self.key(9)
        self.look(0.5, -60, 8.5, 0, -20)
        hungry = self.starve()
        self.xdotool("mousedown", 3)
        # 1.20.1 only shows the number of an effect, which other mods can change. The player has no other effect here.
        self.check("eating it gives an effect", lambda: re.search(r"nourishment|absorption|\bid: \d+", self.effects().lower()) is not None)
        self.xdotool("mouseup", 3)
        self.check("and fills the stomach", lambda: self.food_level() > hungry)
        self.starve()
        self.command(f"item replace entity {PLAYER} weapon.mainhand with {self.given('soulfire_roots', 'soul')}")
        time.sleep(1)
        self.xdotool("mousedown", 3)
        # The only effect of level II. The number that is saved counts from 0.
        self.check("a dish from soul soil makes the player strong", lambda: "amplifier: 1b" in self.effects().lower())
        self.xdotool("mouseup", 3)
        self.check("but slow", lambda: len(re.findall(r"\bduration: ", self.effects().lower())) == 3)
        self.shot("soul-effects")
        self.cure()

    def cure(self):
        """Salmon in snow, over stones that are never lit."""
        self.command(f"fill -1 {Y} -1 1 {Y} 1 dirt")
        self.command(f"setblock 0 {Y} 0 {MOD}:cooking_pit")
        self.command("kill @e[type=item]")
        self.command(f"clear {PLAYER}")
        for slot, item in enumerate([*SALMON, "oak_leaves", "dirt", "snow_block"]):
            self.command(f"item replace entity {PLAYER} hotbar.{slot} with {item} 8")
        self.look(0.5, -60, 2.2, 180, 44)
        for index in range(len(SALMON)):
            self.use(index + 1, f"{index + 1} ingredients lie on the cold stones", lambda: self.ingredients() == index + 1)
        self.shot("message-light-or-cure")
        self.use(5, "leaves wrap the food without fire", lambda: self.stage("wrapped_cold"))
        self.shot("message-only-cures-in-snow")
        self.check("the last message is gone", lambda: not self.message())
        self.key(6)
        self.click()
        self.check("dirt is refused over cold stones", self.message, retry=self.click)
        self.check("and the pit stays open", lambda: self.stage("wrapped_cold"))
        for x, z in ((-1, 0), (1, 0), (0, -1)):
            self.command(f"setblock {x} {Y} {z} snow_block")
        self.use(7, "snow buries the pit", lambda: self.stage("cooking"))
        self.shot("message-buried-in-snow")
        self.key(9)
        self.asks("cures", "curing")
        self.command(f"setblock 1 {Y} 0 air")
        self.asks("loses its cold", "cold-escapes")
        self.command(f"setblock 1 {Y} 0 snow_block")
        self.command(f"data merge block 0 {Y} 0 {{progress:2390}}")
        self.check("the salmon is cured", lambda: self.stage("ready"))
        self.asks("has cured", "cured")
        self.command(f"item replace entity {PLAYER} hotbar.7 with iron_shovel")
        self.use(8, "a shovel digs up the salmon", lambda: self.stage("served"))
        self.command("kill @e[type=item]")
        self.shot("served-salmon")
        self.key(9)
        self.click()
        self.check("an empty hand takes the cured salmon", lambda: f"{MOD}:snow_cured_salmon" in self.holding(), retry=self.click)

    def starve(self):
        """Only a hungry player can eat. Nourishment from the last meal would keep them from getting hungry."""
        self.command(f"effect clear {PLAYER}")
        self.command(f"effect give {PLAYER} hunger 30 255")
        self.check("the player gets hungry", lambda: self.food_level() < 10)
        self.command(f"effect clear {PLAYER}")
        return self.food_level()

    def pictures(self):
        self.command(f"gamemode creative {PLAYER}")
        self.command(f"clear {PLAYER}")
        self.command(f"effect clear {PLAYER}")
        time.sleep(1)
        self.key("F1")
        for index, stage in enumerate(STAGES):
            self.look(20.5 + index * 3, -60, 2.4, 180, 42)
            time.sleep(2)
            self.shot(f"stage-{index}-{stage}")
        self.look(32.5, -59, 6, 180, 25)  # The three kinds of steam next to each other
        time.sleep(8)
        self.shot("steam")
        self.look(88, -59, 5, 180, 25)  # Snowflakes instead of steam
        time.sleep(4)
        self.shot("snowflakes")
        for index, cover in enumerate(COVERS):
            self.look(50.5 + index * 3, -60, 2.4, 180, 42)
            self.shot(f"cover-{cover}")
        self.key("F1")
        self.command(f"gamemode survival {PLAYER}")
        self.look(0.5, -60, 12.5, 0, 0)
        # Every item in the inventory, the dishes with their soil, then in the hand
        soils = [None, "soul", "mud", "sand", "moss", "clay", "snow"]
        for index, item in enumerate(DISHES):
            soil = soils[index % 7] if item not in ("fire_stones", "charred_leftovers") else None
            self.command(f"item replace entity {PLAYER} {'inventory' if index < 9 else 'hotbar'}.{index if index < 9 else index - 9} with {self.given(item, soil)}")
        time.sleep(1)
        self.key("e")
        time.sleep(3)
        for index, item in enumerate(DISHES):
            self.hover(index)
            self.shot(f"tooltip-{item}")
        if not (self.loader == "forge" and not self.old):
            self.jei()
        self.key("Escape")
        for item in DISHES:
            self.command(f"item replace entity {PLAYER} hotbar.0 with {MOD}:{item}")
            self.key(1)
            time.sleep(1)
            self.shot(f"hand-{item}")

        self.key("l")
        time.sleep(3)
        for tab in range(4):  # The mod's own tab isn't always in the same place
            self.xdotool("mousemove", 2 * ((640 - 252) // 2 + 14 + tab * 32), 2 * ((360 - 140) // 2 - 14))
            self.click(1)
            self.shot(f"advancements-{tab}")
        self.key("Escape")

    def hover(self, index):
        """Moves the mouse to a slot of the inventory: the first nine are the top row, then the hotbar."""
        left, top = (640 - 176) // 2, (360 - 166) // 2
        x, y = (index, 84) if index < 9 else (index - 9, 142)
        self.xdotool("mousemove", 2 * (left + 8 + x * 18 + 8), 2 * (top + y + 8))
        time.sleep(0.4)
        self.xdotool("mousemove_relative", 1, 1)
        time.sleep(0.8)

    def jei(self):
        """JEI shows the recipe of the item under the mouse when you press R."""
        for index, item in enumerate(DISHES[:-2]):
            self.hover(index)
            before = self.pixels()
            self.key("r")
            time.sleep(2)
            self.check(f"JEI opens the recipe for {item}", lambda: self.differs(before), limit=30)
            self.shot(f"jei-{item}")
            self.key("Escape")
            time.sleep(1)

    def pixels(self):
        return subprocess.run(["import", "-window", "root", "-resize", "64x36!", "-depth", "8", "gray:-"], env=self.environment,
                              capture_output=True, check=True).stdout

    def differs(self, before):
        now = self.pixels()
        return sum(abs(a - b) > 25 for a, b in zip(before, now)) > len(now) * 0.03

    def run(self):
        began = time.monotonic()
        try:
            self.start()
            self.play()
            self.pictures()
            for run in ("client", "server"):
                found = problems(getattr(self, run).lines)
                self.check(f"nothing about the mod in the log of the {run}" + "".join(f"\n      {line[:400]}" for line in found[:8]),
                           lambda: not found, limit=0)
        except Exception as error:
            self.failed += 1
            say(f"  FAILED {self.name}: {type(error).__name__}: {error}")
        finally:
            self.stop()
        say(f"{'FAILED' if self.failed else 'ok'} {self.name} ({time.monotonic() - began:.0f}s), look at {self.where / 'screenshots'}")
        return not self.failed


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--accept-eula", action="store_true", help="you agree to the Minecraft EULA (https://aka.ms/MinecraftEULA)")
    parser.add_argument("--only", action="append", default=[], help="only the builds with this in their name, can be repeated")
    parser.add_argument("--with", dest="mods", action="append", default=[], help="a mod from Modrinth to add to the game, by its name in the link, can be repeated")
    parser.add_argument("--list", action="store_true", help="show the names and stop")
    options = parser.parse_args()
    games = [Game(build, loader, number, options.mods) for number, (build, loader) in enumerate((b, l) for b in builds() for l in loaders(b))]
    games = [game for game in games if not options.only or any(only in game.name for only in options.only)]
    if options.list:
        print("\n".join(game.name for game in games))
        return
    if not options.accept_eula:
        sys.exit("The server only starts if you agree to the Minecraft EULA: add --accept-eula")
    if not games:
        sys.exit("No build with that name, see --list")
    passed = [game.run() for game in games]
    say(f"{sum(passed)} of {len(games)} passed")
    sys.exit(0 if all(passed) else 1)


if __name__ == "__main__":
    main()
