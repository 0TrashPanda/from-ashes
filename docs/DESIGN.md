# From Ashes: design document

A hard, slow survival overhaul for Minecraft. You start with nothing in the stone age and work your way, over a very long time, to spaceships.

This document covers the overall vision and the stone age, which is the current focus.

**How to read it**

- **Decided:** agreed, build towards this.
- **Suggested:** ideas that came up and fit, but are not confirmed.
- **Open:** still needs an answer. All open questions are collected at the end.

---

## 1. Core rules

### Decided

1. **Realistic, but for Minecraft.** Start from how Minecraft's world works, then ask what would realistically follow. Do not copy real life where Minecraft's rules differ.
2. **Hard, bordering on extreme.**
3. **Long, slow progression** with realistic mechanics and recipes, from the stone age to spaceships.
4. **Mainly singleplayer**, but it must also work with friends.
5. **Everything has at least two uses**, really different and realistic ones. A second use that is forced does not count.

### No wiki needed: the rules of the stone age (decided)

Nobody should have to leave the game to find out how it works. Every feature has to pass these six:

1. **Looking is enough.** You see the state of a thing: wet, dry, ripe, rotten, hot.
2. **Anything sensible works.** If three plants look fibrous, all three give fibre.
3. **Failing teaches.** You always see why it went wrong, and you lose little.
4. **Numbers stay hidden.** Nobody needs to know percentages.
5. **Extras are optional.** The simple way is enough to survive; knowing more makes it faster or better.
6. **Everything has at least two uses**, really different and realistic: every item, plant, animal product, block and tool. Composting, burning and selling do not count, and no use is forced. Exceptions are steps in between, such as a half-finished thing, and decoration that is meant as decoration.

Each later age may adapt these rules when it is designed. Chemistry, for example, may need amounts you can see.

What these rules cannot show, the character thinks of: see Thoughts in chapter 11.

### The Minecraft test

Check every idea against how the game actually behaves:

| Real life | In Minecraft | So |
|---|---|---|
| Mines cave in | Most blocks have no gravity | No cave-ins, no support beams, less deforestation around mines |
| Mines leave waste piles | Dropped items vanish after 5 minutes | There is no waste, only stockpiles |
| Mines flood | Water spreads a few blocks and stops | No flooding |
| A roof is weeks of work | Blocks float, a roof takes a minute | Building a shelter is not a hurdle; keeping warm is |

### Suggested

- Hauling is a challenge for ore and big animals only. It is not a theme for everything.
- Difficulty comes from planning, distance and knowledge, not from repeated clicking.
- Everything tied to the year is set as part of a season, so it stays balanced when the season length changes.

---

## 2. The ground

### Decided

- World generation is fully redesigned.
- **There is no generic stone.** The ground is made of soils, rocks and minerals, like in real life.
- **A block is its composition, and the world is built from such blocks.** Every kind of natural rock has fixed shares of rock and minerals. What comes out depends on two things only: the block and **how it was mined**. It never depends on where the block lies. For now there is one way: digging with a tool. World generation only decides which block goes where. Nothing is pure: every rock holds several minerals, and plain rock holds traces.
- There are **many different minerals, each with its own yield**. The yield changes with the refining method.
- **The rocks**, in percent. The rest of each is the rock itself:

  | Rock | Holds | Where |
  |---|---|---|
  | Limestone | 3 flint, 2 calcite, 1 pyrite | Everywhere in limestone |
  | Chalk | 10 flint, 2 calcite | Edge of a flint body |
  | Flinty limestone | 35 flint, 2 calcite, 1 pyrite | Most of a flint body |
  | Chert bed | 73 flint, 2 quartz, 1 hematite | Its heart |
  | Sandstone | 8 quartz, 2 hematite, 1 magnetite | Everywhere in sandstone |
  | Rusty sandstone | 15 hematite, 6 quartz, 1 magnetite | Edge of an iron body |
  | Banded ironstone | 45 hematite, 6 magnetite, 4 quartz | The rest of it |
  | Granite | 10 quartz, 3 mica, 1 magnetite, 1 pyrite | Everywhere in granite |
  | Pyrite vein | 40 pyrite, 20 quartz, 3 mica, 2 native copper | A pyrite body |
  | Basalt | 3 magnetite, 1 native copper | Everywhere in basalt |
  | Bubbly basalt | 14 native copper, 3 calcite, 2 magnetite, 1 malachite | Edge of a copper body, deep |
  | Copper lode | 42 native copper, 8 malachite, 5 calcite, 3 quartz | Its heart |
  | Weathered basalt | 15 malachite, 4 native copper, 2 hematite, 2 magnetite | Edge of a copper body, near the surface |
  | Green copper rock | 55 malachite, 5 native copper | Its heart |

- **No line is drawn between two rocks.** Borders are uneven, poorer and richer rock mix block by block, and where two rocks meet lies rock that holds some of both. It gives the pieces of the rocks it is made of, never a new kind:

  | Rock | Made of | Where |
  |---|---|---|
  | Sandy limestone | 60 limestone, 32 sandstone | Where the beds meet, and in flat pockets nearby |
  | Limy sandstone | 57 sandstone, 34 limestone | The other side of that border |
  | Broken rock | 34 granite, 28 limestone, 27 sandstone | Where granite pushed up into the beds |
  | Gneiss | The same as granite | The skin of the granite, a few blocks thick |
  | Baked granite | 77 granite, 10 basalt | Granite next to basalt, also along dykes |
  | Basalt with granite | 67 basalt, 26 granite | The edge of the basalt, here and there |
  | Crumbly limestone, sandstone, granite, basalt | The same as the plain rock | One to three blocks under the soil, with stones in the soil and soil in the hollows |

  The rest of each is the minerals of those rocks. Crumbly rock is soft, and half of it comes out as dust.

- **Ore blocks do not exist.** A mineral fills a massive patch of rock, large enough to open a quarry or a mine in. It is all just different concentrations: traces at the edge, rich towards the middle.
- There are no poor, normal and rich versions of ores.
- **Soils and minerals look and behave like in real life.** Each rock turns into its own soil, and minerals sit in the rock the way they really do.
- Colours stay calm, at vanilla quality. You recognise a mineral up close, not from far away.
- Vanilla items without a place, such as iron ore, are removed. Vanilla things that stay but clash, such as flint, amethyst and clay, get a new texture.
- The surface can show what is below, such as orange ground where there is a lot of iron.
- The first version uses a **small set of about 10 materials**: a few soils, clay, flint, basalt, sandstone, limestone, granite, native copper, malachite and an iron mineral.
- **Minerals of later ages may be in the ground already.** A realistic mineral is never left out, hidden or locked because its big use comes later: the player only lacks the real tools and resources for it. It has two honest uses in the stone age like everything else, and what it will be good for later is planned here, not built.

### Suggested

- Large geological regions, each with its own rocks and minerals.
- Minerals follow geology, not climate, so the best copper might be somewhere freezing.
- Surface signs can be ambiguous: orange ground means iron, but not always iron worth mining.
- The land hints at the rock, climate decides what grows on it. Built so far: plateaus, steps and bare rock (see section 11). Still to come: granite domes and tors, sinkholes and more caves in limestone, basalt columns, lusher growth on basalt.

**Example minerals**

| Mineral | Character |
|---|---|
| Native copper | Already metal, can be hammered into shape |
| Malachite | Green, easy to smelt early |
| Chalcopyrite | Common, but needs roasting first |
| Bog iron | Easy to find in swamps, but impure |
| Hematite, magnetite | Rich, but need a proper furnace |

**Stone age materials**

| Material | Use |
|---|---|
| Flint, chert, obsidian | Sharp blades. Obsidian is sharpest but brittle |
| Basalt and other tough rocks | Hammer heads, ground axes |
| Sandstone | Whetstones and grinding stones |
| Clay | Pots, then kilns |
| Ochre and other colourful minerals | Pigments |

