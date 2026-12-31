# How the code is organised

The mod has to grow through many ages, and parts of it may become separate mods. So it is built from modules that each do one thing and know as little as possible about each other.

## Modules

Every package under `dev.trashpanda.fromashes` is a module with one class that implements `AshesModule`. `FromAshes` starts them in order.

| Module | What it does | May use |
|---|---|---|
| `core` | Registering things, config, creative tab, and how hard a player works (`Effort`), which food, thirst and warmth read; what is picked by hand comes to the player (`HandPicked`) | nothing |
| `material` | What things are made of: hardness, toughness, sharpness, colour | core |
| `geology` | Rocks, soils, minerals and world generation | core, material |
| `biomes` | Which vanilla biomes exist, and what takes the place of the others | core |
| `land` | Continents, mountain ranges and valleys of new worlds | core |
| `rivers` | Cutting the beds, falls and banks of the rivers into new ground, and their current | core, geology, land, climate, thirst |
| `tools` | Tools made of a head, a handle and a binding | core, material |
| `knapping` | Striking shards off rocks, and working them on your leg | core, material, geology, tools |
| `whetstone` | Grinding things into shape, and metal tools sharp again | core, material, geology, tools, thirst |
| `harvest` | What hands can break, fibre, cord and bark, honey in a bowl | core |
| `climate` | Seasons and temperature | core |
| `weather` | Rain, storms, clouds, mist and wind that belong to a place and move, see [WEATHER.md](WEATHER.md) | core, climate |
| `far` | The season in the far land of Distant Horizons, if that mod is there | core, climate |
| `warmth` | Body temperature: weather, walls, fires, water and clothes | core, climate, weather |
| `fire` | Campfires that are laid piece by piece (`Pile` holds the rules without the game, `Campfires` puts them in the world, `Look` is what clients see), fire tools (`Strokes` times the hands, the sound and the smoke alike, `Foot` says where the tool stands, `FireClient` draws it, and `Joints` lets knees and elbows bend) and torches that burn down | core, weather |
| `lamp` | The fat lamp: filling, burning by the clock, and light | core |
| `thirst` | Drinking, water quality and boiling | core, climate, warmth, weather |
| `food` | Spoiling and a varied diet | core, climate |
| `wounds` | Bleeding, broken bones and deep wounds, their treatment, and slow healing | core, warmth, thirst, food |
| `disease` | Upset stomach, infection, chill and scurvy | core, warmth, thirst, food, wounds |
| `corpse` | The body you leave behind, and waking up weak | core, warmth, thirst |
| `wildlife` | Animals of our own: what they are, where they live, antlers, births in spring, birds and their nests | core, climate |
| `butchering` | Dead animals, cutting them up and dragging them home | core, food, wildlife |
| `tally` | Counting days by cutting notches in a bone. It may not ask for the season or the time | core |
| `shadows` | The shadow post and the rocks that mark its tip. It draws no conclusion from the shadow: no text, no number | core, climate, geology |
| `animals` | Fleeing, charging and scavenging animals, winning their trust, and shearing | core, wounds, corpse, butchering, wildlife, weather |
| `shadows` | The shadow post and the rocks that mark its tip, and the hanging lodestone. It draws no conclusion from the shadow: no text, no number | core, climate, geology |
| `shadows` | The shadow post and the rocks that mark its tip. It draws no conclusion from the shadow: no text, no number | core, climate, weather, geology |
| `animals` | Fleeing, charging and scavenging animals, winning their trust, and shearing | core, wounds, corpse, butchering, weather |
| `tracking` | Footprints and blood trails | core, wounds, butchering |
| `balance` | How many of each kind live in every area: hunting makes them rare, time brings them back | core, animals, wildlife |
| `tracking` | Footprints, droppings and blood trails | core, wounds, butchering |
| `tracking` | Footprints and blood trails | core, climate, wounds, butchering |
| `traps` | Snares, covered pits, stakes, and bait | core |
| `masonry` | Building with stone: every rock in every form, such as cobble, bricks and pillars | core, geology |
| `hides` | Scraping and drying hides, pelts, leather, fur clothes and the pelt bed | core, climate, butchering |
| `hides` | Scraping and drying hides, pelts, leather, fur clothes, the pelt bed and the leaf bed | core, climate, butchering |
| `hides` | Scraping and drying hides in a small and a large frame (`Lashing` makes the large one from four poles, `Quarters` holds its rules without the game), pelts, leather, fur clothes, the pelt bed and hangings | core, climate, butchering, youngtrees |
| `pottery` | Building, drying and firing clay pots; jars | core, climate, thirst |
| `cooking` | The cooking pot and how hot it is: stews, dye baths, tallow, boiled water, salt; flour, dough and bread | core, climate, thirst, food, pottery, refining |
| `preserving` | The drying rack, smoking and salting | core, climate, thirst, food |
| `baskets` | Willow, baskets, the gathering basket and fish traps | core, climate, food |
| `flax` | Growing flax, soaking, combing and spinning it; rope and linen | core, climate, harvest, preserving |
| `plants` | Wild plants to gather and to start a field with | core |
| `hauling` | Taking hold of heavy things and walking them along: who holds what, and where they walk. The load itself decides how it moves, by implementing `Hauled` | core |
| `carts` | Mine carts, trains and rails | core, geology, hauling |
| `plants` | Wild plants to gather and to start a field with, field crops, and planting trees from their fruit; what cut flowers become (`CutFlowers`) | core, growing, food, cooking, refining, preserving |
| `woods` | The wood of trees that vanilla does not have, and all that is made of it | core, material |
| `youngtrees` | Thin young trees between the sapling and the tall tree, felling them step by step (`Chopping`, all numbers in `Labour`), where they fall, what breaks, and how they lean or crack (`Fall` and `Pose`, without the game; `LeaningTree` is what every block of one that does not lie flat knows), and the poles they give | core, harvest, plants, woods |
| `regrowth` | A trial: forests grow back to what they were and never further, stumps and their shoots, pastures that wear out | core, climate, growing, trunks, youngtrees |
| `trunks` | The wood of grown trees: as thick as the size of the tree, boughs, the twigs in leaves, and what of a crown can be touched | core, climate, growing, youngtrees |
| `carts` | Mine carts, trains and rails | core, geology |
| `refining` | Crushing chunks, sorting the mineral out, and hammering copper | core, material, geology, tools |
| `boats` | Hollowing two logs into a boat, with an axe and with fire | core |
| `charcoal` | Woodpiles that turn into charcoal under earth, and charcoal saved from the embers of a campfire | core, fire, thirst |
| `kiln` | The kiln and its heat, for pots, copper and lime | core, geology, pottery, refining |
| `quarry` | Hammer and chisel, and cracking rock with fire and water | core, material, geology, masonry, refining, fire, thirst, warmth |
| `ruins` | What is left in vanilla structures, and which of them exist | core, material, tools, fire, carts, refining, kiln |
| `growing` | When plants grow, freeze, spread and shed their leaves; rich soil and compost | core, climate |
| `thoughts` | What the character thinks, once per player, and waiting for a quiet moment to say it | core, climate, warmth, thirst, growing, fire, weather |
| `vanilla` | Vanilla things that are removed or changed | core |
| `debug` | `/fromashes here` and `/fromashes survey` | core, geology, climate, warmth, thirst |
| `mixin` | Hooks into Minecraft. They only pass calls on | core, animals, baskets, biomes, butchering, climate, corpse, fire, geology, growing, harvest, land, ruins, whetstone, wounds |
| `mixin` | Hooks into Minecraft. They only pass calls on | core, animals, baskets, biomes, butchering, climate, corpse, fire, geology, growing, harvest, ruins, whetstone, wounds, youngtrees |
| `mixin` | Hooks into Minecraft. They only pass calls on | core, animals, baskets, biomes, butchering, climate, corpse, fire, geology, growing, harvest, ruins, thoughts, vanilla, whetstone, wounds |
| `mixin` | Hooks into Minecraft. They only pass calls on | core, animals, baskets, biomes, butchering, climate, corpse, fire, geology, growing, harvest, land, rivers, ruins, whetstone, wounds |
| `mixin` | Hooks into Minecraft. They only pass calls on | core, animals, baskets, biomes, butchering, climate, corpse, fire, geology, growing, harvest, regrowth, ruins, trunks, whetstone, wounds, youngtrees |
| `debug` | Seasons and years in `/time`; `/fromashes here`, `/fromashes animals` and `/fromashes survey` | core, balance, geology, climate, warmth, thirst |
| `mixin` | Hooks into Minecraft. They only pass calls on | core, animals, balance, baskets, biomes, butchering, climate, corpse, fire, geology, growing, harvest, ruins, whetstone, wounds |
| `debug` | `/fromashes here` and `/fromashes survey` | core, geology, climate, weather, warmth, thirst |
| `mixin` | Hooks into Minecraft. They only pass calls on | core, animals, baskets, biomes, butchering, climate, corpse, fire, geology, growing, harvest, land, ruins, weather, whetstone, wounds |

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
- **The land is one calculation.** `Land` works out the height of a place, and also how far inland, how high in a range and how close to a river it is. It does not touch Minecraft. `LandFunction` hands these numbers to world generation as `from-ashes:land`, and `LandClimate` turns them into the numbers vanilla picks biomes by, so mountain biomes are always on mountains.
- **Old worlds keep their terrain.** A world stores the names of its dimension type and noise settings. New worlds get `from-ashes:overworld` for both, through our copy of the world type `minecraft:normal`; older ones say `minecraft:overworld`, and those files must never use the big land (`LandTests` checks it). The size of the land is kept in `from-ashes-land-size.txt` in the world's folder. The files of the big land are written by `scripts/big_land.py` from vanilla's, so do not edit them by hand. A change to `Land` moves the terrain of worlds that already have it, so after a release it needs a new name.
- **Rivers are part of the land.** `RiverMap` works out where they run from the land alone: rain falls on a net of points and runs down to the sea. It does this one square at a time, and looks as far around as it needs until nothing outside can change the result, so chunks and threads never have to agree on anything. `Land` lays the valleys, so biomes, soil and Distant Horizons see them too; `RiverBeds` cuts the water, the falls and tight banks into each new chunk.
- **A current is kept with its chunk.** River water is made of still blocks, which cannot tell where they run. `Currents` keeps the direction and speed of each column with the chunk. Boats, items, ice and drinking water ask it. What a player builds or digs later does not change it.
- **Many threads ask at once.** Distant Horizons generates land on its own threads. Code that world generation calls may not keep state, except per thread.
- **The far land has no season in it.** What Distant Horizons stores is the land as it is all year: `StoredLand` leaves out thin snow, ice on water, white grass and very small things (tag `left_out_of_far_land`). `FarSeasons` paints today's snow, ice and leaves while the far land is drawn, from the place, the height and the date alone, and asks for a new drawing when these have changed enough. Leaves use the same colours as up close, so a new tree needs its tint registered through `LeafSeasons.color` and the tag `sheds_leaves`, and nothing else. All classes that touch the other mod are only loaded if it is there (`FarLand.isDrawn`).
- **A campfire never sleeps.** Lithium stops the ticks of campfires on which nothing cooks, and ours burn, catch and cool in those ticks. `lithium:options` in `fabric.mod.json` turns off that one part of Lithium.
- **The game picks when, `Drifts` picks where.** Snow falls and melts as often as in vanilla, at random places. From there `Drifts` takes a few steps to the place nearby whose turn it is. So patches cost no memory. `Drifts.patch` is the same noise near, far and in new land.
- **Snow around things is kept beside the blocks.** A block has room for one thing, so `SnowCover` keeps this snow in the chunk, as one small sorted array that is replaced and never changed. The plant stays the block it is. Ask `SnowCover.layers` how much snow lies somewhere, and never only for `Blocks.SNOW`. `SnowCover.holds` decides from the block itself what snow lies around: anything without a collision box, and thin poles up to 10 pixels wide. The tags are for the rest. `SnowAround` draws it on the client. Why it is done this way is in `RESEARCH.md`.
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

