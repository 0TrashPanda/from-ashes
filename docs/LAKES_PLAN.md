# Lakes, beaver ponds and dams: plan, nothing built yet

- **Lake:** a line of 1 to 4 river points of `RiverMap` with a noisy width (12 to 150 blocks), islands from a second noise, shallow edge, deeper in the middle. Its level is the lowest level of the river points inside it, and at least that of the point below, so it changes nothing outside itself and map squares still agree. Look 20 points around a square (`isSure`). Reject it when another river runs through, when it is steep, or when a larger one is near.
- In `look`, a lake wins over a river. Speed 1 in `Currents`, so it freezes early and stays fresh. Give `RiverGround.bed` its own rule for still water.
- **Beaver pond:** a small shallow lake that ends halfway to the next point, where the river falls 2 blocks or more. The dam is a curved, uneven line there. Lodge, stumps and trunks are set in `RiverBeds`, only in cool and mild biomes with trees.
- **Dams in play:** on a change next to river water, fill layer by layer up to the crest, with a limit on columns and work per tick, only in loaded land, never where `made_by_people` or `Traces` (branch `bushy-trees`) say somebody built. Remember what was filled, and drain it when the dam leaks.
- Interface for the beaver: is this a good place, next block to lay, is the dam leaking.
