# Approved, waiting (2026-12-25)

Transcripts, screenshots, mockups and scripts named here ("in this folder", `*.txt`, folder `...`) are not in git: they are in the local notes folder `ecology-notes`.

The user approved all of this but wants to save tokens: start nothing here until they say so. First a playtest.

## Asked for by the user themselves (first)
- Lakes on the rivers; beaver ponds in new land; dams that raise the water, breakable, also buildable by hand, limited; the water may flood what a player built, but slowly, over days (user, 2026-12-31, see "Floods"). Branch `rivers`. Lakes: from mountain pond to very large, bays, islands, calm water, out at the lowest rim.
- Beavers that build and mend dams and a lodge, gnaw thin trees, tail slap; without them the dam decays into a meadow. Branch `deer-boar`, needs the dam interface of `rivers`.
- Willow with real hanging strands: fountain crown, separate strands 4 to 8 blocks, gaps, bare strands in winter (see `wild-plants` or `wild-plants-wip`).
- Banana plant is too flat: thick round stem, 8 to 10 broad bent leaves with depth all around, 3 to 5 blocks; check taro and date palm.
- Sugar cane with five ages: shoot, young with long leaves, half grown with joints, ripe yellow-green or purple with dry leaves below, in flower with a silvery plume. Cut low it regrows from the root; ripe gives most; chew, press for juice, leaves for thatch and bedding.

## "Yes to all" (2026-12-25)
1. Weather you can feel: wind chills, catch rain to drink, drizzle weakens a campfire and heavy rain puts it out, animals see less in mist, a thought when the sky turns dark.
2. More animals after bats/bees, desert/savanna and jungle: crow, reindeer, seal, otter, heron, dragonflies, crab, gull, owl, eagle; a pond fished every day gives less until it rests.
3. Forests keep growing back at the present speed.
4. Falling trees: cut the foot, it leans a second and falls away from the player, lies as logs with sticks and poles; can hurt. It breaks by weight against strength, as young trees do now: a heavy tree may damage a house of twigs and thatch, stone and thick wood stop it. `Fall` and `Weight` in `youngtrees` are ready for it, with a tag of its own beside `crushed_by/young_trees`. So is the crack over an edge (`Fall.cracks`): speed there, times what hangs behind it, against the thickness three times over.

## Running jobs that were parked
- Animals: red deer 3 hides; counts with the real north-south setting; bats, bees, droppings with guano as a real material; desert and savanna; jungle; shared tags `eaten_by/...` with the plants; `grazers` tag with deer.
- Plants: steps 3 to 8 of docs/PLANTS_BY_BIOME.md; calmer yew planks; differences between woods.
- Far view: soft thaw without a checkerboard (if not done), rivers in the far view, dotted holes where near land ends.
- Clouds, later ideas: several layers, clouds that pile up on the windward side of mountains, a dry lee, fog in valleys as real cloud. The rest of the mod with Complementary Unbound.
- Thoughts from the animals thread: see GUIDE.md. New words for the first campfire.
- Boat on the cart/boat branch, after the user likes the cart. Cave paintings: later.

## State after the playtest build (2026-12-25)
- All branches are merged in local `playtest` (checkout `from-ashes-preview`); 479 game tests and unit tests pass. Not merged into `stone-age`, nothing pushed.
- Large hide frame cannot take ochre yet.
- Willow twigs do not sway.
- Bananas (also check taro, date palm) still flat. `GroundTests.oldChunksLearnTheirGround` and its code can go.
- New worlds start in melting snow on spring day 1: ask the user whether that start is wanted.

## River and waterfall look: second pass (2026-12-26)
User: "still needs work but okay for now". In `playtest` as c81bc7d6 (`RiverWater.java`, `Waterfalls.java`; textures drawn by `river-water-textures.py` in this folder, arguments: output folder, "[177,180]").
Ask what bothers them first. Known weak spots: foam seam where two rivers meet, speed and roar never judged in the game, top edge of falls still straight.

## Wounded animals show it on their model (user, 2026-12-26: "later")
Blood on the coat where it was hit, by the kind of wound (scratch, cut, deep wound), a limp with a fracture. The bandaged or healed wound fades. Goes well with the spears of the atlatl: a thrown spear could stay stuck in the animal.

## Better corpse dragging and butchering (user, 2026-12-26: "later")
"improve corpse dragging and butchering". What is wrong with the dragging (user, 2026-12-31): "it looks wrong, the body just slides while you just hold your arms out without tuching it like your fucking yoda".
Wanted: the hands really hold the animal, by a leg or the antlers, and the body hangs on that grip: the held part lifted, the rest trailing and turning behind, legs and head loose, bending over steps and slopes. The player leans into it and walks backwards or half turned with a heavy one. Right in first person, third person and for other players.
**Over the shoulders** (user, 2026-12-31): "if it not to big you can hold it over your sholders". The body lies across the neck, legs hanging down in front, the hands holding them. Which animals, how much it slows you and whether you can still use your hands: not decided.
**Too big to drag** (user, 2026-12-31): "i dont know if you should be able to drag somthing as big as a moose or bear without a cart or somthing". So a whole moose, bear or cow stays where it died: take it apart there and carry the parts, or use something with poles or wheels. What that is (cart, drag frame of poles), and whether several players may drag together: not decided.
A drag mark in snow, grass and mud, with some blood, is an idea. Comes with the butchery job, after its look is approved.

## Harvested items get stuck in fruit trees (user, 2026-12-26: "future")
"items get stuck in fruit trees when harvesting". The picked fruit drops inside or on top of the leaves and stays there. Idea: drop it at the side the player picked from, moving towards the player. Check all plants picked by hand high up, not only fruit trees.

## Rain clouds too flat and too low (user, 2026-12-26: "backlog")
"rain clouds to flat and low". Picture: `rain-clouds-flat.png` in this folder (from high up, with Distant Horizons). The far rain cloud is a thin grey sheet that lies almost on the woods and cuts into the hills; the snowy mountains stand well above it.
Wanted: higher above the land (also above high land near it) and thick, with towers and a ragged underside, so it looks like a rain cloud from the side and from above. First check that the grey sheet is the cloud and not the mist or far rain. Belongs with "ordinary and rain clouds as one sky" under Weather.
User also wants ("that would be really cool"): rain, snow, dark sky and grey light only UNDER the cloud. Fly up through it: grey and thick inside, then above it sun, blue sky and a white cloud top below you, no rain. Also counts for mountain tops that stick out above the cloud (no rain or snow falls there). Check rain sound, thunder (bolts and rumble from below), snow building up, wet/fire rules and Distant Horizons.
User also wants clouds at different heights, "changing with time and location and maybe even terrain". Ideas: several layers (low rain cloud, middle fair-weather heaps, thin high veils); base height drifts slowly with the weather, hour and season (low in the wet and in the morning, higher on a dry afternoon) and with the place (low by the sea and in cold wet land, high over dry land); clouds rise and pile up on the windward side of mountains, with more rain there and a drier lee side; valley fog in the morning. Rain and "above the cloud" must use the cloud height at that place. All smooth, no steps or borders; same answer on server and client; fast enough with Distant Horizons.

## Iris, Sodium and Complementary Unbound (2026-12-26, goal set 2026-12-31)
**Goal (user, 2026-12-31):** the mod must be compatible with Complementary Unbound: everything we draw ourselves is there and looks right with it. The clouds are done with the clouds job. Still to do: one pass over the whole mod with the pack on, with pictures with and without it: river water, snow, see-through things, moving things (falling trees, animals), fire and lamp light. Complementary Reimagined was the goal for a few hours; the user changed it to Unbound the same day.
In the playtest since the user asked for it. Open: Sodium draws water itself, so the river water (`RiverWater`: foam lines, falls) is ordinary water with it, also without shaders; needs a hook into Sodium's fluid renderer. Clouds, far rain, valley mist and far lightning of our weather work with the pack now, see docs/WEATHER.md.
Clouds, small things left (the user on 2026-12-31: "its fine, just merge"): bright white edges on the steps under dark storm clouds, and no shade on the land under thick clouds that bring no rain.

## Spyglass: zoom further than squinting (user, 2026-12-28: "add the rest to backlog")
Holding C squints: a small zoom without a tool (`Squint.java`, 0.7 of the view). Wanted later:
- With a spyglass you can zoom in more. Vanilla's spyglass is closed off now (needs copper and glass), so it needs its own place in an age.
- A more advanced spyglass also lets you change the amount of zoom (idea: scroll while looking).

## A better advancements screen (user, 2026-12-28: "tiny and shit", "in backlog make it better")
Done for now: the window fills the screen (`GuideWindow.java` and the `Advancement*Mixin`s); the look is still vanilla's.
Wanted: a really better screen for the guide. No details given yet, ask what bothers them besides the size. Ideas:
- Titles beside the steps, so you can read it without pointing at every icon; what to do in a panel at the side.
- Chapters as named tabs, with how much of each is done.
- A layout that uses the width: now most steps hang in one tall column under the root.
- A look that fits the mod (hide, bark, cave paint) instead of the grey frame and tiled dirt.
- Zoom, and the steps you can do now standing out from the ones done and the ones still far off.

## The bark handbook becomes a guide / wiki (user, 2026-12-28: "in the backlog")
Comes after knapping; design in the memory note `knapping-design.md`. Wanted by the user:
- It takes no inventory slot.
- You have to add pages, and you can only write things down if you have empty pages.
- There can be different types of pages.
- It slowly fills up.
- Without the handbook no pictures show while knapping; a thought says you could draw it in a handbook of birch bark.
Open, the user has not chosen how it fills: 1. once you get something, everything you can do with it; 2. only things you have done; 3. a mix; 4. something else.
Proposed (mix): getting a thing draws a sketch (picture and name of what it can become); doing it adds the details (tool, where to work, what went wrong) on the same page.
Ideas, not agreed: with no empty page the sketch waits and is drawn as soon as a page is added; page types by material (bark, hide, later paper); swap or copy pages with other players; decide whether the advancements guide moves into it.
More page types (user, 2026-12-28: "even more pages if possible / realistic, like treated bark"). Ideas, not agreed:
raw bark (cracks, small sketch); boiled and oiled birch bark (bends, bigger); bark paper (inner bark boiled with ash and beaten thin); palm leaf strips (scratched, soot rubbed in); papyrus-like sheets of reed; linen (flax, painted); rawhide; leather; parchment (skin limed, stretched, scraped); thin wooden boards; wax boards (can be wiped and reused); clay tablets (fired: permanent, too heavy for the book, so for a shelf or wall); pottery sherds and flat slate (loose notes); rag paper much later.
Rule proposed: a few qualities (rough, good, fine) decide how much fits on a page, so every region has a page of its own and no material is needed for progress.
- **Diagrams of cutting up an animal** (user, 2026-12-31): "add like diagrams on how to cut (after you have cut open the animal)". Details are a proposal: drawings in charcoal on bark, one page for each kind of animal, with the lines where the blade goes: along the belly, at hip and shoulder, between the ribs. A part is only drawn after you have cut it yourself, so the page fills up while you learn. It shows where, not how fast or how steady: the hand still has to do it.

## Knapping by hand: what is left (user, 2026-12-28: "add to backlog")
Knapping itself is built and in `stone-age` and `playtest` (`HandKnapping`, `KnappedShape`, `KnappingScreen`; mockup: `knapping-mockup.html`). Still open:
- Crooked pieces wear out sooner.
- Now and then a good flake is left over as an arrow tip.
- Other players see you crouch and work; now they only see the arm swing, chips and sound.
- With the bark handbook: pictures beside the work, and the thought that you could draw it in a handbook of birch bark.
- After the playtest: tune how often you slip and get cut, and how big the flakes are. The numbers are first guesses.

## Sharpening on the wet boulder without the selection screen (user, 2026-12-28: "add sharpening to the backlog")
After knapping. For granite, basalt, bone, antler, copper and sticks. Rejected: aiming at zones on the boulder with a ghost of the result.
- Idea: hold the piece, scroll to turn it, rub the side you want on the boulder and see it wear down; the result is what it looks like.
- Axe head: one end, both faces. Hammer head: both ends flat. Chisel: both long sides narrow. Copper knife: one long side. Spear head of copper or antler: both sides to a point. Digging stick: one end.
- Flint and obsidian axe head: chip it rough first, then grind the edge. Until this is built these keep the present dialog (`WhetstoneDialog`).
- Open: keep the need for water, but no drying while you grind; copper tools are still sharpened again here.