**A fat or oil:** the item tag `works_as_fat` makes it do for hides, lamps, waterskins, stew and as fuel, whatever fat does. Put it in `lasting_fat` instead when it does not go bad: that one is part of `works_as_fat`, and pemmican needs it. An item that comes in a bowl is not for hides, which do not give the bowl back. `renders` is what melts to tallow in the cooking pot, `scoops` takes things out of hot liquid, and `smoky_lamp_fuel` burns shorter in a lamp.

**A way of mining:** a line in `Extraction` says how much comes out as chunks, bits and dust, and how much is lost. `quarry` has the two besides digging. Ask `GeologyBlocks.untouched` before changing rock that nobody hit: plain rock that a player laid has `laid=true` and is not ground.

**A mineral:** the same, with `Mineral` and its host rock. In `Geology`, give it a field that decides where its bodies are. The textures need a pattern of flecks, which the script grows to any amount. A mineral that only comes along with others has no host and no field, only shares in `RockVariety`, a clean item in `Refining`, and its yields in `Refinable`.

**A recipe:** put it in `data/from-ashes/recipe`. Datagen adds it to the recipe book, where it appears once you hold one of its ingredients.

**A dye:** a plant that gives its colour in the cooking pot goes in the item tag `dye_stuffs/<colour>`; the tooltip follows by itself. Food always becomes stew, so leave that out. Something that is only ground up is an ordinary recipe.

