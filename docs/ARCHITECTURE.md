# How the code is organised

The mod has to grow through many ages, and parts of it may become separate mods. So it is built from modules that each do one thing and know as little as possible about each other.

## Modules

Every package under `dev.trashpanda.fromashes` is a module with one class that implements `AshesModule`. `FromAshes` starts them in order.

| Module | What it does | May use |
|---|---|---|
| `core` | Registering things, config, creative tab | nothing |
| `material` | What things are made of: hardness, toughness, sharpness, colour | core |
| `geology` | Rocks, soils, minerals and world generation | core, material |
| `biomes` | Which vanilla biomes exist, and what takes the place of the others | core |
| `tools` | Tools made of a head, a handle and a binding | core, material |
| `knapping` | Striking shards off rocks | core, material, geology, tools |
| `whetstone` | Grinding things into shape, and metal tools sharp again | core, material, tools |
| `harvest` | What hands can break, fibre, cord and bark, honey in a bowl | core |
| `climate` | Seasons and temperature | core |
| `warmth` | Body temperature: weather, walls, fires, water and clothes | core, climate |
| `fire` | Campfires with fuel, fire tools and torches that burn down | core |
| `lamp` | The fat lamp: filling, burning by the clock, and light | core |
| `thirst` | Drinking, water quality and boiling | core, warmth |
| `food` | Spoiling and a varied diet | core, climate |
| `wounds` | Bleeding, broken bones and deep wounds, their treatment, and slow healing | core, warmth, thirst, food |
| `disease` | Upset stomach, infection, chill and scurvy | core, warmth, thirst, food, wounds |
| `corpse` | The body you leave behind, and waking up weak | core, warmth, thirst |
| `wildlife` | Animals of our own: what they are, where they live, antlers, births in spring, birds and their nests | core, climate |
| `butchering` | Dead animals, cutting them up and dragging them home | core, food, wildlife |
| `tally` | Counting days by cutting notches in a bone. It may not ask for the season or the time | core |
| `shadows` | The shadow post and the rocks that mark its tip. It draws no conclusion from the shadow: no text, no number | core, climate, geology |
| `animals` | Fleeing, charging and scavenging animals, winning their trust, and shearing | core, wounds, corpse, butchering, wildlife |
| `balance` | How many of each kind live in every area: hunting makes them rare, time brings them back | core, animals, wildlife |
| `tracking` | Footprints, droppings and blood trails | core, wounds, butchering |
| `traps` | Snares, covered pits, stakes, and bait | core |
| `hides` | Scraping and drying hides, pelts, leather, fur clothes and the pelt bed | core, climate, butchering |
| `pottery` | Building, drying and firing clay pots; jars | core, climate, thirst |
| `cooking` | The cooking pot: stews, dye baths, boiled water, salt; flour, dough and bread | core, thirst, food, pottery, refining |
| `preserving` | The drying rack, smoking and salting | core, climate, thirst, food |
| `baskets` | Willow, baskets, the gathering basket and fish traps | core, climate, food |
| `flax` | Growing flax, soaking, combing and spinning it; rope and linen | core, climate, harvest, preserving |
| `plants` | Wild plants to gather and to start a field with | core |
| `carts` | Mine carts, trains and rails | core, geology |
| `refining` | Crushing chunks, sorting the mineral out, and hammering copper | core, material, geology, tools |
| `boats` | Hollowing two logs into a boat, with an axe and with fire | core |
| `charcoal` | Woodpiles that turn into charcoal under earth | core |
| `kiln` | The kiln and its heat, for pots and copper | core, pottery, refining |
| `ruins` | What is left in vanilla structures, and which of them exist | core, material, tools, fire, carts, refining, kiln |
| `growing` | When plants grow, freeze, spread and shed their leaves; rich soil and compost | core, climate |
| `vanilla` | Vanilla things that are removed or changed | core |
| `debug` | `/fromashes here`, `/fromashes animals` and `/fromashes survey` | core, balance, geology, climate, warmth, thirst |
| `mixin` | Hooks into Minecraft. They only pass calls on | core, animals, balance, baskets, biomes, butchering, climate, corpse, fire, geology, growing, harvest, ruins, whetstone, wounds |

