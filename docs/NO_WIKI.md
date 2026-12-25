# No wiki needed: what was checked, and what is still open

Everything in the mod was held against the six rules in chapter 1 of DESIGN.md, by reading the code, the recipes and the tags. Nobody has played a full first day with it yet.

## 1. A new player's first day: where they get stuck, in order

| # | Moment | Before | Now |
|---|---|---|---|
| 1 | Hits a tree, nothing happens | No reason at all | Message, and a thought about an axe |
| 2 | Does not know that loose stones matter | Nothing | The first thought points to them |
| 3 | Strikes limestone, gets nothing | Silent | "It only crumbles. Glassy stone breaks sharper." |
| 4 | Starts on limestone or sandstone: no granite or basalt, so nothing to strike with | Stuck until they walked to other rock | Flint strikes flint. It breaks more often |
| 5 | Tears grass by hand, gets no fibre | Silent | Thought: something sharp would cut |
| 6 | Does not know what cord is made of, or for | Recipe book only | Thoughts for fibre and cord, bark works too |
| 7 | Needs an axe head: must find a flat boulder beside water | Dry boulders did nothing, silently | Message and thought. **Still the hardest step:** see table 2, line 1 |
| 8 | Has a digging stick, but not why | Nothing | Thought: loose ground, clay by the water |
| 9 | Has planks, needs a table for bigger things | Nothing | Thought |
| 10 | Uses a fire drill on the ground or on wood | Silent | "Lay a campfire first." |
| 11 | The drill fails a few times | Had a message | Kept |
| 12 | First night, cold, no bed | Message for cold | Thoughts for dark, cold and pelts. **There is no simple place to sleep on day one:** line 2 |
| 13 | Drinks from a pond, gets ill | Told afterwards | Thought as soon as they look at still water |
| 14 | Catches an animal, does not know it can be cut up | Message on the body | Thought after the first kill |
| 15 | Small rabbit hides do not fit the frame | Silent | Message: sew a few together |

## 2. Bigger things

| # | What | Rule | Proposal | Size |
|---|---|---|---|---|
| 1 | Grinding only works on a flat boulder that lies beside water, and it cannot be moved | 2, 5 | Any flat boulder works when you pour a bowl of water on it, for a while. Beside water it stays wet | Small to medium |
| 2 | No sleep before three pelts | 5 | A bed of leaves, grass or needles without pelts: one night, colder, does not remember you | Medium |
| 3 | Vanilla's advancements still pop up, and point to iron, the Nether and the End | 5 | Hide vanilla's advancements and their messages. Thoughts take their place | Small, but it is a choice |
| 4 | Fires and lamps tell minutes, food tells days ("Keeps 8 days") | 4 | Words: "burns low", "will last the evening", "will last the night"; "keeps a few days", "keeps for weeks" | Small, but it is a choice, because these help planning |
| 5 | Sorting shows how much each method keeps, in words now | 4 | Leave out until you have tried a method | Small |
| 6 | Food goes off, but looks the same until it is rotten | 1 | Duller, spotted pictures for old food | Medium, many pictures |
| 7 | A hide, pot or rack shows its stage, but not how dry it is | 1 | Colour that slowly changes from wet to dry | Medium |
| 8 | A stew needs no fixed recipe, but nothing shows what went in | 1 | Bits of the food float in the pot | Medium |
| 9 | Grid shapes for baskets, fish trap, sluice and kiln have to come from the recipe book | 2 | Shapeless, or built in the world like pottery | Medium |
| 10 | A woodpile must be closed on every side in half a minute, and burns up otherwise | 3 | An open pile burns slowly, and you keep the part that was covered | Small to medium |
| 11 | The body after death tells distance in blocks and a compass direction | 4 | "Far to the north, a long walk". Keep the direction | Small |

## 3. Fewer than two uses

Fixed already: grit (gravel; now also keeps the clay of a kiln from cracking), flour (dough; now also thickens a stew), bark (dyes; now also cord and torches), feathers (arrows; now also bedding), bandages (wounds; now also hold a splint), dried flax (spinning; now also torches), flint (now also a poor hammerstone).

