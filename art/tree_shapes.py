"""Gives vanilla's trees the shapes of this mod. Run from the project root with the folder of vanilla's data (data/minecraft):
python art/tree_shapes.py <folder>

Only the trunk and the crown are changed. What a tree is made of, its bees and vines and the leaves on the ground stay vanilla's,
so after an update of the game this can be run again.
"""
import json
import sys
from pathlib import Path

TARGET = Path("src/main/resources/data/minecraft/worldgen/feature")


def spread(low, high):
    return low if low == high else {"type": "minecraft:uniform", "min_inclusive": low, "max_inclusive": high}


def mostly(*weights):
    return {"type": "minecraft:weighted_list", "distribution": [{"data": data, "weight": weight} for data, weight in weights]}


def crown(radius, height, widest, offset=1, **more):
    return {"type": "from-ashes:round_crown", "radius": radius, "offset": offset, "height": height, "widest": widest, **more}


def trunk(base, a, b, boughs, reach):
    return {"type": "from-ashes:branching_trunk", "base_height": base, "height_rand_a": a, "height_rand_b": b, "boughs": boughs, "reach": reach}


# Broad, with a bough or two.
OAK = {"foliage_placer": crown(mostly((2, 3), (3, 2)), 4, 0.4, uneven=0.25), "trunk_placer": trunk(4, 2, 0, mostly((0, 2), (1, 2), (2, 1)), spread(1, 2))}
OLD_OAK = {"foliage_placer": crown(mostly((2, 2), (3, 1)), 4, 0.4, offset=3, uneven=0.3)}
# Slim and light, high above the ground.
BIRCH = {"foliage_placer": crown(mostly((1, 1), (2, 4)), 6, 0.3, offset=2, uneven=0.25, hollows=5)}
# Wide and closed, on a thick trunk.
DARK_OAK = {"foliage_placer": crown(3, 4, 0.35, uneven=0.2, side_radius=2)}
SWAMP_OAK = {"foliage_placer": crown(3, 3, 0.4, uneven=0.3, hollows=5), "trunk_placer": trunk(5, 3, 0, spread(0, 2), spread(1, 2))}
JUNGLE = {"foliage_placer": crown(mostly((2, 2), (3, 1)), 4, 0.4, uneven=0.3), "trunk_placer": trunk(4, 8, 0, spread(0, 1), spread(1, 2))}

SHAPES = {
    kind: shape
    for kinds, shape in (
        (("oak", "oak_bees_0002_leaf_litter", "oak_bees_002", "oak_bees_005", "oak_leaf_litter"), OAK),
        (("fancy_oak", "fancy_oak_bees", "fancy_oak_bees_0002_leaf_litter", "fancy_oak_bees_002", "fancy_oak_bees_005", "fancy_oak_leaf_litter"), OLD_OAK),
        (("birch", "birch_bees_0002", "birch_bees_0002_leaf_litter", "birch_bees_002", "birch_bees_005", "birch_leaf_litter", "super_birch_bees", "super_birch_bees_0002"), BIRCH),
        (("dark_oak", "dark_oak_leaf_litter", "pale_oak", "pale_oak_bonemeal", "pale_oak_creaking"), DARK_OAK),
        (("swamp_oak",), SWAMP_OAK),
        (("jungle_tree", "jungle_tree_no_vine"), JUNGLE),
        # Vanilla's shapes, but without bare tops.
        (("spruce", "pine", "mega_spruce", "mega_pine", "mega_jungle_tree"), {}),
    )
    for kind in kinds
}

if __name__ == "__main__":
    source = Path(sys.argv[1]) / "worldgen/feature"
    for name, shape in SHAPES.items():
        tree = json.loads((source / f"{name}.json").read_text())
        # First, because bees and vines need to know where the leaves are.
        tree["decorators"] = [{"type": "from-ashes:leafy_wood"}] + tree["decorators"]
        (TARGET / f"{name}.json").write_text(json.dumps({**tree, **shape}, indent=2) + "\n", newline="\n")