`ModuleBoundariesTest` fails when a module uses one it should not. Change the table and the test together, and on purpose.

## Splitting it up

`core` and `material` do not know about the rest, so together they can become the library mod. No outside library is needed for now. A butchery mod, for example, would depend only on that library.

Splitting is worth it once a second mod really exists. Until then one project is easier to change.

## Rules that keep it simple

- **The ground is calculated, not stored.** `Geology` works out the rock and the concentrations at any position from the world seed. Generation, drops and loose rocks all ask it, so they always agree. It does not touch Minecraft, so it can be tested in seconds.
- **Rock shapes the land, never the other way round.** `Landforms` only reads the region and the beds from `Geology`. `LandformFunction` adds its result to vanilla's `offset` (the height of the land), and `depth` and `preliminary_surface_level` use that sum, so ground, soil and water move together. Amplified worlds are left alone.
- **Properties, not special cases.** A tool looks at its material's numbers. Nothing in the code says "if obsidian".
- **Data before code.** Materials, recipes and tags are JSON, so a modpack can change them.
- **Season source can be swapped.** Everything asks `Seasons`. Another mod can take over with `Seasons.use(...)`.

## Adding things

**A material** (such as copper for tools): add `data/from-ashes/from-ashes/material/<name>.json` and a name in the language file.

**A rock:**
1. Add it to `Rock`, and to `Geology.Column.rock` so it has a place in the world. Decide in `Landforms` how it shapes the land; without that, the land stays as it was.
2. Give it a hardness in `GeologyBlocks`.
3. Add its material and names.
4. Add palettes to `art/generate_textures.py` and a look to `art/ground_textures.py`, and run both.
5. Run `./gradlew runDatagen`, which writes the models, drops and tags.

**A mineral:** the same, with `Mineral` and its host rock. In `Geology`, give it a field that decides where its bodies are. The textures need a pattern of flecks, and the script grows it into four amounts.

**A recipe:** put it in `data/from-ashes/recipe`. Datagen adds it to the recipe book, where it appears once you hold one of its ingredients.

**A dye:** a plant that gives its colour in the cooking pot goes in the item tag `dye_stuffs/<colour>`; the tooltip follows by itself. Food always becomes stew, so leave that out. Something that is only ground up is an ordinary recipe.

**An age:** a new module, or a few. Add them to `FromAshes` and to the table above.

**A wild plant:** one line in `Plants`, and four files with its name: a biome tag for where it grows, a feature and a placed feature for how rare it is, and a loot table. List it in `spreads_in_spring` so that it comes back.

**An animal.** All of ours are one class, `WildAnimal`, and `WildBird` for those that fly; what makes them different is data. For the next one:

1. *Look:* a shape, a coat and poses in `art/animals.py` or a file next to it (`small_game.py`, `predators.py`; all birds are one function with other sizes), for the grown animal and the young. Run it with a folder as argument and look at the sheets from the side, the front and in motion before you start the game. The script writes `animal_models/<name>.json` and the textures. The renderer needs a pose for `dead`; a `Posture` without a pose of its name just shows nothing. Walking and running follow from the names of the legs, two or four, and wings beat when they are called `left_flight` and so on. A shape may also say `gait: "hop"`, `scale` and `head` (for young that use the shape of the grown ones) and `flap`. Markings are never rectangles: `blotch(...)` paints uneven lumps that run over the edges of the boxes.
2. *Body:* one entry in `Wildlife` with a `Kind`: sizes, speed, voice, food, family, how many meals it takes to trust people, its habits (`Habit`), how it flies (`flies(...)`), and how often it spawns in what herd. `tames(...)` gives it a farm animal to end up as; it then needs coats named `<name>_tame1_1` and `<name>_young_tame1_1` and so on: the generation, and one of three looks. The spawn egg comes with it. In the client, one line `WildAnimalRenderer.register(name, malesLookDifferent, winterCoat, tameCoats, shadow)`.
3. *Behaviour:* one line in `Species`: health, sight in the woods and in the open, speed, temper, and how far the herd hears an alarm. Fleeing, charging, trust and wounds follow from it.
4. *Dead:* one line in `Cuts` with its parts and how heavy it drags, and a loot table `entities/<name>` for when butchering is off.
5. *Tags:* biome tag `<name>` (where it lives), item tag `food/<name>` (what it eats, also as bait: add it to `bait`), entity tag `tracks/<shape>` for its prints. If it is a meat eater, has tusks, or fits in a snare, the tags for that are next to them.
6. *Names and pictures:* `entity.from-ashes.<name>` and the spawn egg in the language file, with the item's model and texture. New meat goes in the tags for spoiling, drying and diet.

