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
| `shadows` | The shadow post and the rocks that mark its tip. It draws no conclusion from the shadow: no text, no number | core, climate, geology |
| `animals` | Fleeing, charging and scavenging animals, winning their trust, and shearing | core, wounds, corpse, butchering |
| `tracking` | Footprints and blood trails | core, wounds, butchering |
| `traps` | Snares, covered pits, stakes, and bait | core |
| `hides` | Scraping and drying hides, pelts, leather, fur clothes and the pelt bed | core, climate, butchering |
| `pottery` | Building, drying and firing clay pots; jars | core, climate, thirst |
| `cooking` | The cooking pot: stews, dye baths, boiled water, salt; flour, dough and bread | core, thirst, food, pottery, refining |
| `preserving` | The drying rack, smoking and salting | core, climate, thirst, food |
| `baskets` | Willow, baskets, the gathering basket and fish traps | core, climate, food |
| `flax` | Growing flax, soaking, combing and spinning it; rope and linen | core, climate, harvest, preserving |
| `plants` | Wild plants to gather and to start a field with, field crops, and planting trees from their fruit | core, growing, cooking, refining, preserving |
| `woods` | The wood of trees that vanilla does not have, and all that is made of it | core, material |
| `youngtrees` | Thin young trees between the sapling and the tall tree, cutting them, and the poles they give | core, plants, woods |
| `trunks` | The wood of grown trees: as thick as the size of the tree, boughs, the twigs in leaves, and what of a crown can be touched | core, climate, growing, youngtrees |
| `carts` | Mine carts, trains and rails | core, geology |
| `refining` | Crushing chunks, sorting the mineral out, and hammering copper | core, material, geology, tools |
| `boats` | Hollowing two logs into a boat, with an axe and with fire | core |
| `charcoal` | Woodpiles that turn into charcoal under earth | core |
| `kiln` | The kiln and its heat, for pots and copper | core, pottery, refining |
| `ruins` | What is left in vanilla structures, and which of them exist | core, material, tools, fire, carts, refining, kiln |
| `growing` | When plants grow, freeze, spread and shed their leaves; rich soil and compost | core, climate |
| `vanilla` | Vanilla things that are removed or changed | core |
| `debug` | `/fromashes here` and `/fromashes survey` | core, geology, climate, warmth, thirst |
| `mixin` | Hooks into Minecraft. They only pass calls on | core, animals, baskets, biomes, butchering, climate, corpse, fire, geology, growing, harvest, ruins, trunks, whetstone, wounds, youngtrees |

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

**A wild plant:** one line in `Plants`, and four files with its name: a biome tag for where it grows, a feature and a placed feature for how rare it is, and a loot table. List it in `spreads_in_spring` so that it comes back. How rare it is, is the `chance` in the placed feature: one patch in that many chunks.

**A plant with its own season:** the same, but with a `Rhythm` in `Plants`: which `Stage` it has from which moment of the year. Only the date decides, so it needs no catching up. The blockstate gives each stage a model and the loot table each pickable stage its harvest. List it in `grows_in_warmth` too. Its feature places it with the state provider `from-ashes:of_the_year`, so that it looks right in new land at once. Loot can ask for a season with the condition `from-ashes:season`. For one that can be sown, use `sown`, whose item is its seeds. `Rhythm.between` sets the climate it can bear in. A fruit or nut that grows into a tree is one line `Planting.grows`.

**A field crop:** one line `crop` in `Plants`, whose harvest is also its seed. It grows by warmth like wheat; the block tags `grows_in_cold` and `grows_in_heat` move that to a colder or a warmer climate, and `killed_by_frost` makes it tender. Its wild form is a wild plant of its own. `art/crop_textures.py` draws the stages.

**A wood:** one line in `Woods`, one line in `art/wood_textures.py` and one in `BoatWood` with its name in `art/boat_models.py`. Run both scripts and `./gradlew runDatagen`. `WoodJsonProvider` copies every file vanilla has for birch: models, recipes, loot, names and all tags, so everything that works with wood works with it. A tree gets it through the `trunk_provider` of its feature.

**A forest tree:** a wood, and one line `ForestTree.create` in `Plants` with its summer and autumn colour. Its leaves are drawn in grey in `forest()` of `art/plant_textures.py`, and the game colours them. The data is a tree feature `<name>_tree` for its shape and a placed feature `<name>` that says what it needs around it, such as water. Where it stands among others is in the features of type `from-ashes:mixed_trees` that replace vanilla's (`data/minecraft/worldgen/feature/trees_*.json`): each kind with its share of the trees and the coldest and hottest year it bears, and in `rest` what vanilla had there. A kind that finds no place leaves it to the next, so the forest stays as dense. Leaves that fall go in `sheds_leaves`.

**The shape of a tree** is one line in `art/tree_shapes.py`, for our trees and for vanilla's, which writes the trunk and crown of the tree feature. The trunk placer `from-ashes:limbed_trunk` has limbs from the bottom to the top of the crown: their lengths give the outline, their rise the character, and `bare`, `bare_among_trees` and `taller_among_trees` say how it grows alone and in a wood (biome tag `thick_woods`, or trees around a sapling). `from-ashes:tiered_crown` is the cone of a spruce, `from-ashes:hanging_twigs` a curtain. Leaves with a texture of the kind `strand` in the atlas are drawn as long twigs where they hang.

**A fruit tree:** one line `FruitTree.create` in `Plants`, with its year, and one `Planting.grows` for what it grows from. The data is a tree feature `<name>_tree` (the foliage placer `from-ashes:round_crown` gives a round crown or a bush, `from-ashes:palm_crown` a palm), a placed feature and biome tag `<name>_trees`, loot for the leaves and the sapling, and three thin textures that lie over the leaves: `<name>_blossom`, `<name>_unripe` and `<name>_fruit`. List the leaves in `leaves`, `grows_in_warmth` and, if it goes bare, `sheds_leaves`. One that does not is `FruitTree.evergreen`, with leaves in their own colour. The placed feature asks the block predicate `from-ashes:climate_suits`, so that none stands where it would never bear.

## Textures

`art/generate_textures.py` draws the mod's textures, `art/ground_textures.py` draws rock and soil as seamless pictures of 8 by 8 blocks (`GroundTextures` shows each block its part), `art/plant_textures.py` puts wild plants together from stalks, leaves and flowers, `art/crop_textures.py` redraws vanilla's crops in the same hand, and `art/vanilla_textures.py` redraws other vanilla ones that clash. They explain their rules at the top. To replace one with hand-drawn art, save over it and remove it from the script.

## Checks

| Command | What it checks |
|---|---|
| `./gradlew test` | Geology, climate, tool numbers and module boundaries, in seconds |
| `./gradlew runGameTest` | The first steps of the stone age, inside a real server |
| `./gradlew runClientGameTest` | A new world in the real client, with screenshots in `build/run/clientGameTest/screenshots` |

To run one set of screenshots, set the environment variable `ASHES_SCREENSHOTS` to its class name, such as `HudScreenshots`. `LandformScreenshots` also measures what the shape of the land costs in world generation, when `ASHES_TIMING` is set to a number of extra rounds.

None of them touch the worlds in `run/saves`.
