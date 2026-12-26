"""Writes the models and the block state of the unfinished boat. Run: python art/boat_models.py

Half a boat, cut out of a log that lies along z. The other half is to the north, so the closed end is in the south.
"""
import json
from pathlib import Path

ASSETS = Path(__file__).resolve().parent.parent / "src/main/resources/assets/from-ashes"
WOODS = ("oak", "spruce", "birch", "jungle", "acacia", "cherry", "dark_oak", "pale_oak", "mangrove", "poplar")
# See wood_textures.py. A wood here also needs a line in BoatWood.
OURS = ("walnut", "olive", "fruitwood", "sweet_cherry", "date_palm",
        "pine", "beech", "ash", "willow", "lime", "maple", "alder", "yew", "holm_oak", "laurel", "ebony")
# How high the wood still stands inside.
FLOORS = {"cut": 9, "hollow": 6, "charred": 4}
TURNS = {"north": 0, "east": 90, "south": 180, "west": 270}


def box(x0, y0, z0, x1, y1, z1, skip=(), **textures):
    """Bark runs along the boat. Textures by face, and bark for the rest."""
    sizes = {
        "north": ([16 - x1, 16 - y1, 16 - x0, 16 - y0], 0), "south": ([x0, 16 - y1, x1, 16 - y0], 0),
        "west": ([y0, z0, y1, z1], 90), "east": ([y0, z0, y1, z1], 90),
        "up": ([x0, z0, x1, z1], 0), "down": ([x0, 16 - z1, x1, 16 - z0], 0),
    }
    faces = {}
    for name, (uv, turn) in sizes.items():
        if name not in skip:
            faces[name] = {"uv": uv, "texture": "#" + textures.get(name, "bark")} | ({"rotation": turn} if turn else {})
    return {"from": [x0, y0, z0], "to": [x1, y1, z1], "faces": faces}


def half(floor):
    return [
        box(1, 0, 0, 15, floor, 13, skip=("north",), up="inside"),
        box(0, 3, 0, 3, 13, 13, skip=("north",), up="cut", east="inside"),
        box(13, 3, 0, 16, 13, 13, skip=("north",), up="cut", west="inside"),
        box(1, 1, 13, 15, 13, 15, up="cut", north="inside", south="end"),
        box(3, 3, 15, 13, 12, 16, up="cut", south="end"),
    ]


def write(path, content):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(content, indent=1) + "\n", newline="\n")


def main():
    parts = []
    for stage, floor in FLOORS.items():
        write(ASSETS / f"models/block/boat/{stage}.json", {"parent": "minecraft:block/block", "textures": {"particle": "#bark"}, "elements": half(floor)})
        for wood in WOODS + OURS:
            mod = "from-ashes" if wood in OURS else "minecraft"
            inside = "from-ashes:block/charred_wood" if stage == "charred" else f"{mod}:block/stripped_{wood}_log"
            write(ASSETS / f"models/block/boat/{wood}_{stage}.json", {"parent": f"from-ashes:block/boat/{stage}", "textures": {
                "bark": f"{mod}:block/{wood}_log", "end": f"{mod}:block/{wood}_log_top", "cut": f"{mod}:block/stripped_{wood}_log", "inside": inside}})
            for facing, turn in TURNS.items():
                model = {"model": f"from-ashes:block/boat/{wood}_{stage}"} | ({"y": turn} if turn else {})
                parts.append({"when": {"facing": facing, "stage": stage, "wood": wood}, "apply": model})
    flames = []
    for angle in (45, -45):
        flames.append({"from": [3, 6, 7], "to": [13, 17, 7], "shade": False, "rotation": {"origin": [8, 8, 7], "axis": "y", "angle": angle},
                       "faces": {side: {"uv": [0, 0, 16, 16], "texture": "#fire"} for side in ("north", "south")}})
    write(ASSETS / "models/block/boat/fire.json", {"textures": {"fire": "minecraft:block/campfire_fire", "particle": "minecraft:block/campfire_fire"}, "elements": flames})
    for facing, turn in TURNS.items():
        parts.append({"when": {"facing": facing, "lit": "true"}, "apply": {"model": "from-ashes:block/boat/fire"} | ({"y": turn} if turn else {})})
    write(ASSETS / "blockstates/unfinished_boat.json", {"multipart": parts})


if __name__ == "__main__":
    main()