## Too much boring grass (user, 2026-12-28: "too much boring grass")
No details given yet. Ask before starting: too many tufts (short and tall grass), or too much bare, even green ground between them?
Ideas, not agreed:
- Fewer of vanilla's plain tufts, in soft patches with open turf between them instead of an even sprinkle.
- More kinds instead of one: by biome, wet or dry ground, wood or open land; heights mixed; seed heads in summer, straw yellow in autumn, flat and brown in winter.
- More in between: herbs, moss, fallen leaves, bare earth, stones.
Check: wild grass is food for the grazers (`Pasture.java`), spreads in spring (`spreads_in_spring`), and gives fibre and tinder (`fibre_plants`, `brushwood`, loot of `short_grass` and `tall_grass`), so less grass must still leave enough of it. Soft borders, and it must look right in Distant Horizons.

## Fewer, bigger jobs: work and reward (user, 2026-12-28: "the work to reward is not quite right, now its pretty vanilla")
Discussed, not built; the user said "dont build" for now and "we will fine tune it once we build it". A tree or a big animal is a real job with a big reward, not a minute for a few sticks or pieces of meat.
Rules: longer is not holding the button longer: different steps, progress you see in the world, stop and go on later. Small things stay quick (berries, roots, fibre, hares, birds). Better tools save time.
All times and amounts are first guesses, to tune while playing. No single job may eat the day: the user found 8 minutes for one animal "a bit crazy", almost an entire day. Aim for about 3 minutes at most, also for a big tree.
Built: the young tree (`Chopping`, all numbers in `Labour`). Proposed order: deer, cord, planks, big tree, fishing.
- **Big tree**: same steps, larger, needs an axe. The notch chooses the side it falls to; the trunk stays lying as a store. 15 to 25 logs, about 10 poles, 40 sticks, 10 bark. Belongs with "Falling trees" above.
- **Animals**: small ones about 15 seconds; boar and deer 1.5 to 2 minutes, cow and bear about 3. Steps: skin (calm work keeps the hide whole), take apart into legs, ribs, back and head, carry the pieces home or cut them up there, save the meat. Guess: boar 15 meat, deer 25, cow and bear 40. Now 5 or 6 meat in 10 to 12 seconds (`Cuts`). Worked out in "Taking a big animal apart" below. Proposal: whole legs are carried in the arms, not in the inventory. Raw meat keeps 2 days and a rack holds 4 pieces, so check that saving it is possible. Belongs with "Better corpse dragging and butchering".
- **Cord**: see "Cord by hand" below. **Planks**: split a log on the ground with wedges and a hammer, not in the grid. **Fishing**: a woven trap or a weir that catches for days. **Cut stone**: also at once in the grid now, less urgent.
- Already right: knapping, hides, pottery, campfire.
- Check the costs: with more wood and meat per job, huts, fires and racks may have to use more.

### From two videos, as inspiration, not to copy (user, 2026-12-28)
Transcripts: `stone-axe.txt`, `cordage.txt`. Screenshots from the user: folder `axe-and-cord`. Not built; numbers are first guesses.
Path: shard -> young tree -> thick piece for a handle -> carve or burn the hole -> knock in the stone -> axe -> big tree.
- **Felling**: built for young trees, and the chips around the stump are an item of their own, tinder and bedding. They must never count as bark, also not for the pages of the handbook.
- **Axe**: the handle is a thick piece of young tree, almost a club, bark at the top and pale carved wood in the grip, not a stick with a stone tied on. The head goes right through and sticks out at the back. No cord needed for the first axe; wrapping it is an upgrade that lasts longer. The hole can be carved whole; a glowing coal in it (blow on it, it lights up, black edge) is optional, faster and makes a better handle, so an axe is possible before fire. A loose rock already shaped like an axe head needs less grinding (see "Sharpening on the wet boulder"). Knife and spear stay simple.
- **Cord by hand**. WARNING from the user: "maybe a little too involved, but add it for now with that warning". Cord is needed all the time, so it must not become a chore. Make a clickable mockup first and let the user judge; be ready to make it simpler (fewer strokes, more cord per stroke) or drop the steps.
  - On the leg, in the same close view as knapping, no crafting grid. The left hand holds the finished cord, two loose strands lie over the leg. Mouse forward: the flat right hand rolls them tight. Mouse back: they jump around each other into cord. About 5 strokes or 6 seconds a cord; 3 fibres a cord, as now; stop when you like, one cord for every full length.
  - The strands get shorter and thinner: click to lay in more fibre, without a knot. Too late and the thin spot snaps: only the last piece is lost. Rolling too wildly does nothing. No cords of different quality, because they would not stack.
  - Grass and nettle fibre: pale and hairy. Bark: darker, stiffer. Lime bast: long, so adding less often. Stalks: one quick crack with a rock at most, no peeling by hand. Rope the same way later, from cords.

## Pottery: pinched by hand, fired in a real fire (user, 2026-12-28: "add it but not patterns")
From a video, as inspiration, not to copy. Transcript: `pottery.txt`; screenshots from the user: folder `pottery`. Not built; numbers are first guesses. Code now: `pottery/`, `kiln/`.
Path: clay and grit -> pinch the shape -> dry, faster by a fire -> into the embers -> stack wood over it -> let it burn down -> brush off the ash.
Order: the fire first (most important), then sherds and looks, shaping last.
- **Fire**: the dry pot goes into a shallow pit, best into the embers of an old fire, which light the new wood. Stack wood over it like our campfire: crosswise around the pot, then pieces leaning against it. Sticks, branches and poles work too. Now it takes exactly two logs (`firing_wood`), so a pot needs an axe first; that must go. Several pots together in a trench stay possible.
- **Warming**: a pot standing near any burning campfire dries much faster, also in wet weather.
- **Mistakes**: a pot that is still damp can be put in the fire, but pops and breaks into sherds (now it is refused). No random cracks when everything was done right. Sherds, crushed, are grit for the next pot.
- **Digging it out**: afterwards there is a heap of ash with a bit of the pot sticking out; brush it off with the hand. The ash is kept as usual.
- **Looks**: from a pit orange with dark smoke patches, from the kiln evenly red. Only looks, and pots must still stack.
- **Shaping**: one hand turns the lump, the other pinches the wall thin: hold use and the pot opens up, about 5 seconds for a bowl, 15 for a jar. The amount of clay still decides the shape. No separate screen; keep it simple, see the warning at "Cord by hand".
- Rejected by the user: patterns scratched in the clay. Also left out: drying and grinding the clay, days of waiting, a water filter.

## Smoke tent (user, 2026-12-28: "add it")
From a video, as inspiration, not to copy. Transcript: `smoking.txt`; screenshots from the user: folder `smoking`. Not built; numbers are first guesses. Needed for "Fewer, bigger jobs": a deer gives about 25 meat and a rack holds 4.
Now (`preserving/`): a rack over any burning campfire smokes in about 5 minutes, however big the fire is, and smoked food keeps as long as dried food (32 days).
- **Build it in the world**: 3 poles leaning together around a campfire, the top tied with cord, the tips sticking out. Sticks tied across in up to 3 layers, 8 pieces a layer, so 24: about one deer. Then a cover: one large hide, a few small ones, or leafy branches (free, but they dry out and must be replaced). One young tree and some grass give all of it.
- **Look**: a loose grid of crooked branches, never a neat ladder. Meat hangs over it in big floppy pieces, each a little different. Small things like fish lie on a skewer (only the look, no item). Smoke comes out at the top when it works.
- **Embers smoke, flames roast**: flames = bright, little smoke, the meat gets roasted and does not keep. Embers = red dots in ash, thick smoke, the meat gets smoked. Cold = it only dries slowly. The embers of a burnt down campfire do this; no new kind of fire.
- **The closed cover makes the smoke**: with little air the embers smoulder about 15 minutes instead of 3. A handful of twigs, dry leaves or bark keeps them going, one or two for a night. A log brings the flames back. No bonus for green wood: much of its cloud is steam, which makes the meat damp (the user asked, rightly).
- **Time**: about one night for a full tent, with almost nothing to do. Dinner on the flames, then close the tent over the embers.
- **See how far it is**, no text: fold the cover open. Bright red with a pale fatty edge; darker with curling edges; dark brown, thin, stiff and wrinkled.
- **What goes wrong**: too big a fire roasts the meat, and a dried out leafy cover can burn. Without a cover only the lowest layer is smoked, slowly.
- **Why choose it**: air drying needs no fuel but good weather; smoking works in the rain and keeps longer; salted first keeps longest. The drying rack stays, for small amounts and fruit.
- Left out: cutting strips (24 places are enough), health risks, which wood is safe, meat that rots inside, smoked fruit.

## Cheese: LATER, after the hunt (user, 2026-12-28: "yes")
From a video about kinds of cheese, only as inspiration. Transcript: `cheese.txt`. Not built; numbers are first guesses. Comes after the big animals, smoke tent and tallow, because it needs a pot, a basket, salt and tame animals. A video of simple cheese making over a fire would help before starting.
Now: milk needs vanilla's iron bucket, so there is none in the stone age. Cheese and milk are a reason to tame cows, sheep and goats.
One cheese that changes with time, not seven recipes.
- **Milk**: from a tame cow, sheep or goat into a bowl or jug. Only a mother with young gives it, so mostly spring to autumn. Spoils in a day.
- **Curds**: warm it gently in the cooking pot with a piece of stomach, a new part from butchering (see "Stomach" below). Without it, warm milk left for a day clumps by itself, but gives less.
- **Drip**: scoop the curds with the spoon with holes into a basket and let them drip. The whey is a drink or goes into a stew.
- **Stages**: fresh, eaten at once, keeps about 3 days; firm, salted and left in a cool place, about a month; hard, left there for a season, through the winter; blue, left in a cave, a surprise to discover. Can also go into the smoke tent.
- **Stomach**: from big animals, washed and dried. Uses: curdles milk; a simple water bag, earlier than the waterskin and worse (holds less, wears out); a bag to store tallow or pemmican (user: "yes", 2026-12-28). The bag can come with the big animals already, before cheese. More uses are welcome.
- Left out: named kinds, washing with beer, stretching, adding cream.

## Charcoal: four small extras, LOW priority (user, 2026-12-28: "yes")
From a video, as inspiration. Transcript: `charcoal.txt`. Not built; numbers are first guesses. The woodpile (`charcoal/`) already works well and stays as it is.
- **Save the embers**: when a campfire has burnt down to red coals, throw earth or water on it and dig out some charcoal. Left alone they burn to ash. The easy way for small amounts, from the first day. So the end of every fire is a choice: charcoal, smoking meat ("Smoke tent") or firing a pot ("Pottery"). Must give less per log than a woodpile. Check it against ash that already covers embers.
- **Smoke of the woodpile tells how far it is**: thick and white, then thin and bluish, then none. Now it only stops.
- **Charcoal burns clean**: hot, with hardly any flames or smoke. Good for cooking indoors, the kiln and copper; no use in the smoke tent.
- **Half-burnt wood**: a woodpile opened a bit too early gives some charred pieces, to burn again.
- Left out: a tin with a hole (metal), pressed charcoal, filtering water (does not remove bacteria; boiling does that).

## Oil palm in the jungle: after tallow (user, 2026-12-28)
From a video, only the plant is useful, not the industry. Transcript: `oil-palm.txt`; screenshots from the user: folder `oil-palm`. Not built; numbers are first guesses.
Why: the jungle has no plant that gives oil, only animals do. Same steps in the pot as "Tallow", so build it after that.
Rule from the user here: "the more the better, 2 is the minimum definitely not the maximum". Counts for everything: never drop a real use because there are already two.
- **Look**: wild ones tall and slim with a round crown of long drooping fronds; young ones short and thick, fronds almost from the ground. The trunk is rough with the stumps of old fronds, and ferns and climbers grow on it. A dead grey frond hangs down here and there. Bunches sit deep between the fronds: green when unripe, bright red-orange when ripe, both on one palm. The stalks of the fronds have thorns that prick. Must differ from the date palm.
- **Getting the fruit**: ripe bunches drop now and then, or climb up and cut one off: quicker, but you can fall.
- **Fruit** (orange flesh, dark shell, white kernel): food, better cooked; animals eat it; red oil, boiled in the cooking pot with water until it floats.
- **Red oil**: thick when cool, keeps very long. Works wherever fat does: lamp, waterskin, pemmican, hides, stew. Orange dye.
- **Kernel**: crack the shell for a nut to eat, or white oil from it. The shells burn well in a fire.
- **Fronds**: thatch, baskets, bedding, cover of a smoke tent. The stiff middle ribs: light sticks for arrows, skewers or a frame.
- **Fibre** between the old stalks: cord and tinder.
- **Empty bunches**: burn to a strong ash, for hides and fields like other ash.
- **Sap**: a sweet drink, tapped from the crown, spoils in a day. An idea; needs a check that it is worth it.
- Left out: soap, margarine, plantations.

