#!/usr/bin/env python3
"""Checks the finished jars on real servers, with the newest loader, Fabric API and Farmer's Delight, like players have them.

    python3 tools/test_jars.py --accept-eula                    everything: 24 servers, two at a time
    python3 tools/test_jars.py --accept-eula --only fabric-26.2 only the servers with that in their name
    python3 tools/test_jars.py --list                           the names

Build the jars first: ./build-all.sh here, and ./gradlew build in the folders of the 1.21.1 and 1.20.1 branches, which have to
be next to this one (../buried-delight-1.21.1 and ../buried-delight-1.20.1). A small helper mod (tools/helper) brings the
in-game tests along. It never ends up in the jars. For every server this checks that:

- a world made with the last release in releases.json keeps every pit and dish (on the newest 26.x also a world from 26.1)
- a dish and a soil from a datapack work, written like the examples in the README
- every in-game test passes
- a world keeps every pit and dish after a restart, and a cooking pit goes on where it was
- the log has no errors or warnings about buried_delight

Everything it makes is in build/test. The logs are in build/test/logs.
"""
import argparse
import concurrent.futures
import json
import re
import shutil
import subprocess
import sys
import threading
import time
import urllib.parse
from pathlib import Path

from common import (FOLDERS, MOD, ROOT, WORK, Server, builds, download, fetch, fingerprint, folder, gradle, java_home, java_of,
                    last_release, loaders, properties, remove, say, server_properties)

LIMIT = 1500  # Seconds for one start of a server. It normally takes one or two minutes.
LOGS = WORK / "logs"
locks = {}
locks_lock = threading.Lock()


def lock(name):
    with locks_lock:
        return locks.setdefault(name, threading.Lock())


def combinations():
    """Every jar on the oldest and the newest Minecraft version it is for: name -> (build, loader of the jar, loader, version)."""
    found = {}
    for build, versions in builds().items():
        for version in dict.fromkeys([versions[0], versions[-1]]):
            for loader in loaders(build):
                found[f"{loader}-{version}"] = (build, loader, loader, version)
            if build == "1.20.1":
                found[f"neoforge-{version}"] = (build, "forge", "neoforge", version)  # NeoForge for 1.20.1 runs the Forge jar
    return found


# --- Jars ---

def jar(build, loader):
    where = ROOT / "build/release" if build not in FOLDERS else folder(build) / loader / "build/libs"
    if build in FOLDERS:
        label, version = build, properties(folder(build) / "gradle.properties")["version"]
    else:
        label = properties(ROOT / f"versions/{build}.properties")["minecraft_label"]
        version = f"{build}.{properties(ROOT / 'gradle.properties')['mod_revision']}"
    found = list(where.glob(f"{MOD}-{loader}-{label}-{version}.jar"))
    if len(found) != 1:
        raise SystemExit(f"There is no {version} jar for {loader} in {where}. Build the jars first.")
    names = subprocess.run(["unzip", "-l", found[0]], capture_output=True, text=True, check=True).stdout
    if "gametest" in names or "buried_delight/check" in names:
        raise SystemExit(f"{found[0].name} has the tests in it")
    return found[0]


def helper(build, loader):
    """The helper mod for a build, made from this checkout's tests."""
    where = WORK / "helper" / build
    made = where / f"helper-{loader}.jar"
    version = build if build in FOLDERS else "26"
    with lock(folder(build)):
        mark = where / "made-from"
        current = fingerprint(ROOT / "tools/helper", ROOT / "tools/helper.gradle", folder(build) / "common/src",
                              *([ROOT / f"versions/{build}.properties"] if build not in FOLDERS else [folder(build) / "gradle.properties"]))
        if not mark.exists() or mark.read_text() != current:
            say(f"  building the helper mod for {build}")
            gradle(folder(build), "-I", str(ROOT / "tools/helper.gradle"), *[f":{name}:helperJar" for name in loaders(build)],
                   f"-PhelperSources={ROOT / 'tools/helper' / version}", f"-PhelperOut={where}",
                   *([] if build in FOLDERS else [f"-Pmc={build}"]), log=LOGS / f"helper-{build}.log")
            mark.write_text(current)
    return made