`AnimalFilesTest` says which file, name or pose is missing. `WildlifeScreenshots` shows every pose in a row, `WildlifeNatureScreenshots` puts the animals in a real forest and counts what the land spawned. A new shape of footprint needs a `MarkBlock.Kind` and its textures; something only one animal does (such as antlers) becomes a `Habit` or a field of `Kind`, never a check for the animal.

How rare an animal is, is the one weight in `Wildlife`. Something that only birds do is in `WildBird`: `FlyGoal` steers by the height map instead of searching a path, so a flock in the air is cheap. Birds that are away for the winter are not entities but lines in `AwayBirds`, by the place they come back to. An animal with a better way out than running overrides `escapes(...)`, which `FleeGoal` asks first.

Measured in one world: 240 of our animals close to the player cost the server 2 ms per tick, and 3 ms while all of them flee.

**A hunter** has `Habit.HUNTS`, and the entity tag `prey/<name>` says what it is after. `HuntGoal` kills, `animals.ScavengeGoal` eats the carcass like any other, `RestGoal` does naps and the winter sleep. Being near its young or a carcass makes it stand its ground (`Animals.guards`), and `ChargeGoal` lets hunters warn before they run. `prey/wolf` and `prey/wolf_weak` are for vanilla's wolves. Hunters and scavengers only go for what `Ways.canGetTo` finds a way to, so nothing behind a fence keeps them busy. `Habit.LONER` makes a group one mother and her young.

**Balance** holds for every animal in every biome of the overworld, also those of other mods, without a list. `Nature` works out what an area of 8 by 8 chunks should have from the spawn list of its biomes. `Stocks` keeps in the save how far a kind is from that, only for areas where something is unusual. `FoodWeb` is plain maths with unit tests: it lets days pass in one go when somebody comes near, so nothing ticks in unloaded land. `Balance` counts the kills, and every two seconds looks at one loaded area near a player, where a herd may walk in or a hunter leave. Vanilla no longer adds land animals to existing land by itself (`NaturalSpawnerMixin`); fish and bats come less often where they are rare. Who eats whom is only in the `prey/` tags, for vanilla's hunters too. A new way of taking animals that does not kill them calls `Balance.taken`. `/fromashes animals` shows the numbers of the area to an operator. Game tests switch the balance off, because they kill too many in one place. `BalanceCensus` lets days pass in real land and logs who lives there.

`WildlifeCensus` travels to every kind of land and writes in the log what lives there. Run it when you change a weight or a biome tag.

Kept in the save per animal: male or female, antlers, how tame it is and when it was last fed, the last day it was seen and the last year it had young. Animals that were away in unloaded land catch up when you come back.

## Textures

`art/generate_textures.py` draws the mod's textures, `art/animals.py` draws and shapes our own animals, `art/ground_textures.py` draws rock and soil as seamless pictures of 8 by 8 blocks (`GroundTextures` shows each block its part), and `art/vanilla_textures.py` redraws vanilla ones that clash. Both explain their rules at the top. To replace one with hand-drawn art, save over it and remove it from the script.

## Checks

| Command | What it checks |
|---|---|
| `./gradlew test` | Geology, climate, tool numbers and module boundaries, in seconds |
| `./gradlew runGameTest` | The first steps of the stone age, inside a real server |
| `./gradlew runClientGameTest` | A new world in the real client, with screenshots in `build/run/clientGameTest/screenshots` |

To run one set of screenshots, set the environment variable `ASHES_SCREENSHOTS` to its class name, such as `HudScreenshots`. `LandformScreenshots` also measures what the shape of the land costs in world generation, when `ASHES_TIMING` is set to a number of extra rounds.

None of them touch the worlds in `run/saves`.
