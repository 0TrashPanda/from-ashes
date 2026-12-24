"""Writes the models of the clay pots, and of the lamp made from a bowl. Run: python art/pottery_models.py

Every shape is a set of boxes, used three times: wet, dry and fired. Hollow parts are four walls and a floor.
"""
import json
from pathlib import Path

MODELS = Path(__file__).resolve().parent.parent / "src/main/resources/assets/from-ashes/models"


def box(x0, y0, z0, x1, y1, z1, texture="#clay"):
    def uv(a0, b0, a1, b1):
        return [a0, b0, a1, b1]

    return {
        "from": [x0, y0, z0], "to": [x1, y1, z1],
        "faces": {
            "north": {"uv": uv(16 - x1, 16 - y1, 16 - x0, 16 - y0), "texture": texture},
            "south": {"uv": uv(x0, 16 - y1, x1, 16 - y0), "texture": texture},
            "west": {"uv": uv(z0, 16 - y1, z1, 16 - y0), "texture": texture},
            "east": {"uv": uv(16 - z1, 16 - y1, 16 - z0, 16 - y0), "texture": texture},
            "up": {"uv": uv(x0, z0, x1, z1), "texture": texture},
            "down": {"uv": uv(x0, 16 - z1, x1, 16 - z0), "texture": texture},
        },
    }


def ring(low, high, y0, y1, thick=1):
    """Four walls around the middle of the block."""
    return [
        box(low, y0, low, high, y1, low + thick), box(low, y0, high - thick, high, y1, high),
        box(low, y0, low + thick, low + thick, y1, high - thick), box(high - thick, y0, low + thick, high, y1, high - thick),
    ]


SHAPES = {
    "bowl": [box(6, 0, 6, 10, 1, 10), box(5, 1, 5, 11, 2, 11)] + ring(4, 12, 2, 5),
    "jug": [box(6, 0, 6, 10, 1, 10), box(5, 1, 5, 11, 7, 11), box(6, 7, 6, 10, 8, 10)] + ring(6, 10, 8, 10) + ring(5, 11, 10, 11)
           + [box(11, 6, 7.5, 13, 7, 8.5), box(12, 3, 7.5, 13, 6, 8.5), box(11, 2, 7.5, 13, 3, 8.5)],
    "pot": [box(5, 0, 5, 11, 1, 11), box(4, 1, 4, 12, 2, 12)] + ring(3, 13, 2, 8) + ring(4, 12, 8, 9) + ring(3, 13, 9, 10)
           + [box(1.5, 6, 7, 3, 7, 9), box(13, 6, 7, 14.5, 7, 9)],
    "jar": [box(5, 0, 5, 11, 1, 11), box(4, 1, 4, 12, 3, 12), box(3, 3, 3, 13, 10, 13), box(4, 10, 4, 12, 12, 12), box(5, 12, 5, 11, 13, 11)],
}
LID = [box(4.5, 13, 4.5, 11.5, 14, 11.5), box(7, 14, 7, 9, 15, 9)]


def save(name, elements, textures, parent="minecraft:block/block"):
    path = MODELS / f"{name}.json"
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps({"parent": parent, "textures": textures, "elements": elements}, indent=1) + "\n", newline="\n")


def clay(texture):
    return {"clay": f"from-ashes:block/{texture}", "particle": f"from-ashes:block/{texture}"}