def released_jar(build, loader):
    """The jar of the last release, built from its own commit in a checkout of its own."""
    number, commits = last_release()
    branch = build if build in FOLDERS else "main"
    where = WORK / "released" / number / branch
    keep = where.parent / f"{build}-{loader}.jar"
    with lock(where):
        if not keep.exists():
            if not where.exists():
                subprocess.run(["git", "worktree", "prune"], cwd=ROOT, check=True)
                subprocess.run(["git", "worktree", "add", "--detach", "--force", str(where), commits[branch]], cwd=ROOT, check=True,
                               capture_output=True)
                # Spares it from unpacking Minecraft again
                if (folder(build) / ".gradle").exists():
                    shutil.copytree(folder(build) / ".gradle", where / ".gradle", dirs_exist_ok=True, symlinks=True,
                                    ignore=shutil.ignore_patterns("*.lock"))
            say(f"  building release {number} for {build}")
            for name in loaders(build):
                remove(where / name / "build/libs")
            gradle(where, *[f":{name}:assemble" for name in loaders(build)], *([] if build in FOLDERS else [f"-Pmc={build}"]),
                   log=LOGS / f"released-{build}.log")
            for name in loaders(build):
                made = [file for file in (where / name / "build/libs").glob("*.jar") if not file.stem.endswith("-sources")]
                shutil.copy(made[0], where.parent / f"{build}-{name}.jar")
    return keep


def modrinth(project, version, loader):
    query = urllib.parse.urlencode({"game_versions": json.dumps([version]), "loaders": json.dumps([loader])})
    found = json.loads(fetch(f"https://api.modrinth.com/v2/project/{project}/version?{query}"))
    if not found:
        return None
    newest = max(found, key=lambda entry: entry["date_published"])
    file = next((entry for entry in newest["files"] if entry["primary"]), newest["files"][0])
    return download(file["url"], WORK / "mods" / file["filename"])


def other_mods(loader, version):
    """Fabric API, and Farmer's Delight where it exists."""
    found = [modrinth("fabric-api", version, "fabric"), modrinth("farmers-delight-refabricated", version, "fabric")] \
        if loader == "fabric" else [modrinth("farmers-delight", version, "forge" if version == "1.20.1" else loader)]
    if loader == "fabric" and None in found:
        raise RuntimeError(f"No Fabric API or Farmer's Delight Refabricated for {version}")
    return [file for file in found if file]


# --- Servers ---

def newest(repository, artifact, prefix):
    metadata = fetch(f"{repository}/{artifact}/maven-metadata.xml").decode()
    found = [version for version in re.findall(r"<version>([^<]+)</version>", metadata)
             if version.startswith(prefix) and not re.search(r"alpha|snapshot|-pre|-rc", version)]
    return max(found, key=lambda version: [int(number) for number in re.findall(r"\d+", version.removeprefix(prefix))])