Inspiration: [Gneiss Name](https://www.youtube.com/@gneissname), a geologist who compares Minecraft's ores with real ones.

---

## 3. Mining and hauling

### Decided

- Mined blocks drop chunks of different minerals that **fill your inventory quickly**. You never carry 1000 ore.
- Chunks have to be carried to a refinery on the surface.
- **Minecarts** hold items like a chest minecart, but with bundle mechanics.
- **Rails are expensive**, so you pick them up and reuse them.

### Suggested

- Crushing and sorting at the mine, so you haul less but spend time doing it.
- Rails are quick to pick up, and carts can be linked into trains.
- Other storage, such as chest boats and donkeys, should not make rails pointless.

---

## 4. Fibre, rope and baskets

### Decided

- Rope, baskets and similar goods are made from plants such as flax.
- Processing is realistic, including steps like **flax retting**.

### Suggested

- Flax: soak the stems, dry them, break and comb out the fibres, then twist or spin them. Retting takes days of waiting, not clicking.
- Early rough cord comes from wild plants such as nettles or the inner bark of trees. Flax comes later, as a farmed crop.
- Baskets use willow shoots or reeds. Flax is for rope, thread, linen and nets.
- Plant cord gives a weak early tool, tendon a good one.

---

## 5. Animals and hunting

### Decided

- Animals are much harder to kill. Bigger animals can take more wounds.
- Animals **flee**. You track them or set traps.
- Some animals fight back.
- A killed animal is **butchered** on the spot, or its corpse is carried back to base.
- Skin, bones, flesh, tendons and other parts each have their own uses.
- New animals are **made by ourselves**: own shapes, coats and poses, in vanilla's style. Red deer and wild boar come first, to judge the look and feel.

### Suggested

| Animal | Behaviour |
|---|---|
| Rabbit | Too quick to chase, use snares |
| Deer | Flees early, needs stalking and tracking. In the mod |
| Boar | May charge, especially when wounded. In the mod, in the place of wild pigs |
| Wolf | Hunts in packs, drawn to blood |

| Part | Uses |
|---|---|
| Hide | Clothing, bags, waterskins, after scraping and tanning |
| Tendons | Bindings, bowstrings, sewing thread |
| Bones | Needles, awls, fish hooks, glue |
| Antler | Soft hammer for finer knapping, spear heads |
| Fat | Lamps, waterproofing, tanning |
| Flesh | Eaten soon, or smoked and dried |

- Butchering on the spot is quick but loses some parts and may attract predators.
- Carrying the corpse home keeps everything, but it slows you down while the meat spoils.
- Traps: snares for small animals, covered pits for large ones.
- Tracking uses footprints, droppings, grazed grass and blood trails.

---

## 6. Health, wounds and the body

### Decided

- **Thirst** is in, and configurable.
- **Wounds replace plain damage**, for both players and animals. Bigger animals can take more wounds.
- **All four diseases** below are in the stone age. They are never random: each has a cause you could have avoided. They have their own on/off setting.

**Wound types**

| Wound | Caused by | Effect |
|---|---|---|
| Bleeding | Blades, spears, arrows, bites | Weakens over time, leaves a trail |
| Fracture | Clubs, hammers, falls | Slows movement or weakens attacks. Poppy tea dulls the pain for a quarter of a day: you walk faster, but it heals no sooner |
| Deep wound | A well-placed spear or arrow, a boar's tusks | Can kill quickly |

**Diseases**

| Illness | Cause | Help |
|---|---|---|
| Stomach sickness | Dirty water, rotten or raw meat | Clean water, madder tea or barley water, rest |
| Infection | Untreated or dirty wound | Clean the wound, honey, fresh bandage |
| Chill | Being cold and wet too long | Warmth, dry clothes, rest, Iceland moss tea |
| Scurvy | A winter of only meat | Berries, pine needle tea |

### Suggested

- Bandages treat bleeding, splints and time treat fractures.
- Healing is slow and depends on food, warmth and rest.
- There is no separate health for each body part.

**Needs.** Food, warmth and thirst. A varied diet heals you faster and keeps you stronger, without detailed nutrition values.

**Water**

- Running water is fairly safe; still or swampy water is risky unless boiled.
- Snow has to be melted first.
- Sea water makes thirst worse, but boiling it dry gives salt for preserving meat.

---

## 7. Climate and seasons

### Decided

- Going **north gets colder, south gets warmer**.
- This happens on a **massive scale**, and the pattern **loops**.
- It is about **20,000 blocks** from the hottest to the coldest point, roughly 4 Minecraft days of plain walking.
- A season lasts **12 days** by default and is configurable. A default year is 48 Minecraft days, or 16 real hours.

### Suggested

- Players start in a temperate climate, in early spring. That gives 36 days, or 12 real hours, before the first winter.
- Walking south to avoid winter is allowed, but you leave behind your hearth, food stores and heavy gear.
- Different climates have different plants and animals.

---

## 8. The stone age

### Decided

- **The main goal is to survive your first winter.**
- **The first playable version is the entire stone age.**
- There are **several ways to make the first fire**. You use whichever you want, or can find the tools and resources for.
- **There are no mobs for now.** This is taken to mean monsters; the animals in section 5 stay.

The danger comes from cold, hunger, thirst, wounds and distance.

### Suggested

**The first year**

| Season | What you do | What pushes you |
|---|---|---|
| Spring | Loose rocks, first blades, cord, fire, basic shelter | Little food, cold nights |
| Summer | Clay pots, better tools, trapping, exploring | Food spoils quickly |
| Autumn | Big hunts, gathering, smoking meat, tanning, firewood | Time is running out |
| Winter | Living off stores, indoor crafts, risky hunts | Cold, hunger, short days |

**Progression**

1. Gather loose rocks, sticks and plant fibre.
2. Knap blades and tie together the first tools.
3. Make fire, a real milestone.
4. Grind better axes and work wood properly.
5. Dig clay and fire pots for cooking, storage and carrying water.
6. Survive the winter.
7. In the second year, start farming, including flax, and build a kiln.
8. Hammer native copper. Smelting malachite ends the age.

**Ways to make fire**

| Method | Needs | Trade-off |
|---|---|---|
| Hand drill | Dry wood, tinder | Available to everyone, but slow and unreliable |
| Bow drill | Wood, cord, tinder | Faster, but needs cord first |
| Striking sparks | Flint, an iron-bearing mineral such as pyrite, tinder | Quick, but you have to find both |
| Natural fire | Lightning or lava | No tools, but rare, and you must keep it alive |

**Winter is not just waiting**

- Indoor crafts: rope, baskets, clothing, bone tools, grinding axes.
- Footprints show in snow, so animals are easier to track.
- Frozen water opens new routes.
- Food keeps longer in the cold.

**Caves** are dangerous because of darkness, falls, getting lost and cold water. Torches burn out.

---

## 9. Death and respawning

### Decided

- You respawn, but have to get your gear back.
- Your items **stay in your corpse** instead of scattering. The corpse can be looted.
- **No time is skipped when you die.** It works the same in singleplayer and with friends, and dying can't be used to fast-forward.
- There should be a lore reason for respawning. It will be decided later in development.

### Suggested

- You wake up weak, hungry, thirsty and cold, so dying is never a free refill.
- The world keeps going while you walk back: food in your corpse rots and animals may find it.
- Animals take food and maybe hides. Friends can take anything, so they can carry your gear home.

**Lore ideas**

- **The machine:** something hidden keeps making new copies of you. Who built it is the long mystery, leading towards the space age.
- **The crashed ship:** you are the crew of a broken colony ship, and its pods wake a new body when you die.
- **The tribe:** you really die, and another member of your people takes over.
- **The world won't let go:** the land regrows you, like it regrows plants.
- **The loop:** you are pulled from another timeline where you didn't die.
- **The rule of this world:** nothing living ever fully ends, and everyone knows it.
- **The hearth:** you re-form in the ashes of your own fire.

The mod's name does not have to be part of the lore. It means starting with nothing.

---

## 10. Changes to vanilla Minecraft

### Decided

- Things that make survival too easy get removed or changed, and many recipes will be different.
- **Buckets** carry water for drinking and crafting, but cannot pick up or place source blocks.
- **Ender chests** only return in the space age.

---

## 11. Already in the mod

- **Thoughts:** when you see, hold or feel something for the first time, your character has one short thought about it, low on the screen and never in the chat. It gives a direction, not a recipe: "Tough stems. Twisted together, these could make cord." Each comes once per player, also after dying. One at a time with 12 seconds between them, and none while you fight, fall or sleep. Cold, heat, thirst, a wound and a fire that dies down are urgent: they go first after five seconds, and are the only ones that come while you bleed or freeze. A thought that no longer fits when its turn comes is not said, and comes the next time instead. What you found out yourself is never told. There is no calendar in them: they only say what can be seen or felt. J opens a page with the earlier ones, and `thoughts` in the config turns them off, on a server and for each player.
- **Squinting:** hold C to narrow your eyes and see things about one and a half times as large. Anyone can do it, without a tool. Seeing further needs a spyglass, which comes later.
- **Reasons:** whatever does not work says why above the hotbar, and work in progress is told in words such as "about half done", never in percentages.

- **Ground:** limestone, sandstone, granite and basalt in large regions with folded beds, each with its own soil. Flint, hematite, native copper, malachite and pyrite in large bodies of changing concentration. Rust in the soil shows iron or pyrite, green crusts show copper.
- **Big land:** new worlds have continents, mountain ranges with foothills, and broad lowlands that slope to the sea, so that rivers can be long. Mountains are wide and rise slowly at first and steeply near the top: old ranges are round, young ones sharp. The world is 192 blocks higher than vanilla (the top is y 511) and the highest summits are near y 480. Snow stays all year from about y 250 at the latitude of the start, higher in the south and lower in the north. A new world starts on low ground near the lower end of a river. `landSize` in the config makes everything wider or narrower. A world keeps the size it was made with, and worlds from before the big land keep their own terrain.
- **Ground:** limestone, sandstone, granite and basalt in large regions with folded beds, each with its own soil. Sandstone is rusty red, so a cliff shows at a glance where it lies on pale limestone, and hematite makes dark bands in it. Flint, hematite, native copper, malachite and pyrite lie in large bodies. Each body goes over from a poor rock at the edge to a rich one in the middle, and you can tell them apart: 13 rocks in all, see section 2. Where two rocks meet there is no line but rock in between, made of both, and the picture of one kind of ground runs raggedly over the edge of the next (`blendedEdges` in the config turns that off; cut stone keeps its clean lines). Quartz, calcite, mica and magnetite only come along with others. In worlds from before this, a rock that was generated then looks and breaks like the one that would lie there now. Rust in the soil shows iron or pyrite, green crusts show copper. Every soil is loose, crumbly earth, darker and browner than its rock. In a meadow or forest grass grows over stained soil and is thin where the crust is thickest, so look for rusty or green patches in the grass. Dug up, covered or under water it is bare, and grass does not come back on it. Sheep eat that grass too, animals live on it as on any grass, and every soil can be tilled; a field on stained soil has lost its stain.
- **Big land:** new worlds have continents, mountain ranges with foothills, and broad lowlands that slope to the sea, so that rivers can be long. Mountains are wide and rise slowly at first and steeply near the top: old ranges are round, young ones sharp. The world is 192 blocks higher than vanilla (the top is y 511) and the highest summits are near y 480. Snow stays all year from about y 250 at the latitude of the start, higher in the south and lower in the north. A new world starts on low ground near a river. `landSize` in the config makes everything wider or narrower. A world keeps the size it was made with, and worlds from before the big land keep their own terrain.
- **Rivers:** streams begin in the hills and mountains, meet, grow and always reach the sea; long ones run for thousands of blocks. The more land a river drains, the wider and deeper it is, from 3 blocks to over 30. In the mountains they rush down in steps through narrow valleys, in the lowlands they wind slowly over a flat floor. The bed is bare rock where the water is fast, then gravel, sand, and soil and clay where it is slow, always from the rock of the place.
  - The current carries boats, items and swimmers to the sea, stronger in the middle and where it is steep. Boats climb the low steps, so one can row home as well.
  - River water is fresh all the way down and safe to drink. In winter ice grows from the slow edges. The middle takes harder frost to close, and rapids stay open: there is water to drink in winter, but no safe way across.
- **Ground:** limestone, sandstone, granite and basalt in large regions with folded beds, each with its own soil. Sandstone is rusty red, so a cliff shows at a glance where it lies on pale limestone, and hematite makes dark bands in it. Flint, hematite, native copper, malachite and pyrite lie in large bodies. Each body goes over from a poor rock at the edge to a rich one in the middle, and you can tell them apart: 14 rocks in all, see section 2. Where two rocks meet there is no line but rock in between, made of both, and the picture of one kind of ground runs raggedly over the edge of the next (`blendedEdges` in the config turns that off; cut stone keeps its clean lines). Quartz, calcite, mica and magnetite only come along with others. In worlds from before this, a rock that was generated then looks and breaks like the one that would lie there now. Rust in the soil shows iron or pyrite, green crusts show copper. Every soil is loose, crumbly earth, darker and browner than its rock. In a meadow or forest grass grows over stained soil and is thin where the crust is thickest, so look for rusty or green patches in the grass. Dug up, covered or under water it is bare, and grass does not come back on it. Sheep eat that grass too, animals live on it as on any grass, and every soil can be tilled; a field on stained soil has lost its stain.
- **Shape of the land:** hills in new terrain hint at the rock below. Basalt makes flat plateaus with steep edges, 30 blocks apart. Limestone and sandstone make steps that follow their tilted beds, with limestone on top in some areas and sandstone in others. Granite stays round, but the soil is thin and bare rock shows through, more so higher up. Everywhere, slopes too steep for soil are bare rock. Land below y 68 keeps its shape, and about a third of the land shows little or nothing. Where rocks and minerals are does not change. Next to land that was generated before, hills can end in an edge of up to 13 blocks; `rockShapesLand` in the config turns it off.
- **Digging:** a block breaks into three pieces of rock or mineral, by the shares of that block. A piece comes in one of three sizes:
  - *Chunks* are heavy, stack to 8 and are crushed first. Most of what you dig is chunks.
  - *Bits* are small already: crushed copper, malachite, hematite or pyrite goes straight to sorting, and flint, quartz, calcite, mica and magnetite are clean. When you dig, a quarter of a mineral breaks this small, and all of it when it makes up less than a tenth of the rock.
  - *Dust* is an eighth of the rock itself, and half of crumbly rock. There is one kind for each of the four rocks, it stacks to 64, and only water gets something out of it.

  A chunk of rock is not pure, and neither is its dust: both keep the traces that plain rock holds. So plain rock gives only its own chunks and dust, what a richer rock holds on top comes out by itself, and all dust of a rock is the same. Two bits or two pieces of dust weigh as much as a chunk, just as when you crush it, so there is nothing to gain by turning chunks into a block and digging it up again.
- **Three ways into the rock.** What a block holds decides what can come out, and the way you mine it how much of that survives, and in what size:

  | | Digging | Hammer and chisel | Fire and water |
  |---|---|---|---|
  | Mineral that is lost | One piece in ten | Nothing | One in four, and all flint |
  | Mineral in chunks, if there is a tenth or more | Three quarters | Nearly all | Three in ten |
  | Rock that is dust | An eighth | Hardly any | Seven in ten |
  | Costs | Time and the hammer | Three times the time, hammer and chisel | Wood, a quarter of a day and a bowl of water |

  - *Digging:* a mineral that is lost shatters. You see and hear it, and it leaves dust.
  - *Hammer and chisel:* one in each hand, no matter which, and hold use on the rock. Cracks show how far you are. A chisel is ground from granite or basalt and lasts 48 blocks. A bone does too, but breaks after about ten, and a shard, flint or quartz after about three. A chunk of granite or basalt can take the place of the hammer, only slower. The same two carve the figure into a polished block that already stands in a wall.
  - *Fire-setting:* a campfire heats the natural rock up to three blocks around it, but not below it: 14 blocks at a straight wall, more in a corner. The rock gets black with soot, ticks, and after a quarter of a day it glows. Pour a bowl of water on it, from a bowl, a jug or a waterskin, or let water run against it, and all of it cracks at once and the fire is out. Too early, the water only hisses and takes some heat away. Once the fire is out you have a minute; rain cools the rock faster, but does not crack it.
  - Fire never touches what people built. Cobble, bricks and plain rock that somebody laid do not get hot, and keep the heat from the rock behind them. That is how a hearth in a cave is safe.
  - Warm rock is good for something else as well: it still warms whoever sits by it for a few minutes after the fire is out.
- **First tools:** loose rocks that match the ground, knapping shards, plant fibre and cord, a digging stick, and a knife, axe and hammer built from a head, a handle and a binding. The material decides how a tool behaves: obsidian is the sharpest and breaks the soonest. Quartz takes an edge too, but a duller one than flint, for whoever lives on granite.
- **Thirst:** a row of drops above the food. A full body lasts a bit longer than a day, less when running or hot. Hold use on water with an empty hand to drink, or fill a bowl. Rain can be caught too: look up under the open sky and hold use, with your hands, a bowl, a jug or a waterskin. It is safe, but it takes a while, longer in a drizzle. Rivers and flowing water are safe, pond water may upset your stomach, sea water makes it worse. Boiling a bowl on a campfire makes it safe, and melts snow. Fruit and stew hold water too.
- **Food:** goes off, from raw meat in two warm days to potatoes in 32. Cool weather or a cellar doubles that, frost makes it eight times as long, so winter is a freezer. The tooltip tells how long it keeps in the warmth: today, until tomorrow, a day or two, a few days, many days, or a whole season. Meat, fruit, vegetables and grain are remembered for about a week; from three kinds on you get extra health and work faster. The inventory shows how you are doing.
- **Wounds:** what a blow leaves depends on how much of the full health it took, for players and animals alike, so a big animal shrugs off what cripples a small one. Hearts still show how close you are to dying.
  - Sharp blows (blades, arrows, bites) make you bleed: a scratch stops by itself, a cut costs about nine half hearts, a deep wound kills in under two minutes and lowers your maximum health for days.
  - Hard blows and falls from nine blocks break a bone: a third slower for two days, or half of that for one day with a splint.
  - Bandages come from plant fibre, poultices add herbs and make you mend faster, splints are sticks and cord. They work on friends and animals too. Milk no longer cures anything.
  - Healing takes minutes instead of seconds: one half heart a minute, faster with varied food and rest, and most of all in a night's sleep. Not at all when you are starving, thirsty, freezing or bleeding.
- **Illness:** four of them, each with a message that tells the cause.
  - *Upset stomach* from pond water, raw meat or rotten food: costs food and water for half a day. Clean water and rest shorten it.
  - *Infection* from cuts that were never bandaged and deep wounds left open: stops healing, then fever, and it kills after about two days. Each poultice or bowl of honey takes one step off.
  - *Chill* from shivering for three minutes, or half that when wet: slow work and no healing for a day, less by a fire.
  - *Scurvy* after a whole season without fruit or vegetables: less health. One helping prevents it for five days. Needle tea (conifer needles in boiled water) works too, and warms you.
- **Animals:** two to three times as tough as in vanilla.
  - Rabbits, chickens, sheep, pigs, cattle and horses notice you from 7 to 18 blocks and run, together with the herd. Sneaking, standing still and coming from behind bring you close enough for one good blow. They outrun you, but tire after fifteen seconds, so following them pays off.
  - Boars, pigs and cattle may charge when hurt. A boar's tusks cut, and a bull can break a bone.
  - *Red deer* live in herds in forests, at their edges and on the plains. In the woods they notice you from 20 blocks, in the open from 34. First one lifts its head and stares; that is the moment to stand still. Then the whole herd runs the same way and stays together. Stags carry antlers, roar in autumn, drop them at the end of winter and grow new ones by autumn. Spotted fawns are born in spring.
  - *Wild boar* live in small families in forests and swamps, and turn the ground over with their noses. They see badly. A wounded one, or one with striped piglets near, does not run but comes for you when you are within 6 blocks.
  - Wild boar take the place of pigs: pigs no longer spawn in new land, those already in a world stay (`boarsReplacePigs` in the config).
  - *From boar to pig:* catch a piglet with a snare, a pit or a rope, and mind its mother. An animal of our own takes one meal a day from your hand; one heart means it liked it. A piglet trusts you after four days, a grown boar after eight, and hitting it undoes everything. Boars that trust you can be bred. Their young are redder and calmer, the next are pink with dark blotches and hardly have tusks, and the young of those are ordinary farm pigs: three generations, about a season each. A wild father sets you back.
  - *Hares* live in open land and *squirrels* in woods. A hare sits up and looks before it runs, and turns white where snow stays. A squirrel runs up the nearest trunk and hides between the leaves for a while. In autumn it buries food: scratched earth on the ground holds seeds, berries, mushrooms or a sapling, until it is forgotten in spring.
  - *Birds fly up* when they are startled, the whole flock the same way, and land together 30 to 80 blocks on. *Partridges* sit tight in the grass and burst up at your feet. *Wood pigeons* rest and breed in treetops. *Ducks* and *geese* live at the water and swim. Leaves do not stop a bird. Chicks cannot fly.
  - *Ducks and geese leave in autumn* where the days get colder than 6 degrees. They fly south high up, one behind the other in a wedge, and the same birds come back in spring. Tame ones stay.
  - *Nests:* in spring birds make a nest with two to four eggs on the ground, pigeons in a treetop. The mother sits on them and leaves now and then to eat. They hatch after a quarter of a season. Take an egg with an empty hand: a goose comes for you, other birds flee. An egg goes cold and dies without a mother. In a nest of your own (four handfuls of dry grass or the like) next to a fire it hatches as well, and that chick takes you for its mother.
  - *Geese are watchdogs:* wild or tame, they make a great noise and look at anything that hunts within 20 blocks: monsters, wolves, foxes, lynxes, bears.
  - *Brown bears* live alone, or as a mother with cubs. They pick berry bushes bare, catch fish in shallow water, and eat what lies dead. A bear that notices you stands up to see better, and goes away. With cubs or a meal it stays: it flattens its ears and growls for some seconds. Walk backwards and it leaves it at that. Come closer, and it charges, which few survive twice. In a cold winter it sleeps under trees or rocks. You hear it breathe, may pass at a few steps, and should not wake it.
  - *Lynxes* creep up on hares, squirrels and birds, flee up a tree, and call in winter, when their coat is grey. They leave the skin and bones of their prey.
  - *Wolverines* live in cold land and smell a dead animal from 44 blocks away. They are at your kill before you come back, and small as they are, they do not give it up.
  - *Moose* are the largest animals of the cold woods: a bull is 2.7 blocks at the hump and clearly heavier than a cow, with all the weight in front, on long pale legs. They live alone, or as a cow with one calf, in taigas, swamps and along rivers, but only where the year is cool. They eat leaves, twigs and water plants, gnaw bark in winter, and wade where others swim. Bulls carry antlers like shovels, almost two and a half blocks from tip to tip, which come and go like those of a stag. A moose sees badly and walks off when you come near. A cow with her calf and a bull in autumn stay: ears flat, the hair on the back up, for some seconds. Go back and it leaves it at that. Come closer, or stand there, and it charges, rears up and strikes with its front hoofs, which can break a bone.
  - *Hunters* get hungry once a day, look for prey within about 20 blocks, and often miss. They do not wipe out what lives around you.
  - *Wolves* hunt hares, rabbits and sheep, and deer, boars and moose that are young or badly wounded. They leave the big hunters alone. Foxes take hares and birds. Vanilla's hunters eat once a day too.
  - *In balance:* the land remembers what was taken from it, valley by valley (128 by 128 blocks). Kill many of one kind and it gets rare there; leave it alone and it returns within a season or two, faster when the land around is still full. Where the hunters are gone, their prey grows to one and a half times as many. Where the prey is gone, the hunters move to the next valley. No kind ever dies out, and hunters leave the last ones alone. New animals walk in where nobody looks, never by a fire or near a bed. Animals that trust you do not count, so farming spares the land. Fishing with a rod does not count yet.
  - *You notice it* by prints, voices and droppings: pellets of deer, moose, hares and sheep, dung of boars, bears and cattle, twisted scat of hunters. They lie for more than a day where animals live, only on natural ground, and less long in rain. There is no number anywhere.
  - *Sheep, cattle and fowl* no longer stand in every field. Sheep live on open hills and in mountain meadows, cattle in plains, savannas and light woods, fowl in warm forests and savannas, in small herds. `fewerFarmAnimals` turns it off, `animalsInBalance` the balance.
  - Any rope works as a lead.
  - Wolves smell blood: they come for you when you bleed. Wolves and foxes eat the food in your body.
  - Feed an animal by hand and it trusts people from then on, and so do its young. Hit it and that is over.
  - A sheep that trusts you holds still while you cut off its wool with a knife or shard: one to three pieces, which grow back when it eats grass, as in vanilla.
- **Butchering:** a dead animal stays where it fell. Hold use with a knife or shard to cut it up: first the wool of a sheep that was not shorn, two pieces in its own colour, then the hide (of a large animal in one large piece), meat, fat, tendons and bones, one part every one and a half seconds. A cow gives seven parts. Sneak and use to drag it home; a pig makes you a third slower, a cow half. The meat ages from the moment of death, wolves and foxes eat from it, and after six days only bones are left.
- **Tracking:** animals leave prints on snow, sand, mud and bare soil, and on grass only when they run. Hoofs and paws look different and point the way the animal went. A bleeding animal, or one that is dragged home, leaves blood on any ground. Marks get lighter halfway and then disappear: 3 minutes on grass, 6 on soft ground, 15 in snow, 8 for blood, and much faster in rain or falling snow.
- **Traps:** a snare (three sticks and a cord) holds rabbits, chickens, foxes and cats. The animal lives for three more minutes, so you can kill it, feed it to win its trust, or let it go. Foxes and cats sometimes tear loose, and one snare in four breaks after a catch. Pit covers lie level with the ground over a hole up to three wide. Rabbits and chickens cross them, anything bigger falls in, and so do you unless you sneak. Stakes at the bottom wound badly, more so in a deeper pit. Food laid on a snare or cover draws animals that like it from 20 blocks, but only when nobody is within 9 blocks.
- **Hides:** stretch a raw hide in a frame of sticks and hold use with something sharp to scrape off the flesh. Then choose: rub it with fat to keep the hair, or scrape on until it is bare. It dries in about a third of a day, two and a half times as fast near a campfire, slower in the cold and not at all in rain. With hair it is a pelt, without it leather. Seven pelts make a full set of fur clothes, the warmest there is; leather clothes cost the same, keep you half as warm and protect better. Four rabbit hides sewn together count as one hide.
  - *Lime* rubbed on a scraped hide loosens the hair, so that only a quarter of the scraping is left. It is for leather, not for a pelt.
  - *Red ochre* rubbed on a hide makes it dry twice as fast, with or without hair. You see the red on the frame. The finished leather or pelt is the ordinary one.
- **Mending clothes:** a needle, one thread and one piece of the same stuff, pelt for fur and leather for leather, mend worn clothes in the crafting grid. The needle wears a little and the clothes keep their colour. One piece gives a coat half its life back, trousers three quarters, and a hat or boots all of it. For a coat and trousers that is half as much again as the piece would do in new ones. Boots save a thread, and a hat costs the same as a new one but keeps its colour. The holes are there already, so leather needs no awl for this.
- **Hides:** stretch a raw hide in a frame of sticks and hold use with something sharp to scrape off the flesh. Then choose: rub it with fat to keep the hair, or scrape on until it is bare. It dries in about a third of a day, two and a half times as fast near a campfire, slower in the cold and not at all in rain. Without hair it also takes bark, acorns or walnut hulls instead of fat. With hair it is a pelt, without it leather. Seven pelts make a full set of fur clothes, the warmest there is; leather clothes cost the same, keep you half as warm and protect better. Four rabbit hides sewn together count as one hide.
- **Tracking:** animals leave prints on snow, sand, mud and bare soil, and on grass only when they run. Hoofs, paws, bears, hares, birds and webbed feet look different and point the way the animal went. A bleeding animal, or one that is dragged home, leaves blood on any ground. Marks get lighter halfway and then disappear: 3 minutes on grass, 6 on soft ground, 15 in snow, 8 for blood, and much faster in rain or falling snow.
- **Antler:** cut from a dead stag, or found on the ground after winter. A knife makes a soft hammer of it. On rock that flakes well, such as flint and obsidian, it gives two or three shards at a time instead of one or two, and the stone survives more often; on other rock it is useless. It also knocks flakes of any size off a shard. Ground on a whetstone, one antler gives two spear heads: less sharp than flint, but they hardly break.
- **Moose antler:** two from a bull, or on the ground after winter. A knife cuts three ordinary antlers out of one, or a blade: with a stick and a thread it becomes a spade, which digs soil and snow twice as fast as a digging stick and lasts almost four times as long. A bull also gives two large hides and sixteen pieces of meat, and is too heavy to drag far.
- **What animals give:** nothing has only one use. Feathers guide arrows and fill a bed. Small pelts of rabbits, hares and squirrels are sewn into a hide, four at a time, or mend fur clothes. A boar's tusks, two from a grown male and only from a wild one or its children, point arrows or make an awl. Goose and duck fat burns and waterproofs like any other. Eggs are roasted on a fire, baked with, or hatched. A bear gives four hides, a lot of fat for lamps, waterskins and furs, and meat that has to be cooked, because it makes you sick raw more surely than any other. The claws of bears, lynxes and wolverines point arrows, or are the hook of a fishing rod, which then needs no string: any thread will do. A bone makes a hook as well.
- **Traps:** a snare (three sticks and a cord) holds rabbits, hares, squirrels, birds, chickens, foxes, cats and lynxes. The animal lives for three more minutes, so you can kill it, feed it to win its trust, or let it go. Geese, foxes, cats and lynxes sometimes tear loose, and one snare in four breaks after a catch. Pit covers lie level with the ground over a hole up to three wide. Rabbits and chickens cross them, anything bigger falls in, and so do you unless you sneak. Stakes at the bottom wound badly, more so in a deeper pit. Food laid on a snare or cover draws animals that like it from 20 blocks, but only when nobody is within 9 blocks.
- **Hides:** stretch a raw hide in a frame of sticks and hold use with something sharp to scrape off the flesh. Then choose: rub it with fat to keep the hair, or scrape on until it is bare. It dries in about a third of a day, two and a half times as fast near a campfire, slower in the cold and not at all in rain. With hair it is a pelt, without it leather. Seven pelts make a full set of fur clothes, the warmest there is; leather clothes cost the same, keep you half as warm and protect better. Four small pelts sewn together count as one hide.
- **Leaf bed:** four handfuls of leaf litter, dry grass, conifer needles or plant fibre, made without a table. It lasts one night, then it is scattered, and you do not wake up there after dying. It keeps the cold ground away, but little more: 4 degrees against 10 for pelts or wool. Three pelts laid over it make a pelt bed.
- **Bed:** three pelts on six handfuls of dry grass, leaf litter, conifer needles or plant fibre. One cow, or three smaller animals, so it competes with a fur coat in the first weeks. It works like vanilla's beds: you sleep through the night, heal most while you do, and wake up there after dying. Nobody sleeps while bleeding. Vanilla's beds need three wool and planks, and its straw bed, from three bales of hay, lasts one night and does not remember you.
- **Hides:** stretch a raw hide in a frame of sticks and hold use with something sharp to scrape off the flesh. Then choose: rub it with fat to keep the hair, or scrape on until it is bare, which goes much faster after rubbing it with wood ash. After the ash it can only become leather. It dries in about a third of a day, two and a half times as fast near a campfire, slower in the cold and not at all in rain. Without hair it also takes bark, acorns or walnut hulls instead of fat. With hair it is a pelt, without it leather. Seven pelts make a full set of fur clothes, the warmest there is; leather clothes cost the same, keep you half as warm and protect better. Four rabbit hides sewn together count as one hide.
- **Large hides:** a cow, a horse or a bear gives its skin in one piece, worth three small hides. Cut it up with anything sharp, or work it whole. Smaller animals, and also donkeys and llamas, still give small ones.
  - *The large frame* is not crafted but built: stand up four poles, two next to each other and two high, and tie cord around each corner. The first knot turns them into a frame with its flesh side towards you, and all four corners must hold before a hide goes in. Only four poles that stand by themselves count, so the wall of a hut stays a wall. Breaking any part takes it down and gives back the poles, the cord and the hide.
  - *The work* is that of three small hides, over the whole skin: scrape, ash if you like, fat or bark, dry. You see each quarter change. Holding use in one place goes on to the next quarter, and two people are twice as fast. Three handfuls do it all.
  - *What for:* a coat with far fewer seams (one thread instead of three), the cover of a bed in one piece, or two hangings. Large pelts and leather can also be cut into three small ones.
  - *Hangings* are tied to a beam or a ceiling, one block wide and two high: the door of a hut, or side by side the wall of a tent. You walk through, animals do not, and use draws one aside. Hanging shut they keep the wind out like a wall, but they do not stop anybody.
- **Bed:** three pelts, or a large one, on six handfuls of dry grass, leaf litter, conifer needles or plant fibre. One cow, or three smaller animals, so it competes with a fur coat in the first weeks. It works like vanilla's beds: you sleep through the night, heal most while you do, and wake up there after dying. Nobody sleeps while bleeding. Vanilla's beds need three wool and planks, and its straw bed, from three bales of hay, lasts one night and does not remember you.
- **Waterskin:** two pieces of leather, thread, and fat or honeycomb. It holds four bowls. Fill it at the water, or click bowls onto it in the inventory to carry boiled water. The worst water in it counts for all of it.
- **Pottery:** lay clay on the ground and keep adding. Three pieces make a bowl, five a jug, six a cooking pot, eight a jar. Smooth it with an empty hand and let it dry for a third of a day; rain makes it soft again. Then put it in a hole, lay two logs on it and light it. After a quarter of a day it is hard. Pots next to each other in a trench catch fire from one another. All bowls are made of clay. A jug holds three bowls and can be boiled on a campfire, a jar stores nine stacks.
  - *Temper:* hard grains knocked into the clay let the water out, so the pot dries twice as fast. Grit, stone dust, sand, quartz, calcite and mica all do, one piece for a pot, before you smooth it. You see the specks. It only saves time: a pot without them is as good.
- **Cooking:** a cooking pot over a campfire holds four bowls. Boiling makes water safe, and sea water leaves salt, one per bowl. For a stew, pour in water, then up to two pieces of food per bowl, and wait a minute. It feeds a fifth better than the same food roasted and counts for every kind of food in it. Vanilla's stews without fire are gone, suspicious stew too.
- **Bread:** three wheat, barley or millet on a crushing stone become three flour in two blows of a hammer. Flour and a bowl of water make dough: fresh or pond water, because baking makes it safe, but no sea water. A campfire bakes four at a time in half a minute. Grain and flour keep forever and dough two days, so you bake when you need it. A stew gets more food out of the same grain, but bread keeps twice as long and needs no bowl. Cookies, cake and pumpkin pie wait for an oven.
- **Tallow:** raw fat goes bad in four warm days, tallow never does. Pour water into the cooking pot, add only fat, up to eight pieces in a full pot, and give it two minutes on the fire. The look tells how far it is: a heap of pale chunks, soft lumps in cloudy water, a yellow broth with the last lumps, golden liquid with scraps, and a cream-white top once it is cold. It bubbles slowly at first, then livelier, and gets quiet when the last water has left as steam. A wooden spoon with holes, carved from a plank or a pole, takes the scraps out while it is hot; without one they come out with the tallow. Scraps roast into cracklings, a snack or something for the stew. A full pot sets into a cake of eight pieces, less fat gives loose pieces. Put the cake down and cut pieces off with a knife or shard. Tallow works wherever fat does, and pemmican needs it.
- **A hot pot:** a bare hand in hot fat or a hot dye bath hurts and gets nothing. Off the fire a pot cools in a minute or two, faster in the cold and slower over embers, and then the hand works too. Hot salt has to cool as well.
- **Dyes:** all sixteen colours can be made in the stone age, each in at least two ways, without a furnace, glass or iron. Earth, minerals and soot are ground in the crafting grid. Plants give their colour in hot water: put them in a cooking pot instead of food, two pieces per bowl of water, and after a minute scoop out the dyes with a wooden spoon, or with an empty hand once the bath has cooled. Every piece gives two. Food and dye do not go into one pot. The tooltip tells what a plant is good for.

  | Colour | Source | Method | Other ways |
  |---|---|---|---|
  | White | Bone | Bone meal | Limestone chunk, ground to chalk with a hammer; calcite; lily of the valley |
  | Light gray | Clay | Crafting grid | Oxeye daisy, azure bluet, white tulip; black or gray with white |
  | White | Bone | Bone meal | Limestone chunk, ground to chalk with a hammer; lily of the valley |
  | Light gray | Clay | Crafting grid | Oxeye daisy, white tulip; black or gray with white |
  | Gray | Charcoal and clay | Crafting grid | Black with white |
  | Black | Charcoal | Crafting grid | Magnetite; bark with red ochre (tannin and iron, the old black ink); ink sac |
  | Brown | Bark | Cooking pot | Iron-stained soil with charcoal (umber); cocoa beans |
  | Red | Red ochre | Crafting grid | Poppy, red tulip, rose bush, beetroot |
  | Orange | Iron-stained soil | Crafting grid | Orange tulip; red with yellow |
  | Yellow | Leaf litter | Cooking pot | Dandelion, wildflowers, sunflower |
  | Black | Charcoal | Crafting grid | Bark with red ochre (tannin and iron, the old black ink); ink sac |
  | Brown | Bark, walnut hulls | Cooking pot | Iron-stained soil with charcoal (umber); cocoa beans |
  | Red | Red ochre | Crafting grid | Madder roots, poppy, red tulip, rose bush, beetroot |
  | Orange | Iron-stained soil | Crafting grid | Orange tulip, heather; red with yellow |
  | Yellow | Leaf litter | Cooking pot | Weld, dandelion, wildflowers, sunflower |
  | Lime | Plant fibre | Cooking pot | Sea pickle; green with white |
  | Green | Malachite | Crafting grid | Conifer needles or cactus in the cooking pot |
  | Cyan | Copper nugget and salt (verdigris) | Crafting grid | Blue with green |
  | Light blue | | | Blue with white |
  | Blue | Copper-stained soil (it holds azurite) | Crafting grid | Woad leaves, cornflower |
  | Purple | Glow lichen (orchil), bilberries | Cooking pot, bilberries also in the grid | Blue with red |
  | Magenta | Allium, prickly pear | Grid, allium also in the pot | Purple with pink |
  | Pink | Two sweet berries | Crafting grid | Peony, pink petals, pink tulip, cactus flower; red with white |

  - Vanilla's flowers in the grid stay, so nobody needs a pot for a first colour. A small flower gives one dye there and two in the pot. Mixing dyes works as in vanilla.
  - *Bark* comes off when you strip a log with an axe, one or two pieces, and the log is still good for planks. A knife or shard scrapes glow lichen off the rock.
  - Dyes colour wool, beds, carpets, leather and also fur clothes. Six pieces of linen and a stick make a white banner, to paint on a loom. A living sheep cannot be dyed: it keeps the colour it was born with, and you dye its wool.
- **Preserving:** a drying rack of sticks and cord holds four pieces of meat, fish, fruit or kelp. In mild, dry weather they are ready in half a day; cold slows it down, rain stops it and a fire nearby helps. Hang the rack over a burning campfire and meat and fish are smoked instead: rain does not matter, and it takes a fifth of a day, about one log. Dried and smoked food lasts 32 warm days, and longer in the cold. Salt works at once and anywhere, but salted food lasts 16 days and makes you thirsty. Old food stays as old as it was.
- **Baskets:** willow grows by the water. Cut with a knife it gives three shoots and grows back in about a day and a half, except in winter; a shoot put in wet ground becomes a new willow. Shoots and reeds (sugar cane) are woven into three things. A basket stores 18 stacks. A gathering basket is a bundle for plants, and what you pick up goes straight into it while you hold it. A fish trap stands under water and catches about two fish a day without bait, up to three before you empty it. It needs open water, catches less in winter, and shares the fish with other traps nearby.
- **Flax:** wild flax with blue flowers grows on plains and meadows and gives the first seeds. A digging stick opens the ground for them, like a hoe. Ripe flax is laid under water, up to four sheaves in a block, and soaks for two days, longer when it is cold. Then it dries on the rack, is combed with a bone comb and spun on a spindle. The same spindle turns a block of wool into two threads, so string is there as soon as a sheep lets you shear it. The thread is vanilla's string, which had no source without spiders, so fishing rods, leads and bundles are possible: in the first year with wool, from the second with flax. Six strings make a piece of linen, good for four bandages. String no longer turns into wool.
- **Baskets:** willow grows by the water. Cut with a knife it gives three shoots and grows back in about a day and a half, except in winter; a shoot put in wet ground becomes a new willow. Shoots and reeds (common reed, or sugar cane in warm land) are woven into three things. A basket stores 18 stacks. A gathering basket is a bundle for plants, and what you pick up goes straight into it while you hold it. A fish trap stands under water and catches about two fish a day without bait, up to three before you empty it. It needs open water, catches less in winter, and shares the fish with other traps nearby.
- **Flax:** wild flax with blue flowers grows on plains and meadows and gives the first seeds. A digging stick opens the ground for them, like a hoe. Ripe flax is laid under water, up to four sheaves in a block, and soaks for two days, longer when it is cold. Then it dries on the rack, is combed with a bone comb and spun on a spindle. The thread is vanilla's string, which had no source without spiders, so fishing rods, leads and bundles are possible from the second year. Six strings make a piece of linen, good for four bandages. String no longer turns into wool.
- **Wild crops:** carrots, potatoes and beetroot grow wild in rare patches, for whoever finds them. Carrots, with white flower heads, on plains and in light forests; potatoes, with purple flowers, in cool hills, meadows and taiga; beetroot, with red stalks, along rivers, rocky coasts and in savanna. Dig them up by hand for one or two carrots or potatoes, or a beetroot and its seeds, and plant those in opened ground. They spread in spring as long as some are left. Only land that is generated from now on has them.
- **Wild wheat:** the only way to the first wheat, because grass and ferns no longer hide seeds. It grows in patches on open, sunny land: plains and savanna. From a distance its thin golden ears stand out in summer, when it is ripe. One plant gives one to three seeds and sometimes a single ear of grain, so it starts a field but feeds nobody. From a cold forest or a swamp it is a walk. Like all wild plants it stays when you pick it and bears again the next summer.
- **More crops:** each has a thin wild form that gives the first ones to sow, and what you harvest is also the seed. Every climate has its own.

  | Crop | Wild in | Climate | For |
  |---|---|---|---|
  | Barley | cool plains, meadows, hills | grows from 1 °C, so earlier and later than wheat; suffers above 24 °C | flour, stew |
  | Peas | plains, meadows | the same | eaten fresh; dried on the rack they keep for the winter stew |
  | Millet | savanna | needs heat, from 12 °C and best at 20; dies in the frost | flour, stew |
  | Lentils | savanna, dry hills | needs heat | stew, keep as long as you like |
  | Yam | jungle | needs heat; dies in the frost | poisonous raw, very filling when baked on a campfire |

  - *Kale* grows on beaches and rocky coasts, and gives seeds for a field. It is ready from autumn to the end of winter: the one crop to pick in the snow. It stays when you pick it.
  - Barley and millet are ground on the crushing stone like wheat. Barley, millet, peas and lentils count with the grain, so they do not stop scurvy. Kale and yam count as vegetables.
  - A field that is too hot for its crop tells so to an empty hand.
- **Wild plants:** each has its own time of the year, grows in rare patches in land that is generated from now on, and is picked with an empty hand or a knife. The plant stays, and bears again the next year. An empty hand also tells why there is nothing to pick.
  - *Nettles*, in cool forests and along rivers: tender tops in spring, for the stew, and from the middle of summer stalks with two or three pieces of fibre.
  - *Wild garlic*, in forests: leaves in spring only, the first fresh vegetable of the year.
  - *Yarrow*, in meadows and on plains, in summer and autumn: one flower makes a bandage into a poultice.
  - *Wild roses*, in forests and on plains: hips from autumn into winter. They count as fruit, and two in hot water make a tea against scurvy.
  - *Acorns* fall from oak leaves you break in autumn. Boars love them as bait. They are too bitter to eat raw, but fine in a stew. Put one in the ground and it becomes an oak.
  - *Willow bark*, cut from willow shoots with a knife, all year. Its tea brings a fever down for half a day. You still have the infection, so clean the wound too.
  - *Woad* (blue), *weld* (yellow) and *madder* (red) give strong dyes in the cooking pot. Woad grows on cool plains and in meadows, weld on dry ground, both ripe in summer; madder grows in warm land, and its roots are ready in autumn. They also give seeds, to sow in opened ground: what is sown in spring is picked in the same year. The plants stay on the field. Where it is too cold or too hot they live but bear nothing, and an empty hand tells so.
- **Cold land, hot land and water:** where the usual plants stop, others begin.
  - *Bilberries*, low bushes in the taiga with dark blue fruit at the end of summer. *Lingonberries*, lower still and always green, with red fruit from autumn until spring.
  - *Heather*, on cold hills and in high meadows, purple at the end of summer. Cut it at any time from spring on.
  - *Iceland moss*, pale tufts in snowy land, for whoever has nothing else in winter.
  - *Prickly pears:* a cactus flower you pick in summer is a fruit. With shears you still get the flower.
  - *Aloe*, a star of thick leaves in the desert and the savanna.
  - *Cattails*, tall leaves with brown clubs in swamps and along rivers. The roots are good from autumn to the end of winter.
  - *Pemmican:* dried meat, tallow and berries. It fills almost as a whole roast, counts as meat and as fruit, and never goes bad.
- **Fruit trees:** nine kinds stand in small, rare groups in new land, in the open and in gaps of the forest. The crown blossoms, so you see one from afar. Then small green fruit hangs in some of the leaves, and later it is ripe. Pick it with an empty hand: it comes to you and does not stay in the leaves, the tree stays, and what nobody picked falls at the end of its season. Where they grow follows from the climate as well as from the biome.

  | Tree | Where | Ripe | Looks like |
  |---|---|---|---|
  | Cherry | light forests, cool land | first half of summer | pink blossom, red pairs of fruit |
  | Plum | plains and light forests | end of summer | small, white blossom before the others |
  | Pear | plains, meadows, light forests | end of summer, autumn | tall and narrow |
  | Apple | plains, meadows, light forests | autumn | round |
  | Hazel | cool forests, along rivers | autumn | a wide bush |
  | Walnut | warmer forests | autumn | the largest crown |
  | Fig | savanna, warm plains, edge of the jungle | end of summer | low and wide |
  | Olive | savanna, warm plains | end of autumn, winter | silver leaves, forked trunk, never bare |
  | Date palm | hot land, close to water | autumn | hanging fronds, never bare |

  - *Planting:* sneak and use a fruit or nut on the ground. There are no pips and no saplings to carry. It takes about twelve warm days to grow into a tree, and the tree bears after its first blossom, so mostly in the next year.
  - Where the year is too cold or too hot, a tree lives but bears nothing.
  - Dates grow from sand too; the others need earth.
  - The wood is that of an oak, and of the vanilla cherry and jungle tree for cherries and palms. Oaks themselves no longer drop apples, they have acorns.
  - Hazelnuts and walnuts count with the grain, so they do not stop scurvy, and they keep for as long as you like. Of the fruit, dates keep longest, then pears, then plums; cherries and figs are soon bad, but dry well.
  - Walnuts come with their hulls, which dye brown in the cooking pot.
  - Raw olives are too bitter to eat. With salt they become food that keeps 32 warm days. They also give oil. A bowl of oil works wherever fat or wax does: in a lamp, or to make a waterskin. The lamp gives the bowl back.
- **Two uses:** everything that grows is good for at least two really different things. Compost, fire and feeding animals do not count.

  | Thing | Use 1 | Use 2 |
  |---|---|---|
  | Woad | blue dye | leaves on a bandage: a poultice (seeds give oil) |
  | Weld | yellow dye | lamp oil from its seeds |
  | Madder | red dye | tea that calms a sick stomach |
  | Yarrow | poultice | tea that eases a fever |
  | Wild garlic | first vegetable of the year | poultice |
  | Nettle | greens for the stew | fibre for cord and bandages |
  | Wild rose | hips to eat | tea against scurvy |
  | Willow bark | tea that eases a fever | tanning |
  | Bark | brown dye | tanning |
  | Birch bark | torches and tinder that catches quickly | tanning |
  | Lime bast | cord | baskets |
  | Common reed | baskets and bedding | thatch, arrow shafts, blowpipe |
  | Banana | food all year | bait for boars |
  | Banana leaves | thatch and bedding | fibre for cord |
  | Taro root | filling when baked or in a stew | flour |
  | Rattan | baskets | binding for tools, as good as tendon |
  | Ebony stave | the longest lasting handles | a digging stick that lasts for years |
  | Sweet acorn | food without soaking | flour |
  | Laurel leaves | keep food in the same basket or chest longer | poultice |
  | Laurel berries | oil for a lamp | oil to make a waterskin |
  | Ash stave | handles | bow |
  | Yew stave | the best bow | handles |
  | Acorn | food in a stew | tanning, bait for boars |
  | Walnut | food that keeps | oil; its hulls dye brown and tan |
  | Hazelnut | food that keeps | oil |
  | Olive | food, once salted | oil |
  | Apple, pear, plum, fig | fresh and dried food | bait for boars |
  | Date | food that keeps very long | bait for boars |
  | Cherry | fresh and dried food | bait for foxes |
  | Wheat, wild wheat | flour, stew | straw: fibre for cord, bedding and tinder |
  | Barley | flour, stew | straw; barley water for a sick stomach |
  | Millet | flour, stew | straw; bait for birds |
  | Peas | fresh, or dried for winter | leave the field rich for the next crop |
  | Lentils | stew | leave the field rich for the next crop |
  | Yam | very filling when baked | bait for boars |
  | Kale | the vegetable of the winter | lamp oil from its seeds |
  | Flax | linen, string, rope | lamp oil from its seeds |
  | Bilberry | fresh and dried food | purple dye |
  | Lingonberry | fruit that keeps through the winter | pemmican |
  | Heather | bedding and tinder | orange dye |
  | Iceland moss | poor winter food for the stew | tea that eases a chill |
  | Prickly pear | food with water in it | magenta dye |
  | Aloe | poultice | a little water in the desert |
  | Cattail | roots to eat, or for flour | fluff for tinder and bedding |
  | Sunflower | oil | yellow dye |
  | Poppy | tea against pain, oil | red dye |
  | Peony | tea against fever | pink dye |
  | Tulips | poor food in winter, cut from the bulb | their dyes |
  | Lily of the valley | poison for arrows | white dye |
  | Snowdrop | the first food for bees | white dye |
  | Winter aconite | poison for arrows, early food for bees | yellow dye |
  | Christmas rose | poison for arrows, food for bees | pink dye |
  | Any dye flower, dried | its dye, all winter | tinder; some colours are healing herbs |
  | Dry stalks | tinder, bedding | compost |

  Lilac, azure bluet and blue orchid are only pretty. They give no dye.

  - *Tanning:* a bare hide takes fat, or three pieces of bark, acorns, hulls or willow bark. Fur still needs fat.
  - *Oil:* four olives, laurel berries, walnuts, hazelnuts or sunflowers, or six seeds of flax, weld, woad or kale, or poppies, beaten into a bowl with a hammer.
  - *Teas:* two yarrow flowers, one madder root or two barley in a bowl of clean water. Yarrow does what willow bark does; madder and barley take a quarter of a day off a stomach sickness, which is half of it. Two poppies make a tea against the pain of a fracture, and one peony a tea against fever.
  - *Poisoned arrows:* a lily of the valley and four arrows. It weakens an animal for a few seconds, so it cannot run as long, but it never kills by itself.
- **Woods:** trees that vanilla does not have give their own wood, with everything that vanilla makes of wood: *walnut* (dark brown), *olive* (yellow with dark lines), *fruitwood* from apple, pear, plum and fig (light reddish), *sweet cherry* (red-brown; vanilla's pink cherry is a garden tree), *holm oak* (dark brown), *laurel* (olive green), *ebony* (nearly black) and *date palm* (fibres instead of rings). Every recipe, fire, woodpile and boat takes them.
- **Forest trees:** eleven more kinds stand among the trees of vanilla, with as many trees as before. Each has its own wood, bark, leaves, crown and autumn colour. They stand in groups, so one part of a forest is mostly beech and the next has more oak. High up and far north only the conifers and vanilla's trees are left. Each is a thin young tree before it is tall, and young ones stand near their parents; a young willow or alder only by the water.

  | Tree | Where | Looks like |
  |---|---|---|
  | Pine | taiga, stony hills, behind the beach; stands on sand and gravel | tall red-brown trunk, flat crown on top, yellow wood with knots |
  | Beech | with oak, also in dark forests | smooth grey trunk, wide dark crown, copper in autumn, pinkish wood |
  | Ash | here and there in forests, on hills and plains | tall and airy, pale wood with long lines |
  | Willow | only within four blocks of water | twigs that hang almost to the ground, grey-green wood |
  | Lime | forests with flowers, plains, meadows | tall and dense, often with bees, nearly white wood |
  | Maple | forests, hills, meadows | round crown, red in autumn, cream wood |
  | Alder | only within four blocks of water, also in swamps and in the north | narrow, dark bark, orange wood |
  | Yew | rare, in forests and on hills | low, broad and dark, green all year, red wood with light streaks |
  | Holm oak | warm forests, plains and hills | round, dark and grey-green, never bare; sweet acorns in autumn |
  | Laurel | warm forests | a narrow dark cone, never bare; black berries in autumn |
  | Ebony | rare, jungle and savanna | dark and dense, black trunk, never bare |

  A forest in warm land is another forest: from a year of about 14 degrees the birches, beeches and ashes make way for holm oak, laurel, olive and fig. There is no line on the ground, the kinds change over a few hundred blocks.

  Every wood does for everything. A few are better for something, which nobody has to know and anyone can notice:
  - *Bark* taken off with a stone axe: birch bark catches fire quickly (like cattail fluff, it is worth two failed attempts), makes a torch and tans hides. The bast of a lime is a cord by itself, and is woven like willow. A willow gives willow bark. All others give plain bark.
  - *Staves*, split from an ash or yew log with a hammer. As a handle they last longer than a stick, if the binding is as good: tendon, not cord. With one bowstring an ash stave is a bow that lasts longer, and a yew stave a yew bow, whose arrows fly a quarter faster.
  - *Fire:* a log of oak, holm oak, beech, ash, yew, ebony, olive or fruitwood burns for eight minutes, other logs for five.
  - *Willow leaves* drop shoots now and then, next to the low willows that can be cut every year.

- **Common reed:** stands in shallow water of rivers, lakes and swamps, from the far north to where the year gets warm. Green in summer, brown with plumes in autumn and winter, and then it rustles. Only the brown stems are good to cut; the root shoots again in spring. Reeds are woven like willow, make bedding, catch fire like dry grass, and are straight enough for arrows and hollow enough for a blowpipe. Bundled they are *thatch*, a roof with stairs and slabs.
- **Jungle:** the richest land feeds you all year, without a summer or winter.
  - *Banana plant:* taller than you, with long arching leaves. A purple flower comes first, then a yellow bunch, twice a year and not all plants at once. Cut the leaves with a knife and they grow back.
  - *Taro:* heart-shaped leaves on wet ground, in jungles and warm swamps. The root has to be baked, stewed or crushed first.
  - *Rattan:* a thin cane that climbs along a trunk into the tree. It holds back whoever walks through it, and pricks. It is the best thing to weave and to bind with.
  - *Ebony:* a rare dark tree with nearly black wood, in jungles and in the savanna.
- **Plants of vanilla:** they grow in new land only where they could live. Pumpkins need a mild year (12 degrees), melons and sugar cane a warm one (16 degrees): savanna, warm plains, warm water. From the start of the world the nearest pumpkin is at most some 2200 blocks away, melons and cane some 3700.
- **Trees that look grown:** no cubes of leaves. A crown is loose and ragged, and between the leaves you see the twigs, in the bark of the tree. In winter only the twigs are left, each one coming out of the wood.
  - *Trunks* are round and as thick as the size of the tree: slim for most, thick only for tall ones, wider at the foot and thinner to the top. The end of the wood is always hidden in leaves.
  - Each block of wood of a grown tree gives one log, and thin boughs give a pole. A log you place is a full block, so it builds a wall. Thin wood breaks by hand with patience, thick wood wants an axe.
  - What you can hit and stand on is what you see. Leaves carry whoever climbs on them, but a bare twig in winter does not. Only next to the trunk a bough holds.
- **Each kind has its shape**, in summer and as a skeleton in winter, so you know a tree from far away:

  | Tree | Shape |
  |---|---|
  | Oak | wide, with heavy crooked limbs; an old one is wider than it is tall |
  | Birch | slim and light, thin twigs hang at the ends |
  | Beech | smooth bare trunk under a wide closed dome |
  | Ash | tall and open, its boughs go up and light falls through |
  | Lime | tall and thick, an egg |
  | Maple | a ball |
  | Alder | a narrow cone, often two or three trunks from one foot |
  | Pine | high bare trunk with a flat crown |
  | Yew | low, wide and dark, almost down to the ground |
  | Spruce | a cone whose lower boughs hang a little |
  | Willow | a fountain: limbs rise from a short thick trunk, bend over and come down, and from them hang long separate twigs almost to the ground or the water, bare and yellow-brown in winter. You walk through them, they give shoots now and then, and grow again |
  | Acacia, jungle tree | a flat plate; an umbrella on a long bare trunk |
  | Apple, plum, fig | short trunk, wide crown; pears stand upright, walnuts are the largest |
  | Olive | low, with a twisted trunk that often forks |

  No two of a kind are the same: every tree has its own height, limbs and bends, and some have a second top. *Where it stands* shapes it too: alone in a field it is low and wide with limbs close to the ground, in a thick wood it is taller and bare up to its crown.
- **Young trees:** a sapling first becomes a young tree of two to five blocks with a thin trunk, and later a grown one. Young ones stand in the forests too. By hand it only bends and springs back. With a shard or an axe it is a small job, about a minute or twenty seconds for a tall one: cut the foot, where a pale notch gets deeper, take off the branches, peel off the bark by hand if you want it, and cut it into *poles* for frames, racks, stakes, fences and light walls. Every step stays as you leave it, and anybody can go on with it. A shard lasts for about one tall tree, and shows how blunt it is.
  - *It falls away from you*, so you choose the side. It flattens plants and breaks weak things such as thatch, torches, mats and bushes, which drop what they are made of. Poles, planks and stone stop it, and it stays one tree: with little force it leans there, its foot by the stump; with enough it cracks at the edge as if cut halfway, and the part behind sinks on a strip of bark onto whatever is there: the ground, a step or a slope. If it reaches nothing it hangs steeply down along the wall or the cliff. How fast it is there and how much hangs behind it count, against how thick it is. Right beside a high wall it slides off to the side. Take away what holds it and it comes down. The work on it is the same as on flat ground. It hurts whoever stands right in its way a little.
  - *The chips* around the stump give wood chips, two handfuls for each tree, picked up with an empty hand. They are tinder, and bedding for a nest or a bed. They are no bark: far too small for anything that needs a sheet of it.
  - *A torn stump* stays. That of a hazel sprouts again and gives rods for baskets, all others rot away.
- **Forests grow back (a trial, `forestsGrowBack` in the config):** a cut wood fills up again within some years, as long as grown trees of the same kind stand within 24 blocks. It never gets more trees than there were when the land was new, so open land stays open. Nothing comes up within five blocks of what a player placed, by fields, or on ground that is walked often. Where all trees are gone it stays empty until somebody plants.
  - *Stumps:* a cut tree leaves one. Broad-leaved kinds send up straight shoots again and again: long rods for baskets, fish traps and good arrow shafts. The stump of a conifer rots away. Digging a stump out clears the place for good.
  - *Pastures (`pasturesWearOut`):* five or more grazing animals on nine by nine blocks eat the grass down to the bare earth. With two or fewer it comes back in some days. Turf that a player laid is left alone.
- **Boats:** no longer made of planks. Lay two logs of the same wood end to end on the ground, and hold use with an axe on top of them: five strokes, and the axe gets no deeper. Light the hollow with any fire tool or a torch. It burns for a quarter of a day and goes out by itself; rain puts it out earlier, but then it can be lit again and goes on where it was. Five more strokes scrape out the charred wood, and the boat is done. Breaking it halfway leaves only sticks. A raft needs no fire, because bamboo is hollow already: three blocks of bamboo and two ropes. A chest still fits in both; it holds less than a mine cart and goes only where there is water.
- **Rope:** tie it to the top of a wall and use more rope on it to let it down as far as you like. Sneak and use it with an empty hand to pull it up again. It can be made of rough cord or of string.
- **More tools:** a shard becomes a knife blade, a spear head or an arrow tip by knapping. A spear takes two sticks, reaches further than anything else and hits harder the faster you run. Tools can be bound with cord, string or tendon: string lasts longer than cord, tendon longest. Bows are strung with tendon or string, and arrows tipped with a shard, or a bit of flint or quartz. A knife makes a needle or an awl from bone. Fur is sewn with the needle, leather and waterskins need the awl. Logs are split into planks with an axe in the crafting grid. The tool wears and stays in the grid. An axe also strips the bark off a log, as in vanilla.
- **Cut stone:** bricks, polished and chiselled stone, pillars, slabs and stairs are cut with a hammer in the crafting grid, the way an axe makes planks: the same stone in, the same number out, but the shape in the grid does not matter. A wall is only stacked, so it needs no tool. Baked and mud bricks need none either. The stone itself is our own rock: three chunks and a hammer give the plain block back, and digging it up gives three chunks again, so nothing is gained or lost and you can build with every rock. Every rock has the same set in its own colour and grain: bricks, polished stone, pillars, and slabs, stairs and walls of them. A polished block can be carved, and each rock gets a figure of its own, in lines a flint point could scratch: a spiral, a deer, a sun and a bird. Armour stands, stone buttons and pressure plates take any of our rocks. Vanilla's stone, granite and basalt cannot be made any more and are hidden, but they still work in worlds that have them. Pale sandstone is pressed from four sand.
- **Tally bone:** a way to know how far the year is without a calendar. Hold a bone in the off hand, and hold use for a second and a half with a knife or shard to cut a notch. Let go before the next one. The bone only tells how many notches it has. It never looks at the date, so whoever forgets a day has a wrong count, and nothing stops a second notch on one day, because that would tell the time. It has room for 64, whatever the length of the year. With seasons of 12 days, 12 notches are a season and 48 a year.
- **Shadow post:** the second way to know how far the year is. Two sticks and a cord make a post one and a half blocks tall. Its shadow reaches 9 pixels north in midsummer, 12 on the first day of autumn, 33 on the first day of winter and 42 in midwinter. Use a chunk of rock on the ground within 5 blocks of a post to lay it exactly where you point, and an empty hand to take it back. The first year teaches the marks; from the second year on you can see winter coming. In autumn the tip moves one to two pixels a day, around midsummer and midwinter hardly at all. The tip stays equally far north all day and only moves from west to east, so you need not be there exactly at noon. It needs the sun: there is no shadow at night, in rain or snow, or under a roof. It ends at a wall or a drop. Marks from different places can be compared, because the sun is equally high everywhere.
- **Hanging lodestone:** a piece of magnetite on a thread turns until its pale end points north. You have to hold it or look at it in your bag: nothing shows on the screen, and it knows no way home, only north. North is where the cold is.
- **Sun:** it stands in the south, 70 degrees high at noon in midsummer and 30 in midwinter. A whole day still takes 20 minutes, but the sun is up for about 14 of them in midsummer and about 8 in midwinter. Beds, bees, villagers and monsters follow the light, and whoever sleeps in winter wakes at first light. A new world starts at first light too. Food, drying and crops keep counting the same hours. Both can be switched off in the config, as `seasonalSun` and `seasonalDayLength`; without the first, the post says nothing about the season. On a server, everybody needs the same settings, or the shadow and the sky do not match.
- **Death:** your body stays where you fell, wearing your clothes, and never disappears by itself. Use it to search it, sneak and use to take everything back into its old slots. Friends can do the same. You cannot put things in. It floats, survives lava, and crumbles to ash when empty. You respawn with 6 hearts and half your food and water, and less if you die again within a day. A message tells roughly where your body is.
- **Knapping:** hold a shard in one hand and a stick, bone or antler in the other, and use the tool. You see your lap from close by: click along the edge to knock off flakes, scroll to turn the stone. Nothing asks what you want to make. One sharp side is a knife blade, a long leaf with both sides and the tip sharp a spear head, a small pointed triangle an arrow tip, and its name shows once it is good enough. Small or crooked is not enough: a piece that looks like nothing is nothing, and stays a shard to work on. A stick is unwieldy: it takes wide flakes, more or less than you want, only roughly where you aim, and slips the most. Bone takes small ones exactly where you aim and slips a quarter as often, so it also cuts you less. With antler the flake grows the longer you press, and it is nearly as steady as bone. Each can make everything. Flakes run towards a good shape by themselves; too many on one spot make the piece smaller. Cut through, it breaks in two and both halves can be worked on. Unfinished pieces keep their shape. Slips happen on brittle obsidian twice as often as on flint, and on bare legs they can cut. A piece of leather or trousers over the legs prevents it and holds the stone steadier. An arrow tip makes twice as many arrows as a rough shard.
- **Whetstone:** any flat boulder, as long as it is wet. Most lie by rivers. A few lie far from water, at the foot of slopes and where rock is near the surface, and are of the rock of the place: sandstone, granite or basalt, never soft limestone. Beside water it stays wet. Elsewhere it dries in three minutes, enough for a few axe heads: pour a bowl or waterskin on it, splash it with your hands when water is within three blocks, or use the rain. A wet boulder is dark and shines. Work that is not finished when it dries waits for more water. Grinding takes real strokes, more for harder stone.
- **Hands:** blocks that need a tool cannot be broken without it, except for some soft ones.
- **Sharp edges:** a knife or shard also does what vanilla keeps for iron shears: it carves a pumpkin, and cuts dry grass, bushes, hanging roots and seagrass in one piece.
- **No golems yet:** a carved pumpkin on blocks of snow, copper or iron stays a pumpkin. Golems come back with a story behind them; until then `golems` in the config wakes them as in vanilla.
- **Climate:** colder to the north, warmer to the south, looping. Seasons of 12 days. Both can be changed in `config/from-ashes.json`. Rain turns to snow below 2 °C, water freezes, and both melt again; ground nobody visited catches up when someone returns. Snow falls through bare trees and lies on the ground below. The ice that frozen peaks are made of stays all year; only ice on ponds melts there.
- **Thaw and first snow:** snow goes and comes in patches with soft edges, one layer at a time, not square by square. It goes first on slopes to the south, on tree crowns, by water and near fires, and lasts longest in hollows and in the shade to the north. The first snow of the winter lies where the last snow of spring lay.
- **Far land:** with Distant Horizons, the land behind the real chunks shows the same season as the land near you: snow and ice down to the same height, bare trees in winter, the colours of autumn, and green again in spring. `seasonalFarLand` in the config turns it off.
- **Snow around things:** snow lies around grass, flowers, saplings, crops, leaf litter, loose rocks, fences, stakes, pots and baskets, just as high as beside them, so a white field has no holes. Deep snow hides small things, and the thaw gives them back. Dig the snow away and the thing stays; pick the thing and the snow stays. What you look at decides which of the two you take, and what is buried must be dug out first. Snow in the hand can be piled around things. Campfires, torches, lamps, cooking pots and rails stay clear. A pack or another mod can add to the block tags `snow_lies_around` and `snow_keeps_off`; plants of other mods work without that.
- **Atlatl:** a stick with a hook of bone, antler or tusk, made with a knife or shard and cord. It throws the spears you carry, the one in the other hand first. Hold to swing back, let go to throw: harder than a bow, but slower and less far, and there are only as many throws as spears. A spear stays where it lands for five minutes. A body wears its point a little, rock wears it more, soft ground hardly. It also reaches fish under water.
- **Native copper:** three nuggets beaten flat on a crushing stone give a sheet, which a whetstone turns into a knife blade or a spear head. An axe takes too much metal for that and needs molten copper. Copper is less sharp than flint but does not chip, and a worn copper tool is ground sharp again on a whetstone. That is the only way to mend a tool: laying two worn ones together in the grid is gone, and it gave back a blank tool without its head anyway. Every stroke takes off a little metal for good. Stone stays the better hammer.
- **Charcoal:** three logs make a woodpile. Put piles together (up to 64), cover them with earth until one side is open, light it there and close the hole within half a minute. Its smoke tells how far it is: thick and white, then thin and bluish, then none. That takes a third of a day, and every pile has become two or three pieces of charcoal. A pile that air gets to burns up. Dug out while the smoke is thin, it gives a piece or two of charred wood, for a fire or for the next woodpile; before that, nothing.
- **Kiln:** clay walls around a fire, with room for four pots or four ingots. The colour of its glow tells how hot it is. Wood is enough for clay, which takes half as long as in a pit and needs no hole. Copper melts at 1085 °C: that takes charcoal, and somebody who blows through a blowpipe. Nine malachite or nine nuggets make an ingot. It also bakes eight balls of clay into eight bricks, and four blocks of clay into four terracotta. Vanilla's furnace recipe is gone, so there is no glass yet.
  - *Lime:* four chunks of limestone, or eight pieces of its dust or of calcite, burn to lime. It takes more heat than clay does, but wood is enough if you keep it going.
  - *Red ochre:* eight pieces of pyrite roast to four red ochre, for who lives far from iron.
- **What an ingot is for:** axe heads, and vanilla's copper shovel, hoe, pickaxe and armour. The vanilla copper axe, sword and spear are gone, because ours take their place. Copper is for tools and armour only: blocks, cut copper, doors, trapdoors, bars, grates, chains, chests and lightning rods wait for a later age. An old copper block still turns back into nine ingots.
- **Weather:** rain belongs to a place and drifts over the land with the wind, so you can see it come and walk out of it. Showers are over in minutes, a front is a wet day, and thunderstorms come on hot afternoons. Mountains catch the rain and the land behind them stays drier; deserts see almost none. Autumn is wet and windy, winter brings snow. Everything asks for the rain at its own place: fires, torches, racks, pots, tracks, crops, animals and your clothes. In thick mist animals notice you from less than half as far. More in [WEATHER.md](WEATHER.md).
- **No ruins:** you start with nothing, so new terrain has no old buildings, mines, dungeons, desert wells or chests to loot, and wandering traders do not come. To have a kind back, take it off `structuresLeftOut` in the config; dungeons are `monster_room` and `monster_room_deep`. A config from before this change keeps its old, shorter list. It only affects chunks that are generated from now on. In what is brought back, nothing is ahead of the player:
  - Rails are wooden, chest minecarts are our carts, furnaces are kilns, anvils are crushing stones, torches are burnt out. Iron, gold and redstone are gone.
  - Chests, pots and archaeology give worn stone tools, leather, rope, linen, copper and the like in place of later things, and nothing enchanted.
- **Cobble:** three chunks of one rock without a hammer are stacked into a dry wall of loose stones, with slabs, stairs and walls of it. You can take it apart by hand and have your three chunks back, so it is the first thing to build with stone. It is not vanilla's cobblestone and does nothing for it: no furnace, no stone tools, no redstone.
- **Whitewash:** use lime on a wall of cobble, bricks, packed mud or mud bricks and it turns white, one piece for a block. The stones still show through. A white wall is only looks: it is as strong as before, and taken apart it gives what was under the lime, which is lost.
- **Nether:** closed for now. Obsidian breaks into chunks, so a portal frame cannot be moved or completed. Flowing lava that water cools becomes basalt instead of stone or cobblestone.
- **Biomes:** the ones that could not exist are left out of new terrain: sulfur caves, lush caves, the deep dark, the pale garden, ice spikes and mushroom islands. Ordinary caves, dark forest, snowy plains and islands that fit the climate take their place. The dappled forest is green until autumn. Can be changed in the config. In hot land rain decides what grows: desert where it is dry, then savanna, light jungle and thick jungle, each in wide areas. Mangroves only grow near the sea, and cherries only in cool hills.
- **Growing:** plants need a day average above 5 °C and grow at full speed from 13 °C. At the start of the world that is from day 3 of spring to day 9 of autumn. Crops take three times as long as in vanilla, but fields keep growing while you are away. Potatoes, melons and pumpkins die in the frost; wheat, flax and the rest wait. A fire within three blocks keeps a plant going in winter. Berry bushes bear in summer and autumn. Wild plants spread in spring and mushrooms in autumn, but only where some are left. Leaves turn, fall and leave litter; bare trees are only looks, the leaf blocks stay.
- **Flowers:** they wither when the average of the day falls from 8 to 1.5 °C, one after the other over four or five days at the end of autumn, each fading for about a day first. What stands there then is a brown bent stalk with its seed head. They bloom again at the same place in the first days of spring, later where it is colder, and in the warm south they never go. It follows the date and the place alone, as the bare trees do, so the far land agrees. A planted flower does the same as a wild one; one in a flower pot keeps blooming. A withered flower gives one bundle of dry stalks, which is tinder, bedding and compost, and an empty hand tells you that the roots still live.
- **Drying flowers:** a cut flower wilts to dry stalks after about eight warm days, later in the cold. On the drying rack it becomes a dried bunch that keeps for good. There are eight, one for each colour that flowers give, and they dye like fresh ones. The yellow, light gray, blue and magenta ones also heal a little as herbs. Dye for the winter is made in autumn; a thought says so while the first flowers are about to go.
- **Winter flowers:** three kinds bloom when nothing else does, rare, and through thin snow. The Christmas rose keeps its leaves and blooms all winter in light woods and meadows; snowdrops and winter aconites come up near its end in the woods and are gone early in spring. Pick them for white, yellow or pink dye, or plant them near home. Christmas rose and winter aconite are poison for arrows. On the first mild days they feed the bees, which stay in their hive below 3 °C and do not visit withered flowers.
- **Rich soil:** bone meal no longer makes anything jump up. One piece on a field, or on the crop that stands there, makes that block rich for a season, and crops on it grow one and a half times as fast, also while you are away. More does not add up, it is refused while it is too cold, and it does nothing for wild plants, saplings or water plants. An empty hand on a crop tells whether its soil is rich. A composter gives compost, which works the same but is no dye and no bone. So rotten food still has a use.
- **Mine carts:** wooden, so they belong to the stone age. A cart holds 36 stacks counted by weight like a bundle, so any mix of kinds fits: as much as a player can carry. You see what is in it. Sneak and use to load everything of a kind, or throw things in. Rope ties up to eight carts into a train that follows curves and slopes exactly.
- **Pushing by hand:** hold use on a cart with an empty hand to take hold of it, at the end or at the side, and let go of the button to let go. A short click opens it. Both arms reach out to the rim, for everybody to see. Walk forward to push and backward to pull; you follow the cart along the track, and your view turns with it in a curve. Walking into a cart does nothing.
  - The first steps are slow, then it rolls. A full cart is three times as heavy: it starts slowly and goes two thirds as fast on the flat, and much slower uphill. Two full ones do not go uphill by hand, unless two players push together.
  - Hard work, so a heavy load or a slope, costs food and water and warms you. An empty cart on the flat costs little.
  - On a slope you hold it as long as you hold the button. Let go and a loaded cart rolls back.
  - A heavy cart creaks. There is no button mashing and no timing.
- **Wooden rails are slow:** wood rubs, so a cart goes no faster than you walk, even downhill, and stops within five blocks of the last push. Iron rails, in a later age, let it go twice as fast and roll much further.
- **Copper on top:** a sheet of hammered copper nailed onto a wooden rail, in the grid or by using the sheet on a rail that already lies there. A cart then goes one and a half times as fast, so as fast as you can run, and rolls about twelve blocks from top speed. One sheet covers two rails; laid on placed rails it also takes the next one, and a single rail takes the whole sheet. So 64 rails take 32 sheets or 96 nuggets, from about 54 chunks sorted by hand. Copper that is nailed on does not come off again. That is for the line from the mine, not for every side track. All kinds of rail connect to each other.
- **Rails:** three planks each, so 64 rails cost 48 logs. Using a rail on a rail adds one at the far end, up to 16 blocks away. Breaking one while sneaking lifts up to 32 connected rails straight into the inventory. Both also work with the iron rails of later ages.
- **Refining:** three steps, and each makes the load smaller. A chunk takes an eighth of a slot, crushed it takes a sixteenth, and clean at most a thirty-second. So you choose between hauling and working at the mine.
  - *Crushing:* lay chunks on a crushing stone and strike them with a hammer. Malachite falls apart at one blow, copper takes three. Plain rock falls to dust. Nothing is wasted on the stone.
  - *Sorting:* by hand on the stone, with a washing pan at any water, or in a sluice, which works by itself while water runs in at its high end (so not when it freezes). The tooltip shows how much each way saves. What is left is grit, and four grit make gravel.
  - *Washing dust:* in the pan or sluice, four times as fast as crushed pieces. It gives the traces: flint, calcite and pyrite from limestone, quartz, ochre and magnetite from sandstone, quartz, mica, magnetite and pyrite from granite, magnetite and copper from basalt. A stack gives a handful at best, so it is worth it for what you have no body of. Mica comes from granite; its flakes float off, so a pan keeps more of it than a sluice.

  | Clean pieces from 100 crushed | By hand | Pan | Sluice | Why |
  |---|---|---|---|---|
  | Native copper | 90 | 65 | 80 | Flattens instead of breaking, easy to pick out |
  | Malachite | 80 | 45 | 40 | Bright green, but soft: the dust washes away |
  | Hematite | 25 | 60 | 90 | Looks like any red sand, but is twice as heavy |
  | Pyrite | 55 | 65 | 80 | Glitters, and is heavy |
  | Magnetite, in dust | | 75 | 95 | The heaviest |
  | Quartz, in dust | | 45 | 40 | As light as the rock |
  | Flint, in dust | | 40 | 35 | The same |
  | Calcite, in dust | | 35 | 30 | The same |
  | Mica, in dust | | 30 | 20 | Flat flakes, the water carries them off |

  - Native copper becomes nuggets. Hematite becomes red ochre: a dye now, iron in a later age. Malachite is a green dye as well as copper. Pyrite crystals strike sparks as well as a chunk does.
- **What everything from the ground is for.** A test checks that rock, minerals, dust and grit have two uses each.

  | Thing | Uses |
  |---|---|
  | Limestone | Building, lime, white dye (chalk) |
  | Sandstone | Building, whetstone |
  | Granite, basalt | Building, hammer heads |
  | Obsidian | The sharpest blades, axe heads |
  | Flint | Blades, arrow points and axe heads; striking fire with pyrite |
  | Quartz | Arrow points, temper |
  | Calcite | White dye, lime, temper |
  | Mica | Lamp panes, temper |
  | Magnetite | Black dye, hanging lodestone |
  | Hematite (red ochre) | Red dye, curing hides |
  | Pyrite | Striking fire, roasting to red ochre |
  | Malachite | Green dye, copper |
  | Native copper | Sheet for blades, spears and rails; ingots; cyan dye |
  | Lime | Loosening hair, whitewash |
  | Grit | Gravel, temper |
  | Dust of every rock | Washing for traces, temper; of limestone also lime, of sandstone also sand |
  | Soils | Fields, covering woodpiles; stained soil also gives orange, brown or blue |
  | Chunks | Building and crushing; as marks at a shadow post |
  | Bits | Dye, fire, copper and the other uses of the clean mineral, without a hammer |
- **Warmth:** you cool down and warm up with the weather, wind, wet clothes and what you wear. Walls and a roof help, a fire helps most. Wind chills more the harder it blows, up to eight degrees in a storm, and gets through everything but furs; one wall on the side it comes from is enough to stop it, and two poles next to each other make one. A small thermometer appears when something is wrong; frost creeps over the screen before the cold really hurts.
- **Fire:** a campfire is built unlit and burns what you put on it: a log lasts five minutes, a stick 25 seconds. Rain drowns it. Embers glow for three minutes, and tinder wakes them. An empty hand tells how long it will last, in fixed steps: a short while, a good while, the evening, the night, a day and a night. "The night" holds even for the longest one in midwinter; three logs are enough. Lamps and kilns use the same words. Light it with a hand drill, a bow drill, flint and pyrite, or a torch lit at lava, a wildfire or another campfire. Each failed try makes the next one likelier.
- **Fire:** there is no campfire to craft. You lay it where it burns, piece by piece, and every piece stays visible with its own wood.
  - *Laying:* tinder on the ground first (bark, dry grass, leaf litter, plant fibre, cattail fluff), then sticks, which lean together over it, then logs, poles, planks or charcoal. Sneak and use an empty hand to take the last piece back.
  - *Lighting:* a hand drill, a bow drill or flint and pyrite need tinder in the fire; birch bark and other quick tinder catches sooner. You see the work: palms rub the stick and slide down it, faster and faster, one hand presses the spindle while the other saws the bow, flint strikes sparks from pyrite. Others see you go down on one knee at it. Close to the fire the tool stands in the tinder. From further away, or above a pit, it stands on a hearth board on the ground. A burning torch lights sticks too. Each failed try makes the next one likelier. The tinder flares up, the sticks catch, then the logs, light wood before heavy wood. Without sticks the logs stay cold. A breath (use with an empty hand) helps whatever has not caught.
  - *Burning:* how much burns decides the size of the flames, the light and the warmth. One log lasts five or eight minutes, more logs together burn longer and hotter. Pieces blacken, get thinner and slump, and new ones go on top. A few sticks are enough to roast something.
  - *Afterwards:* a bed of embers, for three minutes after light wood and six after heavy wood, that still gives a little warmth. Tinder and a breath wake it. Under ash it keeps five times as long, until the morning. Ash also smothers a fire, which saves the wood.
  - *Water:* rain wets tinder and wood, which then hardly light, and makes a fire small and hungry. A drizzle leaves it at that; heavier rain drowns it, a small one first. A roof keeps it dry.
  - *Ash* lies where a fire burnt out. It feeds a field like bone meal, loosens the hair of a hide, and covers embers. A half burnt log sometimes leaves charcoal.
  - *Saving the embers:* earth or water on the bare embers puts them out, and some charcoal lies in them to be dug out: one piece for about two logs, two at most, which is less than a woodpile gives. It has to be soon, because left alone they burn to ash. Under ash they stay alive instead, so blow that off first.
  - *Charcoal* burns clean: one piece is as hot as a log, with small flames and hardly any smoke. Nothing gets smoked over it.
- **Torches:** stick and fibre, lit at a flame. One lasts 14 minutes, in the ground or in your hand, and goes out in water. Vanilla's copper torch and copper lanterns never burn out, so they wait for a later age.
- **Fat lamp:** a clay bowl with a plant fibre wick, for the home. It gives less light than a torch (11 against 14), but stays, and only wants fat. A lump of tallow or a honeycomb burns for a day and a night, raw fat only two thirds of that and with more smoke, and three fit. It burns by the clock, so also while you sleep or are away: sneak and use it with an empty hand to put it out. It keeps its fat when you move it, and goes out in the rain. Four sheets of mica around the flame keep the rain off, and the light comes through: that makes it a lantern for the yard. They stay on it when you pick it up.
- **Honeycomb:** cut from a full hive with a knife or a shard. The bees get angry unless a campfire smokes below it. Wax burns in a lamp and makes a waterskin tight, just like fat.
- **Honey:** taken from a full hive with an empty bowl, by the same smoke rule. It cleans wounds, never goes off, and leaves the bowl. Glass bottles still work, once there is glass.
- **Guide:** the advancements screen (L) leads through the stone age like the quests of a modpack, in five chapters: the first day, the hunt, hearth and field, body and seasons, rock and copper. A step says what to do and how, more openly than a thought, for whoever wants to be led. It holds nobody back: all chapters are open from the start, a step counts whenever it is done, and one only follows another when it needs what that one gives. What you have is the only limit. Each step makes a small pop-up and nothing in the chat. `guide` in the config turns it off.
- **Advancements:** vanilla's are silent: no pop-ups, no messages and an empty screen, because they lead to iron, the Nether and the End. They still count, so recipes and data packs that ask for them work, and those of other mods stay as they are. `vanillaAdvancements` in the config brings them back. New recipes go into the recipe book without a pop-up, unless `recipePopups` is on.
- **Vanilla:** no candles, no monsters, buckets do not move water, no wooden or stone vanilla tools, no ender chests, no ores, no grindstone, no spyglass and no concrete. Hanging signs hang from rope, and an armour stand has a foot of plain stone slab.
- **Paper:** not until a later age, and neither are books, bookshelves, name tags and cartography tables. Sugar cane and reed are for weaving and for blowpipes. Signs still work.

How the code is organised is in [ARCHITECTURE.md](ARCHITECTURE.md), and the research behind it in [RESEARCH.md](RESEARCH.md).

---

## 12. Shape of the project

- It may grow into a heavily modified modpack, with other mods such as Create, and perhaps Ecliptic Seasons for the seasons.
- Parts that can stand on their own, such as butchering, could become separate mods. A core mod keeps what everything shares.

---

## 13. Saved for later

- The lore behind respawning.
- Monsters. An earlier idea was to make them rare and scary.
- Golems, with a story of their own.
- Every age after the stone age, up to spaceships.

---

## 14. Open questions

1. Which materials come next, and where is each one found?
2. In what order do we build the stone age?
3. Which items and recipes does the stone age need?