**Something to mend:** a recipe of type `from-ashes:mending` says which tool, which item, what goes into it, and which share of its life comes back.

**An age:** a new module, or a few. Add them to `FromAshes` and to the table above.

**A wild plant:** one line in `Plants`, and four files with its name: a biome tag for where it grows, a feature and a placed feature for how rare it is, and a loot table. List it in `spreads_in_spring` so that it comes back. How rare it is, is the `chance` in the placed feature: one patch in that many chunks.

**Something picked high up:** give it with `HandPicked.drop`, not `popResource`, so that it does not stay in the tree. For blocks whose drops come from vanilla's code there are the block tags `comes_to_hand_when_used` and `comes_to_hand_when_broken`.

**A plant with its own season:** the same, but with a `Rhythm` in `Plants`: which `Stage` it has from which moment of the year. Only the date decides, so it needs no catching up. The blockstate gives each stage a model and the loot table each pickable stage its harvest. List it in `grows_in_warmth` too. Its feature places it with the state provider `from-ashes:of_the_year`, so that it looks right in new land at once. Loot can ask for a season with the condition `from-ashes:season`. For one that can be sown, use `sown`, whose item is its seeds. `Rhythm.between` sets the climate it can bear in. A fruit or nut that grows into a tree is one line `Planting.grows`.

