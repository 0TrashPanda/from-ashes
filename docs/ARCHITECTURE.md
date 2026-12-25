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
| `land` | Continents, mountain ranges and valleys of new worlds | core |
| `tools` | Tools made of a head, a handle and a binding | core, material |
| `knapping` | Striking shards off rocks | core, material, geology, tools |
| `whetstone` | Grinding things into shape, and metal tools sharp again | core, material, tools |
| `harvest` | What hands can break, fibre, cord and bark, honey in a bowl | core |
| `climate` | Seasons and temperature | core |
| `far` | The season in the far land of Distant Horizons, if that mod is there | core, climate |
| `warmth` | Body temperature: weather, walls, fires, water and clothes | core, climate |
| `fire` | Campfires with fuel, fire tools and torches that burn down | core |
| `lamp` | The fat lamp: filling, burning by the clock, and light | core |
| `thirst` | Drinking, water quality and boiling | core, climate, warmth |
| `food` | Spoiling and a varied diet | core, climate |
| `wounds` | Bleeding, broken bones and deep wounds, their treatment, and slow healing | core, warmth, thirst, food |
| `disease` | Upset stomach, infection, chill and scurvy | core, warmth, thirst, food, wounds |
| `corpse` | The body you leave behind, and waking up weak | core, warmth, thirst |
| `butchering` | Dead animals, cutting them up and dragging them home | core, food |
| `tally` | Counting days by cutting notches in a bone. It may not ask for the season or the time | core |
| `shadows` | The shadow post and the rocks that mark its tip. It draws no conclusion from the shadow: no text, no number | core, climate, geology |
| `animals` | Fleeing, charging and scavenging animals, winning their trust, and shearing | core, wounds, corpse, butchering |
| `tracking` | Footprints and blood trails | core, climate, wounds, butchering |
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
| `debug` | `/fromashes here` and `/fromashes survey` | core, geology, climate, warmth, thirst |
| `mixin` | Hooks into Minecraft. They only pass calls on | core, animals, baskets, biomes, butchering, climate, corpse, fire, geology, growing, harvest, land, ruins, whetstone, wounds |

`ModuleBoundariesTest` fails when a module uses one it should not. Change the table and the test together, and on purpose.

## Splitting it up

`core` and `material` do not know about the rest, so together they can become the library mod. No outside library is needed for now. A butchery mod, for example, would depend only on that library.

Splitting is worth it once a second mod really exists. Until then one project is easier to change.

## Rules that keep it simple

- **The ground is calculated, not stored.** `Geology` works out the rock and the concentrations at any position from the world seed. Generation, drops and loose rocks all ask it, so they always agree. It does not touch Minecraft, so it can be tested in seconds.
- **Rock shapes the land, never the other way round.** `Landforms` only reads the region and the beds from `Geology`. `LandformFunction` adds its result to vanilla's `offset` (the height of the land), and `depth` and `preliminary_surface_level` use that sum, so ground, soil and water move together. Amplified worlds are left alone.
- **The land is one calculation.** `Land` works out the height of a place, and also how far inland, how high in a range and how close to a river it is. It does not touch Minecraft. `LandFunction` hands these numbers to world generation as `from-ashes:land`, and `LandClimate` turns them into the numbers vanilla picks biomes by, so mountain biomes are always on mountains.
- **Old worlds keep their terrain.** A world stores the names of its dimension type and noise settings. New worlds get `from-ashes:overworld` for both, through our copy of the world type `minecraft:normal`; older ones say `minecraft:overworld`, and those files must never use the big land (`LandTests` checks it). The size of the land is kept in `from-ashes-land-size.txt` in the world's folder. The files of the big land are written by `scripts/big_land.py` from vanilla's, so do not edit them by hand. A change to `Land` moves the terrain of worlds that already have it, so after a release it needs a new name.
- **Many threads ask at once.** Distant Horizons generates land on its own threads. Code that world generation calls may not keep state, except per thread.
- **The far land has no season in it.** What Distant Horizons stores is the land as it is all year: `StoredLand` leaves out thin snow, ice on water, white grass and very small things (tag `left_out_of_far_land`). `FarSeasons` paints today's snow, ice and leaves while the far land is drawn, from the place, the height and the date alone, and asks for a new drawing when these have changed enough. Leaves use the same colours as up close, so a new tree needs its tint registered through `LeafSeasons.color` and the tag `sheds_leaves`, and nothing else. All classes that touch the other mod are only loaded if it is there (`FarLand.isDrawn`).
- **The game picks when, `Drifts` picks where.** Snow falls and melts as often as in vanilla, at random places. From there `Drifts` takes a few steps to the place nearby whose turn it is. So patches cost no memory. `Drifts.patch` is the same noise near, far and in new land.
- **Snow around things is kept beside the blocks.** A block has room for one thing, so `SnowCover` keeps this snow in the chunk, as one small sorted array that is replaced and never changed. The plant stays the block it is. Ask `SnowCover.layers` how much snow lies somewhere, and never only for `Blocks.SNOW`. `SnowCover.holds` decides from the block itself what snow lies around: anything without a collision box, and thin poles up to 10 pixels wide. The tags are for the rest. `SnowAround` draws it on the client. Why it is done this way is in `RESEARCH.md`.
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

## Textures

`art/generate_textures.py` draws the mod's textures, `art/ground_textures.py` draws rock and soil as seamless pictures of 8 by 8 blocks (`GroundTextures` shows each block its part), and `art/vanilla_textures.py` redraws vanilla ones that clash. Both explain their rules at the top. To replace one with hand-drawn art, save over it and remove it from the script.

## Checks

| Command | What it checks |
|---|---|
| `./gradlew test` | Geology, climate, tool numbers and module boundaries, in seconds |
| `./gradlew runGameTest` | The first steps of the stone age, inside a real server |
| `./gradlew runClientGameTest` | A new world in the real client, with screenshots in `build/run/clientGameTest/screenshots` |

To run one set of screenshots, set the environment variable `ASHES_SCREENSHOTS` to its class name, such as `HudScreenshots`. `LandformScreenshots` also measures what the shape of the land costs in world generation, when `ASHES_TIMING` is set to a number of extra rounds.

None of them touch the worlds in `run/saves`.
