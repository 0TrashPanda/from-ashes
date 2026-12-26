"""Gives every tree its shape, vanilla's and ours. Run from the project root with the folder of vanilla's data (data/minecraft):
python art/tree_shapes.py <folder>

Only the trunk and the crown are changed. What a tree is made of, its bees and vines and the leaves on the ground stay as they are,
so after an update of the game this can be run again.
"""
import json
import sys
from pathlib import Path

TARGET = Path("src/main/resources/data/minecraft/worldgen/feature")
OURS = Path("src/main/resources/data/from-ashes/worldgen/feature")


def spread(low, high):
    return low if low == high else {"type": "minecraft:uniform", "min_inclusive": low, "max_inclusive": high}


def mostly(*weights):
    return {"type": "minecraft:weighted_list", "distribution": [{"data": data, "weight": weight} for data, weight in weights]}


def crown(radius, height, widest=0.4, offset=0, **more):
    """The leaves at the end of each limb. Offset 0 puts their middle on the wood of a crown three high."""
    return {"type": "from-ashes:round_crown", "radius": radius, "offset": offset, "height": height, "widest": widest, **more}


def tree(height, bare, count, lengths, rise, leaves, crooked=0.3, taller=0, hangs=None, weeps=None, **more):
    """
    height  shortest, and by how much it differs, twice
    bare    share of the trunk without limbs: alone, and between other trees
    lengths of the limbs, from the lowest to the highest
    rise    of a limb with each step out, from the trunk to its end
    hangs   how many of the leaves have twigs that hang from them, and how long
    weeps   the same for the curtain of a willow: how many, the shortest and the longest
    """
    base, a, b = height
    shape = {
        "trunk_placer": {
            "type": "from-ashes:limbed_trunk", "base_height": base, "height_rand_a": a, "height_rand_b": b,
            "limbs": {"count": spread(*count), "lengths": lengths, "rise": rise, "crooked": crooked},
            "taller_among_trees": taller, "bare": bare[0], "bare_among_trees": bare[1], **more,
        },
        "foliage_placer": leaves,
    }
    if hangs:
        shape["twigs"] = {"type": "from-ashes:hanging_twigs", "chance": hangs[0], "longest": hangs[1]}
    if weeps:
        shape["twigs"] = {"type": "from-ashes:weeping_twigs", "twigs": {"id": "from-ashes:weeping_twigs"}, "chance": weeps[0], "shortest": weeps[1], "longest": weeps[2]}
    return shape


CLUMP = crown(2, 3, uneven=0.25, hollows=2)
DOME = crown(2, 4, 0.35, offset=1, uneven=0.2, hollows=1)
AIRY = crown(mostly((1, 3), (2, 2)), 3, uneven=0.3, hollows=3)
SMALL = crown(1, 3, uneven=0.25, hollows=1)

