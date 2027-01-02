# Changelog

## Release 6

The server and every player have to update together.

- ❄️ New soil: snow. It cures food instead of cooking it, over Fire Stones that you don't light. Lay leaves over the food and bury it with a Snow Block. Snow Blocks, Packed Ice and Blue Ice count as walls. Snowflakes show how far along it is, and it can't burn.
- 🍣 New dish: Snow-Cured Salmon. Bury 2 raw salmon, sweet berries and kelp in snow. It takes two minutes and makes three servings. Over lit stones, the same food in snow still makes Leaf-Wrapped Salmon.
- 💬 While you add food to cold stones, the message above the hotbar says when you can cure it instead of lighting them.
- 🏆 An advancement for Snow-Cured Salmon. It also counts for "Well Grounded" now, so if you already had that one, you get it back by eating the salmon.
- 🧩 For modpacks: soils can have `"needs_no_fire": true`, for recipes that work over cold stones.

## Release 5

The server and every player have to update together.

- 👻 New soil: soul soil. Food from it makes you strong but slow: Strength II and Slowness, both for a minute. Soul soil and soul sand both count, as walls and as the cover. The effects come on top of the one that the dish already has.
- 🔥 New dish: Soulfire Roots. Bury a potato, a carrot and a beetroot in soul soil. It fills more than Ember Roots, and its effect lasts longer.
- 🐛 A pit on protected land stays buried. When another mod stopped a player from breaking the cover, the pit was dug up anyway.
- 🏆 An advancement for Soulfire Roots. It also counts for "Well Grounded" now, so if you already had that one, you get it back by eating the roots.
- 🧩 For modpacks: soils can give `"effects"` to whoever eats the food. The README has an example.

## Release 4

The server and every player have to update together.

- 🐛 After you mine the cover of a pit, you see the food in it right away. The pit used to look empty until someone took something out of it.
- 🐛 Holding the mouse button a moment too long while you mine the cover no longer breaks the pit under it. For one second, only the cover comes off.
- 🏺 New soil: clay. It seals the pit, so the food in it can't burn, however long you leave it. Clay and terracotta in any color (not glazed) count as walls, and clay as the cover. A comparator stays at 8 there.
- 🍖 New dish: Clay-Baked Ham. Bury 2 raw porkchops, an apple and an onion (or an allium) in clay. It fills more than a Pulled Pork Parcel, and its effect lasts longer.
- 💬 Use a buried pit with an empty hand and it says how dinner is doing: still cooking, losing its heat through a missing wall, ready or burnt. Before, a buried pit said nothing.
- 🪨 Pits next to each other work better: a buried pit counts as the block it's covered with, so a row of mud pits still gives the bonus of mud.
- 🏆 An advancement for Clay-Baked Ham. It also counts for "Well Grounded" now, so if you already had that one, you get it back by eating the ham.
- 🧩 For modpacks: soils can have `"prevents_burning": true`. If a block is in your own soil and in one of this mod's, yours now wins.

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
