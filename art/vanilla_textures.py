"""Redraws the vanilla textures that look out of place next to the mod's. Run: python art/vanilla_textures.py

Same rules as generate_textures.py. Drawn from scratch, not recoloured from Minecraft's files.
"""
import random
import zlib
from pathlib import Path

from PIL import Image

from generate_textures import carve, layered, noise, palette, quantize, water_bowl

TEXTURES = Path(__file__).resolve().parent.parent / "src/main/resources/assets/minecraft/textures"

DIRT = palette("54433a 64503f 735c49 806853 8d745e 9a8f82")
CLAY = palette("858b91 8f9498 989c9e a1a4a4 abacaa")
SAND = {"": palette("b3a282 bfae8d c9b999 d2c3a5 dccfb4"), "red_": palette("8d654c 997055 a57b5f b0876b bc9479")}
AMETHYST = palette("4b3d66 65538a 7e6ba3 9886b8 b6a5cd ddd1e6")


def rng_for(name):
    return random.Random(zlib.crc32(name.encode()))


def dirt(colors=DIRT):
    return layered("dirt", colors, (10, 18, 27, 28, 16, 1.5), ((2, 2, 0.6), (2, 1, 0.4), (1, 1, 0.9)))


def coarse_dirt():
    image = dirt(palette("463a33 55463a 655343 736050 836e5c 8d847a"))
    colors = palette("5b5650 77716a 918a81")
    for x, y, wide in ((2, 2, 3), (9, 1, 2), (13, 5, 3), (5, 6, 2), (1, 10, 2), (8, 9, 3), (12, 12, 2), (4, 14, 3)):
        for dx in range(wide):
            image.putpixel(((x + dx) % 16, y), colors[2 if dx < wide - 1 else 1])
            image.putpixel(((x + dx) % 16, y + 1), colors[1 if dx == 0 else 0])
    return image


def rooted_dirt():
    image = dirt()
    dark, light = palette("6f5a45 a5927a")
    rng = rng_for("roots")
    for start in (1, 5, 10, 14):
        x = start
        for y in range(16):
            if rng.random() < 0.75:
                image.putpixel((x % 16, y), light)
                if rng.random() < 0.5:
                    image.putpixel(((x + 1) % 16, y), dark)
            x += rng.choice((-1, 0, 0, 1))
    return image


def fringe(name, low, high):
    """How far something hangs down over the side of a block, for each column."""
    rng = rng_for(name)
    result = []
    for x in range(16):
        result.append(rng.randint(low, high) if x % 2 == 0 or rng.random() < 0.6 else result[-1])
    return result