def install(loader, version, build):
    """Installs the newest server for a loader once. Returns its folder and how to start it."""
    where = WORK / "servers" / f"{loader}-{version}"
    where.mkdir(parents=True, exist_ok=True)
    java = java_home(java_of(build)) / "bin/java"
    if loader == "fabric":
        newest_of = lambda what: next(entry["version"] for entry in json.loads(fetch(f"https://meta.fabricmc.net/v2/versions/{what}"))
                                      if entry["stable"])
        name = newest_of("loader")
        launcher = download(f"https://meta.fabricmc.net/v2/versions/loader/{version}/{name}/{newest_of('installer')}/server/jar",
                            where / f"fabric-{name}.jar")
        return where, [java, "-jar", launcher.name, "nogui"], f"Fabric Loader {name}"
    if loader == "forge" or version == "1.20.1":
        repository = "https://maven.minecraftforge.net" if loader == "forge" else "https://maven.neoforged.net/releases"
        artifact = "net/minecraftforge/forge" if loader == "forge" else "net/neoforged/forge"
        name = newest(repository, artifact, f"{version}-")
        file = f"{repository}/{artifact}/{name}/forge-{name}-installer.jar"
    else:
        repository, artifact = "https://maven.neoforged.net/releases", "net/neoforged/neoforge"
        # 1.21.1 is 21.1.x, 26.1 is 26.1.0.x and 26.1.2 is 26.1.2.x
        prefix = version.removeprefix("1.") + "." if version.startswith("1.") else version + ("." if version.count(".") == 2 else ".0.")
        name = newest(repository, artifact, prefix)
        file = f"{repository}/{artifact}/{name}/neoforge-{name}-installer.jar"
    arguments = where / "libraries" / artifact / name / "unix_args.txt"
    shim = where / f"{'forge' if loader == 'forge' else 'neoforge'}-{name}-shim.jar"
    if not (where / f"installed-{name}").exists():
        installer = download(file, WORK / "installers" / file.rsplit("/", 1)[1])
        for attempt in range(1, 5):
            with open(LOGS / f"install-{loader}-{version}.log", "w") as output:
                if subprocess.run([java, "-jar", installer, "--installServer"], cwd=where, stdout=output, stderr=subprocess.STDOUT).returncode == 0:
                    break
            if attempt == 4:
                raise RuntimeError(f"Installing {loader} {name} failed, see {output.name}")
            time.sleep(120)
        (where / f"installed-{name}").touch()
    start = ["-jar", shim.name] if shim.exists() else [f"@{arguments.relative_to(where)}"]
    return where, [java, *start, "nogui"], name


def problems(lines):
    """Errors and warnings about the mod, apart from what the helper mod causes."""
    found = []
    level = ""
    for line in lines:
        match = re.search(r"[\[/ ](INFO|WARN|ERROR|FATAL|DEBUG)\b", line)
        level = match.group(1) if match else level
        own = re.search(rf"{MOD}(?!_gametest)", re.sub(rf"tech\.jarno\.{MOD}\.(check|gametest)|\S*/\S*{MOD}\S*/\S*", "", line))
        # Forge and NeoForge say which mods were updated since the world was saved, which is the whole point here
        updated = re.fullmatch(rf"\s*{MOD} \(version \S+ -> \S+\)\s*", line)
        if level in ("WARN", "ERROR", "FATAL") and own and not updated and "[check]" not in line:
            found.append(line)
    return found


def items(mod):
    """The names of the items in a jar."""
    names = subprocess.run(["unzip", "-l", mod], capture_output=True, text=True, check=True).stdout
    return set(re.findall(rf"assets/{MOD}/models/item/(\w+)\.json", names))


def renumbered(line, new):
    """Forge numbers items per world and warns when a new item gets another number there. With an old item it's a problem."""
    match = re.search(rf"Registry minecraft:item: Object did not get ID it asked for\. Name: {MOD}:(\w+) ", line)
    return match is not None and match.group(1) in new


def start(name, step, where, command, checks, manifest, port):
    """Starts the server, lets the helper mod do its checks, and stops it. Returns what went wrong and the lines about the checks."""
    java, *rest = command
    server = Server([java, "-Xmx2G", f"-Dburied_delight.check={checks}", f"-Dburied_delight.manifest={manifest}", *map(str, rest)],
                    where, LOGS / f"{name}-{step}.log")
    try:
        done = server.wait(r"\[check\] done", LIMIT)
    finally:
        server.stop()
    results = [line.split("[check] ", 1)[1] for line in server.lines if "[check] " in line]
    wrong = [line for line in results if line.startswith("FAILED")]
    if not done:
        wrong.append(f"FAILED the server never finished: {' / '.join(server.lines[-4:])}")
    return wrong, results, problems(server.lines)


def mods_folder(where, *files):
    remove(where / "mods")
    remove(where / "config")
    (where / "mods").mkdir()
    for file in files:
        shutil.copy(file, where / "mods" / file.name)


