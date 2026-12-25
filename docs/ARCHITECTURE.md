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
| `butchering` | Dead animals, cutting them up and dragging them home | core, food |
| `tally` | Counting days by cutting notches in a bone. It may not ask for the season or the time | core |
| `shadows` | The shadow post and the rocks that mark its tip, and the hanging lodestone. It draws no conclusion from the shadow: no text, no number | core, climate, geology |
| `animals` | Fleeing, charging and scavenging animals, winning their trust, and shearing | core, wounds, corpse, butchering |
| `tracking` | Footprints and blood trails | core, wounds, butchering |
| `traps` | Snares, covered pits, stakes, and bait | core |
| `masonry` | Building with stone: every rock in every form, such as cobble, bricks and pillars | core, geology |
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
| `kiln` | The kiln and its heat, for pots, copper and lime | core, geology, pottery, refining |
| `quarry` | Hammer and chisel, and cracking rock with fire and water | core, material, geology, masonry, refining, fire, thirst, warmth |
| `ruins` | What is left in vanilla structures, and which of them exist | core, material, tools, fire, carts, refining, kiln |
| `growing` | When plants grow, freeze, spread and shed their leaves; rich soil and compost | core, climate |
| `vanilla` | Vanilla things that are removed or changed | core |
| `debug` | `/fromashes here` and `/fromashes survey` | core, geology, climate, warmth, thirst |
| `mixin` | Hooks into Minecraft. They only pass calls on | core, animals, baskets, biomes, butchering, climate, corpse, fire, geology, growing, harvest, ruins, whetstone, wounds |

`ModuleBoundariesTest` fails when a module uses one it should not. Change the table and the test together, and on purpose.

## Splitting it up

`core` and `material` do not know about the rest, so together they can become the library mod. No outside library is needed for now. A butchery mod, for example, would depend only on that library.

Splitting is worth it once a second mod really exists. Until then one project is easier to change.

## Rules that keep it simple

- **The ground is calculated, not stored.** `Geology` works out the rock and the concentrations at any position from the world seed. Generation and loose rocks ask it, so they always agree. It does not touch Minecraft, so it can be tested in seconds.
- **A block is its composition.** `Geology` only chooses which block goes where. What a block consists of stands in one table, `RockVariety`. `Extraction` takes that and the way of mining, and says what comes out. Datagen writes the loot tables for digging from it; the other ways take a block apart with `Extraction.roll`. Nothing about a block may depend on its position.
- **A chunk of rock carries its traces.** It holds what the plain rock holds, and so does its dust, so three chunks and the plain block are the same thing, and going from one to the other gains nothing. `Extraction` gives a richer rock as such chunks plus what is left over.
- **Bodies first, borders after.** `Geology.Column.rock` draws smooth bodies and beds, and `Landforms` and the signs on the surface go by it. `RockBorders` then decides what really lies near a border: it makes it uneven and puts rock in between, without moving anything by more than a few blocks. `GeologyMaterialRule` does the same for the change from soil to rock. To see how a block came to be where it is, ask `Column.variety`.
- **Rock shapes the land, never the other way round.** `Landforms` only reads the region and the beds from `Geology`. `LandformFunction` adds its result to vanilla's `offset` (the height of the land), and `depth` and `preliminary_surface_level` use that sum, so ground, soil and water move together. Amplified worlds are left alone.
- **Properties, not special cases.** A tool looks at its material's numbers. Nothing in the code says "if obsidian".
- **Data before code.** Materials, recipes and tags are JSON, so a modpack can change them.
- **Season source can be swapped.** Everything asks `Seasons`. Another mod can take over with `Seasons.use(...)`.

## Adding things

**A material** (such as copper for tools): add `data/from-ashes/from-ashes/material/<name>.json` and a name in the language file.