**A flower that withers in winter:** list it in the block tag `withers_in_winter`, also one of another mod. `Flowers` works out from the date and the place whether it is withered; the block never changes. `FlowerSeasons` shows dry stalks instead, `FarSeasons` colours them in the far land, and `CutFlowers` replaces what the block would drop. When only flowers change, `LeafSeasons` draws only the chunk sections again that hold such flowers and where the cold can have reached them, six chunks per tick. An item tag `dries/<colour>_flowers` says what a flower becomes on the drying rack, the item tag `wilts` that it wilts to dry stalks when its days are over, and the block tag `blooms_in_winter` lists those that bloom in the cold.

**A field crop:** one line `crop` in `Plants`, whose harvest is also its seed. It grows by warmth like wheat; the block tags `grows_in_cold` and `grows_in_heat` move that to a colder or a warmer climate, and `killed_by_frost` makes it tender. Its wild form is a wild plant of its own. `art/crop_textures.py` draws the stages.

**A wood:** one line in `Woods`, one line in `art/wood_textures.py` and one in `BoatWood` with its name in `art/boat_models.py`. Run both scripts and `./gradlew runDatagen`. `WoodJsonProvider` copies every file vanilla has for birch: models, recipes, loot, names and all tags, so everything that works with wood works with it. A tree gets it through the `trunk_provider` of its feature.

**A forest tree:** a wood, and one line `ForestTree.create` in `Plants` with its summer and autumn colour. Its leaves are drawn in grey in `forest()` of `art/plant_textures.py`, and the game colours them. The data is a tree feature `<name>_tree` for its shape and a placed feature `<name>` that says what it needs around it, such as water. Where it stands among others is in the features of type `from-ashes:mixed_trees` that replace vanilla's (`data/minecraft/worldgen/feature/trees_*.json`): each kind with its share of the trees and the coldest and hottest year it bears, and in `rest` what vanilla had there. A kind that finds no place leaves it to the next, so the forest stays as dense. Leaves that fall go in `sheds_leaves`.