| Has one use | What it does now | Second use, with what we have | Size |
|---|---|---|---|
| Spindle | Spins flax | Spins wool into thread. String would come earlier than the second year: a choice | Small |
| Flax comb | Combs flax | Combs a tame sheep: a little wool without shearing it | Small |
| Blowpipe | Heats a kiln | Blows the embers of a campfire back to life without tinder | Small |
| Bow drill | Lights fires | Drills: a needle, awl or hole in stone without losing a blade | Small |
| Flint and pyrite | Lights fires | Its sparks scare wolves off for a moment | Medium |
| Jar | Stores | Food in it keeps longer, because air stays out | Small |
| Basket | Stores | Keep what is in it when you pick it up, so it also carries (slower walking) | Medium |
| Gathering basket | Gathers plants | Sifts: hold it in water to catch small fish or wash roots | Medium |
| Fish trap | Fish | Laid on land with bait: birds | Medium |
| Washing pan, sluice | Wash crushed rock | Wash gravel and sand for flint and grit | Small |
| Hide frame | Hides | A pelt or cloth in it is a wind screen: it counts as a wall for warmth | Medium |
| Stakes | Bottom of a pit | Around a camp: wolves and boars will not cross them | Medium |
| Splint | Broken bones | Mends a tool with a broken handle | Medium |
| Wooden rails | Carts | Perhaps an exception: a second use would be forced | None |
| Compost | Rich soil | Mushrooms grow on it in the dark, also in winter | Medium |
| Tally bone | Counting | It counts anything you like, so perhaps an exception | None |
| Rabbit hide | Four make a hide | One lines a fur hat or boots (animals thread) | Small |
| Pyrite crystals, malachite, ochre, stained soils | Sparks, or colour | With the rocks thread. Ochre: rubbed into a hide instead of fat, as people did | Theirs |

`TwoUsesTest` fails for a new item with fewer than two uses, unless `src/test/resources/uses.json` explains it. Search that file for "one use so far" to find what is open.

## 4. Thoughts to add when other branches come in

Put them in `ThoughtProvider`, one line each.

| Branch | When | Words |
|---|---|---|
| wild-plants | Nettles | They sting. But such tough stems could make cord. |
| | Wild garlic | The whole wood smells of it. Good in a stew. |
| | Yarrow | This stops blood. I should carry some. |
| | Wild rose, in bloom | Pretty now. The red fruit comes when it gets colder. |
| | Acorns | Bitter. But one in the ground could become an oak. |
| | Willow bark | Bitter, but it cools a hot head. |
| | Woad, weld or madder | It stains my fingers. Cloth would take this colour. |
| | Apple tree in bloom | Blossom now. I should remember where this tree stands. |
| | Hazel | Nuts. They will keep long after the snow comes. |
| | Wild wheat | Grass with heavy ears. Every grain could be another plant. |
| deer-boar | Boar digging | It has not seen me. |
| | Boar stares | It lifts its head. Stand still. |
| | Boar about to charge | Head down, ears back. It is coming! |
| | Piglet | Small enough for a snare. Its mother is never far. |
| | Feeding a wild animal | It is not hungry. I will come back tomorrow. |
| | Young of a raised boar | It does not look quite like its parents. |
| | Deer looks up | One looks up, and the whole herd is about to run. |
| | Antler on the ground | It fell off by itself. Hard, and it does not split. |
| | A rope in hand near an animal | Any rope could lead it home. |
| recipes-dyes | Quartz | Hard and clear. It breaks with an edge, like flint. |
| | Magnetite | So heavy, and it pulls at others of its kind. |
| | Mica | It splits into thin sheets that shine. |
| | Copper lode | Green, and something bright inside. This is what stained the soil. |
| | Worn clothes | A needle, thread and a patch would save this. |
| rail-golems | First cart on rails | One good push, and it rolls. |
| big-terrain | High mountain | Colder with every step up. No trees grow there. |

The warnings of a boar have to come at once: they should not wait in the queue, so a pose or a sound is better than a thought.

## 5. Later: cave paintings (a proposal, nothing is built)

People painted what mattered to them on rock walls, and players could leave each other the same kind of guide. You hold a dye and use it on bare rock, and paint with your finger: a small picture on one side of a block, one colour at a time. Water washes it off, rain too, so paintings last in caves and under overhangs. That is also why you find them there.

You do not paint free pixels. You choose from about twenty signs that look like real cave art: a hand, a deer, a boar, a fish, a spear, a fire, water, a pot, a leaf, a stone, a sun, snow, an arrow, a line of dots. Signs next to each other read as a story: *stone, stone, hand* or *hide, fire, sun*. A friend who joins later can follow the wall from left to right. Your own hand print, in the colour you used, is your signature.

The character may help to start. After something important, such as the first pot, a thought says: "I should remember how I did this." Whoever then holds a dye in front of a wall gets the signs that belong to it offered first. The game never paints by itself and never checks whether it is right, so a wall can also be a joke, a map or a warning.

It gives dyes and ochre a second use besides cloth, which rule 6 asks for. It fits systems we have: blocks with a picture on one side, like glow lichen, with sixteen colours as a tint. Open questions: whether signs are drawn by hand in the art scripts, how you choose one without a menu full of buttons, and whether animals or old walls with a few paintings may exist in the world, although nobody lived here before. Size: medium, most of it in drawing the signs.