**A variety of a rock:** a line in `RockVariety` with its shares, a hardness in `GeologyBlocks`, a name, and the limits in `Geology.variety` between which it belongs. Draw it in `art/ground_textures.py`, on top of the picture of its rock so that the two fit, and run datagen. The script also cuts the strips out of it that run over other ground. `GroundTextures` lays them over whichever comes earlier in the enum. If it lies between two rocks, give the shares of the other rocks as well, and a place in `RockBorders`; it should hold no more of a mineral than its rocks do, or it gives loose bits. `GeologyTest` prints how much of everything there is in a world.

**A rock:**
1. Add it to `Rock` and `RockVariety`, and to `Geology.Column.rock` so it has a place in the world. Decide in `Landforms` how it shapes the land; without that, the land stays as it was.
2. Give it a hardness in `GeologyBlocks`.
3. Add its material and names.
4. Add palettes to `art/generate_textures.py` and a look to `art/ground_textures.py`, and run both. Then run `art/masonry_textures.py`, which draws its cobble and cut stone from that; give it a carving there.
5. Run `./gradlew runDatagen`, which writes the models, drops and tags, and for its cobble and cut stone the recipes too.

**A form of cut stone:** a line in `Form` with the parts it has, a recipe in `MasonryFiles`, a picture in `art/masonry_textures.py` and names. All rocks get it. The whitewashed forms are no recipe: `Form.bare()` says what lies under the lime.

**A second use:** everything needs at least two. Many jobs are an item tag, so that a module does not have to know the item: `temper`, `loosens_hair`, `cures_hides`, `whitewash`, `lamp_panes`, `chisels` (and `brittle_chisels` for what breaks soon). What the kiln makes is a line in `Kilns`. `TwoUsesTests` counts the uses of everything that comes out of the ground; a new tag that is a job goes in its list.

**A way of mining:** a line in `Extraction` says how much comes out as chunks, bits and dust, and how much is lost. `quarry` has the two besides digging. Ask `GeologyBlocks.untouched` before changing rock that nobody hit: plain rock that a player laid has `laid=true` and is not ground.

**A mineral:** the same, with `Mineral` and its host rock. In `Geology`, give it a field that decides where its bodies are. The textures need a pattern of flecks, which the script grows to any amount. A mineral that only comes along with others has no host and no field, only shares in `RockVariety`, a clean item in `Refining`, and its yields in `Refinable`.

**A recipe:** put it in `data/from-ashes/recipe`. Datagen adds it to the recipe book, where it appears once you hold one of its ingredients.

**A dye:** a plant that gives its colour in the cooking pot goes in the item tag `dye_stuffs/<colour>`; the tooltip follows by itself. Food always becomes stew, so leave that out. Something that is only ground up is an ordinary recipe.

**Something to mend:** a recipe of type `from-ashes:mending` says which tool, which item, what goes into it, and which share of its life comes back.

**An age:** a new module, or a few. Add them to `FromAshes` and to the table above.

**A wild plant:** one line in `Plants`, and four files with its name: a biome tag for where it grows, a feature and a placed feature for how rare it is, and a loot table. List it in `spreads_in_spring` so that it comes back.

## Textures

`art/generate_textures.py` draws the mod's textures, `art/ground_textures.py` draws rock and soil as seamless pictures of 8 by 8 blocks (`GroundTextures` shows each block its part), `art/masonry_textures.py` draws what is built of rock, and `art/vanilla_textures.py` redraws vanilla ones that clash. All explain their rules at the top. To replace one with hand-drawn art, save over it and remove it from the script.

## Checks

| Command | What it checks |
|---|---|
| `./gradlew test` | Geology, climate, tool numbers and module boundaries, in seconds |
| `./gradlew runGameTest` | The first steps of the stone age, inside a real server |
| `./gradlew runClientGameTest` | A new world in the real client, with screenshots in `build/run/clientGameTest/screenshots` |

To run one set of screenshots, set the environment variable `ASHES_SCREENSHOTS` to its class name, such as `HudScreenshots`. `LandformScreenshots` also measures what the shape of the land costs in world generation, and `BorderScreenshots` what the blended edges cost, when `ASHES_TIMING` is set to a number of extra rounds.

None of them touch the worlds in `run/saves`.