**The shape of a tree** is one line in `art/tree_shapes.py`, for our trees and for vanilla's, which writes the trunk and crown of the tree feature. The trunk placer `from-ashes:limbed_trunk` has limbs from the bottom to the top of the crown: their lengths give the outline, their rise the character, and `bare`, `bare_among_trees` and `taller_among_trees` say how it grows alone and in a wood (biome tag `thick_woods`, or trees around a sapling). `from-ashes:tiered_crown` is the cone of a spruce, `from-ashes:hanging_twigs` a curtain. Leaves with a texture of the kind `strand` in the atlas are drawn as long twigs where they hang.

**What a falling young tree does to a block:** one line in a tag. `gives_way_to_trees` lies flat under it, `bends_aside_for_trees` lets it past, `crushed_by/young_trees` breaks and drops. Everything else stops it, also blocks of other mods.

**A fruit tree:** one line `FruitTree.create` in `Plants`, with its year, and one `Planting.grows` for what it grows from. The data is a tree feature `<name>_tree` (the foliage placer `from-ashes:round_crown` gives a round crown or a bush, `from-ashes:palm_crown` a palm), a placed feature and biome tag `<name>_trees`, loot for the leaves and the sapling, and three thin textures that lie over the leaves: `<name>_blossom`, `<name>_unripe` and `<name>_fruit`. List the leaves in `leaves`, `grows_in_warmth` and, if it goes bare, `sheds_leaves`. One that does not is `FruitTree.evergreen`, with leaves in their own colour. The placed feature asks the block predicate `from-ashes:climate_suits`, so that none stands where it would never bear.

**An animal.** All of ours are one class, `WildAnimal`, and `WildBird` for those that fly; what makes them different is data. For the next one:

1. *Look:* a shape, a coat and poses in `art/animals.py` or a file next to it (`small_game.py`, `predators.py`; all birds are one function with other sizes), for the grown animal and the young. Run it with a folder as argument and look at the sheets from the side, the front and in motion before you start the game. The script writes `animal_models/<name>.json` and the textures. The renderer needs a pose for `dead`; a `Posture` without a pose of its name just shows nothing. A pose `wade` lifts the head as the water gets deeper. Walking and running follow from the names of the legs, two or four, and wings beat when they are called `left_flight` and so on. A shape may also say `gait: "hop"`, `scale` and `head` (for young that use the shape of the grown ones), `flap`, and `lies` (how high the middle of a dead one is above the ground, and above its feet when it stood). Markings are never rectangles: `blotch(...)` paints uneven lumps that run over the edges of the boxes.
2. *Body:* one entry in `Wildlife` with a `Kind`: sizes, speed, voice, food, family, how many meals it takes to trust people, its habits (`Habit`), how it flies (`flies(...)`), and how often it spawns in what herd. `tames(...)` gives it a farm animal to end up as; it then needs coats named `<name>_tame1_1` and `<name>_young_tame1_1` and so on: the generation, and one of three looks. The spawn egg comes with it. In the client, one line `WildAnimalRenderer.register(name, malesLookDifferent, winterCoat, tameCoats, shadow)`.
3. *Behaviour:* one line in `Species`: health, sight in the woods and in the open, speed, temper, and how far the herd hears an alarm. Fleeing, charging, trust and wounds follow from it.
4. *Dead:* one line in `Cuts` with its parts and how heavy it drags, and a loot table `entities/<name>` for when butchering is off.
5. *Tags:* biome tag `<name>` (where it lives), item tag `food/<name>` (what it eats, also as bait: add it to `bait`), entity tag `tracks/<shape>` for its prints. If it is a meat eater, has tusks, or fits in a snare, the tags for that are next to them.
6. *Names and pictures:* `entity.from-ashes.<name>` and the spawn egg in the language file, with the item's model and texture. New meat goes in the tags for spoiling, drying and diet.

`AnimalFilesTest` says which file, name or pose is missing. `WildlifeScreenshots` shows every pose in a row, `WildlifeNatureScreenshots` puts the animals in a real forest and counts what the land spawned. A new shape of footprint needs a `MarkBlock.Kind` and its textures; males that are built differently get `animal_models/<name>_male.json` (as the moose); something only one animal does (such as antlers) becomes a `Habit` or a field of `Kind`, never a check for the animal.

