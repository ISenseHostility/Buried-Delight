# Buried Delight

A Farmer's Delight addon where you cook by burying food, and the ground you bury it in is part of the recipe.

This is a **0.1 prototype**: the pit, four soils and nine dishes, built to find out whether the idea is fun.

- Minecraft 1.21.1, NeoForge 21.1.219 or newer
- Farmer's Delight 1.3.0 or newer (required)
- JEI (optional, shows the pit recipes)

## How to cook

1. Dig a hole one block deep. Craft **Fire Stones** (3 cobblestone or similar in a T shape around 1 coal or charcoal) and place them at the bottom.
2. Light them with flint and steel or a fire charge.
3. Right-click the ingredients in, one at a time. The message above your hotbar tells you when they make a dish. An empty hand takes the last one back out.
4. Right-click with any leaves (or a cabbage leaf, big dripleaf or lily pad) to wrap the food.
5. Right-click with a soil block to bury it. All four sides of the hole must be solid.
6. Watch the steam, then right-click with a shovel, or just mine the cover:
   - thin wisps: still cooking
   - a thick column: ready
   - black smoke: burnt, which happens five minutes after it was ready
7. Right-click to take one serving at a time.

Dig too early and you get the ingredients back, but the stones go cold. Break a wall and the cooking pauses until you fix it.

## Soils

The four walls and the cover are five slots. If at least three are the same soil, it seasons the food.

| Soil | Blocks | Bonus |
|---|---|---|
| Dirt (or any mix) | everything else | none |
| Mud | mud, packed mud, muddy mangrove roots | one extra serving |
| Sand | sand, red sand | eaten in half the time |
| Moss | moss block, mossy cobblestone | clears one harmful effect |

## Dishes

| Dish | Ingredients | Servings | Time |
|---|---|---|---|
| Ember Roots | potato, carrot, beetroot | 2 | 1:00 |
| Pit Roast | 2 raw beef or mutton, potato, carrot, onion | 3 | 2:00 |
| Pulled Pork Parcel | 2 raw pork, apple, onion | 2 | 2:00 |
| Leaf-Wrapped Salmon | 2 raw salmon, sweet berries, kelp | 2 | 1:00 |
| **Moss-Smoked Salmon** | the same, buried in **moss** | 2 | 1:30 |
| Pit Chicken | 2 raw chicken, mushroom, rice | 2 | 1:30 |
| **Beggar's Chicken** | the same, buried in **mud** | 2 + 1 | 2:00 |
| Ash Bread | 2 wheat dough | 3 | 0:45 |
| **Sand-Baked Bread** | the same, buried in **sand** | 3 | 0:45 |

## For modpacks

Recipes go in `data/<namespace>/recipe/`. `soil` is optional; a recipe that names one wins over a plain recipe with the same ingredients.

```json
{
  "type": "buried_delight:pit_cooking",
  "ingredients": [{ "tag": "c:foods/raw_chicken" }, { "item": "minecraft:kelp" }],
  "soil": "buried_delight:mud",
  "result": { "id": "minecraft:cooked_chicken", "count": 2 },
  "cook_time": 1200,
  "experience": 1.0
}
```

Soils go in `data/<namespace>/buried_delight/soil/`. Every field except `blocks` is optional.

```json
{
  "blocks": "#mypack:volcanic_soils",
  "extra_servings": 0,
  "eat_time_multiplier": 1.0,
  "clears_harmful_effect": false
}
```

Name a new soil with the language keys `soil.<namespace>.<name>` and `soil.<namespace>.<name>.bonus`. The item tags `buried_delight:pit_covers` and `buried_delight:leaf_wraps` decide what can bury and wrap a pit.

## Not in this prototype

Clay, snow and soul soil; buried crocks that age over days; animals that sniff out and dig up food; lost larders in villages and trail ruins.

## Development

Build the jar into `build/libs`:

```bash
./gradlew build
```

Play with Farmer's Delight and JEI loaded:

```bash
./gradlew runClient
```

Run the game tests in `src/gametest`:

```bash
./gradlew runGameTestServer
```
