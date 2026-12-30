# Changelog

## Release 3

- 🐛 Minecraft 1.20.1: joining a multiplayer server with Buried Delight works. Release 2 disconnected everyone with "Missing tag". The server needs this update.
- 🐛 Minecraft 26.x: JEI always shows the pit recipes on Fabric and NeoForge. They could be missing, depending on which mod loaded first.
- 🐛 Minecraft 26.x: opening a world from before 26.3 in 26.3 or newer no longer writes a warning in the log for every pit.
- 📖 JEI shows how long every dish takes.
- 📖 The recipe book shows Fire Stones as soon as you pick up cobblestone, blackstone or cobbled deepslate, instead of only after you've crafted them.
- 🔴 Redstone can tell when dinner is ready. A comparator behind one of the walls gives 1 to 7 while the food cooks, 8 when it's ready and one more every minute, up to 12 just before it burns. Burnt food gives 15.
- 🏆 Seven advancements, from your first Fire Stones to eating every dish that comes out of a pit.
- 🧩 For modpacks: the example dish in the README used a tag that NeoForge for 26.x doesn't have, which kept a server from starting. It now uses one that works on every loader.

## First release

- 🕳️ Cook by burying your food: heat stones in a hole, lay leaves over the ingredients and cover them with earth.
- 🪨 The soil is the seasoning. Mud, sand and moss each give the meal a bonus of their own.
- 🍗 Nine dishes, three of which only exist if you bury them in the right soil.
- 💨 The steam shows how far along a pit is. Leave it too long and dinner burns.
- 📖 Pit recipes show up in JEI, on every loader JEI supports.
- 🧩 Dishes and soils are datapack files, so modpacks can add their own.