How rare an animal is, is the one weight in `Wildlife`. `Kind.upTo` keeps it out of land that is too warm, whatever the biome, and `Nature` does not count on it there. Vanilla's animals are added to the biomes of the tag `also/<name>` (`NEWCOMERS`) and taken out of those of `without/<name>` (`MISPLACED`). Something that only birds do is in `WildBird`: `FlyGoal` steers by the height map instead of searching a path, so a flock in the air is cheap. Birds that are away for the winter are not entities but lines in `AwayBirds`, by the place they come back to. An animal with a better way out than running overrides `escapes(...)`, which `FleeGoal` asks first.

Measured in one world: 240 of our animals close to the player cost the server 2 ms per tick, and 3 ms while all of them flee.

**A hunter** has `Habit.HUNTS`, and the entity tag `prey/<name>` says what it is after. `HuntGoal` kills, `animals.ScavengeGoal` eats the carcass like any other, `RestGoal` does naps and the winter sleep. Being near its young or a carcass makes it stand its ground (`Animals.guards`), and `ChargeGoal` lets hunters, and those with `Habit.KICKS`, warn before they run. `prey/wolf` and `prey/wolf_weak` are for vanilla's wolves. Hunters and scavengers only go for what `Ways.canGetTo` finds a way to, so nothing behind a fence keeps them busy. `Habit.LONER` makes a group one mother and her young.

**Balance** holds for every animal in every biome of the overworld, also those of other mods, without a list. `Nature` works out what an area of 8 by 8 chunks should have from the spawn list of its biomes. `Stocks` keeps in the save how far a kind is from that, only for areas where something is unusual. `FoodWeb` is plain maths with unit tests: it lets days pass in one go when somebody comes near, so nothing ticks in unloaded land. `Balance` counts the kills, and every two seconds looks at one loaded area near a player, where a herd may walk in or a hunter leave. Vanilla no longer adds land animals to existing land by itself (`NaturalSpawnerMixin`); fish and bats come less often where they are rare. Who eats whom is only in the `prey/` tags, for vanilla's hunters too. A new way of taking animals that does not kill them calls `Balance.taken`. `/fromashes animals` shows the numbers of the area to an operator. Game tests switch the balance off, because they kill too many in one place. `BalanceCensus` lets days pass in real land and logs who lives there.

`WildlifeCensus` travels to every kind of land and writes in the log what lives there. Run it when you change a weight or a biome tag.

Kept in the save per animal: male or female, antlers, how tame it is and when it was last fed, the last day it was seen and the last year it had young. Animals that were away in unloaded land catch up when you come back.
**A thought:** one line in `ThoughtProvider` (datagen), with a name, the words, what brings it up, and what shows that the player knows it already:

```java
this.thought("fibre", "Tough stems. Twisted together, these could make cord.", has("from-ashes:plant_fibre")).unless(has("from-ashes:cord"));
```

It becomes an advancement without a display in `advancement/thought`, so any trigger of vanilla works, and a data pack can add one as well: criteria whose name starts with `known` settle it silently, those that start with `urgent` (`.urgent()` in the provider) go first and also come while the player bleeds or freezes, the others bring it up in their turn, and the text is `thought.<namespace>.<name>`. Our own trigger `from-ashes:notice` adds what vanilla does not know: what you look at, which water it is, leaves that turn, cold, thirst, sleep, the dark and a fire that dies down. When its turn comes, `Thoughts.fits` asks once more whether it still holds: the item is still carried, the state or illness still there, the place still near. If not it is dropped, and comes up again the next time. Every new item, block and danger gets one, when a new player would wonder about it. An id that does not exist stops the world from loading, so run `runGameTest` after adding one.

**A step of the guide:** one line in `GuideProvider` (datagen), in its chapter, with the step it needs, an item as picture, a title, what to do, and what shows that it is done:

```java
this.step("cord", "fibre", "from-ashes:cord", "Something to Tie With", "Twist three plant fibres or pieces of bark into a cord.", has("from-ashes:cord"));
```

It becomes an ordinary advancement in `advancement/guide`. Put it after another step only when it cannot be done without what that one gives, otherwise after `root`: the guide never sets an order of its own. `.and(...)` asks for one more thing, `.goal()` marks a milestone. `GuideScreenshots` shows every chapter.