def main():
    for shape, boxes in SHAPES.items():
        whole = boxes + (LID if shape == "jar" else [])
        for state, texture in (("wet", "clay_wet"), ("dry", "clay_dry"), ("fired", "pottery")):
            save(f"block/pottery/{shape}_{state}", whole, clay(texture))
    for amount in range(1, 9):
        # Wider when there is more to come of it, and always one coil higher.
        low = 5 if amount < 3 else 4 if amount < 6 else 3
        high = 16 - low
        walls = ring(low, high, 1.5, 1 + 1.25 * amount, 1.5) if amount > 1 else []
        save(f"block/pottery/work_{amount}", [box(low, 0, low, high, 1.5, high)] + walls, clay("clay_wet"))

    def log(x0, y0, z0, x1, y1, z1, along):
        side = {"texture": "#bark", "uv": [0, 0, 4, 16]}
        element = box(x0, y0, z0, x1, y1, z1)
        for name, face in element["faces"].items():
            end = name in (("north", "south") if along == "z" else ("east", "west"))
            face.update({"texture": "#end", "uv": [6, 6, 10, 10]} if end else dict(side))
            if not end and (along == "x" or name in ("east", "west")):
                face["rotation"] = 90
        return element

    wood = {"bark": "minecraft:block/oak_log", "end": "minecraft:block/oak_log_top", "particle": "minecraft:block/oak_log"}
    lower = [log(0, 0, 0, 3, 4, 16, "z"), log(13, 0, 0, 16, 4, 16, "z"), log(3, 0, 0, 13, 3, 3, "x"), log(3, 0, 13, 13, 3, 16, "x")]
    upper = [log(0, 4, 1, 16, 8, 4, "x"), log(0, 4, 12, 16, 8, 15, "x"), log(1, 8, 0, 4, 12, 16, "z"), log(12, 8, 0, 15, 12, 16, "z"), log(0, 11, 6, 16, 14, 10, "x")]
    save("block/pottery/logs_1", lower, wood)
    save("block/pottery/logs_2", lower + upper, wood)
    planes = []
    for angle in (45, -45):
        planes.append({"from": [1, 1, 8], "to": [15, 17, 8], "shade": False, "rotation": {"origin": [8, 8, 8], "axis": "y", "angle": angle},
                       "faces": {side: {"uv": [0, 0, 16, 16], "texture": "#fire"} for side in ("north", "south")}})
    # Two poles beside the campfire, and a stick across that the pot hangs from.
    poles = [box(0, -16, 7.25, 1.5, 15, 8.75, "#stick"), box(14.5, -16, 7.25, 16, 15, 8.75, "#stick"), box(-0.5, 13, 7, 16.5, 14.5, 8.5, "#bar"),
             box(2, 6.5, 7.75, 2.5, 13, 8.25, "#cord"), box(13.5, 6.5, 7.75, 14, 13, 8.25, "#cord")]
    for pole in poles[:2]:
        for face in pole["faces"].values():
            face["uv"] = [2, 0, 4, 16]
    for face in poles[2]["faces"].values():
        face["uv"] = [0, 4, 16, 6]
    save("block/pottery/pot_poles", poles, {"stick": "from-ashes:block/trap_stick", "bar": "from-ashes:block/trap_bar", "cord": "from-ashes:block/snare_cord",
                                             "particle": "from-ashes:block/trap_stick"})
    for content, height in (("water", 7.5), ("raw", 7.5), ("stew", 7.5), ("salt", 2.2)):
        surface = {"from": [4, height, 4], "to": [12, height, 12], "faces": {"up": {"uv": [4, 4, 12, 12], "texture": "#content"}}}
        save(f"block/pottery/pot_{content}", [surface], {"content": f"from-ashes:block/pot_{content}", "particle": f"from-ashes:block/pot_{content}"})
    # Coloured by the game.
    surface = {"from": [4, 7.5, 4], "to": [12, 7.5, 12], "faces": {"up": {"uv": [4, 4, 12, 12], "texture": "#content", "tintindex": 0}}}
    save("block/pottery/pot_dye", [surface], {"content": "from-ashes:block/pot_dye", "particle": "from-ashes:block/pot_dye"})
    for lumps, height in ((1, 2.4), (2, 3.2), (3, 4)):
        surface = {"from": [5, height, 5], "to": [11, height, 11], "faces": {"up": {"uv": [5, 5, 11, 11], "texture": "#fat"}}}
        save(f"block/lamp/fat_{lumps}", [surface], {"fat": "from-ashes:block/lamp_fat", "particle": "from-ashes:block/lamp_fat"})
    for state in ("wick", "wick_lit"):
        wick = box(7.5, 2, 7.5, 8.5, 7, 8.5, "#wick")
        for name, face in wick["faces"].items():
            face["uv"] = [7, 10, 8, 11] if name == "up" else [7, 10, 8, 15]
        save(f"block/lamp/{state}", [wick], {"wick": f"from-ashes:block/lamp_{state}", "particle": f"from-ashes:block/lamp_{state}"})
    save("block/pottery/fire", planes, {"fire": "minecraft:block/campfire_fire", "particle": "minecraft:block/campfire_fire"})


if __name__ == "__main__":
    main()
