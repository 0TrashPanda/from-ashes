"""Writes the world generation files of the big land, from the vanilla ones.

    python scripts/big_land.py <folder or jar with vanilla's data/minecraft>

Everything that depends on the shape of the land is copied under our own name, so that worlds with vanilla's shape are left alone.
Run it again after a Minecraft update, or to change the height of the world.
"""
import json
import os
import sys
import zipfile

MIN_Y, HEIGHT = -64, 576
TOP = MIN_Y + HEIGHT
OUT = os.path.join(os.path.dirname(__file__), "..", "src", "main", "resources", "data")
OURS = "from-ashes:big_land/"
VANILLA = "minecraft:overworld/"
# Made by the land itself instead of vanilla's noises.
FIELDS = ["continents", "erosion", "ridges", "factor"]
COPIED = ["depth", "preliminary_surface_level", "chunk_surface_level", "sloped_cheese", "final_density"]


def read(path):
    if os.path.isdir(sys.argv[1]):
        with open(os.path.join(sys.argv[1], path), encoding="utf8") as file:
            return json.load(file)
    with zipfile.ZipFile(sys.argv[1]) as jar:
        return json.loads(jar.read("data/minecraft/" + path))


def write(namespace, path, data):
    path = os.path.join(OUT, namespace, path)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf8", newline="\n") as file:
        json.dump(data, file, indent=2)
        file.write("\n")


def land(field):
    return {"type": "from-ashes:land", "field": field}


def ours(data):
    """Points a vanilla function to our land and to the higher world."""
    if isinstance(data, list):
        return [ours(value) for value in data]
    if isinstance(data, str):
        name = data.removeprefix(VANILLA)
        if name == "jaggedness":
            return 0.0
        return OURS + name if data.startswith(VANILLA) and name in FIELDS + COPIED + ["offset", "temperature"] else data
    if not isinstance(data, dict):
        return data
    if data.get("type") == "minecraft:gradient" and data.get("axis") == "y":
        if data["to_coordinate"] == 320:
            # The height itself: one unit is 128 blocks.
            return data | {"to_coordinate": TOP, "to_value": 1.5 - HEIGHT / 128}
        if data["from_coordinate"] == 240:
            # Nothing may reach the top of the world.
            return data | {"from_coordinate": TOP - 16, "to_coordinate": TOP}
    if data.get("type") == "minecraft:clamp" and data.get("max") == 320.0:
        data = data | {"max": float(TOP)}
    return {ours(key) if key.startswith(VANILLA) else key: ours(value) for key, value in data.items()}


for name in FIELDS:
    write("from-ashes", f"worldgen/density_function/big_land/{name}.json", {"type": "minecraft:cache", "input": land(name)})
write("from-ashes", "worldgen/density_function/big_land/offset.json", {
    "type": "minecraft:cache",
    "input": {"type": "minecraft:add", "left": land("offset"), "right": {
        "type": "minecraft:mul", "left": land("steps"), "right": {"type": "from-ashes:landforms", "land": land("offset")},
    }},
})
write("from-ashes", "worldgen/density_function/big_land/start.json", land("start"))
write("from-ashes", "worldgen/density_function/big_land/temperature.json", {
    "type": "minecraft:sub", "left": "minecraft:overworld/temperature", "right": land("cooling"),
})
for name in COPIED:
    data = read(f"worldgen/density_function/overworld/{name}.json")
    if name == "depth":
        data = {"type": "minecraft:add", "left": {"type": "minecraft:gradient", "axis": "y", "from_coordinate": MIN_Y, "from_value": 1.5,
                                                   "to_coordinate": 320, "to_value": -1.5}, "right": VANILLA + "offset"}
    write("from-ashes", f"worldgen/density_function/big_land/{name}.json", ours(data))

settings = ours(read("worldgen/noise_settings/overworld.json"))
settings["noise"]["height"] = HEIGHT
settings["spawn_target"] = [{OURS + "start": [0.99, 1.0], OURS + "temperature": [-0.15, 0.15]}]
write("from-ashes", "worldgen/noise_settings/overworld.json", settings)

dimension = read("dimension_type/overworld.json")
dimension["height"] = dimension["logical_height"] = HEIGHT
write("from-ashes", "dimension_type/overworld.json", dimension)

preset = read("worldgen/world_preset/normal.json")
preset["dimensions"]["minecraft:overworld"]["type"] = "from-ashes:overworld"
preset["dimensions"]["minecraft:overworld"]["generator"]["settings"] = "from-ashes:overworld"
write("minecraft", "worldgen/world_preset/normal.json", preset)