## Coconut palm on warm beaches: with the oil palm (user asked for it, 2026-12-28)
Not built; numbers are first guesses. Why: PLANTS_BY_BIOME.md calls the beach "poor" (kale, pine, date palm). Each palm has its own place: coconut on warm beaches, oil palm in the jungle, date palm in dry land near water.
- **Look**: slim, leaning towards the sea, a crown of long fronds with a few nuts under it, green and brown.
- **Opening it is work** (user: "you also still need to work to open it"). This keeps clean water and a bowl on the first day fair. Never by bare hand.
  - Green: hack the top off with a shard, knife or axe, about 10 seconds, then drink.
  - Ripe: pull the husk off on a pointed stake, about 15 seconds, then crack the shell with a rock. Careful taps around the middle give two halves for bowls; smashing gives only flesh.
- **Getting them**: ripe nuts fall by themselves, and one on your head hurts; or climb up for the green ones. Only a few on a palm at a time, and they come back slowly.
- **Water** in a green one: clean, without a fire. Good where there is only sea.
- **Flesh** of a ripe one: food, dried it keeps long. White oil from it: lamp, waterskin, hides, cooking.
- **Shell**: a bowl without clay or fire, but it cannot go on a fire; a scoop; good charcoal.
- **Husk fibre**: strong cord and rope that does not mind salt water, tinder, bedding, a brush.
- **Fronds**: thatch, baskets, mats, cover of the smoke tent. **Trunk**: hard wood for posts and beams.
- **It floats**: a nut can wash up on another warm beach and grow there. Never covering every beach (see the rule on trees that grow back).

## Taking a big animal apart (user, 2026-12-28)
From a video of a bison butchered with stone tools, as inspiration. Transcript: `butchering.txt`; screenshots from the user: folder `butchering` (01 to 21). Not built; numbers are first guesses. Replaces the rounds in `butchering/Cuts.java` for boar, deer, cow, bear and the like; hares and birds stay quick. Brings the user's "Better corpse dragging and butchering" along.
**Look** (user: "i am not scared of a bit of blood and gore as long as it looks good, not just a blob of red"): real anatomy, drawn with care. White and pink fat and skin, dark red muscle with its grain, pale ribs, joints, spine, the stomach as a pale ball, liver, guts. Blood where it belongs: on the ground, the hide, the tool and the hands, soaking in and drying dark, washed off by rain and water. Never one flat red texture. Make pictures of every stage and let the user judge before building the rest.
Point at the part you want to work on and hold use. Stop at any time; the animal stays as it is.
1. **First cut** (01, 02): through the hide only, along the belly. A thin white line in the fur opens up.
2. **Skin** (03 to 06): one hand pulls, the other cuts. The hide comes up like a stiff sheet, white inside, and stays under the animal as a clean mat; meat laid on bare ground spoils a bit sooner.
3. **Legs** (07, 13): through the joint, not the bone. A whole leg is carried in the arms or dragged, or cut up on the spot.
4. **Back and neck**: along the spine, the best meat, and the tendons.
5. **Ribs** (08 to 11): knock a stone wedge in with a rock, or use an axe; they come off as one rack.
6. **Inside** (11, 12), last: fat, stomach (see "Stomach"), liver, guts.
7. **Roll it over** (16 to 18): only cow- and bear-sized animals. Slow alone, quicker with two.
8. **Bones** (12, 15): crack them with a rock for marrow; the rest for tools. What stays: bones, head and a dark patch.
- **Time**: about 2 minutes for a deer or boar, about 3 for a cow or bear; never most of a day (user). More players work on different parts at once.
- **Tools** (20, 21): a plain shard is quickest for the skin, a knife with a handle for the joints, and both can do everything. Hair blunts them. Blunt is slower and can tear the hide; a few taps make a knife sharp again. The knife could look like picture 20: a leaf-shaped blade wrapped onto the handle over a wide band.
- **New parts**, each with as many real uses as possible: liver (very filling, spoils in a day); head (horns or antlers, skull for the wall); guts (left for wolves, foxes and birds, or laid out to lure them; cleaned gut as cord or a casing is an idea).
- Leaving it half done has a price: scavengers come, and the meat ages.

## Hides: three kinds of leather, softening, smoking and the fur robe (user, 2026-12-28: "yes")
From two videos, as inspiration. Transcripts: `tanning-deer.txt`, `tanning-bison.txt`; screenshots from the user: folder `tanning` (01 to 09 deer, 10 to 18 bison). Not built; numbers are first guesses. Builds on `hides/` (frame, scraping, ash, fat or bark, drying), which already works and stays. Comes after "Taking a big animal apart" and needs the "Smoke tent" for the smoking.
Path: scrape -> fur or bare -> rub in brain, egg or fat -> soften while it dries -> smoke -> wear it.
- **Rawhide**: scraped and dried, nothing else. Hard and stiff: strong binding for tools, shoe soles, boxes, storage bags. Also what you get when you forget to soften, so nothing is lost.
- **Soft leather**: rubbed with brain (new, from the head), egg or fat, then worked soft. Light, comfortable clothes.
- **Bark leather**: rubbed with bark, acorns or hulls, as now. Tough: waterskins, belts, protection.
- **Softening**, when the hide is nearly dry: a small one with a blunt stick, spot by spot; it bulges and gets baggy (05, 16), about 15 seconds. A large one: lay the frame flat and walk and jump on it (14), about 40 seconds, faster with friends. WATCH OUT: must not be too much after all the scraping; test it early.
- **Smoking**: soft leather or fur hangs for a night in the smoke tent; after that rain does not make it stiff. Without smoke it goes stiff when it gets wet and dries, and must be softened again. Later perhaps a smoke hut (06, 07): any small closed room with embers.
- **Scraping** cleans where you point, with a visible border between red or hairy and smooth white (01, 02, 12). Scrapings fall on the ground: flesh and fat for dogs or as bait, dry shavings boiled in water give glue.
- **Look**: the hide has the uneven shape of the animal and hangs in a web of cords, pulled at every corner (03, 05, 11), not a square. Raw red, pink and white; rawhide pale, tight, a bit see-through; soft cream-white with folds; smoked golden yellow; bark leather dark red-brown.
- **Thread**: the long tendon along the spine is the best for sewing.
- **Fur robe** (18): a whole large fur thrown over the shoulders, no sewing. Very warm, but heavy and in the way of the arms. Also a blanket at night. Sewn fur clothes stay better for work.
- **Clothes** look like the shirt in 09: golden with loose fringes, not vanilla's brown leather armour.
- Left out: washing, soaking three times, sewing up holes, scraping it thin.

## Resin: glue, salve, better torches (user, 2026-12-28: "yes")
From a video, as inspiration. Transcript: `resin.txt`; screenshots from the user: folder `resin` (01 to 17). Not built; numbers are first guesses. Nothing with resin is in the mod yet. Needs "Tallow" for the glue and the salve.
Path: scrape the tree -> melt slowly over embers -> take the dirt out -> mix into glue or salve -> the dirt becomes a fire starter.
- **Finding it** (01 to 03): on hurt pines and spruces, where a branch broke or a deer rubbed its antlers. A rough, pale, dirty crust with some red-brown drops, not clean golden drops. A stick is enough to scrape it off.
- **Making more**: cut the bark and come back days later. Too many cuts make the tree weak.
- **Raw** (07): dirty lumps with needles in them, so you see that it needs cleaning. Works as tinder even when wet; chewed for a sore throat.
- **Melting** (08, 09, 13 to 15): in a bowl over embers, about a minute, stay close. You see it change: pale lumps, then brown and bubbling, then dark and clear. The liquid is hot and burns.
- **It can catch fire** (10 to 12), over flames above all: flames in the bowl. Take it off and cover it with a lid, hide or earth, and most of the resin is kept. Wait too long and it is all gone. Water spreads the fire.
- **Dirt out**: with the spoon with holes. MAYBE LATER: a bowl with holes on top of another bowl (12, 13), if it gets more uses, such as draining cheese.
- **Pitch glue**: resin, a little tallow, and charcoal or cattail fluff. Tools last longer (stone in the handle, cord, glue on top), arrows, mending cracked pots, sealing baskets, mending boats.
- **Salve** (16): resin with much more tallow, about one part to three. For wounds; for leather and shoes against water; for bows and handles.
- **Look of rubbed leather** (17): darker and shiny. When it goes dull, it is time to do it again.
- **Torch**: resin on the stick burns longer and survives light rain.
- **Fire starter** (04 to 06): the leftover dirt mixed with dry grass or shavings into a clump, lit by sparks.
- Left out: rabbit droppings.

## Floods (user, 2026-12-31: "yes add floods and volcanoes to the backlog")
Not built; everything below except the rule is an idea. Goes with the lakes, dams and beavers at the top of this file.
Rule from the user, for the whole mod: "do dumb shit win stupid prices", such as a tree felled onto your own house, or building in a flood zone or at the bottom of a volcano. The world does not protect what you build from a bad choice. But the danger can be read in the land beforehand, how strong you build counts, and nobody who chose a good place loses a house to pure chance.
- **When**: high water in spring when the snow melts, after days of heavy rain upstream, and above or below a dam that is built or breaks.
- **How**: the river rises slowly, over a day or more, and only over its own flood plain; then it goes back. A dam that breaks is the quick one, and you can hear and see that it is weak.
- **Signs**: a line of silt and dead reeds on the banks, driftwood in the bushes, wet flat ground with willows and alders, water turning brown and rising before it comes over the edge. A thought when you put a house or bed there.
- **What it does**: puts out fires, wets food and beds, carries off loose light things, softens clay and thatch. Thick logs and stone stay; a floor on poles keeps dry.
- **Why live there anyway**: silt makes the fields there the best, driftwood and clay lie around after it, fish are left in the pools.
- Open: how the water level can change in land that is already there, fast enough and also right in Distant Horizons. Animals must get out of the way.

## Volcanoes: MUCH LATER, a big job (user, 2026-12-31)
Not built; ideas only. Same rule as "Floods".
- **Land**: rare, seen from far away: a tall cone with a crater, old lava fields of basalt with obsidian, black sand, hot springs, and very green old slopes, because the ash feeds the plants.
- **Most of the time quiet.** Before it wakes: more smoke, small quakes, warm ground, dead trees, animals that leave. Days of warning, so you can pack up.
- **When it erupts**: lava runs down the valleys, slow enough to walk away from; ash falls over a wide area, darkens the sky, covers fields and can bring down a weak roof; stones fly close to the crater. New rock stays behind.
- **Why go there anyway**: obsidian, basalt, sulphur for fire making, warm ground in winter, hot springs, rich soil.
- Open: how often, and whether it can happen while nobody is near. It must fit the terrain, the weather, the regrowth and Distant Horizons.

## Diamonds in volcanic pipes (user, 2027-01-01: "definitely in the backlog")
Not built. From the user: diamonds are mainly found in the chimneys of old volcanoes (kimberlite pipes), not at a certain depth. Rock decides what you find, as for everything else. `RESEARCH.md` says the same.
Much later, also from the user: diamonds can be grown in a lab, "but that's a long way ahead". Belongs with the late ages in `ROADMAP.md`.
Ideas, not agreed:
- **Shape**: a rare, steep pipe of its own rock, wide at the top and narrowing downwards like a carrot, through whatever rock lies around it. The diamonds are thinly spread in it, so you dig a lot of rock for a few.
- **Where**: real pipes are very old and long dead, and stand in old, quiet land such as granite, not under the active volcanoes of "Volcanoes". So they do not have to wait for those.
- **Signs**: a round hollow or pond, yellow crumbly ground on top and blue-grey rock below, small red garnets in the soil and in the streams that come from it.
- "Mainly": now and then one in the river gravel downstream, to be found with the washing pan. It shows the way to the pipe.
- Open: what diamonds are for, and from which age. Every item needs at least two real uses.

## Crude oil and natural gas: MUCH LATER (user, 2027-01-01: "definitely add natural gas and oil and crude oil to the backlog")
Not built. Belongs with "Oil and electricity" in `ROADMAP.md`. The user liked how it works in real life: heat, time and the kind of rock decide, not only the depth.
In real life: dead plankton in old mud is cooked into oil at about 60 to 120 degrees, often 2 to 4 km down; deeper and hotter it becomes gas. It creeps up through porous rock and stays under a tight lid, with gas on top, oil below it and salt water at the bottom.
Ideas, not agreed:
- **Where**: in sandstone and porous limestone of old basins, in the top of a fold under a tight layer. Never in granite or basalt. Our folded beds already have such shapes; a tight rock such as shale or salt would be new.
- **Signs**: a black, sticky seep or a tar pit, gas bubbling up in a pond, a rainbow film on water.
- **Early use**: tar from a seep for glue and for sealing boats and baskets, long before anybody can drill. It would stand beside the pitch of "Resin", not replace it.
- **Late use**: a well, then fuel, light and heat, plastics. Gas in a closed space can explode, so a mine through such rock needs fresh air.
- Open: whether oil is a fluid in the world or an amount that a well draws from, how a pocket runs dry, and how deep the world becomes.