def old_world(build, jar_loader, loader, version, port):
    """A world with pits in every stage and dishes from every soil, made with the last release. Returns it with its manifest."""
    number, _ = last_release()
    name = f"{loader}-{version}"
    kept = WORK / "worlds" / f"{name}-release-{number}"
    with lock(kept):
        if not (kept / "manifest.txt").exists():
            where, command, _ = install(loader, version, build)
            released = released_jar(build, jar_loader)
            with lock(where):
                remove(where / "world")
                remove(kept)
                kept.mkdir(parents=True)
                server_properties(where, port)
                mods_folder(where, released, helper(build, jar_loader), *other_mods(loader, version))
                wrong, results, _ = start(name, f"release-{number}", where, command, "build", kept / "making.txt", port)
                if wrong or not any(line.startswith("built") for line in results):
                    raise RuntimeError(f"Release {number} couldn't make a world: {wrong}")
                shutil.copytree(where / "world", kept / "world")
                (kept / "making.txt").rename(kept / "manifest.txt")
    return kept / "world", kept / "manifest.txt"


def write_datapack(world, build):
    """The example dish and soil from the README, changed for older versions like its table says."""
    examples = [json.loads(block) for block in re.findall(r"```json\n(.*?)```", (ROOT / "README.md").read_text(), re.DOTALL)]
    dish = next(example for example in examples if example.get("type") == f"{MOD}:pit_cooking")
    soil = next(example for example in examples if "blocks" in example)
    soil["extra_servings"] = 2  # The example leaves everything at its default, which nobody would notice
    old = build == "1.20.1"
    if build in FOLDERS:
        dish["ingredients"] = [{"tag": name[1:]} if name.startswith("#") else {"item": name} for name in dish["ingredients"]]
        version = properties(folder(build) / "gradle.properties")
        pack = {"pack_format": int(version.get("data_pack_format", version["pack_format"]))}
    else:
        version = properties(ROOT / f"versions/{build}.properties")
        pack = {"min_format": int(version["pack_max_format"]), "max_format": int(version["pack_max_format"])}
    if old:
        dish["result"]["item"] = dish["result"].pop("id")
    where = world / "datapacks/mypack"
    files = {
        "pack.mcmeta": {"pack": {"description": "The examples from the README", **pack}},
        f"data/mypack/{'recipes' if old else 'recipe'}/chicken.json": dish,
        f"data/mypack/{MOD}/soil/volcanic.json": soil,
        f"data/mypack/{MOD}/soil/pottery.json": {"blocks": ["minecraft:red_terracotta"]},  # Counts as clay without this
        f"data/mypack/tags/{'blocks' if old else 'block'}/volcanic_soils.json": {"values": ["minecraft:blackstone", "minecraft:magma_block"]},
    }
    for name, content in files.items():
        (where / name).parent.mkdir(parents=True, exist_ok=True)
        (where / name).write_text(json.dumps(content, indent=2))