def topped(name, colors, low, high, overlay=False):
    """Dirt with something on top. An overlay holds only the top, in grey, for the biome's grass colour."""
    image = Image.new("RGBA", (16, 16)) if overlay else dirt()
    depth = fringe(name, low, high)
    grain = noise(rng_for(name + "grain"), 2, 1)
    for x in range(16):
        for y in range(depth[x]):
            shade = int(grain(x, y) * (len(colors) - 1) + 0.5)
            image.putpixel((x, y), colors[0 if y == depth[x] - 1 else max(1, shade)])
        if not overlay:
            r, g, b, a = image.getpixel((x, depth[x]))
            image.putpixel((x, depth[x]), (r * 4 // 5, g * 4 // 5, b * 4 // 5, a))
    return image


def farmland(colors):
    grain = noise(rng_for("farmland"), 1, 4)
    fine = noise(rng_for("farmland fine"), 1, 1)
    height = (0.0, 0.5, 1.0, 0.6)
    values = {(x, y): height[x % 4] + 0.5 * grain(x, y) + 0.3 * fine(x, y) for x in range(16) for y in range(16)}
    return quantize(values, colors, (16, 22, 24, 22, 13, 3))


def gravel():
    """Rounded pebbles of all the rocks around, washed together."""
    rng = rng_for("gravel6")
    stones = [palette(p) for p in ("68686a 7d7d7e 8f8f8f 9f9e9c", "6d655f 82786f 958b81 a59b90", "565659 68696b 797a7b 8b8b8b", "77736c 8d897f a09b90 b0aba0")]
    seeds = []
    while len(seeds) < 34:
        spot = rng.randrange(16), rng.randrange(16)
        if all(min((spot[0] - s[0]) % 16, (s[0] - spot[0]) % 16) + min((spot[1] - s[1]) % 16, (s[1] - spot[1]) % 16) > 2 for s, _ in seeds) or rng.random() < 0.02:
            seeds.append((spot, rng.choice(stones)))
    image = Image.new("RGBA", (16, 16))
    for x in range(16):
        for y in range(16):
            near = []
            for (sx, sy), colors in seeds:
                dx, dy = (x - sx + 8) % 16 - 8, (y - sy + 8) % 16 - 8
                near.append(((dx * dx * 0.7 + dy * dy) ** 0.5, dy + 0.5 * dx, colors))
            near.sort(key=lambda n: n[0])
            gap, side, colors = near[1][0] - near[0][0], near[0][1], near[0][2]
            shade = 0 if gap < 0.45 and side > 0 else 3 if side < -0.8 else 2 if side < 0.6 else 1
            image.putpixel((x, y), colors[shade])
    return image


def sand(colors):
    return layered("sand", colors, (7, 22, 38, 24, 9), ((4, 2, 0.35), (2, 1, 0.5), (1, 1, 0.7)))


def sandstone(colors, part):
    """Vanilla's sandstone blocks: a smooth cap, and beds of sand turned to stone below it."""
    smooth = layered("sandstone top", colors, (2, 18, 46, 28, 6), ((8, 2, 0.6), (4, 1, 0.7), (1, 1, 0.3)))
    if part == "top":
        return smooth
    beds = layered("sandstone beds", colors, (9, 22, 34, 25, 10), ((8, 2, 0.7), (4, 1, 0.9), (2, 1, 0.5), (1, 1, 0.3)))
    if part == "bottom":
        return beds
    image = beds if part == "side" else smooth.copy()
    dark, light = colors[0], colors[4]
    for x in range(16):
        for y in range(3):
            image.putpixel((x, y), smooth.getpixel((x, y)))
        image.putpixel((x, 0), light)
        image.putpixel((x, 3), dark)
        image.putpixel((x, 15), dark if part != "side" else image.getpixel((x, 15)))
    if part == "chiseled":
        # A sun over a horizon.
        for y, row in enumerate(("......####......", "....##....##....", "...#...##...#...", "...#..####..#...", "...#..####..#...", "...#...##...#...",
                                 "....##....##....", "......####......", "................", ".####.####.####.")):
            for x, char in enumerate(row):
                if char == "#":
                    image.putpixel((x, y + 5), dark)
                    if y + 6 < 15 and image.getpixel((x, y + 6)) != dark:
                        image.putpixel((x, y + 6), light)
    return image


def clay():
    return layered("clay", CLAY, (8, 24, 36, 24, 8), ((8, 4, 0.5), (4, 2, 0.6), (2, 1, 0.4)))


def crystal(colors, base, tip, width):
    """A six-sided crystal as three lit faces, from the middle of its base to its tip."""
    (bx, by), (tx, ty) = base, tip
    length = ((tx - bx) ** 2 + (ty - by) ** 2) ** 0.5
    ux, uy = (tx - bx) / length, (ty - by) / length
    px, py = -uy, ux
    if px > 0:
        px, py = -px, -py
    half = width / 2
    shoulder = length - width * 0.9

    def at(along, across):
        return bx + ux * along + px * across, by + uy * along + py * across

    return carve(colors, [
        (3, [at(0, half), at(shoulder, half), at(length, 0), at(shoulder, -half), at(0, -half)]),
        (4, [at(0, half), at(shoulder, half), at(length, 0), at(shoulder, half * 0.2), at(0, half * 0.2)]),
        (2, [at(0, -half * 0.2), at(shoulder, -half * 0.2), at(length, 0), at(shoulder, -half), at(0, -half)]),
        (1, [at(0, -half * 0.65), at(shoulder * 0.8, -half * 0.65), at(shoulder * 0.8, -half), at(0, -half)]),
        (1, [at(0, half), at(length * 0.2, half), at(length * 0.12, -half), at(0, -half)]),
        (5, [at(shoulder * 0.55, half * 0.8), at(shoulder, half * 0.8), at(length, 0), at(shoulder * 0.9, half * 0.2)]),
    ], outline=False)


def crystals(*shapes):
    image = Image.new("RGBA", (16, 16))
    for base, tip, width in shapes:
        image.alpha_composite(crystal(AMETHYST, base, tip, width))
    return image


def shard():
    """A single crystal, with the outline items have."""
    inside = crystals(((4, 12), (13, 2.5), 5))
    image = Image.new("RGBA", (16, 16))
    for x in range(16):
        for y in range(16):
            for dx, dy, shade in ((-1, 0, 0), (0, -1, 0), (1, 0, 1), (0, 1, 1)):
                if 0 <= x + dx < 16 and 0 <= y + dy < 16 and inside.getpixel((x + dx, y + dy))[3]:
                    image.putpixel((x, y), palette("33294a 4b3d66")[shade])
    image.alpha_composite(inside)
    return image


def amethyst_block(budding=False):
    """Crystals grown into each other, seen as flat faces that catch the light differently."""
    rng = rng_for("amethyst4")
    seeds = [(rng.uniform(0, 16), rng.uniform(0, 16), rng.uniform(0.6, 1.8), rng.choice((1, 2, 2, 3, 3, 4))) for _ in range(34)]
    image = Image.new("RGBA", (16, 16))
    owner = {}
    for x in range(16):
        for y in range(16):
            def far(seed):
                dx, dy = (x - seed[0] + 8) % 16 - 8, (y - seed[1] + 8) % 16 - 8
                along, across = dx * 0.7 + dy * -0.7, dx * 0.7 + dy * 0.7
                return (along / seed[2]) ** 2 + (across * seed[2] * 0.8) ** 2
            owner[x, y] = min(range(len(seeds)), key=lambda i: far(seeds[i]))
    for (x, y), seed in owner.items():
        shade = seeds[seed][3]
        if owner[(x - 1) % 16, y] != seed and owner[x, (y - 1) % 16] != seed:
            shade += 1
        elif owner[(x + 1) % 16, y] != seed and owner[x, (y + 1) % 16] != seed:
            shade -= 1
        image.putpixel((x, y), AMETHYST[max(0, min(5, shade))])
    if budding:
        for y, row in enumerate(("..4..", ".3.4.", "3.0.2", ".2.1.", "..1..")):
            for x, char in enumerate(row * 1):
                if char != ".":
                    for ox, oy in ((2, 2), (9, 8), (12, 1), (3, 11)):
                        image.putpixel(((x + ox) % 16, (y + oy) % 16), AMETHYST[int(char) if char != "4" else 5])
    return image


def flint():
    """A flake off a nodule, with a bit of its chalky rind left."""
    image = carve(palette("171618 272628 38373a 4d4c4f 69686b 949296"), [
        (2, [(3, 11), (4, 6), (8, 2), (12, 3), (14, 8), (11, 13), (6, 14)]),
        (3, [(4, 10), (5, 6), (8, 3), (9, 6), (6, 11)]),
        (4, [(6, 6), (8, 3), (10, 4), (9, 6), (7, 9)]),
        (5, [(8, 3), (10, 4), (9, 6), (8, 6)]),
        (1, [(10, 4), (12, 4), (13, 8), (10, 8)]),
        (3, [(10, 8), (13, 8), (11, 12), (9, 11)]),
        (1, [(6, 11), (9, 11), (10, 13), (7, 14)]),
    ])
    for (x, y), color in zip(((3, 10), (4, 11), (4, 12), (5, 13), (5, 12)), palette("8f8c84 b3b0a4 9d9a90 8f8c84 a9a69b")):
        image.putpixel((x, y), color)
    return image


def clay_ball():
    colors = palette("4f555b 6f767c 878d92 9a9e9f acaeac c3c3be")
    return carve(colors, [
        (3, [(2, 10), (3, 6), (6, 3), (10, 3), (13, 6), (14, 10), (11, 14), (5, 14)]),
        (4, [(3, 9), (4, 6), (7, 4), (10, 4), (9, 8), (5, 10)]),
        (5, [(5, 7), (6, 5), (9, 4), (8, 6)]),
        (2, [(5, 12), (10, 10), (13, 8), (13, 11), (10, 13), (6, 13)]),
    ], 0.18, "clay ball")


def save(image, path):
    target = TEXTURES / f"{path}.png"
    target.parent.mkdir(parents=True, exist_ok=True)
    image.save(target)


def main():
    save(dirt(), "block/dirt")
    save(coarse_dirt(), "block/coarse_dirt")
    save(rooted_dirt(), "block/rooted_dirt")
    grass = palette("6d6d6d 828282 949494 a5a5a5 b4b4b4")
    save(topped("grass", grass, 2, 4, overlay=True), "block/grass_block_side_overlay")
    save(topped("grass", palette("4c6238 5a7343 66804c 708b54 7b965d"), 2, 4), "block/grass_block_side")
    save(topped("snow", palette("b9c6cc dbe5e8 e9f0f1 f3f7f7 fcfdfd"), 4, 6), "block/grass_block_snow")
    save(topped("podzol", palette("3b2d20 4e3a25 5f482c 6d5333 7d613d"), 2, 5), "block/podzol_side")
    save(topped("mycelium", palette("514a4d 625a5e 71686c 80777a 908789"), 2, 5), "block/mycelium_side")
    save(topped("path", palette("6d5c3b 7f6c45 8d794e 9a8558 a89466"), 2, 3), "block/dirt_path_side")
    save(layered("path top", palette("76643f 85714a 917d53 9d885c aa956a"), (8, 22, 34, 26, 10), ((4, 2, 0.4), (2, 1, 0.5), (1, 1, 0.5))), "block/dirt_path_top")
    save(farmland(palette("5b4838 6c5644 7b6350 896f5a 967c66 a38a74")), "block/farmland")
    save(farmland(palette("2e221b 3b2c22 47362a 524033 5e4a3c 6b5647")), "block/farmland_moist")
    save(gravel(), "block/gravel")
    save(clay(), "block/clay")
    for prefix, colors in SAND.items():
        save(sand(colors), f"block/{prefix}sand")
        for part, name in (("side", ""), ("top", "_top"), ("bottom", "_bottom")):
            save(sandstone(colors, part), f"block/{prefix}sandstone{name}")
        for part in ("cut", "chiseled"):
            save(sandstone(colors, part), f"block/{part}_{prefix}sandstone")

    save(amethyst_block(), "block/amethyst_block")
    save(amethyst_block(budding=True), "block/budding_amethyst")
    save(crystals(((4, 16), (1.5, 8), 4), ((12, 16), (14.5, 7), 4), ((8, 17), (8, 0.5), 6)), "block/amethyst_cluster")
    save(crystals(((5, 16), (3, 10), 3.5), ((11, 16), (13, 9), 3.5), ((8, 17), (8, 5), 5)), "block/large_amethyst_bud")
    save(crystals(((6, 16.5), (4, 12), 3), ((10, 16.5), (12, 11), 3), ((8, 17), (8, 9), 4)), "block/medium_amethyst_bud")
    save(crystals(((6, 17), (5, 13), 3), ((10, 17), (11, 13), 3), ((8, 17.5), (8, 12), 3)), "block/small_amethyst_bud")
    save(shard(), "item/amethyst_shard")
    save(flint(), "item/flint")
    save(clay_ball(), "item/clay_ball")
    save(water_bowl("empty"), "item/bowl")
    for stew in ("mushroom_stew", "rabbit_stew", "beetroot_soup", "suspicious_stew"):
        save(water_bowl(stew), f"item/{stew}")


if __name__ == "__main__":
    main()
