# Unfinished backlog work

The agents that wrote these were cut off halfway. Nothing here was ever compiled or run. This branch itself holds three finished jobs as normal code: fruit-drop, charcoal and felt-weather.

Take one up from the root of the repo:

    git apply --3way wip/tallow.patch

Delete the patch when the job is done. All of them are made against `stone-age` at b2606cbd. Alone, each applies cleanly on this branch, except `tallow` (conflict in `burns_as_lump.json`) and `clouds` (conflict in `LocalWeather.java`): keep both sides there. Patches may also conflict with each other. What each job should become stands in `docs/BACKLOG.md`.

Listed by how far they look, judging from the files only.

| Patch | Lines added | What is in it | Still missing, as far as the files show |
|---|---|---|---|
| tallow | 3240 | pot heat, rendering, the cake block, lamps, hides, texts, tests | a full check |
| moose | 3484 | the old work from `deer-boar-wip` (its CI failed) plus fixes, a browse goal, tests | the failing game test, a full check |
| small-looks | 940 | flowers that wither and return, config, tests | the later half was not committed by its agent; drying of dye flowers to be checked |
| palms-cane | 591 | fuller banana and taro (done), sugar cane started | the rest of the cane, coconut |
| young-tree | 756 | chopping, falling, trimming, strain, wearing shards | `ShardItem` is not used by any other file; textures, texts, tests |
| drill-anim | 673 | strokes for drill, bow and flint, first person and others, a unit test | a check in the game |
| lakes | 665 | lake calculation in `Land` and `RiverMap` | water and ground in the world, tests, docs |
| wounds-look | 583 | marks, stains, fractures on the server | anything on the client: nothing is drawn yet; tests |
| clouds | 558 | cloud body and height, sky, fog, thunder | tests, docs |
| pottery-fire | 542 | pit fire, any wood | texts, looks, sherds to be checked; tests |
| boulder-grind | 460 | `GroundShape`, the rules only | nothing uses it yet: screen, block, texts, tests |
| smoke-tent | 150 | small changes to the fire, `Shelter` | almost all: tent, layers, covers, looks |
| knapping-left | 77 | first change to `KnappedShape` | almost all |

Not started: falling big trees, the cord mockup.