# Wide, with heavy crooked limbs. The old ones are wider than they are tall.
OAK = tree((5, 2, 1), (0.4, 0.6), (4, 6), [3.2, 2.8, 1.5], [0.6, 0.2], CLUMP, crooked=0.9, taller=3)
OLD_OAK = tree((7, 2, 2), (0.3, 0.55), (6, 9), [5.0, 4.6, 3.2, 1.5], [0.7, 0.1, 0.3], CLUMP, crooked=1.0, taller=3, forks=0.35)
SWAMP_OAK = tree((5, 2, 1), (0.45, 0.6), (4, 6), [3.4, 3.0, 2.0], [0.7, 0.2, 0.0], CLUMP, crooked=1.0, taller=2)
DARK_OAK = tree((6, 2, 1), (0.5, 0.6), (5, 7), [3.6, 3.4, 2.4], [0.7, 0.2], crown(3, 3, uneven=0.2, side_radius=2), crooked=0.7, taller=1, great=True)
# Slim and light. Its thin twigs hang at the ends.
BIRCH = tree((8, 3, 1), (0.3, 0.5), (5, 7), [1.6, 2.0, 1.0], [1.0, 0.4], SMALL, taller=2, hangs=(0.35, 2))
TALL_BIRCH = tree((10, 3, 3), (0.35, 0.5), (6, 9), [1.6, 2.2, 1.0], [1.0, 0.4], SMALL, taller=2, hangs=(0.35, 2))
# A smooth bare trunk under a wide, closed dome.
BEECH = tree((9, 2, 1), (0.36, 0.62), (8, 10), [2.8, 3.4, 3.0, 1.8], [1.2, 0.5], DOME, taller=4)
# Its boughs go up, and light falls through.
ASH = tree((9, 3, 1), (0.35, 0.58), (5, 7), [2.6, 2.6, 1.6], [0.7, 1.6], AIRY, taller=3, forks=0.25)
# An egg, tall and thick.
LIME = tree((10, 2, 2), (0.2, 0.45), (10, 13), [2.0, 2.9, 2.8, 2.0, 1.0], [1.1, 0.6], DOME, taller=3)
MAPLE = tree((7, 1, 1), (0.33, 0.52), (8, 10), [2.0, 3.0, 2.6, 1.4], [0.9, 0.5], DOME, taller=3)
# Narrow and pointed, often a few from one foot.
ALDER = tree((9, 2, 1), (0.15, 0.35), (12, 15), [1.9, 1.5, 0.9, 0.5], [0.4, 0.1], SMALL, taller=2, feet=mostly((1, 3), (2, 2), (3, 1)))
# High and bare, with a flat crown.
PINE = tree((10, 3, 2), (0.76, 0.84), (5, 7), [2.4, 3.0, 2.4], [0.6, 0.2], crown(2, 2, 0.2, uneven=0.35, hollows=2), crooked=0.8, taller=3)
# Low, broad and dark, with boughs close to the ground.
YEW = tree((4, 1, 1), (0.3, 0.4), (6, 8), [3.6, 3.2, 1.6], [0.5, 0.0], CLUMP, crooked=0.7, taller=1, feet=mostly((1, 2), (2, 2), (3, 1)))
# A fountain: the limbs rise from the top of a short trunk, bend over and come down, and a curtain hangs from their ends.
WILLOW = tree((6, 1, 1), (0.55, 0.6), (9, 11), [4.6, 5.0, 5.4, 5.0], [1.0, 1.0, 0.6, 0.1, -0.5, -1.0], crown(2, 3, 0.4, uneven=0.2, hollows=1), crooked=0.25, taller=1, weeps=(0.95, 4, 8))
HOLM_OAK = tree((5, 1, 1), (0.45, 0.6), (6, 8), [2.6, 3.0, 2.2, 1.0], [0.6, 0.2], crown(2, 3, uneven=0.12, hollows=0), crooked=0.7, taller=2, feet=mostly((1, 4), (2, 1)))
LAUREL = tree((6, 1, 1), (0.2, 0.25), (9, 11), [1.6, 1.4, 1.0, 0.5], [0.4, 0.2], crown(1, 3, uneven=0.12, hollows=0), taller=1, feet=mostly((1, 3), (2, 1)))
SPRUCE = {
    "trunk_placer": {"type": "minecraft:straight_trunk_placer", "base_height": 8, "height_rand_a": 3, "height_rand_b": 3},
    "foliage_placer": {"type": "from-ashes:tiered_crown", "radius": mostly((2, 1), (3, 3)), "offset": spread(1, 2), "bare": 0.12},
}
GREAT_SPRUCE = {"foliage_placer": {"type": "from-ashes:tiered_crown", "radius": 4, "offset": 2, "bare": 0.2}}
# The trunk is long and bare, and the crown an umbrella above the others.
JUNGLE = tree((9, 4, 3), (0.8, 0.85), (4, 6), [2.6, 3.0, 2.4], [0.8, 0.3], crown(2, 2, 0.2, uneven=0.3, hollows=2), crooked=0.6, taller=2)
# Forked and flat, as if somebody had laid plates on it.
ACACIA = tree((5, 1, 1), (0.75, 0.75), (4, 5), [3.4, 3.0], [1.0, 0.5, 0.0], crown(2, 1, 0.5, offset=0, uneven=0.25, hollows=1), crooked=0.4, forks=0.6)

# Slender and dark, with a bare trunk and level tiers.
EBONY = tree((9, 2, 2), (0.4, 0.6), (7, 9), [2.4, 2.2, 1.6, 0.8], [0.4, 0.1], crown(2, 2, 0.3, uneven=0.2, hollows=1), taller=3)