**A reason:** anything that can fail calls `Hints.say`. Progress, amounts and how long something lasts go through `Rough`, which turns them into words.

**Uses:** `TwoUsesTest` counts what every item is made into and the tags that give it a job, and fails for a new item with fewer than two. When code gives it a use, or when it is a step in between, write that down in `src/test/resources/uses.json`. The file is also the list of exceptions.

**A wild plant:** one line in `Plants`, and four files with its name: a biome tag for where it grows, a feature and a placed feature for how rare it is, and a loot table. List it in `spreads_in_spring` so that it comes back.

## Textures

`art/generate_textures.py` draws the mod's textures, `art/ground_textures.py` draws rock and soil as seamless pictures of 8 by 8 blocks (`GroundTextures` shows each block its part), `art/masonry_textures.py` draws what is built of rock, and `art/vanilla_textures.py` redraws vanilla ones that clash. All explain their rules at the top. To replace one with hand-drawn art, save over it and remove it from the script.
`art/generate_textures.py` draws the mod's textures, `art/ground_textures.py` draws rock and soil as seamless pictures of 8 by 8 blocks (`GroundTextures` shows each block its part), `art/plant_textures.py` puts wild plants together from stalks, leaves and flowers, `art/crop_textures.py` redraws vanilla's crops in the same hand, and `art/vanilla_textures.py` redraws other vanilla ones that clash. They explain their rules at the top. To replace one with hand-drawn art, save over it and remove it from the script.
`art/generate_textures.py` draws the mod's textures, `art/animals.py` draws and shapes our own animals, `art/ground_textures.py` draws rock and soil as seamless pictures of 8 by 8 blocks (`GroundTextures` shows each block its part), and `art/vanilla_textures.py` redraws vanilla ones that clash. Both explain their rules at the top. To replace one with hand-drawn art, save over it and remove it from the script.
`art/generate_textures.py` draws the mod's textures, `art/ground_textures.py` draws rock and soil as seamless pictures of 8 by 8 blocks (`GroundTextures` shows each block its part), `art/plant_textures.py` puts wild plants together from stalks, leaves and flowers, `art/crop_textures.py` redraws vanilla's crops in the same hand, `art/fire_textures.py` draws tinder, embers and ash, `art/hide_textures.py` draws hides and writes the models and blockstates of the frames and hangings, and `art/vanilla_textures.py` redraws other vanilla ones that clash. They explain their rules at the top. To replace one with hand-drawn art, save over it and remove it from the script.

**Shapes that boxes cannot make:** the clay vessels, what is in the cooking pot, its frame and the tallow cake are models of the type `from-ashes:mesh`, which `MeshModel` reads: a list of quads with the light already in their colours, one per side and as strong as vanilla's. Vessels and cake are squares with cut corners in whole pixels, with textures of 16 pixels in a few colours, so that they fit beside a cauldron and a cake. `art/cooking_pot.py` and `art/tallow.py` write them with the tools in `art/mesh.py` and print how many faces each one has. A blockstate cannot turn such a model, so another direction is another model. Items are also lit by the game, so they have their own, lighter models. In the inventory the clay vessels are drawn icons; `DRAWN_ICONS` in `art/cooking_pot.py` puts the models back there.

## Checks

| Command | What it checks |
|---|---|
| `./gradlew test` | Geology, climate, tool numbers and module boundaries, in seconds |
| `./gradlew runGameTest` | The first steps of the stone age, inside a real server |
| `./gradlew runClientGameTest` | A new world in the real client, with screenshots in `build/run/clientGameTest/screenshots` |

To run one set of screenshots, set the environment variable `ASHES_SCREENSHOTS` to its class name, such as `HudScreenshots`. `LandformScreenshots` also measures what the shape of the land costs in world generation, and `BorderScreenshots` what the blended edges cost, when `ASHES_TIMING` is set to a number of extra rounds.

None of them touch the worlds in `run/saves`.

All game tests share one world, at a random place and in rounds that come in a random order. `TestWorld` keeps that out of the results: the climate is that of the middle, rain stops at once between rounds, the clock stands still, and nothing ticks by chance. A test that needs growing or melting calls `randomTick` itself, and one that needs time to pass moves the clock with `TestWorld.at`.