## Cubic chunks: a possible answer to lag from a very tall or deep world (user, 2027-01-01)
Not built, not decided. From the user: cubic chunks as a possible solution when terrain that is too large or too high causes lag, and the way to go if the world becomes really deep. Rejected by the user: a separate dimension under the world.
Why the world may get deeper: little reason to go down in the early ages, but with electricity an elevator takes you down quickly.
- **Now**: from -64 to 511, 576 blocks. The game loads each chunk over its full height, so every layer costs memory in every loaded chunk, also where nobody digs. Its own limit is -2032.
- **With cubic chunks** the world is split into cubes of 16 blocks, and only those near a player are loaded.
- **Looked at on 2027-01-01, from their pages only, nothing tried**:
  - [Cubic BigInt](https://github.com/cloudandx/cubic_bigint): Fabric 26.4.1, beta, very young. Tested by its maker with Sodium, Lithium and Iris; no promise for Distant Horizons. AGPL.
  - [CubicChunks Re:Make](https://github.com/javiercplus/cubicchunks-remake): 26.3, with a Fabric version. Its page could not be read in full.
  - [Better Cubic Chunks](https://www.curseforge.com/minecraft/mc-mods/better-cubic-chunks): Minecraft 1.21.1 only, beta, all rights reserved. Has its own version of Distant Horizons.
- **Measure first**: time to make new land, memory, size of the save and frame time, with Distant Horizons, at the present height and at a few deeper ones. Proposed first try: -512. Only if that is too slow are cubic chunks worth the trouble.
- **Watch out**: our land, rivers, snow, weather and roofs ask for the height of a whole column, and Distant Horizons must keep working.

## Water and bad air in mines (user, 2027-01-01: yes to both)
Not built. The user likes both; how they work below is a proposal, not agreed in detail. Pressure that closes or bursts tunnels is left out: the user was not sure about it, and the rule in `DESIGN.md` is no cave-ins and no support beams.

**Water that seeps in**
- **Water table**: worked out from the land, like the rivers. High by rivers and in wet land, low under dry hills; higher in spring and after long rain.
- Dig below it and some walls get damp and drip. Water slowly gathers at the lowest place, about a block or two a day, and rises no higher than the water table. Never a sudden burst.
- **The same system as beaver ponds and dams**: water creeps up to a level inside a limited space. Build it once, with the dams; a wet cellar can use it too. The rule of "Floods" counts here as well: leave it alone and you lose what lies down there, slowly and with warning.
- **Against it**: bail it out with a pot, line the walls with clay, or dig a drain that runs downhill out of the hillside. Pumps in a later age.
- Open: which rocks let water through, and what happens to natural caves below the water table.

**Bad air**
- In deep or long dead ends the air gets used up, sooner with a fire or torches burning there.
- **Signs before harm**: a flame gets small, then goes out; then heavy breath and a thought. Time enough to walk out.
- **Against it**: a second opening or a shaft so that air moves through. Fans in a later age.
- Goes with smoke inside a house, if that is built: one system for the air in a closed space. Gas from "Crude oil and natural gas" comes on top much later.
- Open: how to work this out fast enough, and from how deep or how long it counts.

## Caves that follow the rock (user, 2027-01-01: "now we're getting somewhere")
Not built. The user finds the caves of now not realistic, and liked underground streams and lava tubes. The rest is a proposal. No cave biomes of our own are needed: rock, water table and temperature decide. Whether we want them after all is open ("not sure yet").
- **Limestone: wet caves.** Water dissolved them, along cracks and beds, in flat levels above each other, each at an old water table. Dripstone hangs where water still drips, most under warm, wet land with much growing on it.
- **Streams in caves**: a river meets limestone, drops into a sinkhole, runs underground and comes out as a spring further down the valley. Still water blocks with the current kept beside them, as in our rivers, so nothing drains away. Hard part: where they run must be calculated like `RiverMap`, the same from every chunk.
- **Basalt: lava tubes.** Long, round, gently winding pipes near the surface, down the old slope, with ledges on the walls. Dry, so a good early shelter. You find them by a line of fallen-in holes. Hot caves in active ground can come later (the user: keep the idea in mind).
- **Granite**: hardly any, only narrow cracks. **Sandstone**: open.
- **Ice**: a cave that slopes down in cold land keeps the cold air of winter and stays frozen all year: a natural freezer. Decide what happens to vanilla's ice caves then.
- **Malachite** grows as green crusts and small stalactites where water drips through copper rock: a sign of copper.
- Order: water table first (see "Water and bad air in mines"), then the caves, then the streams. Caves must still open to the surface often enough, and Distant Horizons must be right.

## Cool things under the ground (user, 2027-01-01: "all of them")
Not built. The user wants all five; how they work is a proposal. Salt first: it is useful in the stone age at once.
- **Rock salt**: thick buried beds, here and there pushed up into a dome. Mined as chunks, for food and hides, far from the sea too. Signs: a salty spring, bare ground with salt plants, animals that come to lick. A salt dome is also the tight lid over oil and gas.
- **Coal seams**: thin beds between sandstone layers, never in granite or basalt. A black band in a cliff or river bank shows one. Burns long and hot, but smokes. Later its gas can explode.
- **Caves that breathe**: air moves through an entrance. On a cold day steam puffs out of a hidden crack, on a hot day cool air comes out. That is how you find a cave without a map.
- **Fossils** in limestone, and in shale if that comes: shells, ammonites, fish, now and then a large bone. They need two real uses like everything else, for example an ornament and lime, and a page in the bark handbook.
- **Mushrooms in a cave**: dark and always as cool, so they grow all year, but only on something that rots, such as dung, guano, compost or old wood (`PLANTS_BY_BIOME.md` says the same). A reason to have a cellar.

## Gas (user, 2027-01-01: "sounds pretty feasible")
Not built; a proposal. Belongs with "Water and bad air in mines" and "Crude oil and natural gas".
- **Gas in a cave**: no gas that flows from block to block. A low pocket has one level, kept with the chunk, and below it the air is bad. CO2 is heavy and lies in dips, in limestone and in volcanic ground. Methane is light, gathers under the roof, and explodes near a flame. So: one system of "a level in a space" for water, heavy gas and, upside down, light gas.
- **Gas in the rock**: no hollow full of gas, but rock with gas in its pores. A deposit is a few numbers: amount, pressure and mix. Where it lies comes from the seed like the minerals; only what was taken out is saved.
- **Digging into it** by hand: the rock hisses and fills the tunnel, faster with more pressure. That is the blowout.
- **A well**: it flows by itself through a wellhead with a valve, and the pressure falls with what you take. Later it needs a compressor. Without a cap it leaks.
- **Uses**: natural gas as fuel; propane and butane from it for bottles; helium from some wells for cooling and balloons; CO2 for greenhouses and putting out fires; sour gas is poisonous, but gives sulphur.
- **Early**: a seep that you can light, a flame that never goes out.

## A base worth building (user, 2027-01-01)
Not built. Wished for by the user: realistic, but in the world of Minecraft, so blocks keep floating. A proper home must be better than a box of dirt, and not only by its looks.
From the user:
- **Warmth**: a proper home keeps you warm in cold winter nights; the material counts.
- **Loose dirt**: digging dirt gives loose dirt, which is not a good wall. The dirt of the world does not wash away.
- **Rain comes through** a roof of dirt that is only a few blocks thick. A cave stays dry, because there is stone above.
Proposals, not agreed:
- Three numbers for each block: how warm it keeps, how well it stops rain, how well it stops wind. Thatch sheds rain even when thin. Loose dirt becomes a good wall when packed, or daubed on woven sticks.
- A leak puts out the fire, wets food, hides and bed.
- **Smoke**: a fire inside needs a hole in the roof, or the room fills with smoke. Shares the system for bad air.
- **Floor**: bare ground is cold and damp; a raised floor or bedding helps.
- **Door**: a closed house keeps wolves and bears out.
- To fix with it: `Climate.underground` and `Surroundings.wind` only look at the height of the topmost block, so one plank 20 blocks up counts as a deep cave. Count what is really overhead.

**Made blocks are placed whole, raw stuff never is** (user, 2027-01-01: "that seems pretty good"):
- Raw dirt, gravel and sand cannot be placed as a block. Loose dirt can still be dumped to fill a hole or raise the ground, but it never becomes a wall. Layers like snow: rejected, "that's annoying". Open: how dumping looks, and how it is kept from being used as a wall or a pillar after all.
- What was made is placed whole: logs, cut stone, mud bricks, rammed earth, workbenches.
- **Walls of mud in a wooden frame** (the user's idea): a frame of woven sticks, then mud with leaves, straw or grass smashed into it, then it dries. Proposal: wet mud can wash off in the rain until it is dry. Rammed earth, packed between boards, is the heavier wall.
- Other mods that want to place blocks do not matter (user).
- Without pillars and bridges of dirt a player must have other ways up and across: see "Getting around".

## Getting around: ledges and a grappling hook (user, 2027-01-01: yes to the backlog)
Not built. Belongs with the rule on raw blocks in "A base worth building", and must be there before that rule, or people get stuck in holes.
- **Ledges** (user): you can climb up a ledge of two blocks. Proposal: slower than a jump, costs effort (`core` `Effort`), not with something heavy in your arms or a broken arm.
- **Grappling hook** (user): throw it, then climb up the rope. Proposal: a forked branch or an antler on a rope; it catches or falls back, depending on what it hits; the rope can stay hanging.
- **Swinging**: wanted perhaps, but no steering in the air (user: no air strafing). Proposal: a real pendulum, you only pump at the right moment, and after letting go nothing but momentum.
- **Getting it loose**, proposal: lying over an edge, a flick of the rope frees it. Wedged in a crack or round a branch it holds better, but you have to climb up for it or leave it.
- **Slipping** while you hang on it, liked by the user: never by chance. It depends on what it holds: wedged is safe, over an edge or on dirt and leaves it can slip, sooner when you swing. First a scrape, a jerk and some dust, so there is a second to act. Tug before you climb to test it.

## Big things are built in steps (user, 2027-01-01: yes, the kiln first)
Not built. **From the user: not like the multi-blocks of other mods, where it is just a combination of blocks. You build a frame, then you fill it, and so on, step by step.** So there is no pattern of whole blocks that suddenly "forms".
**The steps happen on the same block, the same frame** (user): you set up one frame and keep working on that one thing. It changes where it stands, from bare frame to filled to dry to finished. You do not place other blocks next to it to complete it.
As the large hide frame, the campfire and the hollowed boat already work: real parts, each step visible in the world, stop and go on later.
Proposals, not agreed:
- Every step is work with the hands (see "Playing is doing" in `CLAUDE.md`), and shows by itself what comes next. No wiki, no layout to learn.
- Size counts where it makes sense: a larger kiln holds more and eats more fuel.
- Damage is local: a broken wall is repaired there, the rest stays.
- Only for big things. A workbench, basket or pot stays one block.
- **Size** (user, 2027-01-01): the first kiln is one block wide and two high; two by two is too much. Later ages need bigger furnaces, built in the same way.
- **Kiln, the first one** (now crafted as one block): set up a frame of woven sticks, which is the kiln from then on; lay stones in its foot, smash mud with straw into the frame from the bottom up, leave a hole for the fire and one at the top, let it dry, then a small first fire burns the sticks out and hardens it. Too hot while it is wet: it cracks, and you fill the cracks with mud.
- After that: the smoke tent, a hearth with a chimney (takes the smoke out of a house), later a bloomery for iron, a gas well and the elevator.
- The same steps of frame, mud and drying make the walls in "A base worth building": build them once, for both.
- One at a time: each has its own shapes and half-finished states. A small piece first, to be played before the rest.

## Dark nights, and light that costs something (user, 2027-01-01: "the dark night seems good")
Not built. Now: nights are as bright as in vanilla. Torches, campfires and the fat lamp already burn up.
Liked by the user as a whole; the details are a proposal:
- **A night without a moon is really black**; a full moon gives enough light to walk by. So the moon becomes something to plan by. Clouds take its light away.
- **Your eyes get used to the dark slowly** and lose it at once when you look at a fire. An eye patch: rejected.
- **Every light has its price**: a fire warms, but smokes out a house without a hole in the roof; a fat lamp is clean but weak and eats fat; a rushlight, a reed dipped in fat, is cheap and soon gone (new).
- **Light is seen**: a fire in the doorway can be noticed from far away. Open: by whom. In real life fire keeps most animals away, and there are no monsters.
- Check: a player must still see enough to play on a normal screen, in multiplayer where one sleeps and one does not, in caves, and with Complementary Unbound, which makes its own nights. Turning up the brightness must not undo it.

**Put aside by the user for now ("I'll put a pin in that")**: another sky than ours, with other planets or more than one moon. Mind the shadow post, the tally bone and the seasons, which a player can now learn from the real sky. One odd thing that is rare, such as a comet that returns, would be the small version.

## Storage you can see and touch (user, 2027-01-01: "let's do the interactive storage for the early game")
Not built. Now a jar (9 stacks) and a basket (18 stacks) open a chest screen.
**From the user**: in the early game you put the things in yourself and see them go in, with dedicated pots, not everything dumped in one chest through a screen. Storage for the late game, with thousands of items, is decided later; do not build towards it yet.
**Not a storage of its own for every item** (user): a few types of storage, such as a drawer or a rack, and each type takes a whole group of things.
Proposals, not agreed:
- **A handful of types**, chosen by the shape of the thing:
  - *Jar*: loose small things, such as grain, nuts, seeds, salt and flour.
  - *Rack or pegs*: long things and tools, such as axes, spears, bows, poles.
  - *Hanging cord or beam*: meat, fish, herbs, bunches of flax.
  - *Shelf*: things that stand or lie by themselves, such as bowls, jugs, tallow and folded hides.
  - *Open basket*: all odd bits together, such as feathers, bones and flints; you see them lie in it and take what you point at.
  - *Drawer*: small things sorted in compartments. Needs planks and good tools, so a step later.
- **Mixed is fine** on racks, shelves, in baskets and drawers: different things of the same group beside each other. Only a jar holds one kind at a time, because it is poured.
- Use it with the thing in your hand to put it in, with an empty hand on the thing you point at to take it out; sneak for a whole stack. You see what is there and how full it is. No screen.
- Which group a thing belongs to is an item tag, so a new item needs no new storage.
- **Where it stands counts** (food already keeps longer in the cold): damp ground spoils grain, a lid keeps it dry, a pit lined with bark in dry ground is cool and hidden, a small store on posts stays dry.
- **Mice** come to open grain (agreed, 2027-01-01), see "Mice and cats". A jar with a lid is a full answer.
- **The gathering basket** stays as it is: that is for carrying.
- **Food of different ages in one jar** (agreed, 2027-01-01): while all of it is still fresh, it gets the average age by amount, so nobody has to sort. **But fresh grain on grain that is spoiling spoils pretty fast too** (user): the bad infects the good.
  - Agreed: as soon as one part is "almost rotten" (`Freshness.Stage`), the whole jar takes nearly the age of the worst part, even if that is only a handful. So you cannot save old grain with new, and it pays to look first and empty the jar.
  - Agreed: you can see it before you pour: a darker colour, clumps, some mould on top. A thought the first time.
- Open: how much each type holds, so that a normal home does not need a wall full of them.
- First piece to try: the jar and the rack, one that is poured and one where you point.

## Animals near home (user, 2027-01-01: "yeah, that all sounds great")
Not built. Already there: boars bred into pigs in three generations, trust by feeding, shearing, geese that warn, chicks that take you for their mother, droppings. New is a reason to live with them, and the work that comes with it.
- **What they give**: manure for the fields; some warmth when they sleep under your roof; milk, only from a mother with young (see "Cheese"); eggs from nests that you make; dogs.
- **What they ask**: hay, cut and dried in summer for the winter; a shelter out of wind and rain, closed at night against wolves; room, because too many on one piece of land wear out the grass.
- **Not a daily chore**: they eat by themselves from a rack that you fill now and then.
- Hay gives the grass a use (see "Too much boring grass"). Manure ties the animals to the fields, hay the summer to the winter.
- **Dogs**: from wolf pups raised by hand, changing over generations like the pigs. They guard and help to follow a blood trail.

## Taming takes time, not one meal (user, 2027-01-01: "yes")
Not built. Now only the boar works this way (a piglet trusts you after four days of feeding by hand, a grown one after eight, a blow undoes it). Cattle, sheep and the other animals of vanilla trust you for good after one meal (`Animals`, `TRUSTS`), and a wolf is tamed with bones as in vanilla. Agreed: cattle, sheep and wolves lose that shortcut.
1. **Get one**: a young one with a snare, pit or rope, or stand still and let a hungry one come in winter.
2. **Keep it close**: a pen, or it walks off.
3. **Win its trust**: food from your hand every day, no running, no blows. You see it relax: it flees, it watches, it eats near you, it eats from your hand.
4. **Breed it**: trust makes a tame animal, generations make a farm animal. Only the young and their young change, as from boar to pig.
- **Sheep and goats**: the easiest, they follow the herd. **Cattle**: slow, and the mother defends her calf.
- **Wolves**: only a very young pup; a grown wolf stays wild. Dogs come after generations.
- **Deer, moose, bears**: get used to you at most, never farm animals.
- Open: days and generations for each kind; whether the cattle and sheep of vanilla count as wild forms (aurochs and wild sheep stand in `ROADMAP.md`), so that there is something to breed them from; horses and foxes. Cats: see "Mice and cats".
- Shearing, milk and breeding wait for trust, so check that wool and milk do not come too late for the first winter.

## Tools: which stone, and edges that get dull (user, 2027-01-01)
Not built. **Rule from the user: not every kind of rock has to be useful.** You use the rock that lies around in your area, because you have a lot of it, instead of searching for one that is a little better but far away. So do not give each rock its own job, and a rock may simply be worse than another.
**Rule from the user, for the whole mod: nothing special is generated near the spawn.** The only thing that may be chosen is where you spawn: a place where one can live reasonably well. The land there is made by the same rules as everywhere. So the choice of the place must see to it that the first day works (water, wood, and stone with an edge within reach), not extra items.
Counted from the code (axe, wooden handle, plant cord; speed and uses): obsidian 4.0 and 17, flint 3.6 and 41, basalt 2.4 and 84, granite 1.8 and 80, copper 2.9 and 98 and it can be sharpened.
- Nothing gets dull: a tool works at full speed until it breaks (`ToolStats`). Hardness only counts while grinding.
- Every shard lasts the same, 12 pieces of work, whatever its stone; an obsidian knife also lasts 12.
- Against the rule now: flint is 12% of the loose stones everywhere (`LooseRocksFeature`), so nobody needs the stone of the place for a blade. Limestone and sandstone land has no tough stone at all for a hammer head.
Proposals, not agreed:
- **Flint** common in limestone, where it forms, and along rivers; rare elsewhere. Granite land then lives on quartz.
- **Obsidian** in a few places instead of evenly over all basalt: a black, shiny outcrop on old volcanic ground with pieces around it, and none elsewhere. In real life it comes from thick, light lava that cools fast, seldom from basalt.
- **Rivers carry stones from upstream**: now a bank only has the rock of the place. With stones from upstream you can follow obsidian or copper to where it comes from.
- **Dulling**: a tool gets slower as it wears; hard stone stays sharp longer. **A new edge** by a few taps, and the blade gets smaller each time; basalt and granite are ground again. Goes with "Sharpening on the wet boulder" and the blunt knife in "Taking a big animal apart".
- **Breaking depends on the work**: obsidian is the best on hide and meat, and chips on wood and bone.
- A good stone from far away is worth carrying home, and later worth trading.
- Not measured yet: how rare each stone is in real land, and how long making each tool takes.

## Settings and a difficulty of our own (user, 2027-01-01: still thinking)
Not built, not decided. From the user: how good the place is where you start should probably be a setting, and the settings may follow a difficulty, either that of vanilla or a separate one of the mod, which changes things like this.
Proposal:
- **A difficulty of the mod, chosen when the world is made**, separate from vanilla's. That of vanilla can be changed in the game at any time, while the start is chosen once; and it is about monsters and hunger, which are different here.
- It is only a set of values for the settings there are. Each can still be changed by itself, then it says "own settings".
- Three or four, for example: *gentle*: a good start is promised, food keeps longer, the first winter comes later; *normal*: as the mod is meant; *harsh*: you start anywhere on dry land.
- It changes how forgiving the world is, never what is true: the rocks, the recipes and how things work stay the same. So nothing special near the spawn, on any of them.
- Open: names; what each one changes; whether it can be changed later for what is not fixed by the land; multiplayer, where the server decides.

## Trails where you walk often (user, 2027-01-01: "yeah, sure")
Not built, but half of it is there: `Traces` (regrowth) already counts steps for each column and lets no tree come up where people walk often. The details are a proposal.
- **A way you take often wears down**: first the tall grass lies flat, then the grass gets thin and yellow, then a narrow strip of bare earth, uneven and not one block wide everywhere. Left alone it grows back within a season or so.
- **Walking on it is faster and quieter** than through grass, leaves and brush, so animals notice you later. Small differences; nobody should have to walk on trails.
- So trails come by themselves between home, water, field and hunting ground, and show where somebody lives, also to other players.
- **Game trails**: herds make them too, to water and grazing land. A way to find both, and a good place for a snare or a pit.
- **In wet land** a trail turns to mud and is slower. Later you can lay wood, gravel or stone on it: a real road, also good for carts and dragging.
- Snow: a trodden path through deep snow, until new snow falls.
- Watch out: fields, turf that a player laid and floors do not wear; running round the camp must not turn it all to dirt in two days; no blocks that flicker between two states; cheap for many players; what Distant Horizons shows.

## Finding your way without a map (user, 2027-01-01: "yeah, and mountains and stuff like that")
Not built. The user wants to find the way by marked trees, piles of stones, the stars, and by mountains and other things in the land. The details are a proposal.
Already there: the hanging lodestone (north only, no way home), the sun in the south at noon, rivers that always end in the sea, rock and soil that differ by region, colder to the north, far land with Distant Horizons.
- **The land itself**: a mountain you can know again from every side, with its own shape: a broken top, a double peak, a white band, one dark tower of basalt. Rare single things on the way: a huge old tree, an odd rock, an arch, a waterfall. They follow from the rock, and are nowhere placed on purpose (see the rule on the spawn in "Tools").
- **From high up** you see further, so climbing a hill is how you plan a journey.
- **Marks you make**: a cut in the bark (a pale blaze that slowly darkens), a pile of stones that can be built higher and seen from further, an arrow of sticks or stones, a strip of hide on a branch, paint on a rock.
- **Smoke** of your fire by day and its light by night show home from far away.
- **Stars**: one point in the north around which the sky turns. Check how our leaning sky does that now; clouds hide it.
- **Names**: the character names a place by what it sees ("the split mountain"), to write in the bark handbook. Later a map that you draw yourself, in that book or on a hide, only of what you have seen.
- **No coordinates and no direction on the F3 screen in survival** (agreed, 2027-01-01), with a setting to have them back. They stay in creative. Check what else gives them away: the chunk lines, the message where your body lies after death, `/fromashes here`. On a server the server decides.
- Players without Distant Horizons see far less of the land, so nothing may depend on it alone.

## Birds that find the dead (user, 2027-01-01)
Not built. Wanted by the user as a way to find your body again when coordinates are gone, **but not a massive group of ravens every time you die**: it must stay natural and differ each time. The numbers are first guesses.
- **Ravens and crows** in forests and the north do not circle: one sees the body, lands near it, hops around and calls, and the calls may bring others. **Vultures** in warm, open land circle high above it, to be seen from far away.
- **How many** follows from the land and from time, not from the death: often none at first, mostly one or two, seldom more than four or five, and only after a day or so. None at night, in heavy rain, under a roof or in a cave, and few in thick forest.
- They come to **every dead animal** as well, so birds mean "something dead lies there", not "your body". They belong to the scavengers and to "Animals in balance", and are not made for the occasion.
- They eat of meat and of the food in your bag, like wolves and foxes do now, but take nothing else. They fly up when you come.
- So birds help, but are no promise. Also: your own memory of the place in words instead of the message with the direction, and the marks you left.
- Ravens also follow wolves and hunters: where they call, there may be prey or danger.

## Cooking that you do yourself (user, 2027-01-01: "all of them")
Not built. Spoiling, diet, stew, bread, drying, smoking and salting are there; but cooking is only putting food in and waiting, and nothing can burn. The user wants all six; how they work is a proposal. Order: roasting and the pit first.
1. **Roasting on a stick**: hold meat or fish over the fire and turn it yourself. Flames burn the outside while the inside stays raw, embers roast it evenly (the same split as in "Smoke tent"). You see the colour change and decide when it is done; no bar, no text. A large piece or a whole leg goes on a spit (see "Taking a big animal apart").
2. **Without a pot**: a flat stone by the fire; fish in leaves or clay in the embers; a pit with hot stones, food in leaves, earth on top. Bury it, do something else, dig up dinner in the evening. For a large piece that would burn on a stick.
3. **Bone broth**: cracked bones, long on a low fire. Good when cold or ill, and one more use for bones.
4. **Herbs and salt** in a stew: wild garlic, berries, salt. A small bonus, never needed.
5. **Clay oven**: built like the kiln, one frame in steps (see "Big things are built in steps"). For better bread, and for cookies, cake and pumpkin pie, which wait for an oven now.
6. **Warm food** warms you in winter and cools down when you leave it. Warm again by the fire.
- **Forgiving**: a bit burnt still fills you, only what is black is lost. Raw inside makes ill, as raw meat does now, and you can see it when you cut or bite it.
- **Not a chore**: the pot stays the easy way for several people, and a campfire may still roast by itself, slower or a little worse, for who has no time. Open: whether that stays.
- Warm and cold food, and different degrees of roasting, must not fill the bag with stacks that do not lie together.

## Clothes for rain, snow and heat (user, 2027-01-01)
Not built. Each one was said yes to, except layers.
**Wish of the user: preferably not just one way to make something** (see "More than one way to make things"). Shoes and a rain cloak can also be made of fur or hide. Not exactly the same: a coat of birch bark does not behave like one of fur, but they serve a similar purpose. So each material gives the piece its own strong and weak sides.
- **Rain cloak**: of grass or reed in layers like a thatched roof, of bark, or of hide. Keeps you from getting soaked; little help against wind or real cold. Proposal: grass is cheap and soon worn, bark stiff, hide heavy but lasting and better in the wind, greased hide the best.
- **Drying clothes**: hang them by the fire overnight and they are dry in the morning.
- **Snowshoes**: bent branches and cord, or strips of rawhide; you walk on top of deep snow.
- **Shoes**: of bark, woven grass, hide or fur; against sharp stones and snow, stuffed with dry grass for warmth.
- **Hot land**: light linen, a woven hat, and shade at noon keep you cooler.
- **Holes and patches**: clothes wear and you mend them with needle and thread, also with what comes from an animal: tendon as thread, pieces of hide, fur or small pelts as patches. Mending furs with small pelts, and leather, is there already. Proposal: the patch stays visible.
- **Rejected: clothes in layers** that you take on and off while you work, "too much micromanaging". That counts for other ideas as well.

## Cotton, and more kinds of thread (user, 2027-01-01: yes)
Not built. Now `from-ashes:thread` holds cord, tendon and string (spun from flax or wool).
- **Cotton** for hot land, as flax is for cooler land. Proposal: needs a long warm summer and dies in the frost; a thin wild form gives the first seeds, like the other crops. Pick the fluff when the pods open, take the seeds out by hand, spin it on the spindle; no soaking. Light cloth for the clothes in "Clothes for rain, snow and heat". More real uses: wicks for lamps, bandages, padding and tinder; oil from the seeds.
- **From animals**, besides tendon (the user asked for more; a proposal): cleaned and twisted gut, thin strips of rawhide for heavy things such as shoes and snowshoes, long hair of horses.
- As with the clothes: each thread has its own strong side, and any of them will do. Put them in the tag `thread`, so that no recipe asks for one kind.

## Wounds and illness: new ideas (user, 2027-01-01)
Not built. Only what the user said yes to; the details are a proposal.
- **Wash a wound with clean water before you bandage it**: less chance of an infection. Boiled or river water from a bowl, jug or waterskin; pond water makes it worse. A bandage alone still works, as now, so a fight does not become harder. Heavy bleeding first needs pressure or a bandage, washing comes after.
- **Stitch a deep wound** with needle and thread, the same as for clothes: it heals faster, but it hurts, and in a dirty wound the infection is shut in, so wash it first. Proposal: only for deep wounds, never needed, because a bandage and time do it too; you can do it yourself just as well, a friend is only quicker; also for animals of your own.
- **Rest when you are ill**: a warm bed, a fire and something hot to drink make you recover faster, running around makes it worse. Clean water and rest shorten an upset stomach already; extend that to fever and chill.

## More than one way to make things (user, 2027-01-01)
Not built. **Rule from the user, for the whole mod: several materials for the same thing are preferred, but not everything needs them. If only one thing will do, there must be a logical reason, and that reason is explained.** Proposal: written in `DESIGN.md` beside the recipe, and a thought of the character when somebody tries the wrong thing.
**Decided case by case, together with the user**: the lists below are only a start, do not build from them without asking.
Each material keeps its own strong and weak side. Counted from the recipes: tinder takes 19 things, healing herbs 12, bedding at least 10, baskets 6. Good as it is.

**Only one way now, without a good reason** (the other materials are proposals):
- **Bowl** (decided, 2027-01-01): now only clay. Carved wood and folded birch bark are added, and only clay can stand on the fire. First, because it is needed on the first day. Check what a bowl is used for now: boiling water, the fat lamp (no flame in wood or bark), stew, dough. Open: coconut and a large shell.
- **Waterskin**: only leather. Also a washed stomach, a gourd, a tube of bamboo.
- **Needle**: only bone. Also antler, fish bone, a thorn; copper later.
- **Bandage**: only plant fibre or linen. Also moss, soft bark, soft leather.
- Smaller: bows (see "Real bows"), the flax comb only of bone, the weight of the spindle only of clay (a stone with a hole does it too), and only red ochre cures hides.

**Only one way, with a reason:**
- Hanging lodestone: only magnetite is magnetic by nature.
- Hammer head and crushing stone: only granite and basalt, because flint and obsidian splinter, and limestone and sandstone crumble.
- Fire by striking: needs pyrite, because that gives the sparks; flint on flint hardly does. Open: other hard stones in the place of flint, such as quartz.
- Kiln and pots for the fire: clay, because it gets hard in the heat where wood burns.
- Pemmican: tallow, because raw fat goes bad.
- Arrows: feathers are light and stiff and spring back. Open: a split leaf as a poor replacement, or none at all and a worse flight.

## One can live in most kinds of land (user, 2027-01-01)
Not built. **From the user: in at least most biomes and climates you can live, with all that is needed in the area itself**, such as cotton for thread and animals to eat in a hot, dry climate. Not by the same things everywhere, and not equally easy.
**Not every area has to be liveable, or completely so** (user): most are, and you can always travel to land nearby for what you miss. **Every area does something best or has a nice extra, but nothing is locked to one biome** (agreed, 2027-01-01). No list of biomes to tick off because each has one special thing: what you need to get on can be found in several kinds of land, only rarer or with more work. You go there because it is worth it, not because you have to.
Needed to live: water, food all year or something that keeps, meat or another source of fat, fibre or thread, wood or other fuel, a stone with an edge, something warm or shade, something for a bowl.
Looked up in `PLANTS_BY_BIOME.md`, `ECOLOGY.md` and the biome tags, not tried in the game:
- **Fine**: plains, all forests, meadows, taiga, river land, savanna (grain, flax, cattle, trees), jungle.
- **Gaps**: desert (aloe, dates, rabbits and camels; no good fibre or grain), snowy plains (moss, lingonberries, some barley; few trees, so hardly any fuel, and little meat in winter), mangrove swamp (no animals to hunt), beach (kale and dates, little else).
- **Almost nothing**: badlands, above all the eroded ones. Only aloe, cactus and armadillos.
- **May stay empty**: high peaks and open sea. A place to cross, not to live.
Proposals: cotton, a hardy grain and antelope for dry land, with dry dung as fuel; reindeer and seal for the far north, with fat and dung as fuel and low shrubs; crabs, shells and seabirds for the coast and mangroves. Many of these stand in `ROADMAP.md` already.
- **Badlands stay harsh** (agreed), but they are the easiest place for bright **ochre and coloured clay**, and **fossils** lie open on the ground, because the rain has washed it bare. All of these exist elsewhere too, rarer and harder to dig. Little water, so you go with a full waterskin and come back with a full bag.
- Open: what the other poor areas do best, such as desert (salt pans, glass-like stone, dates), snowy plains (reindeer, seal), peaks (ibex, clear quartz), mangroves (crabs, tannin from the bark), beach (shells, driftwood, salt).
- Desert and badlands are lived in along water: a river or an oasis within reach counts as the area itself.
- **A test that counts it**: for each biome, whether each need has at least one source in reach, so that a gap shows by itself when something changes. It must also look at the stones (see "Tools") before flint gets rarer.

## Where you hit an animal counts (user, 2027-01-01: "that's fine")
Not built. Now only how hard a blow is for that animal counts, and whether it is sharp or blunt (`Wounds`). Agreed, and no more detailed than this:
- **Heart and lungs**, just behind the front leg: the best shot. It bleeds badly and goes down soon.
- **Gut**: a slow death and a long trail to follow, and some of the meat is spoilt.
- **Neck or spine**: it drops on the spot. A small target.
- **Head**: kills when it is a clean hit, but it is small, and the skull of a large animal can stop a spear.
- **Leg**: it limps, is slower and tires sooner, but can still flee.
- **The angle matters**: from the side you reach the heart, straight from the front bone and muscle stop it.
- **Wounds of the player have a place too** (user). What each does is a proposal:
  - *Leg*: you walk slower and jump less high; climbing and running are bad. A fall breaks a leg, not an arm.
  - *Arm*: you work, throw and draw a bow slower.
  - *Head*: dizzy and blurred for a short while.
  - *Chest and belly*: bleeds the most, and you are out of breath sooner.
  - You see it on your own body: blood, a bandage or a splint on that arm or leg, also for others. **Alone you can find out everything yourself** (user: solo friendly): on your own hands in first person, by looking down, on the figure of yourself in the inventory, and by a thought ("My leg. I can hardly stand on it."). No screen with body parts: a bandage goes to the worst wound by itself, so it stays without micromanaging.
  - Clothes protect the place they cover, such as leather trousers the legs (they already keep flakes out while knapping).
Proposals:
- No text and no mark on the target: you learn it from the blood, the limp and how it falls. A light, frothy red for the lungs, dark for the gut. The guide may say once where to aim.
- Zones are boxes in the animal's own shape that turn with its body, a few numbers for each kind in data, the same for spear, arrow and blows from close by. Hares and birds are too small: any good hit kills.
- Goes with "Wounded animals show it on their model" and the blood trails: both need to know where it was hit. Build the zones first.
- Check that hunting does not become too easy with a bow, and that one player alone can bring down a large animal with spears, a trap and patience.

## Solo friendly (user, 2027-01-01: "we definitely want to make this mod solo friendly")
**Rule for the whole mod: one player alone can do everything, and nothing needs a second person.** Friends may make work quicker or more fun, never possible in the first place.
Check with each job: lifting, rolling over and dragging large animals, felling big trees, carrying a boat, treating your own wounds, climbing with the rope, keeping a fire or kiln going, guarding animals at night.
- Work that takes long goes on by itself, also while you sleep or are far away: see "What you build keeps working".
- **A cut on your own head** (asked by the user): you can stitch it alone. You cannot see it, so it takes longer; still water or polished obsidian as a mirror makes it as quick as elsewhere. Proposal.
- Nothing that you can only learn by seeing it on somebody else or asking them.
- With several players it must not become too easy: balance it for one, and check it with four.

## What you build keeps working (user, 2027-01-01: "yeah, that sounds good")
Not built as a whole. **From the user:**
- What you built keeps working, also where no chunk is loaded. That a computer cannot load everything is a limit of the game, so **the player pays no price for it**: no chunk loader, no anchor to build.
- **Nothing happens while the game is closed.** Time outside the game does not count.
- Example: Satisfactory, where the whole factory is always worked out and distance only changes what is drawn.
How, a proposal:
- **Logic and looks are apart.** What works is kept as data of the world, not of the chunk, and is worked out everywhere. A loaded chunk only shows it. What a player sees on coming back is where it really is.
- **Now and for simple jobs**: remember when it began and catch up by the clock of the world when somebody comes (`CatchUp` does this for plants, and lamps, drying and spoiling go by the clock). That clock stands still while the game is closed, and jumps when you sleep. Good enough for the kiln, the smoke tent, hides and fields. The weather of the past can be worked out again from place and time.
- **Later, for machines that feed each other**: catching up one by one goes wrong there. Then a network as data: machines, stores and the lines between them, with amounts in a second instead of each item. Decide this before the first machine is built, because it can hardly be added afterwards.
- Animals, fire that spreads and water that rises stay tied to loaded land, or get a simple rule of their own. Open: which.
- A setting for how much is worked out, for weak computers and busy servers. On a server it runs while somebody is online.

## Machines of our own instead of Create (user, 2027-01-01: "on the fence")
Not decided. From the user: wants what makes Create good, that you can touch it and see everything move. But would rather have no dependencies, and would have to change a lot: **the concept fits our mod, the implementation does not.** (`DESIGN.md` and `ROADMAP.md` still name Create as a possible part.)
- **State of Create, looked up 2027-01-01**: the official mod is still being brought to 26.1. For Fabric 26.4.1 there are only unofficial ports. Its code is MIT, its textures, models and sounds are All Rights Reserved: never copy those, and write down any code that is taken over in `THIRD_PARTY.md`.
- **Proposal: our own, small and step by step**, each part with a real use in its age: a hand crank and a bow lathe; a potter's wheel; a water wheel in our rivers, whose current is known already; a millstone for grain; a trip hammer for ore and bark; bellows for the furnace. Shafts of wood that wear and creak, cord or leather as a belt, pegs as the teeth of a wheel.
- Speed and strength follow from the river or the wind, and a load that is too heavy makes it stand still, which you can see.
- Built on "What you build keeps working": the network is data from the first wheel on, and movement is only drawn where somebody looks.
- **The mod goes far beyond the stone age** (user): up to water wheels, automation and electricity. So the look of the machines changes with the ages, from wood and rope to bronze, iron, brass and steel. The look of Create is no reason against it.
- **Art is our own anyway** (user): that of Create is too simple beside ours.
- **Many moving parts**: Create has its own library for drawing them, Flywheel, because drawing each part by itself is slow. A few wheels can do without; a large factory cannot. Check the licence of its present version, and whether it works with 26.4.1, Sodium and shader packs, before using it.
- First piece to try: one water wheel, one shaft, one millstone.

## Fewer items, and animals made from one line (user, 2027-01-01)
Not built. The worry of the user: every animal gets its own parts, and with 30 animals planned the inventory, above all in creative, becomes a hassle.
- **Rule (agreed): an item is only split where you would notice the difference. What works the same stays one item.** Duck meat and boar meat look and behave differently, so they are two; the bones of a duck and a goose are both a small bone.
- Counted now: hide, fat, tendon and bone are one item for all animals, and meat comes in groups (venison for deer and moose, fowl for birds, small game). Good as it is. The new parts in "Taking a big animal apart" follow the same rule.
- **Proposal: animals work like the woods**, one line for each with what it gives, and datagen and the scripts in `art/` make items, names, tags, recipes and pictures of it. Now the meat is registered by hand, and what each animal gives is a list in `Cuts`. To do before the next group of animals.
- Later, for chemistry: what a part consists of can be kept with the item, as the rocks do, without an item of its own. Mind that only equal things stack.
- **Creative tabs**: see "A creative screen of our own". Until then the tabs of now.

## A creative screen of our own: LOW priority (user, 2027-01-01: "not a high priority at all")
Not built. Survival comes first. The mod is meant to go all the way up to rockets in the same detail as the stone age, so many times the items of now, and the tabs of vanilla will not hold that.
Liked by the user ("sounds pretty good"); the details are a proposal:
- One screen with a search field and filters: age, kind of thing (food, tools, stone), material, and where it comes from, such as an animal or a rock. Favourites for what you use often.
- You narrow it down instead of scrolling. Built in, without another mod.
- The filters follow from the data and tags that the items have, so a new animal or rock is in the right place by itself. So give new items those tags from now on.
- Perhaps later the same screen in survival, showing only what you have found: see "The bark handbook becomes a guide / wiki".

## Fishing by knowing the water (user, 2027-01-01: "yeah, sounds good")
Not built. There already: the rod with a hook, the woven fish trap, and spears thrown with the atlatl, also at fish. New is that the place and the time count, and more ways to catch. The user asked whether it is realistic: it is, in a simple form.
- **Where the fish are** follows season and hour: in the shallows at dawn and dusk, deep and slow in winter, in the shade under a bank in the heat.
- **Reading the water**: rings on the surface, a shadow, birds that dive, a still place behind a rock in a river. No marks on the screen.
- **Spear at night with a torch**: the light draws fish up and lets you see them. By day from a rock, standing still.
- **Trap**: put it in the right place and look each morning.
- **Weir**: a fence of sticks or stones across a stream, built in steps like the other big things, with a narrow gap and a trap in it. Catches for days. The current is known from our rivers.
- **Hook and line**: bone and shell hooks are very old, so they may stay early.
- A place that is fished every day gives less until it rests (agreed earlier, see "Yes to all", number 2).
- Goes with more kinds of fish (eel, pike, trout in `ROADMAP.md`) and with the lakes. Works alone, and the trap and weir work while you are away.

## Music by the fire: PUT ASIDE (user, 2027-01-01: "pin it")
Not decided, only kept so that it is not lost. Bone flutes and hide drums; playing by the fire while you rest gives a small boost, such as healing a bit faster. Ask again before doing anything with it.

## Gourds: bottles and bowls that you grow (user, 2027-01-01: "sounds pretty cool")
Not built. The bottle gourd is one of the oldest crops, grown for what you make of it and not as food. It fills gaps of "More than one way to make things": a bottle without leather, a bowl without clay. The details are a proposal.
- **Growing**: a vine that creeps over the ground or up a fence, in land with a warm, long summer. A thin wild form gives the first seeds, like the other crops. Green in summer, pale and hard in autumn.
- **Making**: leave the fruit on the vine until it is dry and light and the seeds rattle. Cut the top off for a bottle, or cut it in half for a bowl or a scoop, take the seeds out, let it dry. Cut too early it shrivels and rots, and you can see that it is still green.
- **Good**: light and tight, earlier than the waterskin. **Bad**: cannot stand on the fire, and breaks when you fall hard or drop it; holds less than a waterskin.
- **More uses**: a float for fishing nets and lines, a jar for seeds, a rattle (see "Music by the fire", put aside).
- A reason to farm that is not food, and something for hot land. Not locked to it: bark and wood do the same elsewhere.

## Salt licks (user, 2027-01-01: "yeah, sure")
Not built. Plant eaters need salt and come to salty ground to lick it. The details are a proposal.
- **Where**: bare, trampled, pale ground where a bed of rock salt comes near the surface, or a salty spring (see "Rock salt" in "Cool things under the ground"). Game trails lead to it, so you find it by following them, and it is also a sign of salt below.
- **Who**: deer, moose, wild sheep, goats, aurochs, mostly in spring and summer, at dawn and dusk. Hunters know the place too. Not boars and birds.
- **For hunting**: a good place to wait. Hunted too often, they stay away for a while ("Animals in balance").
- **A lick of your own**: lay salt on a stone or a stump. It draws animals over some days, and they get used to you there, which helps with "Taming takes time, not one meal". Rain washes it away slowly. Salt does not take the place of feeding by hand.
- One more use for salt, besides keeping food.

## Rejected for now: wind carries your smell to animals (user, 2027-01-01: "let's skip it for now")

## Fields: the ground counts, and rice (user, 2027-01-01: "yeah, that sounds good")
Not built. Now every field is the same farmland of vanilla; only compost, bone meal, peas and lentils make it richer. There are four soils already, one for each rock, with names and looks of their own, but under the grass and without any effect on crops. Use their names, not those of the rocks. The details are a proposal.
- **The soil decides what grows well**, never whether anything grows at all:
  - *Sandy Soil* (on sandstone): warm early and easy to dig, good for roots; dries out soon and loses what you feed it.
  - *Red Clay Soil* (on limestone, in real life terra rossa): the good middle; sticky, holds its food well; grain, peas, flax, olives and figs.
  - *Dark Soil* (on basalt): volcanic and rich, the best ground.
  - *Gritty Soil* (on granite): thin and poor; hardy crops, or compost first.
  - *River silt* (new, on flat land by rivers, which now only have clay and mud in the bed): holds water and food, but stands under water after long rain. Good for rice.
- You see it: the field keeps the colour of its ground, wet is darker, dry is pale and cracked. An empty hand tells what is wrong.
- **Rice**: for warm, wet land. Stands in a hand of shallow water for most of its time, and the water keeps weeds away. You make a low bank around a field on clay and let water in from a river or the rain; on sand it drains off. Before harvest you let it dry. Dry rice without water gives less. Terraces on slopes come by themselves that way.
- The water in such a field is the same "level in a limited space" as in the ponds, dams and mines. Build it after that.
- **Watering**: see "Leading water".
- Not a chore: no sowing by the day and no numbers; a poor field gives less, it does not die.
- **Still missing**: work in the field that gets easier with time. See "Harvesting by the handful" and "Opening a field". Watering is in "Leading water".

## Harvesting by the handful (user, 2027-01-01: yes)
Not built. Now one blow takes a whole block of crop.
**From the user**: with a small stone knife you do not cut a whole cubic metre of crop in one go, but in small bunches, about four cuts for a block.
- You see the block get thinner with each cut: full, three quarters, half, a quarter, then stubble. Each cut gives its part of the harvest, and you can stop and go on later.
- **Better tools mean fewer cuts for a block**, not magic: a shard or knife about four, a sickle about two, and much later a scythe several blocks in one sweep. Numbers are first guesses.
Proposals:
- **Sickle**: first of wood or antler with small flakes of flint set in a row with pitch (see "Resin"), later of copper and bronze. The flakes that fall out can be replaced.
- By hand you pull out stalks or pick ears, slower still and with some loss.
- **Each tool has its own motion** (user): a stone edge saws to and fro through a bunch, which is slow; a sickle sweeps across it in one pull, which is fast. So the better tool feels different, and is not only a smaller number. Proposal: move the mouse to and fro for the stone, and once across for the sickle; the other hand holds the bunch. The next bunch is a little further on, so you move through the field with a rhythm.
- Stubble stays: dig it under for the soil, let animals graze on it, or burn it. Straw and grain may come apart only later, by threshing. Open: whether that is wanted.
- Also for reed, tall grass and hay. Not for plants that you pick or dig up, such as roots, peas and kale.
- Watch out: a field for a whole winter must not become an evening of clicking. Count the cuts for the food of one player for a winter before fixing the numbers.

## Opening a field: digging stick, foot plough, ox (user, 2027-01-01: "yeah, do it like that")
Not built. Agreed order, each a clear step up, and all of it possible alone:
1. **Digging stick**, as now: one spot at a time, slow.
2. **Foot plough**, the good tool for one person: a long spade of wood with a step. Push it in with your foot, then lever the soil over. As the cas-chrom of Scotland and the chaki taklla of the Andes.
3. **Ard with an ox**: a pointed beam that scratches a furrow, drawn by a tame ox while you steer. A whole strip at a walk. Waits for tame cattle ("Taming takes time, not one meal").
- **No plough that the player pulls by hand**: it takes two people, one to pull and one to steer, so it does not fit "Solo friendly".
Proposals:
- Each has its own motion, as the sickle does: the stick pokes and turns; the foot plough goes down with a push and over with a pull of the mouse, and you step back for the next one; the ard you only steer.
- The blade can be of hard wood, then antler, stone or moose antler, later bronze and iron. Heavy soil (Red Clay Soil) needs a better blade than Sandy Soil.
- An ox needs hay and rest, and can also draw a cart or a log.
- Ground that is frozen or soaked does not open.

## Leading water: ditches, weirs and mill races (user, 2027-01-01)
Not built. The user said yes to watering, and asked how blocked rivers, channels, wheels and waterfalls made by people fit together. Belongs with lakes, dams and "Floods": one system for water.
**Ditch for a field**
- **Rule from the user: a ditch is never an item, and never a block that you can hold or place in survival.** **Nor is it a special action** (user): it is simply where you dug, see "Digging and mining in small pieces". You dig with a digging stick, foot plough or spade, and breaking it or filling it in gives nothing but the dirt. No recipe, no drop, not by picking either; in creative it need not show as an item.
- It is a narrow groove with a thin stream, not a trench of a full block deep and wide. Grooves join by themselves, also around corners and in branches, and wet the crops beside them.
- Water runs only downhill: start upstream, where the river is higher than the field. If the far end is higher, it stays dry, and you see where it stops. A clod of earth or a board closes it.
- **Dry spells**: in a dry summer a field gives less without water. Near water, or with a jug, a small field does well. It does not die at once.
**Blocking and lifting a river**
- Block a river and the water rises behind it over days, until it finds the lowest way out: over the top, around the ends, or through. Downstream it gets low for that time. Water that runs over loose earth cuts through it and washes it away; wood and stone hold.
- **A waterfall of your own**: a weir, a low wall that the water spills over; or a channel that stays nearly level along the slope until it is high above the river, and then falls back. Both look like the waterfalls that rivers have already.
**Water wheel** (see "Machines of our own")
- In the river, pushed by the current: weak, but easy. With a channel from upstream that lets the water fall on top of the wheel: much stronger.
- The power follows from the height of the fall and the amount of water. Ditches and channels get a stored current like the rivers (`Currents`), worked out from the height between beginning and end.
- A full canal, for boats and large wheels, comes later.

## Digging and mining in small pieces: a BIG job (user, 2027-01-01: yes)
Not built. **From the user**: no special action that makes a channel, but digging in general: you dig into the earth and it takes the shape of how you dig. Stone too. Layers like snow are not enough, because then a ditch is still a full block wide.
Agreed:
- **A block that you dig into is a grid of 4 by 4 by 4 pieces**; each stroke takes some away where you aim. So a ditch can be a quarter of a block wide and half a block deep.
- **The tool decides the size of the bite**: a small tool takes one piece, for ditches and shaping; a heavy pick or a spade a large part or the whole block, so that a tunnel does not become endless.
- Water runs to where the ground is lower (see "Leading water").
- **Holes in rock**: drill or chisel a small hole. First a row of holes with wooden wedges that swell when wet, later iron wedges, and in a far age a charge of explosive in the hole (the user's idea). An explosion leaves a ragged hole, larger in soft rock than in hard, and rubble.
How:
- **Saving**: 64 pieces are 64 bits, so 8 bytes and its place for each block that was touched, kept with the chunk like `SnowCover`. Nothing for untouched blocks, and nothing any more when it is dug out. So saving is not the problem.
- **The hard parts**: drawing many cut blocks fast, also with Sodium, shader packs and Distant Horizons; what you stand on and bump into; ways for animals; light; water in a part of a block; what the other blocks around do (grass, snow, plants, fields, torches); the network when several people dig; which minerals come out of a part of a block.
- It touches nearly everything, so first a trial apart from the rest: one kind of soil, one tool, no water. Measure, play, then decide.
- Pieces may only be taken away, not put back, or raw dirt could be built with after all (see "A base worth building").

## Fire-setting: keep it as it is (talked about on 2027-01-01)
It is built already (`FireSetting`) and much better than was said in that talk: a campfire cracks all natural rock up to three blocks around it at once, about 14 blocks at a straight wall, after a quarter of a day and a bowl of water. Hammer and chisel is the other way. The user found a quarter of a block for one fire "really slow", so do not make it weaker. With small pieces: the cracked rock may come loose with a ragged edge.

## Iron, step by step (user, 2027-01-01: "sounds pretty good")
Not built; belongs with "Iron age" in `ROADMAP.md`, after copper and bronze.
1. **Ore**: bog iron, rusty lumps in marshes, as the easy start; hematite and magnetite from rock (both are there, hematite mostly in sandstone).
2. **Roast** it in an open fire, which dries and cracks it, then crush it.
3. **Charcoal**, several times the weight of the ore.
4. **Bloomery**: a shaft of clay about chest high with a hole for air below, built as one frame in steps (see "Big things are built in steps").
5. **Smelt**: layers of charcoal and ore, air from bellows for hours. The iron does not melt but becomes a spongy bloom full of slag.
6. **Hammer the bloom** while it glows, to press the slag out, then into a bar. Needs tongs and an anvil of stone.
7. **Forge** the tool. Quenching in water only hardens it if it took up carbon from the charcoal; plain iron stays soft. So good work in steps 5 and 6 makes the better tool. Proposal: you see it in the sparks and the colour, no numbers.

## Weeds and visitors in the field (user, 2027-01-01)
Not built. **Condition of the user: only if they have a good side too, not just negatives.** The details are a proposal.
- **Weeds** creep slowly into an open field and take some of the harvest, never all of it. **Good side**: each can be used. Fat hen and chickweed are greens for the pot, nettles give fibre and soup, dandelion is food and medicine; the rest feeds animals or the compost. So weeding is a small harvest, above all in spring when there is little else.
- **Visitors**: hares, pigeons and deer come to ripe grain and eat a little. **Good side**: the edge of the field is the best place for a snare, and game comes to you.
- **Against it**: a fence or hedge keeps hares and deer out, a scarecrow works on birds for a while until they are used to it, and you move it. A dog or geese help too.
- **Little work**: pull weeds once or twice a season, by hand or with a hoe of antler or stone. In a flooded rice field hardly any grow. A field left alone gives less, it is not lost, also while you are far away.
- Seeds of weeds in the harvest: no, that is too much fuss.
- A plant gets one item only where it does something of its own (see "Fewer items").

## Mice and cats (user, 2027-01-01: yes, also to new looks and behaviour for cats)
Not built. The cats of vanilla come from villages, which new land does not have, so there are hardly any now. The details are a proposal.
**Mice**
- Nibble a little in the field, but the real harm is in the store: grain and seeds in an open basket or a pile get less. A jar with a lid, a store on posts or hanging food keeps them out.
- Warning first: droppings, a gnawed basket, rustling at night. They come slowly, and never take all.
- Good side, as with weeds: they draw owls, foxes and wildcats, and food for a cat costs you nothing.
- Against them: tight storage, a small trap of stone and stick, a cat.
**Cats**
- **Wildcats** live in the woods, shy, hunting alone at dusk. You do not tame one in the ordinary way: no fish, no sitting down, no teleporting after you.
- **It moves in by itself**: where mice are, one begins to hang around. Leave it be, do not chase it, and have a dry, quiet place near the store, and over weeks it sleeps there. It stays half wild: it hunts, comes and goes, and does not follow you like a dog. Kittens born with you are calmer, and after generations house cats with coats in many colours.
- **Looks of our own**, in the style of our other animals: a wildcat with a grey, striped coat, strong head and thick tail with rings and a blunt black tip; slimmer house cats later. Poses for stalking, the pounce, washing, sleeping curled up, a raised back. From the scripts in `art/` like the others.
- **Behaviour of our own**: creeps up low and slow, waits still at a mouse hole, pounces; climbs trees and fences; sleeps on warm and high places, by the fire, on your bed or a basket; flees from dogs and wolves; brings a mouse now and then.
- They also take small birds, so chicks need shelter.
- To do with the next group of animals, after "Fewer items, and animals made from one line".

## More weapons: sling, throwing stick, bola, harpoon (user, 2027-01-01: "they all sound pretty fun")
Not built. There already: spear, atlatl, bows of ash and yew, arrows, knife. The user wants all four, and liked most about the sling that it takes **skill: that of the player, not a number that goes up**. The details are a proposal. Sling first.
- **Sling**: a strip of leather or woven cord and a stone, very cheap. Hold to whirl it, faster with each turn up to a limit; the stone flies where the sling points when you let go, so a little too early or late and it goes wide. You hear and see the rhythm, no aiming mark. Round pebbles from a river fly true, rough stones wobble, and balls of dried clay later. For birds and small game, and it can stun something larger. Needs room around you: not in a hut or thick wood.
- **Throwing stick**: a heavy, bent stick that spins flat over the ground. For hares and birds in open land; wide, so it forgives a bad aim, but short. It does not come back. Pick it up again.
- **Bola**: two or three stones on cords. Whirl and throw; it wraps around legs or wings and holds a deer or a large bird for some seconds, so you can catch up or take it alive ("Taming takes time, not one meal").
- **Harpoon**: a barbed head of bone or antler that comes off and stays in the prey, on a line that you hold or tie to something. For large fish, seal and beaver. You then have to tire it, and it can pull you or tear loose.
- Each has its own motion and its own prey, so none is simply the best. They use the places of "Where you hit an animal counts": a stone to the head stuns, a stone to the body does little.
- Whirling should feel the same for sling and bola, so build it once.

## Real bows: two sizes, and the wood counts (user, 2027-01-01: yes, except the carving)
Not built. Now it is vanilla's bow: of sticks and string (would snap in real life), of an ash stave (the same, but lasts longer), of a yew stave (arrows a quarter faster). One size, and the wood hardly counts.
Agreed:
- **Short bow**: quick to draw, handy in a forest, shoots less far and less hard.
- **Long bow**: about as tall as you; far and hard, but slow to draw and clumsy between trees.
- **The wood decides the rest**: yew is the best, ash good, hazel enough for a first bow, weak wood breaks. (Elm would be good too; add it only if that tree comes.)
- **The bow of sticks goes away.** So a first bow must be possible early: a hazel rod and a string of tendon.
Proposals:
- Wood with plain limbs, such as ash and hazel, wants a flat, wide bow; yew a narrow one. Only looks and numbers, no extra kinds.
- Range as with hunters: good aim to 10 to 30 metres, further is luck. Holding a drawn bow makes your arm shake.
- Much later a bow of wood, horn and tendon: short, but as strong as a long one.
- The string wears and gets slack in the rain, the bow itself lasts long.
**Drying the stave** (user, 2027-01-01: "yeah, add the drying")
- A split stave dries for some days under a roof or on a rack. You never have to wait: carved wet it also becomes a bow, but a weaker one. So the first bow is quick and a good one takes patience.
- Proposal: dry wood counts for more than bows, such as handles, arrow shafts and firewood. Case by case, not a state on every piece of wood.

**The other steps: put aside by the user (2027-01-01), not decided.** Order: split, dry, rough out, carve until it bends evenly, string, rub with fat or resin against damp.
- Idea for roughing out, no yes yet: lay the stave on a log or stump and chop along it with the axe; wood comes off where you aim, as with knapping but larger and hard to spoil. Middle thick, ends thin. Here you choose the size: leave it long, or chop the ends off.

**The carving: NOT decided.** The user wants to think about it and work it out in more detail first. Do not build it. First idea: shave wood off a split stave until both arms bend evenly; too stiff on one side shoots badly, too thin breaks.

## Arrows, the quiver and a wheel to choose (user, 2027-01-01: yes to all three)
Not built. Now arrows can be made of many things (shaft of stick, reed or hazel; point of stone, tusk or claw), but all become the same arrow of vanilla; the material only changes how many you get. Poisoned ones are the exception.
**Arrows: the parts count**
- *Shaft*: hazel flies straight, reed is light and breaks soon, a rough stick flies badly.
- *Point*: sharp stone bleeds more, bone is tougher and breaks less. A shaft hardened in the fire as the first, poor one (proposal).
- *Blunt arrow*: a thick wooden end; stuns birds and small game and spoils no fur.
- *Feathers*: without them it wobbles; good enough for close by. This settles the open question in "More than one way to make things".
- You pick them up again. Now and then one is broken, and you use its point again.
- **Only a few kinds, where you notice the difference** ("Fewer items"): what shaft and point are made of is kept with the arrow, and like arrows stack.
**Quiver** (the user's idea)
- Worn on the back or hip, and seen by others with the arrows sticking out. Takes one place and holds many arrows, so they no longer fill the bag. Several ways to make it: hide, birch bark, woven grass or reed.
- Keeps feathers dry and makes the next arrow quicker to hand. Arrows that you pick up go into it by themselves.
- It is no second bag: arrows only, perhaps also the darts of later ages.
**Wheel** (the user's idea)
- Hold a key and the kinds of arrow in the quiver stand in a ring; flick to one and let go. It shows picture and number. A quick tap takes the kind you had before.
- It can serve for other choices later, so build it as a part of its own. No choice to make with only one kind: then the wheel stays away.

## Spears: more than one (user, 2027-01-01: "it all sounds pretty interesting")
Not built. There already: one spear, a head of stone, antler or copper on two sticks with a binding; it reaches far, hits harder while you run, and the atlatl throws it. The user likes the kinds below; the details are a proposal.
- **Sharpened stick**: the first weapon, before you have worked stone. Scrape a straight stick to a point and harden it in the fire. Weak and soon blunt, but sharpened again in a moment.
- **Light spear or dart**: to throw, by hand or further with the atlatl. Poor at stabbing.
- **Heavy spear**: to stab, long and strong, flies badly.
- **Fishing spear**: three prongs that hold a slippery fish. Goes with "spear at night with a torch" under fishing. Not the harpoon: that one has a line, for large prey.
- **Boar spear**: a crossbar behind the head, so that a charging animal cannot come up the shaft to you. Plant the end in the ground and aim: the animal's own run does the harm. Moment and aim count, holding alone is not enough.
- The head and the shaft decide which spear it is, not five loose recipes ("Fewer items"). Each has its own use, so none is simply the best.