# Fruit trees have a short trunk and a wide crown, so that a hand can reach it.
APPLE = tree((4, 1, 0), (0.5, 0.6), (6, 7), [2.4, 2.4, 1.4], [0.8, 0.3], CLUMP, crooked=0.9, taller=1)
PEAR = tree((6, 1, 1), (0.3, 0.4), (6, 8), [1.5, 1.6, 0.8], [1.2, 1.4], SMALL, taller=1)
PLUM = tree((4, 1, 0), (0.5, 0.6), (4, 6), [2.2, 1.8, 1.0], [0.9, 0.3], SMALL, crooked=0.8, taller=1)
CHERRY = tree((5, 2, 1), (0.4, 0.5), (5, 7), [2.4, 2.6, 1.4], [0.9, 0.5], AIRY, taller=2)
WALNUT = tree((7, 2, 1), (0.35, 0.5), (8, 10), [3.8, 4.2, 3.4, 1.8], [1.0, 0.5], DOME, crooked=0.6, taller=2)
FIG = tree((3, 1, 0), (0.6, 0.7), (5, 7), [3.2, 2.8, 1.8], [0.6, 0.0], crown(2, 2, 0.3, uneven=0.3, hollows=2), crooked=0.8, feet=mostly((1, 1), (2, 2), (3, 1)))
# Old and twisted, with a thin silver crown.
OLIVE = tree((5, 1, 0), (0.45, 0.5), (4, 6), [2.2, 2.0, 1.2], [0.8, 0.3], AIRY, crooked=1.4, bends=0.4, forks=0.6)

SHAPES = {
    kind: shape
    for kinds, shape in (
        (("oak", "oak_bees_0002_leaf_litter", "oak_bees_002", "oak_bees_005", "oak_leaf_litter"), OAK),
        (("fancy_oak", "fancy_oak_bees", "fancy_oak_bees_0002_leaf_litter", "fancy_oak_bees_002", "fancy_oak_bees_005", "fancy_oak_leaf_litter"), OLD_OAK),
        (("birch", "birch_bees_0002", "birch_bees_0002_leaf_litter", "birch_bees_002", "birch_bees_005", "birch_leaf_litter"), BIRCH),
        (("super_birch_bees", "super_birch_bees_0002"), TALL_BIRCH),
        (("dark_oak", "dark_oak_leaf_litter", "pale_oak", "pale_oak_bonemeal", "pale_oak_creaking"), DARK_OAK),
        (("swamp_oak",), SWAMP_OAK),
        (("jungle_tree", "jungle_tree_no_vine"), JUNGLE),
        (("spruce",), SPRUCE),
        (("mega_spruce",), GREAT_SPRUCE),
        (("acacia",), ACACIA),
    )
    for kind in kinds
}
# Vanilla's pine is our pine too, so that each keeps its own file and its own wood.
PINES = ("pine",)
OUR_SHAPES = {
    "pine": PINE, "beech": BEECH, "ash": ASH, "lime": LIME, "maple": MAPLE, "alder": ALDER, "yew": YEW, "willow": WILLOW, "holm_oak": HOLM_OAK, "laurel": LAUREL, "ebony": EBONY,
    "apple": APPLE, "pear": PEAR, "plum": PLUM, "cherry": CHERRY, "walnut": WALNUT, "fig": FIG, "olive": OLIVE,
}


def shaped(file, shape):
    return json.dumps(with_shape(json.loads(file.read_text()), shape), indent=2) + "\n"


def with_shape(tree, shape):
    tree["decorators"] = [decorator for decorator in tree["decorators"] if decorator["type"] not in ("from-ashes:hanging_twigs", "from-ashes:weeping_twigs")]
    twigs = shape.get("twigs")
    tree["decorators"] += [twigs] if twigs else []
    return {**tree, **{key: value for key, value in shape.items() if key != "twigs"}}


if __name__ == "__main__":
    source = Path(sys.argv[1]) / "worldgen/feature"
    for name, shape in SHAPES.items():
        (TARGET / f"{name}.json").write_text(shaped(source / f"{name}.json", shape), newline="\n")
    for name in PINES:
        (TARGET / f"{name}.json").write_text(shaped(TARGET / f"{name}.json", PINE), newline="\n")
    for name, shape in OUR_SHAPES.items():
        file = OURS / f"{name}_tree.json"
        file.write_text(shaped(file, shape), newline="\n")
        # Some have bees or litter only in the wild, so that tree is written in the place where it stands.
        wild = OURS.parent / f"placed_feature/{name}.json"
        placed = json.loads(wild.read_text()) if wild.exists() else {}
        if isinstance(placed.get("feature"), dict):
            placed["feature"] = with_shape(placed["feature"], shape)
            wild.write_text(json.dumps(placed, indent=2) + "\n", newline="\n")
