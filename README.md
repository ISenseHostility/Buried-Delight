<div align="center">

<img src="https://raw.githubusercontent.com/ISenseHostility/buried-delight/HEAD/branding/banner.png" alt="Buried Delight" width="100%">

[![Download on CurseForge](https://img.shields.io/badge/CurseForge-Download-f16436?style=for-the-badge&logo=curseforge&logoColor=white&labelColor=2d1b13)](https://www.curseforge.com/minecraft/mc-mods/buried-delight/files)
[![Minecraft 1.21.1 LTS](https://img.shields.io/badge/Minecraft-1.21.1%20LTS-ee7429?style=for-the-badge&labelColor=2d1b13)](https://github.com/ISenseHostility/buried-delight#supported-versions)
[![License: MIT](https://img.shields.io/badge/License-MIT-f6c443?style=for-the-badge&labelColor=2d1b13)](LICENSE)

</div>

# Buried Delight for Minecraft 1.21.1 (LTS)

An addon for [Farmer's Delight](https://www.curseforge.com/minecraft/mc-mods/farmers-delight) where you cook by burying food, and the ground you bury it in is part of the recipe.

**What it does, how to cook and every dish: see the [main README](https://github.com/ISenseHostility/buried-delight#readme).** This branch holds the code for Minecraft 1.21.1, a long-term support (**LTS**) version: it gets the same new features and bug fixes as the newest one.

| Jar | Runs on | Needs |
| --- | --- | --- |
| `buried_delight-fabric-1.21.1-*.jar` | Fabric Loader 0.16+ | [Farmer's Delight Refabricated](https://www.curseforge.com/minecraft/mc-mods/farmers-delight-refabricated), [Fabric API](https://www.curseforge.com/minecraft/mc-mods/fabric-api) |
| `buried_delight-forge-1.21.1-*.jar` | Forge 52+ | Nothing |
| `buried_delight-neoforge-1.21.1-*.jar` | NeoForge 21.1+ | [Farmer's Delight](https://www.curseforge.com/minecraft/mc-mods/farmers-delight) 1.3.0+ |

There is no Farmer's Delight for Forge on 1.21.1. There, vanilla items and effects fill in: an Allium counts as an onion and Wheat as rice and dough, Nourishment becomes Absorption, and Comfort becomes a short Regeneration.

## Building

Gradle has to run on Java 25. The mod itself is compiled for Java 21.

```bash
./gradlew build
```

The jars end up in `<loader>/build/libs`. For a test run in a development client, use `./gradlew :fabric:runClient`, `:forge:runClient` or `:neoforge:runClient`.

Run the GameTests, which cover the pit, the soils and the dishes, on a server for one loader:

```bash
./gradlew :fabric:runGameTestServer
```

Swap `fabric` for `forge` or `neoforge`. Fabric and NeoForge run with Farmer's Delight, Forge without.

## Layout

- `common/`: all game logic, data and assets, written against vanilla and JEI's API.
- `fabric/`, `forge/`, `neoforge/`: each loader's entrypoint, with registration, events and the renderer.
- `common/src/gametest/`: the GameTests, shared by every loader.
- `buildSrc/`: shared Gradle conventions, based on the MultiLoader-Template.

The logo and other artwork live in [`branding/`](https://github.com/ISenseHostility/buried-delight/tree/HEAD/branding) on the default branch.

## License

Buried Delight is © 2026 ISenseHostility and released under the [MIT License](LICENSE).