def test(name, port):
    build, jar_loader, loader, version = combinations()[name]
    began = time.monotonic()
    wrong = []
    try:
        mod = jar(build, jar_loader)
        expected = len(re.findall(r"new TestCase\(", (folder(build) / f"common/src/gametest/java/tech/jarno/{MOD}/gametest/CookingPitTests.java").read_text()))
        where, command, loader_name = install(loader, version, build)
        extras = other_mods(loader, version)
        new = items(mod) - items(released_jar(build, jar_loader))
        worlds = [(f"release {last_release()[0]}", *old_world(build, jar_loader, loader, version, port))]
        newest_build, newest_versions = list(builds().items())[-1]
        if build == newest_build and version == newest_versions[-1]:
            worlds.append(("26.1", *old_world("26.1", loader, loader, "26.1", port)))
        with lock(where):
            server_properties(where, port)
            mods_folder(where, mod, helper(build, jar_loader), *extras)
            manifest = WORK / "worlds" / f"{name}.txt"
            for index, (origin, world, old_manifest) in enumerate(reversed(worlds)):
                remove(where / "world")
                shutil.copytree(world, where / "world")
                last = index == len(worlds) - 1
                if last:
                    write_datapack(where / "world", build)
                step = f"world-from-{origin.replace(' ', '-')}"
                failed, results, about = start(name, step, where, command, "verify,datapack,tests" if last else "verify", old_manifest, port)
                wrong += [f"{origin}: {line}" for line in failed] + [line for line in about if not renumbered(line, new)]
                if last:
                    passed = sum(line.startswith("ok test ") for line in results)
                    datapack = sum(line.startswith("ok datapack") for line in results)
                    if passed != expected:
                        wrong.append(f"FAILED {passed} of the {expected} in-game tests passed")
                    if datapack != 4:
                        wrong.append("FAILED the datapack")
                if sum(line.startswith("ok pit ") for line in results) < 50 or not any(line.startswith("ok dishes") for line in results):
                    wrong.append(f"FAILED not every pit from {origin} was checked")
            # Now a world of its own, saved in every stage, and started again
            remove(where / "world")
            for step, checks in (("build", "build"), ("restart", "verify")):
                failed, results, about = start(name, step, where, command, checks, manifest, port)
                wrong += [f"{step}: {line}" for line in failed] + about
            if sum(line.startswith("ok pit ") for line in results) < 50 or not any(line.startswith("ok dishes") for line in results):
                wrong.append("FAILED not every pit was checked after the restart")
        what = f"{mod.name}, {loader_name}, {', '.join(file.name for file in extras) or 'no other mods'}, {passed} in-game tests"
    except Exception as error:  # One broken server shouldn't stop the others
        wrong.append(f"FAILED {type(error).__name__}: {error}")
        what = "stopped"
    say(f"{'FAILED' if wrong else 'ok'} {name} ({what}, {time.monotonic() - began:.0f}s)")
    different = list(dict.fromkeys(wrong))
    for line in different[:8]:
        say(f"    {line[:600]}")
    if len(different) > 8:
        say(f"    and {len(different) - 8} more, see {LOGS}")
    return not wrong


def speed(name, port):
    """Compares how long the pits take every tick with the last release."""
    build, jar_loader, loader, version = combinations()[name]
    where, command, _ = install(loader, version, build)
    with lock(where):
        for what, mod in (("last release", released_jar(build, jar_loader)), ("this one", jar(build, jar_loader))) * 2:
            remove(where / "world")
            server_properties(where, port)
            mods_folder(where, mod, helper(build, jar_loader), *other_mods(loader, version))
            wrong, results, _ = start(name, "speed", where, command, "speed", where / "unused", port)
            say(f"{name}, {what}: {'; '.join(wrong + [line for line in results if line.startswith('speed')])}")


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--accept-eula", action="store_true", help="you agree to the Minecraft EULA (https://aka.ms/MinecraftEULA)")
    parser.add_argument("--only", action="append", default=[], help="only the servers with this in their name, can be repeated")
    parser.add_argument("--jobs", type=int, default=2, help="how many servers run at the same time (default 2)")
    parser.add_argument("--speed", action="store_true", help="instead, compare the tick time of 100 buried pits with the last release")
    parser.add_argument("--list", action="store_true", help="show the names and stop")
    options = parser.parse_args()
    names = [name for name in combinations() if not options.only or any(only in name for only in options.only)]
    if options.list:
        print("\n".join(names))
        return
    if not options.accept_eula:
        sys.exit("The servers only start if you agree to the Minecraft EULA: add --accept-eula")
    if not names:
        sys.exit("No server with that name, see --list")
    LOGS.mkdir(parents=True, exist_ok=True)
    if options.speed:
        for name in names:
            speed(name, 25599)
        return
    with concurrent.futures.ThreadPoolExecutor(options.jobs) as pool:
        passed = list(pool.map(test, names, range(25600, 25600 + len(names))))
    say(f"{sum(passed)} of {len(names)} servers passed")
    sys.exit(0 if all(passed) else 1)


if __name__ == "__main__":
    main()
