"""Draws the mod's textures. Run from the project root: python art/generate_textures.py

The rules, taken from how vanilla textures work:
- a handful of colours per texture, picked by hand, with cooler shadows and warmer highlights;
- pixels in short runs and clumps, never loose noise;
- low contrast in the ground. Minerals are a few dull flecks: you notice them up close, not from a hill away;
- items lit from the top left, with a dark outline that is darkest at the bottom right.

Everything is original. Items that come in every material are grey, because the game multiplies them with the material's
colour. Hand-drawn art can replace any file; then remove it here.
"""
import math
import random
import zlib
from pathlib import Path

from PIL import Image

TEXTURES = Path(__file__).resolve().parent.parent / "src/main/resources/assets/from-ashes/textures"


def palette(text):
    return [tuple(int(c[i:i + 2], 16) for i in (0, 2, 4)) + (255,) for c in text.split()]


# From dark to light.
ROCKS = {
    "limestone": palette("8f8c84 9d9a90 a9a69b b3b0a4 bebbae c9c6b9"),
    "sandstone": palette("8a5a41 99674a a77454 b38060 be8e6d c99d7d"),
    "granite": palette("565253 7a706e 8f7f7a 9d8b84 a69b96 b8b0aa"),
    "basalt": palette("393a40 434449 4c4d52 55565a 5f6063 6b6b6c"),
}
MINERALS = {
    "flint": palette("55555a 626166 6f6e72 7d7c7e d0cdc0"),
    "hematite": palette("5a3a33 66443a 724e43 7f594c 93705f"),
    "native_copper": palette("44443f 63503f 7d5f4c 936e58 ab866d"),
    "malachite": palette("3d4a45 47584f 53695e 62796c 768b7e"),
    "pyrite": palette("62543f 7a694a 927e56 ab9666 c8b586"),
    "quartz": palette("a19d99 b1ada8 c0bcb6 cdcac4 dbd8d3"),
    "calcite": palette("9e998e b0aba0 c0bcb0 cfccc1 dedbd2"),
}
SOILS = {
    # What each rock weathers into, always darker and browner than the rock: red clay, warm sandy loam, grey-brown grit, and dark crumbly earth.
    "limestone": palette("422419 532f22 643b2b 734735 815341 90614e"),
    "sandstone": palette("4c3423 5e422d 6f5038 7e5d43 8c6a4f 9a785c"),
    "granite": palette("3c2f25 4c3c2f 5c4a3a 6b5745 7a6552 897562"),
    "basalt": palette("231b17 30261f 3c3029 483a32 54453c 615148"),
}
CHUNKS = {
    "limestone": palette("55524b 77746a 928f84 a9a69a bebbaf d3d0c5"),
    "sandstone": palette("52301f 754a33 97664a ad7a5b c2916f d8ae8e"),
    "granite": palette("403a3b 645a5a 82756f 998b84 ada099 c8beb7"),
    "basalt": palette("1f2025 313238 43444a 55565b 696a6d 838384"),
    "obsidian": palette("0d0b12 17141f 221d2e 30293f 483f5b 756a8b"),
    "flint": palette("171618 272628 38373a 4d4c4f 69686b 949296"),
    "hematite": palette("291b1a 422c29 5b3d37 734f46 8c665a ab8879"),
    "native_copper": palette("33241f 543a30 755242 926a54 b0866c cfab90"),
    "malachite": palette("1c2923 2e4138 405a4d 547263 6d8b7b 93aa9b"),
    "pyrite": palette("2f2519 51432b 776540 9b8556 bca66e e0ce9d"),
    "quartz": palette("58545a 827e83 a7a3a5 c4c1c0 dad8d5 f2f0ed"),
}
GREY = palette("3c3a40 625f66 89868b adabae d0cecf f4f3f1")
PLANT = palette("38391f 55572f 716f3f 8b8852 a5a06a bdb688")
WOOD = palette("281e0b 49361a 684e25 896a35 9c7d48")


def noise(rng, cell_x, cell_y):
    """Smooth 16x16 noise that tiles."""
    w, h = 16 // cell_x, 16 // cell_y
    grid = [[rng.random() for _ in range(w)] for _ in range(h)]

    def ease(t):
        return t * t * (3 - 2 * t)

    def at(x, y):
        x0, y0 = x // cell_x, y // cell_y
        tx, ty = ease(x % cell_x / cell_x), ease(y % cell_y / cell_y)
        top = grid[y0 % h][x0 % w] * (1 - tx) + grid[y0 % h][(x0 + 1) % w] * tx
        low = grid[(y0 + 1) % h][x0 % w] * (1 - tx) + grid[(y0 + 1) % h][(x0 + 1) % w] * tx
        return top * (1 - ty) + low * ty

    return at


def quantize(values, colors, shares):
    """The darkest share of the pixels gets the first colour, and so on. Keeps the balance the same whatever the noise did."""
    order = sorted(values, key=values.get)
    image = Image.new("RGBA", (16, 16))
    total, done = sum(shares), 0
    limits = []
    for share in shares:
        done += share / total * len(order)
        limits.append(done)
    for i, pos in enumerate(order):
        image.putpixel(pos, colors[next(k for k, limit in enumerate(limits) if i < limit + 1e-6)])
    return image


def layered(name, colors, shares, layers, slant=0.0):
    """Adds up noise layers of (cell width, cell height, weight). A cell of 1 is single pixels."""
    rng = random.Random(zlib.crc32(name.encode()))
    parts = [(noise(rng, w, h), weight) for w, h, weight in layers]
    values = {}
    for x in range(16):
        for y in range(16):
            sx = int(x + slant * y) % 16
            values[x, y] = sum(layer(sx, y) * weight for layer, weight in parts)
    return quantize(values, colors, shares)


def rock(name, colors=None):
    colors = colors or ROCKS[name]
    if name == "limestone":
        return layered("limestone", colors, (3, 13, 27, 32, 19, 6), ((8, 4, 0.35), (4, 2, 0.7), (2, 1, 0.9), (1, 1, 0.3)))
    if name == "sandstone":
        return layered("sandstone3", colors, (4, 14, 26, 30, 19, 7), ((8, 4, 0.5), (8, 2, 0.6), (4, 1, 0.9), (2, 1, 0.4), (1, 1, 0.35)))
    if name == "granite":
        # Interlocking crystals: pink feldspar, grey quartz and a little black mica.
        return layered("granite4", colors, (6, 15, 26, 27, 17, 9), ((2, 2, 0.45), (2, 1, 0.35), (1, 1, 0.8)))
    return layered("basalt", colors, (6, 18, 28, 26, 16, 6), ((4, 4, 0.4), (4, 2, 0.5), (2, 2, 0.6), (2, 1, 0.3), (1, 1, 0.35)), slant=0.5)


# Where the flecks sit. 5 is lightest, 1 darkest; s is a shadow in the rock and h a lit edge, both in the rock's own colours.
FLECKS = {
    # Nodules with the pale chalky rind they have in real life, lying in rows along the beds.
    "flint": """
        ................
        ................
        ...555..........
        ..53325.........
        ..522215....55..
        ...5555....5325.
        ............55..
        ................
        ................
        .......555......
        ......53325.....
        .55....5555.....
        5325............
        .55........555..
        ..........53215.
        ...........555..""",
    # Iron settled in thin bands between the layers of sand.
    "hematite": """
        ................
        ....43..........
        3343223.........
        .......334......
        ................
        ................
        ..........4343..
        .......433.2.233
        334..33.........
        ................
        ................
        .....343........
        .33422.3343.....
        ............33..
        ................
        ................""",
    # Metal that filled old gas bubbles in the lava, tarnished at the rim.
    "native_copper": """
        ................
        ....33..........
        ...3421.....3...
        ....21.....34...
        ............1...
        ................
        .......34.......
        ......3432......
        .......21....3..
        .3...........21.
        341.............
        .1..............
        .........33.....
        ........3421....
        ...3.....21.....
        ...21...........""",
    # A thin green skin along cracks.
    "malachite": """
        ................
        ..........3.....
        .........34.....
        ........231.....
        ..3....34.......
        ...343.21.......
        .....2431.......
        ......21.34.....
        ..........243...
        .............32.
        ..............3.
        ....3...........
        ...342..........
        ..23.1..........
        .31.......3.....
        ..........23....""",
    # Small cubes, alone and grown together, in the seams between the crystals.
    "pyrite": """
        ................
        ...54...........
        ...32......5....
        ...........2....
        ................
        .....54.........
        ....5432........
        ....321.........
        ............54..
        ..5........5432.
        ..2.........21..
        ................
        .......54.......
        .......32.......
        .54..........5..
        .21.............""",
}


# How far a fleck spreads sideways compared to up and down.
SPREAD = {"flint": (1.7, 1.0), "hematite": (4.0, 0.9), "native_copper": (1.0, 1.0), "malachite": (1.2, 1.2), "pyrite": (1.3, 1.1)}


def earth(name, size=16):
    """Loose earth: soft clods of all sizes with crumbs between them, a small stone here and there, and a bit of root. No beds and no glitter, or
    it looks like rock. The clods are lit from above and only a little lighter or darker than each other."""
    colors = SOILS[name]
    rng = random.Random(zlib.crc32((name + " earth").encode()))
    cell = 4
    across = size // cell
    clods = {(cx, cy): ((cx + rng.random()) * cell, (cy + rng.random()) * cell, rng.uniform(0.75, 1.35), rng.gauss(0, 0.5)) for cx in range(across) for cy in range(across)}

    def shade(x, y):
        near = []
        for dx in range(-2, 3):
            for dy in range(-2, 3):
                cx, cy = x // cell + dx, y // cell + dy
                px, py, wide, tone = clods[cx % across, cy % across]
                px, py = px + (cx - cx % across) * cell, py + (cy - cy % across) * cell
                near.append((math.hypot(x + 0.5 - px, (y + 0.5 - py) * 1.15) / wide, tone, y + 0.5 - py + 0.4 * (x + 0.5 - px)))
        near.sort()
        (first, tone, side), second = near[0], near[1]
        gap = second[0] - first
        # Dark where two clods meet, light on top of each.
        return tone - 0.22 * side - (1.3 if gap < 0.5 else 0.45 if gap < 1.0 else 0)

    values = {(x, y): shade(x, y) + rng.gauss(0, 0.32) for x in range(size) for y in range(size)}
    order = sorted(values, key=values.get)
    image = Image.new("RGBA", (size, size))
    limits, done = [], 0
    for share in (7, 20, 31, 26, 13, 3):
        done += share / 100 * len(order)
        limits.append(done)
    for i, pos in enumerate(order):
        image.putpixel(pos, colors[next((k for k, limit in enumerate(limits) if i < limit), 5)])

    def mixed(color, other, part):
        return tuple(round(a * part + b * (1 - part)) for a, b in zip(color, other))

    blocks = (size // 16) ** 2
    stone = [mixed(ROCKS[name][k], colors[3], 0.55) for k in (1, 3, 5)]
    for _ in range(max(1, blocks * 5 // 4)):
        x, y, wide = rng.randrange(size), rng.randrange(size), rng.choice((2, 2, 3))
        for dx in range(wide):
            image.putpixel(((x + dx) % size, y), stone[2 if dx < wide - 1 else 1])
            image.putpixel(((x + dx) % size, (y + 1) % size), stone[1 if dx == 0 else 0])
        for dx in range(wide):
            image.putpixel(((x + dx) % size, (y + 2) % size), colors[0])
    root = mixed(palette("a98f6c")[0], colors[4], 0.45)
    for _ in range(blocks // 2):
        x, y, way = rng.randrange(size), rng.randrange(size), rng.choice((-1, 1))
        for _ in range(rng.randint(4, 7)):
            image.putpixel((x % size, y % size), root)
            x, y = (x + way, y) if rng.random() < 0.55 else (x + rng.choice((0, way)), y + 1)
    return image


def soil(rock_name):
    return earth(rock_name)


def shade_of(colors, pixel):
    """The nearest of the colours, by brightness."""
    return min(range(len(colors)), key=lambda k: abs(sum(colors[k][:3]) - sum(pixel[:3])))


def stained_soil(rock_name, stains, amount):
    image = soil(rock_name)
    colors = SOILS[rock_name]
    rng = random.Random(zlib.crc32(stains_key(stains)))
    clumps, runs = noise(rng, 4, 4), noise(rng, 2, 1)
    where = {(x, y): 0.8 * clumps(x, y) + runs(x, y) for x in range(16) for y in range(16)}
    for pos in sorted(where, key=where.get)[-amount:]:
        image.putpixel(pos, stains[min(shade_of(colors, image.getpixel(pos)), len(stains) - 1)])
    return image


def stains_key(stains):
    return bytes(channel for color in stains for channel in color)


def loose(name):
    """The mod's own rock texture, in the colours of a material."""
    source = Image.open(TEXTURES / "block/rock.png").convert("RGBA")
    rng = random.Random(zlib.crc32(name.encode()))
    clumps = noise(rng, 2, 2)
    values = {(x, y): source.getpixel((x, y))[0] + 9 * clumps(x, y) for x in range(16) for y in range(16)}
    if name in ("native_copper", "malachite"):
        # Mostly the basalt it came out of.
        image = quantize(values, ROCKS["basalt"], (8, 20, 28, 26, 13, 5))
        crust = noise(rng, 4, 2)
        where = {pos: crust(*pos) + 0.3 * clumps(*pos) for pos in values}
        for pos in sorted(where, key=where.get)[-60:]:
            image.putpixel(pos, MINERALS[name][min(ROCKS["basalt"].index(image.getpixel(pos)), 4)])
        return image
    if name == "pyrite":
        return quantize(values, palette("5a4d39 6f5f46 82704f 93805b a7936a c0ad83"), (8, 20, 30, 27, 11, 4))
    if name == "obsidian":
        return quantize(values, palette("1b1822 221e2b 282432 302b3b 3a3447 4d465c"), (8, 20, 30, 27, 11, 4))
    if name == "flint":
        return quantize(values, palette("38373a 424144 4c4b4e 565558 636265 7c7a7b"), (8, 20, 30, 27, 11, 4))
    if name == "quartz":
        return quantize(values, palette("8a8685 9b9795 aba7a4 bab6b2 c8c5c0 d8d5d0"), (8, 20, 30, 27, 11, 4))
    if name == "hematite":
        return quantize(values, palette("4c3631 5a4039 664a41 71544a 7e6156 917468"), (8, 20, 30, 27, 11, 4))
    return quantize(values, ROCKS[name], (8, 20, 28, 26, 13, 5))


def inside(points, x, y):
    result = False
    for (x1, y1), (x2, y2) in zip(points, points[1:] + points[:1]):
        if (y1 > y) != (y2 > y) and x < (x2 - x1) * (y - y1) / (y2 - y1) + x1:
            result = not result
    return result


def carve(colors, facets, grain=0.0, seed="", outline=True):
    """Fills flat facets of (shade, corners), later ones on top, and outlines the whole."""
    rng = random.Random(zlib.crc32(seed.encode()))
    clumps = noise(rng, 2, 1)
    cells = {}
    for shade, points in facets:
        for x in range(16):
            for y in range(16):
                if inside(points, x + 0.5, y + 0.5):
                    cells[x, y] = shade
    image = Image.new("RGBA", (16, 16))
    for (x, y), shade in cells.items():
        lit = (x - 1, y) not in cells or (x, y - 1) not in cells
        dark = (x + 1, y) not in cells or (x, y + 1) not in cells
        if outline and dark:
            shade = 0
        elif outline and lit:
            shade = 1
        elif grain:
            jitter = clumps(x, y)
            shade += (jitter > 1 - grain) - (jitter < grain)
        image.putpixel((x, y), colors[max(0, min(len(colors) - 1, shade))])
    return image


def drawn(colors, text):
    """One character a pixel: 0 is the darkest colour."""
    image = Image.new("RGBA", (16, 16))
    for y, row in enumerate(text.split()):
        for x, char in enumerate(row):
            if char != ".":
                image.putpixel((x, y), colors[int(char)])
    return image


def wide_noise(rng, cell, size=64):
    """Smooth noise that tiles, for pictures of 4 by 4 blocks."""
    n = size // cell
    grid = [[rng.random() for _ in range(n)] for _ in range(n)]

    def at(x, y):
        x0, y0 = int(x // cell), int(y // cell)
        tx, ty = (x % cell) / cell, (y % cell) / cell
        tx, ty = tx * tx * (3 - 2 * tx), ty * ty * (3 - 2 * ty)
        top = grid[y0 % n][x0 % n] * (1 - tx) + grid[y0 % n][(x0 + 1) % n] * tx
        low = grid[(y0 + 1) % n][x0 % n] * (1 - tx) + grid[(y0 + 1) % n][(x0 + 1) % n] * tx
        return top * (1 - ty) + low * ty

    return at


def soot():
    """Lies on rock next to a fire, over 4 by 4 blocks. How dark it is depends on the heat, see HotRockRenderer."""
    rng = random.Random("soot")
    clouds, spots = wide_noise(rng, 16), wide_noise(rng, 4)
    image = Image.new("RGBA", (64, 64))
    for x in range(64):
        for y in range(64):
            thick = 0.5 + 0.6 * clouds(x, y) + 0.35 * (spots(x, y) - 0.5) + 0.12 * (rng.random() - 0.5)
            image.putpixel((x, y), (20, 16, 14, round(255 * min(0.95, max(0.0, thick)))))
    return image


def embers():
    """The glow in the cracks of hot rock: thin lines where two kinds of noise meet, with a dull red around them."""
    rng = random.Random("embers")
    first, second, patches = wide_noise(rng, 16), wide_noise(rng, 8), wide_noise(rng, 32)
    image = Image.new("RGBA", (64, 64))
    for x in range(64):
        for y in range(64):
            crack = min(abs(first(x, y) - 0.5), abs(second(x, y) - 0.5) * 0.8)
            strength = min(1.0, 0.45 + patches(x, y))
            if crack < 0.03:
                image.putpixel((x, y), (255, 170, 66, round(250 * strength)))
            elif crack < 0.07:
                image.putpixel((x, y), (236, 96, 26, round(215 * strength)))
            else:
                image.putpixel((x, y), (188, 46, 14, round(120 * strength * max(0.0, 1.0 - 2.2 * crack))))
    return image


def chunk(name):
    colors = CHUNKS[name]
    if name in ("limestone", "sandstone"):
        # Breaks along its beds into slabs.
        image = carve(colors, [
            (3, [(1, 7), (5, 3), (13, 3), (15, 6), (15, 10), (11, 14), (3, 13), (1, 11)]),
            (4, [(2, 7), (5, 4), (13, 4), (14, 6), (10, 9), (3, 8)]),
            (5, [(4, 6), (6, 4), (10, 4), (7, 6)]),
            (2, [(10, 9), (14, 6), (14, 10), (11, 13)]),
        ], 0.2, name)
        for x, y, shade in ((3, 10, 2), (4, 10, 2), (5, 11, 2), (6, 11, 2), (7, 11, 2), (12, 10, 1), (13, 9, 1), (4, 12, 2), (5, 12, 2)):
            image.putpixel((x, y), colors[shade])
        return image
    if name in ("granite", "basalt"):
        image = carve(colors, [
            (3, [(2, 6), (5, 2), (10, 1), (14, 5), (15, 10), (12, 14), (5, 15), (1, 11)]),
            (4, [(3, 6), (6, 3), (10, 3), (8, 7), (4, 9)]),
            (5, [(5, 5), (7, 3), (9, 3), (7, 5)]),
            (2, [(8, 7), (10, 3), (14, 6), (13, 9), (9, 10)]),
            (2, [(4, 9), (8, 7), (9, 10), (8, 14), (4, 13)]),
            (1, [(9, 10), (14, 9), (12, 13), (8, 14)]),
        ], 0.27 if name == "granite" else 0.14, name)
        return image
    if name in ("flint", "obsidian", "quartz"):
        # Glassy: large clean flakes and a bright edge.
        return carve(colors, [
            (2, [(2, 9), (4, 4), (8, 1), (12, 3), (14, 8), (13, 13), (8, 15), (4, 14)]),
            (3, [(3, 9), (5, 4), (8, 2), (7, 7), (5, 11)]),
            (4, [(5, 5), (8, 2), (9, 3), (7, 7), (5, 8)]),
            (5, [(8, 2), (9, 3), (7, 7), (6, 7)]),
            (1, [(9, 3), (12, 4), (13, 8), (10, 7)]),
            (3, [(10, 7), (13, 8), (12, 11), (9, 10)]),
            (4, [(10, 7), (11, 7), (10, 10), (9, 10)]),
            (1, [(5, 11), (9, 10), (12, 11), (11, 13), (7, 14)]),
            (3, [(5, 11), (8, 11), (7, 12), (5, 12)]),
        ], 0, name)
    if name == "hematite":
        # Rounded, kidney-like lumps.
        return carve(colors, [
            (3, [(1, 9), (2, 6), (5, 5), (6, 2), (10, 2), (12, 5), (15, 7), (15, 11), (12, 14), (4, 14), (1, 12)]),
            (4, [(6, 4), (8, 3), (10, 4), (9, 6), (6, 6)]), (5, [(7, 3), (9, 3), (8, 5), (7, 5)]),
            (2, [(6, 7), (9, 6), (11, 6), (10, 8), (6, 8)]),
            (4, [(2, 8), (4, 6), (6, 8), (5, 10), (3, 10)]), (5, [(3, 7), (5, 7), (4, 9), (3, 9)]),
            (4, [(10, 9), (12, 7), (14, 8), (13, 10), (11, 10)]), (5, [(11, 8), (13, 8), (12, 9), (11, 9)]),
            (1, [(6, 9), (9, 9), (9, 12), (7, 11)]), (2, [(3, 11), (7, 11), (12, 11), (14, 10), (12, 13), (4, 13)]),
        ], 0.1, name)
    if name == "native_copper":
        # Grows in branches.
        return carve(colors, [
            (3, [(1, 8), (3, 5), (5, 6), (6, 2), (9, 1), (10, 5), (13, 3), (15, 5), (13, 9), (14, 12), (11, 14), (8, 12), (5, 14), (3, 12)]),
            (4, [(7, 3), (9, 2), (9, 6), (6, 9), (6, 6)]), (5, [(7, 3), (8, 2), (8, 5), (7, 6)]),
            (4, [(2, 8), (4, 6), (5, 8), (4, 10)]), (5, [(3, 7), (4, 6), (4, 8), (3, 8)]),
            (4, [(11, 6), (13, 4), (14, 5), (12, 8)]), (5, [(12, 5), (13, 4), (13, 5), (12, 6)]),
            (2, [(9, 6), (11, 7), (12, 12), (9, 11), (6, 9)]), (2, [(4, 10), (6, 9), (6, 12), (5, 13)]),
            (1, [(9, 10), (12, 10), (12, 12), (10, 12)]),
        ], 0.12, name)
    if name == "pyrite":
        # Cubes grown into each other, each with a lit top, a bright left and a dark right side.
        return carve(colors, [
            (4, [(7, 4), (11, 2), (15, 4), (11, 6)]), (3, [(7, 4), (11, 6), (11, 12), (7, 10)]), (2, [(11, 6), (15, 4), (15, 9), (11, 12)]),
            (5, [(1, 7), (5, 5), (10, 7), (6, 10)]), (4, [(1, 7), (6, 10), (6, 15), (1, 12)]), (2, [(6, 10), (10, 7), (10, 13), (6, 15)]),
            (4, [(9, 11), (12, 9), (15, 11), (12, 13)]), (3, [(9, 11), (12, 13), (12, 15), (9, 14)]), (1, [(12, 13), (15, 11), (15, 13), (12, 15)]),
        ], 0.08, name)
    # Malachite: a lump of basalt with a banded green crust on the lit side.
    lump = [(2, 6), (5, 3), (9, 2), (13, 4), (15, 9), (13, 13), (8, 14), (3, 13), (1, 10)]
    image = carve(CHUNKS["basalt"], [(3, lump), (2, [(8, 7), (15, 7), (13, 13), (7, 14)]), (1, [(10, 11), (14, 10), (12, 13), (9, 13)])], 0.14, name)
    crust = carve(colors, [
        (3, [(2, 6), (5, 3), (9, 2), (12, 4), (11, 7), (8, 8), (7, 11), (4, 12), (1, 10)]),
        (4, [(3, 7), (6, 4), (9, 3), (10, 5), (7, 7), (5, 10), (3, 10)]),
        (2, [(4, 8), (6, 6), (9, 4), (9, 5), (7, 7), (5, 9)]),
        (5, [(4, 6), (6, 4), (8, 3), (7, 5), (5, 7)]),
    ], 0.12, name)
    image.alpha_composite(crust)
    for pos in ((12, 9), (12, 10), (11, 10), (10, 12)):
        image.putpixel(pos, colors[3])
    return image


def fibre():
    """A handful of torn strands, held together in the middle."""
    image = Image.new("RGBA", (16, 16))
    for strand, shade in ((-3, 1), (3, 0), (-2, 3), (2, 1), (-1, 2), (1, 3), (0, 4)):
        length = 9 - abs(strand) % 3
        for step in range(-length * 2, length * 2 + 1):
            t = step / 2 / 9
            off = strand * (0.45 + 1.1 * abs(t) ** 1.6) + 0.8 * t * t * (1 if strand % 2 else -1)
            x, y = 7.8 + t * 6.6 + off * 0.7, 7.8 - t * 6.6 + off * 0.7
            if 0 <= x < 16 and 0 <= y < 16:
                image.putpixel((int(x), int(y)), PLANT[max(0, shade - (abs(t) < 0.15) - (abs(t) > 0.85))])
    for pos, shade in (((6, 6), 5), ((7, 7), 4), ((8, 8), 2), ((9, 9), 1), ((5, 6), 3), ((9, 10), 0)):
        image.putpixel(pos, PLANT[shade])
    return image


def axe_head():
    """A ground stone through the handle, its wide edge to the top left."""
    return carve(GREY, [
        (3, [(2, 7), (2, 5), (4, 2), (7, 1), (9, 3), (14, 8), (13, 11), (11, 11), (7, 8), (4, 9)]),
        (4, [(2, 7), (2, 5), (4, 2), (7, 1), (8, 3), (6, 4), (5, 6), (5, 8)]),
        (5, [(3, 6), (4, 3), (6, 2), (5, 4), (4, 6)]),
        (2, [(6, 8), (9, 7), (13, 10), (12, 11), (10, 10)]),
    ])


PARTS = {
    # A flake struck off a rock: a ridge along the middle, thin edges.
    "rock_shard": """
        ................
        ..........11....
        .........1530...
        ........15430...
        .......154320...
        .......145320...
        ......1545320...
        .....15445230...
        .....14452320...
        ....154453230...
        ....14452320....
        ....1345320.....
        ....124320......
        .....0220.......
        ......00........
        ................""",
    "knife_blade": """
        ................
        ............11..
        ...........1540.
        ..........15430.
        .........154420.
        ........1544320.
        .......1544320..
        ......1544320...
        .....1544320....
        ....1344320.....
        ...1234320......
        ...122320.......
        ..122200........
        ..1200..........
        ...0............
        ................""",
    "celt_head": """
        ................
        .......111......
        .....115431.....
        ....15544320....
        ....15443320....
        ...155443320....
        ...1544433220...
        ...1544433220...
        ..15544433220...
        ..154443433220..
        ..154444333220..
        ..145444433210..
        ...35554443320..
        ....0355544300..
        ......000000....
        ................""",
    "hammer_head": """
        ................
        ................
        ................
        ...111111111....
        ..155555554410..
        .15544444443310.
        .15443444443320.
        .14444444344320.
        .14443444433320.
        .13444443443220.
        .13344344332210.
        ..122222222210..
        ...0000000000...
        ................
        ................
        ................""",
    "knife_handle": """
        ................
        ................
        ................
        ................
        ................
        ................
        ................
        .......1........
        ......1430......
        .....14430......
        ....14320.......
        ...14320........
        ..14320.........
        ..1320..........
        ...00...........
        ................""",
    "knife_head": """
        ................
        .............1..
        ............150.
        ...........1540.
        ..........15430.
        .........154320.
        ........154320..
        .......1.4320...
        .........420....
        ..........0.....
        ................
        ................
        ................
        ................
        ................
        ................""",
    "knife_binding": """
        ................
        ................
        ................
        ................
        ................
        ................
        ................
        .......14.......
        .......3420.....
        ........130.....
        ................
        ................
        ................
        ................
        ................
        ................""",
    "axe_handle": """
        ................
        ...........10...
        ..........1430..
        .........14320..
        .........1320...
        ........1430....
        .......1430.....
        ......14320.....
        ......1320......
        .....1430.......
        ....14320.......
        ....1320........
        ...1430.........
        ..14320.........
        ..1220..........
        ...00...........""",
    "axe_binding": """
        ................
        ................
        ................
        ................
        .........5......
        ........4.3.....
        .......4.2......
        ........1.......
        ................
        ................
        ................
        ................
        ................
        ................
        ................
        ................""",
    "hammer_handle": """
        ................
        ................
        ................
        ................
        ................
        ........130.....
        .......1430.....
        ......14320.....
        ......1320......
        .....1430.......
        ....14320.......
        ....1320........
        ...1430.........
        ..14320.........
        ..1220..........
        ...00...........""",
    "hammer_tool_head": """
        ......11........
        .....15410......
        ....1554430.....
        ....15444330....
        .....1444.330...
        ......13..4330..
        .......0.444330.
        ........1344320.
        .........133220.
        ..........1220..
        ...........00...
        ................
        ................
        ................
        ................
        ................""",
    "hammer_binding": """
        ................
        ................
        ................
        ................
        .........4......
        ........42......
        ........3.......
        .......0........
        ................
        ................
        ................
        ................
        ................
        ................
        ................
        ................""",
}
PLAIN = {
    # A coil with a loose end.
    "cord": (PLANT, """
        ................
        .....113311.....
        ...1345245341...
        ..14210000135...
        ..340.1331.0240.
        .1420135431.130.
        .1301420.031.30.
        .13013....30130.
        .14014....30140.
        .13102410240230.
        ..24100330.1410.
        ..1341100013420.
        ...014352453100.
        .....0000001420.
        ............1340
        .............00."""),
    # Whittled to a point at the bottom left.
    "digging_stick": (WOOD, """
        ................
        .............11.
        ............1430
        ...........14320
        ..........14320.
        .........14320..
        ........14320...
        .......14320....
        ......14320.....
        .....14320......
        ....14320.......
        ...44320........
        ..4430..........
        ..430...........
        .30.............
        ................"""),
}

WOVEN = palette("3d3422 6a5e40 93845c b5a77a d2c699 e8deb8")
PLAIN |= {
    # A pelt, hair side down, with the legs still on it.
    "raw_hide": (palette("3f2119 7a4538 a8695a c48b79 d8a998 e9c9b9"), """
        ................
        ..00........00..
        .0330......0320.
        .03430.00.03320.
        ..0344044033200.
        ...03455443320..
        ...0455444332 0.
        ...0454444332 0.
        ...0444443332 0.
        ...0444343322 0.
        ...0443433321 0.
        ..034333332210..
        .0333203302221 0
        .0320.0220.0210.
        ..00...00...00..
        ................""".replace(" 0", "0")),
    "fat": (palette("6b5a3c a8956a cdbd92 e2d6b0 f0e8cb faf6e6"), """
        ................
        ................
        ................
        ......000000....
        ....00444433 0..
        ...0455544332 0.
        ..045554443332 0
        ..045544344322 0
        .0344443333221 0
        .0334433443321 0
        .0333344332210..
        ..0223333221 0..
        ...001222110....
        .....00000......
        ................
        ................""".replace(" 0", "0")),
    # Tough white cords, frayed at the ends.
    "tendon": (palette("5b4a3a 9a8468 c3b08f ddceb0 efe5cd fbf6e8"), """
        ................
        ............0.0.
        ..........004040
        .........0430430
        ........04304310
        .......04304310.
        ......043043100.
        .....0430431 0..
        ....04304310....
        ...043043100....
        ..043043100.....
        .04304310.......
        .0304310........
        040310..........
        .0.00...........
        ................""".replace(" 0", "0")),
    # A roll of woven strip, its end hanging out.
    "bandage": (WOVEN, """
        ................
        ................
        .....00000......
        ...004434400....
        ..04553234530...
        ..05521112540...
        .0452144312430..
        .0441405412440..
        .0431421412430..
        .0342122124320..
        ..03431134233100
        ..01343342332441
        ...0123321344320
        ....00000123210.
        .........00000..
        ................"""),
}
# a-f woven, g-l herbs, m-o their flowers.
POULTICE_COLORS = dict(zip("abcdef", WOVEN)) | dict(zip("ghijkl", palette("26331a 3b5226 527036 6c8c48 88a660 a8bf7c"))) | dict(zip("mno", palette("a87a1f d9a92f f3d566")))
POULTICE = """
        ................
        ................
        ......gg.gg.....
        ....ggjkgkjgg...
        ...gjkijlmnijg..
        ..aijlkhjnokiha.
        .aeekjimnjhkjdca
        .aedfeknokjeedca
        .adeedefeeefddca
        .aceeedadeeedcba
        ..acdddadddddba.
        ...abccaccccba..
        ....aaabbbaaa...
        .......aaa......
        ................
        ................"""
# a-e wood, k-p cord.
SPLINT = """
        ................
        ..........ba....
        .........bdca...
        ........bdca.ba.
        .......bdca.bdca
        .....knoca.bdca.
        .....lonmkbdca..
        ....bdlonmkca...
        ...bdca.lonmk...
        ..bdkoca.klo....
        .bdclonmkca.....
        bdca.blonmk.....
        .aa.bdcalonk....
        ...bdca..kk.....
        ....aa..........
        ................"""


# a-f needles, g-i the twig.
NEEDLES = """
        ................
        ..........c..b..
        ....b....d..d...
        ....d..c.e.e..b.
        ..b..e.d.f.egd..
        ...d.e.ee.ghe...
        ....e.e.eghiddcb
        .bc..eedghie....
        ...deeeghicdeec.
        .....dghiccd...b
        ..cddghicdbcdd..
        .b..ghiacb.b..c.
        ...ghia.c.b.b...
        ..ghi..b..b.....
        .hi.....b..a....
        ................"""
# Two curled strips: a-e the rough outside, x-z the pale inside.
BARK_STRIPS = """
        ................
        .........aaa....
        .......aabdca...
        ......abdcecba..
        .....abcedbcxa..
        ....abdbcdcxya..
        ...abcdcebxyza..
        ..abdcbdcxyza...
        ..acbdcbxyzaaa..
        ..abcebxyzabdca.
        ..aabcxyzabcedxa
        ...axxyzabdcbxya
        ....aaaabcdcxyza
        .......abebxyza.
        .......aacxyza..
        .........aaaa..."""
BARK_COLORS = dict(zip("abcde", palette("2a2018 453427 5c4735 745b44 8c7258"))) | dict(zip("xyz", palette("a87c50 c0935f cfa873")))
NEEDLE_COLORS = dict(zip("abcdef", palette("1c2b1d 263c27 335034 446843 5b8355 7da070"))) | dict(zip("ghi", WOOD[1:4][::-1]))


BAST = """
        ................
        ....abca........
        ...abdecba......
        ...acdaadca.....
        ..abda..acda....
        ..acda...adca...
        ..abdca..acda...
        ...acdcaacdba...
        ....abddddba....
        .....addedca....
        ....abdcacdba...
        ...abdca..acda..
        ...acda....adca.
        ..abda......acba
        ..aca........aca
        ..aa..........aa"""
BAST_COLORS = dict(zip("abcde", palette("7a5f3c a98a58 c7a873 dcc292 ecd9b2")))
STAVES = {"ash": palette("7d6d4c b0a07a d0c39c e6dcbe"), "yew": palette("54230f 8e4426 b5643f dca26b")}


def stave(colors):
    """Split wood, as long as a man: straight, with the light sapwood along one side."""
    image = Image.new("RGBA", (16, 16))
    for step in range(14):
        x, y = 1 + step, 14 - step
        for dx, dy, shade in ((0, 0, 2 if step % 5 else 1), (0, -1, 3), (1, 0, 1), (1, 1, 0)):
            if 0 <= x + dx < 16 and 0 <= y + dy < 16 and (step < 13 or dx == 0):
                image.putpixel((x + dx, y + dy), colors[shade])
    return image


def bow(colors, bend, pull):
    """Held as vanilla's: the ends at the top right and the bottom left, the arrow points to the top left."""
    image = Image.new("RGBA", (16, 16))
    string = palette("cfc6b4")[0]
    back = 1.5 if pull is None else 2.2 + pull / 8
    ends = ((14 - back + 1.5, back - 0.5), (back - 0.5, 14 - back + 1.5))

    def line(start, end, color):
        for step in range(33):
            image.putpixel(tuple(round(a + (b - a) * step / 32) for a, b in zip(start, end)), color)

    if pull is None:
        line(*ends, string)
    else:
        for end in ends:
            line(end, (pull, pull), string)
    for step in range(65):
        t = step / 64
        x, y = (ends[0][i] * (1 - t) ** 2 + 2 * bend * t * (1 - t) + ends[1][i] * t ** 2 for i in (0, 1))
        grip = abs(t - 0.5) < 0.09
        image.putpixel((round(x), round(y)), colors[2])
        image.putpixel((round(x + 0.7), round(y + 0.7)), colors[0] if grip else colors[1])
        if abs(t - 0.5) < 0.38:
            image.putpixel((round(x - 0.7), round(y - 0.7)), colors[1] if grip else colors[3])
    if pull is not None:
        line((pull, pull), (max(0, pull - 11), max(0, pull - 11)), WOOD[3])
        tip = round(max(0, pull - 12))
        for dx, dy in ((0, 0), (1, 0), (0, 1), (1, 1), (2, 1), (1, 2)):
            image.putpixel((tip + dx, tip + dy), palette("6f747a 9aa0a6")[(dx + dy) % 2])
        for dx, dy in ((0, -1), (-1, 0), (1, 0), (0, 1)):
            image.putpixel((round(pull) + dx, round(pull) + dy), palette("d8d4cb")[0])
    return image


def from_letters(colors, text):
    image = Image.new("RGBA", (16, 16))
    for y, row in enumerate(text.split()):
        for x, char in enumerate(row):
            if char != ".":
                image.putpixel((x, y), colors[char])
    return image


FLAME = palette("6b2f10 b4500f e8850c ffb81c ffe27a fffbe0")
CHAR = palette("17130f 241d17 322820 43372b")


def torch(state):
    """Vanilla's stick, with a head of wrapped fibre instead of coal. The model only uses the middle two columns."""
    image = Image.new("RGBA", (16, 16))
    for y in range(9, 16):
        image.putpixel((7, y), WOOD[(4, 3, 4, 4, 3, 2, 3)[y - 9]])
        image.putpixel((8, y), WOOD[(2, 1, 1, 2, 1, 1, 0)[y - 9]])
    head = {
        "": [PLANT[4], PLANT[3], PLANT[5], PLANT[2], PLANT[3], PLANT[1], PLANT[4], PLANT[2]],
        "_lit": [FLAME[3], FLAME[2], FLAME[5], FLAME[4], FLAME[2], FLAME[1], PLANT[1], CHAR[2]],
        "_burnt": [CHAR[2], CHAR[1], CHAR[3], CHAR[0], CHAR[1], CHAR[0], CHAR[3], CHAR[1]],
    }[state]
    for i, color in enumerate(head):
        image.putpixel((7 + i % 2, 6 + i // 2), color)
    return image


# Fire tools mix materials: a-e are wood, k-p the cord, 0-5 stone and 6-9 pyrite.
FIRE_COLORS = dict(zip("abcde", WOOD)) | dict(zip("klmnop", PLANT)) | dict(zip("012345", CHUNKS["flint"])) | dict(zip("6789", CHUNKS["pyrite"][1::1][:4])) | {
    "y": CHUNKS["pyrite"][5], "z": CHUNKS["pyrite"][0], "x": CHAR[0], "w": CHAR[2], "f": FLAME[4], "g": FLAME[2]}
FIRE_TOOLS = {
    # A straight stick between the palms, turning in a scorched notch in a flat piece of wood.
    "hand_drill": """
        ...........ba...
        ..........bea...
        ..........dca...
        .........bea....
        .........dca....
        ........bea.....
        ........dca.....
        .......bea......
        .......dca......
        ......bea.......
        ..bbbbwxwbbbbb..
        .bdeedxxxeeddea.
        .bccdcbdccdccca.
        ..aaaaaaaaaaaaa.
        ................
        ................""",
    # The same, but a bow with a cord spins the stick.
    "bow_drill": """
        ....bbb.........
        ...bddda........
        ....aca.........
        ....bda.....bba.
        ....bda...bbdca.
        .bb.bda.bbdcaa..
        .bdbbdabdcaa....
        ..koonoonnnno...
        ...lbdalllll.o..
        ....bda.....bo..
        ....bda.....ba..
        .bbbwxwbbbbbbbb.
        bdeedxxeeddeedea
        bccdcbdccdccddca
        .aaaaaaaaaaaaaa.
        ................""",
    # Struck past each other.
    "flint_and_pyrite": """
        ................
        ..........111...
        ........114431..
        .......1543320..
        ......15433210..
        .f...15443220...
        ....1544322 0...
        ..g.1443210.....
        .....13210......
        .6666.00..f.....
        6yy986..........
        6y99876.........
        6998877z........
        .688777z........
        ..67766z........
        ...zzzz.........""".replace("22 0", "2210"),
}


def fire_tool(text):
    return from_letters(FIRE_COLORS, text)
ROT = palette("1c1a10 322d1a 4b4527 666036 857d4c a6a06a")
MOULD = palette("4d5b4a 74866c a3b196")


def rotten_food():
    """A slumped lump with mould on it, that could have been anything."""
    image = carve(ROT, [
        (3, [(1, 10), (3, 6), (7, 4), (11, 5), (14, 8), (15, 12), (11, 14), (4, 14)]),
        (4, [(3, 9), (5, 6), (8, 5), (10, 6), (8, 9), (5, 10)]),
        (2, [(8, 9), (12, 7), (14, 11), (11, 13), (7, 13)]),
    ], 0.3, "rot")
    for x, y, shade in ((5, 7, 1), (6, 7, 2), (6, 8, 1), (5, 8, 0), (11, 9, 1), (12, 9, 2), (12, 10, 1), (11, 10, 0), (8, 12, 1), (9, 12, 0), (4, 11, 1)):
        image.putpixel((x, y), MOULD[shade])
    return image


COMPOST = palette("2b2117 3d3020 514129 66542f 7a6a3a 91854f")
DOUGH = palette("8a6f49 a98d62 c6ab7d d9c296 e8d7b1 f4e9cc")


def dough():
    """A ball that has been pressed flat, with the dents of a hand in it."""
    image = carve(DOUGH, [
        (3, [(1, 10), (3, 6), (7, 4), (11, 5), (14, 8), (14, 12), (10, 13), (4, 13)]),
        (4, [(3, 9), (5, 6), (8, 5), (11, 6), (9, 9), (5, 10)]),
        (2, [(8, 11), (13, 9), (13, 11), (10, 12), (6, 12)]),
    ], 0.15, "dough")
    for x, y in ((6, 7), (7, 8), (10, 8), (9, 7)):
        image.putpixel((x, y), DOUGH[2])
    return image


# What is in a bowl, from dark to light: boiled, river, pond, sea, and snow piled up.
IN_BOWL = {
    "clean": palette("3a6f9c 4c86b4 6fa5cc a9cfe6"),
    "fresh": palette("35688f 477ea3 6797b6 95bcd0"),
    "still": palette("4a5f42 5a7150 708664 93a585"),
    "salt": palette("2f6a72 3f7f86 5b9a9d 9cc9c4"),
    "tea": palette("6f6a24 8b8432 a8a047 c9c271"),
    "honey": palette("b8650f d98a1c efab35 fbd56e"),
    "snow": palette("a9bccb c8d6e0 e3ecf1 fbfdfe"),
    "stew_meat": palette("6b3f22 8a5630 a97244 cda071"),
    "stew_vegetable": palette("8a7a35 a89745 c3b45e ddd189"),
    "stew_hearty": palette("7d4a22 a0672e bf8a45 dfb878"),
    # Vanilla's, for vanilla_textures.py.
    "empty": palette("4a2416 57301d 653a25 6f4229"),
    "mushroom_stew": palette("86684b a5835f c2a07b dcc0a0"),
    "rabbit_stew": palette("774a26 996336 b9804b d5a56b"),
    "beetroot_soup": palette("671722 85222f 9f3b45 bb6169"),
    "suspicious_stew": palette("566b43 6f8656 8b9f70 abba92"),
}


def water_bowl(kind):
    """Bowls are made of clay here, the ones with vanilla's stews too."""
    clay = palette("3b1d12 4f2a1a 623522 6d3d27 7d482f 8a5236 a86a48")
    image = Image.new("RGBA", (16, 16))
    text = """
        ................
        ................
        ................
        ................
        ................
        .....dddddd.....
        ...ddBCCBBBdd...
        ..dBBCDDCBBBBa..
        ..deeBBCCBBeea..
        ..dgfeeeeeefca..
        ...bggggggfca...
        ....aafggfaa....
        ......aaaa......
        ................
        ................
        ................"""
    if kind == "snow":
        text = text.replace("." * 16 + "\n        .....dddddd.....\n        ...ddBCCBBBdd...",
                            ".....CDDC.......\n        ....CDDDDCCdd...\n        ...dBDDCDDDCBd..", 1)
    for y, row in enumerate(text.split()):
        for x, char in enumerate(row):
            if char != ".":
                image.putpixel((x, y), IN_BOWL[kind]["ABCD".index(char)] if char in "ABCD" else clay["abcdefg".index(char)])
    return image


FAT = palette("a8956a cdbd92 e2d6b0 f0e8cb")


def fat_lamp(full):
    """The clay bowl, with a wick standing in it."""
    image = water_bowl("empty")
    if full:
        for y in range(16):
            for x in range(16):
                if image.getpixel((x, y)) in IN_BOWL["empty"]:
                    image.putpixel((x, y), FAT[IN_BOWL["empty"].index(image.getpixel((x, y)))])
    for y, (left, right) in enumerate(((CHAR[2], CHAR[0]), (CHAR[1], CHAR[0]), (PLANT[4], PLANT[2]), (PLANT[3], PLANT[1]), (PLANT[4], PLANT[1]), (PLANT[3], PLANT[1]))):
        image.putpixel((7, 2 + y), left)
        image.putpixel((8, 2 + y), right)
    return image


def lamp_wick(lit):
    """Twisted fibre, charred where it burns. The model only uses the middle column."""
    image = Image.new("RGBA", (16, 16))
    top = [FLAME[5], FLAME[3], CHAR[2]] if lit else [CHAR[1], CHAR[2], PLANT[2]]
    for y, color in enumerate(top + [PLANT[4], PLANT[2], PLANT[3]]):
        image.putpixel((7, 10 + y), color)
    return image


# One stride, walking up: 0 is deep, 1 the edge.
MARKS = {
    # Narrow and pointed, one foot almost in front of the other.
    "deer": """
        ................
        ........0..0....
        ........0..0....
        .......00..00...
        .......00..00...
        .......001100...
        ........1..1....
        ................
        ................
        ...0..0.........
        ...0..0.........
        ..00..00........
        ..00..00........
        ..001100........
        ...1..1.........
        ................""",
    # Two long, pointed toes, and the two small ones behind them, which only heavy animals press in.
    "moose": """
        .........0..0...
        ........00..00..
        .......000..000.
        .......000..000.
        .......001..100.
        ........1....1..
        ................
        .......1......1.
        ..0..0..........
        .00..00.........
        000..000........
        000..000........
        001..100........
        .1....1.........
        ................
        1......1........""",
    # Short and wide, with the two small toes behind it.
    "boar": """
        ................
        .........00.00..
        ........000.000.
        ........000.000.
        ........000.000.
        .........11.11..
        ........0.....0.
        .......0.......0
        ................
        ..00.00.........
        .000.000........
        .000.000........
        .000.000........
        ..11.11.........
        .0.....0........
        0.......0.......""",
    "hoof": """
        ................
        ................
        ...........0.0..
        ..........00.00.
        ..........00.00.
        ..........01.10.
        ...........1.1..
        ................
        ................
        ..0.0...........
        .00.00..........
        .00.00..........
        .01.10..........
        ..1.1...........
        ................
        ................""",
    "paw": """
        ................
        ................
        ...........0.0..
        .........0.0.0..
        .........0....0.
        ...........00.0.
        ..........0000..
        ..........1001..
        ................
        ..0.0...........
        0.0.0...........
        0....0..........
        ..00.0..........
        .0000...........
        .1001...........
        ................""",
    # Broad feet with the marks of long claws ahead of them.
    "bear": """
        .........0.0.0..
        ................
        ........00.0.00.
        ........0000000.
        .........00000..
        ........1000001.
        ........1000001.
        .........11111..
        .0.0.0..........
        ................
        00.0.00.........
        0000000.........
        .00000..........
        .10001..........
        .10001..........
        ..111...........""",
    # The long hind feet land in front of the small front feet.
    "hare": """
        ................
        ......0...0.....
        .....00...00....
        .....00...00....
        .....00...00....
        .....10...01....
        ......1...1.....
        ................
        ................
        ................
        .......00.......
        .......01.......
        ................
        .......0........
        .......01.......
        ................""",
    "bird": """
        ................
        ..........0.....
        ..........0.....
        ........0.0.0...
        ........0.0.0...
        .........000....
        ..........0.....
        ..........1.....
        ................
        ....0...........
        ....0...........
        ..0.0.0.........
        ..0.0.0.........
        ...000..........
        ....0...........
        ....1...........""",
    "webbed": """
        ................
        .........0.0.0..
        .........01010..
        .........01110..
        .........01110..
        ..........010...
        ..........010...
        ...........0....
        ..0.0.0.........
        ..01010.........
        ..01110.........
        ..01110.........
        ...010..........
        ...010..........
        ....0...........
        ................""",
    "pellets": """
        ................
        ................
        ......0.........
        .....10.0.......
        .......001......
        ....00..10.0....
        ....01.....01...
        ......00........
        ...0..01..00....
        .......0..10....
        .....0..0.......
        .....10....0....
        ........01......
        ........0.......
        ................
        ................""",
    "dung": """
        ................
        ................
        ................
        .....111........
        ....100011......
        ...10001001.....
        ..1001100001....
        ..1010011001....
        ..10100101001...
        ..1001000100 1..
        ...100111001....
        ...1000000011...
        ....11000011....
        ......11111.....
        ................
        ................""".replace("0 1", "01"),
    "scat": """
        ................
        ................
        ................
        .........00.....
        ........0110....
        .......0110.....
        ....0..0100.....
        ...010..00......
        ...0110.........
        ....0110..00....
        .....010.0110...
        .....00.01100...
        .........00.....
        ................
        ................
        ................""",
    "blood": """
        ................
        .....1..........
        ............0...
        ...00...........
        ..0110....1.....
        ..0100..........
        ...00......00...
        ..........0110..
        ......1...01100.
        ...........000..
        .1..............
        .....00.......1.
        ....01100.......
        .....000........
        ..........1.....
        ................""",
}


DROPPINGS = {"pellets": "2c2118 4d3a29", "dung": "3f3020 5c4830", "scat": "2a211b 54463a"}


def mark(kind, faded):
    """Darkens the ground instead of covering it, so it fits on every soil and on snow."""
    if kind == "blood":
        colors = [(92, 20, 16, 235), (128, 30, 24, 235)] if not faded else [(84, 34, 24, 140), (96, 44, 32, 110)]
    elif kind in DROPPINGS:
        colors = [color[:3] + (255 if not faded else 170,) for color in palette(DROPPINGS[kind])]
    else:
        colors = [(30, 26, 22, 130), (30, 26, 22, 80)] if not faded else [(30, 26, 22, 70), (30, 26, 22, 40)]
    return from_letters(dict(zip("01", colors)), MARKS[kind])


def moose_antler_block():
    """The colours of the animal's own antler, from the brown beam on the left to the pale points on the right."""
    import moose
    image = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            grain = moose.chances(x // 3, y // 2, "shed") - 0.5
            image.putpixel((x, y), moose.ANTLER[max(0, min(7, int(2 + 0.34 * x + 1.3 * grain)))])
    return image


ANTLER = palette("3f3022 6b543d 8f7657 b49d7c d6c5a4 efe4cc")
ANTLER_LETTERS = dict(zip("abcdef", ANTLER))
ANTLER_ITEM = """
        ................
        ...........a....
        .....a....afa...
        ....afa...aea...
        ....aeda.aeda...
        a....adeaeda..a.
        fa....aedda..afa
        aea...aeda..aea.
        .aea..aeca.aea..
        ..adaaadcaada...
        ...adddccdca....
        ....aaadcca.....
        .....aacca......
        ....abcba.......
        ...abbba........
        ....aaa........."""
# A bowl with short points along its round edge, on a brown stem.
MOOSE_ANTLER = """
        ......a...a.....
        .a...afa.afa..a.
        afa..afa.afa.afa
        aefa.aeeaeeaaefa
        .aeeaeeeeeeeeea.
        ..aeeeefeeefeea.
        aa.aeeeeeeeeeaa.
        afaaeefeeefeeefa
        .aeeeeeeeeeeeaa.
        ..aadeeeeeeea...
        ....adddeeda....
        ....acdddaa.....
        ...accaaa.......
        ..abca..........
        .abba...........
        .aaa............"""
# A wide blade with a straight, worn edge, bound to a stick.
ANTLER_SPADE = """
        ................
        ........aa......
        .......affaa....
        ......aeeeffa...
        ......aeeeeefaa.
        .....adeeeeeeffa
        .....adeedeeeefa
        .....addeeedeea.
        ....qpddedeeea..
        ....pqqdddaaa...
        ...nqpqaaa......
        ..nmoqp.........
        .nmo............
        nmo.............
        mo..............
        ................"""
# A thick end to strike with, wrapped where the hand goes.
ANTLER_HAMMER = """
        ................
        .........aaa....
        ........aefda...
        ........aeedda..
        .......aedddca..
        .......addccba..
        ......addccba...
        .....aedcaaa....
        ....aedcba......
        ...qedcba.......
        ..qpedba........
        ..apqda.........
        .aeqpa..........
        aedca...........
        adca............
        .aa............."""
HAUNCH = """
        ................
        ................
        ........aaaa....
        ......aaddeea...
        .....adeccdfea..
        ....adccbccdfa..
        ...adccbbccdda..
        ..adcbbccccdea..
        ..aebccfccddaa..
        .adfcccccddeaa..
        .aedfccddeeaa...
        .aaeefeeedaaa...
        ..aaaddddaaa....
        ....aaaaaa......
        ................
        ................"""
# A plucked bird, legs up.
FOWL = """
        ................
        ................
        ..........aa....
        ........aafga...
        .......aefga....
        ....aaaaeea.....
        ...addddccaa....
        ..adeeedddccaa..
        .adeffeedddcfga.
        .adeffeeddcceea.
        .acdeeeddcccaa..
        .abcdddddccba...
        ..abccccccba....
        ...abbbbbba.....
        ....aaaaaa......
        ................"""
# A skinned hind leg with a bit of the back.
SMALL_GAME = """
        ................
        ................
        ................
        ....aaaa........
        ..aaddeeaa......
        .adeeffeddaa....
        .adeffeddccba...
        .acdeedddccba...
        ..accddccccba...
        ...aabccccba....
        .....abbcdca....
        ......aaabdca...
        .........abdfa..
        ..........agga..
        ...........aa...
        ................"""
EGG = """
        ................
        ................
        ................
        ......aaaa......
        .....adeeda.....
        ....adeffeda....
        ....adeffedca...
        ...addeeeddca...
        ...addeedddca...
        ...addddddcca...
        ...acddddccba...
        ....acccccba....
        ....abbccbba....
        .....aabbaa.....
        .......aa.......
        ................"""
TUSK = """
        ................
        ................
        .........aa.....
        ........afea....
        ........aeda....
        ........aeda....
        ........aeda....
        .......aedca....
        .......aedca....
        ......aeddca....
        .....aeddca.....
        ...aaeddcba.....
        ..acdddcba......
        ..abcccba.......
        ...abbaa........
        ....aa.........."""
# A big piece from the shoulder, dark, with a thick white rim.
BEAR_MEAT = """
        ................
        ................
        .....aaaaaa.....
        ...aagfffgfaa...
        ..agfeeddeefga..
        .agfeddccddefga.
        .afeddccbccddfa.
        .afedccbccddefa.
        .agfedccddgdefa.
        ..afeddcdggdfga.
        ..agfeeddddefa..
        ...aagfeeefga...
        .....aagffaa....
        .......aaaa.....
        ................
        ................"""
CLAW_ITEM = """
        ................
        ................
        ....aaaa........
        ...affeeaaa.....
        ...afeeeedda....
        ....aaeeeddda...
        .....accddddca..
        ......aabdddca..
        ........abddcba.
        .........addcba.
        ..........adcba.
        ..........accba.
        ...........acba.
        ...........aba..
        ............a...
        ................"""
NEST_ITEM = """
        ................
        ................
        ................
        ................
        ...a..aaaa..a...
        ....adccbdaa....
        ..aadbaaaabda...
        .adcbaaaaaabcda.
        .acdcbaaaabdcba.
        aabcddcbbcddcbaa
        .acbacddcdcabca.
        ..abccbaabccba..
        .a.aabccccbaa.a.
        ....a.aaaa.a....
        ................
        ................"""


def animal_egg(name, colors, mark, eyes="dark", nose=None, ears=()):
    """An egg in the coat of the animal, with a face. ears: pixels above the shell."""
    image = Image.new("RGBA", (16, 16))
    rng = random.Random(zlib.crc32(name.encode()))
    spots = noise(rng, 3, 2)
    rows = {1: (6, 9), 2: (5, 10), 3: (4, 11), 4: (4, 11), 5: (3, 12), 6: (3, 12), 7: (2, 13), 8: (2, 13), 9: (2, 13), 10: (2, 13), 11: (2, 13), 12: (3, 12), 13: (3, 12), 14: (5, 10)}
    for y, (first, last) in rows.items():
        for x in range(first, last + 1):
            edge = x in (first, last) or y in (1, 14)
            light = 3 - (x > 9) - (y > 11) + (x < 7 and y < 7)
            image.putpixel((x, y), colors[0 if edge else mark[0] if spots(x, y) > 0.3 and y < 8 else max(1, min(4, light))] if not isinstance(mark[0], tuple) or edge or not (spots(x, y) > 0.3 and y < 8) else mark[0])
    for x, y, color in ears:
        image.putpixel((x, y), color)
    for x in (5, 10):
        for y in (8, 9):
            image.putpixel((x, y), palette("16110f")[0])
    for x, y, color in nose or ():
        image.putpixel((x, y), color)
    return image


# An egg in the colours of the animal, with its ears and what else you know it by.
DEER_EGG = """
        .n.n........n.n.
        .n.m.n....n.m.n.
        .mnm.m....m.mnm.
        ..mm.m.cc.m.mm..
        ....mmcddcmm....
        .cc..cdeedc..cc.
        .cpbcdeeeedcbpc.
        ..bbdeeeedddbb..
        ...bdkeeedkdb...
        ...bdkeeedkdb...
        ..bcdddeedddcb..
        ..bccdpooppccb..
        ..bbccpkkpcbbb..
        ...bbcpppccbb...
        ....abbbbbba....
        ......aaaa......"""
BOAR_EGG = """
        ................
        ...a........a...
        ..aba.aaaa.aba..
        ..acbabbbbabca..
        ...abcbaabcba...
        ...acdcbbcdca...
        ..abcdcbbcdcba..
        ..accddccddcca..
        ..acykdccdkyca..
        .abcdddccdddcba.
        .abgsstttsssgba.
        .aigstkttkstgia.
        .aiggttttttggia.
        ..aggssssssgga..
        ...aabbccbbaa...
        .....aaaaaa....."""


SNARE_LOOPS = {
    "set": """
        ................
        ................
        ................
        ................
        ................
        .......n........
        .......l........
        ......nmo.......
        .....m...n......
        ....n.....m.....
        ....l.....n.....
        ....m.....o.....
        ....n.....m.....
        .....m...l......
        ......nmn.......
        ................""",
    "holding": """
        ................
        ................
        ................
        ................
        ................
        .......n........
        .......l........
        .......m........
        .......n........
        ......nom.......
        ......l.n.......
        ......nmo.......
        ................
        ................
        ................
        ................""",
    "sprung": """
        ................
        ................
        ................
        ................
        ................
        .......n........
        .......l........
        .......m........
        .......n........
        .......o........
        .......m........
        .......l........
        ......n.........
        .....n..........
        .....lm.........
        .......no.......""",
}
# a-e wood, k-p cord.
SNARE = """
        ................
        .aa.............
        .edca........ba.
        ..bdcca.....bda.
        ..ab.bdccaabdca.
        ..bca..bddcdca..
        ..bda...lbddca..
        ..bda...m.bdcca.
        ..bda.nmon.bcbda
        ..bdan...mm.bda.
        ..bdal....n.bda.
        ..bdam....o.bda.
        ..bdakn..mk.bda.
        ..bca.kmnk..bca.
        ..aa........aa..
        ................"""


def stick(tips):
    """Poles standing side by side, two pixels each. Tips are freshly cut."""
    colors = WOOD if not tips else palette("7a5c34 957446 ab8a59 c2a46f d3b985")
    rng = random.Random("trap_stick")
    image = Image.new("RGBA", (16, 16))
    for x in range(16):
        for y in range(16):
            image.putpixel((x, y), colors[(3 if x % 2 == 0 else 2) - int(rng.random() < 0.25) + int(rng.random() < 0.08)])
    return image


def pit_cover():
    """Dead leaves and grass over a lattice of sticks, with gaps where you can see it is hollow."""
    rng = random.Random("pit_cover")
    image = Image.new("RGBA", (16, 16), (43, 36, 24, 255))
    for line in (2, 7, 12):
        for along in range(16):
            image.putpixel((along, line), WOOD[3 - int(rng.random() < 0.3)])
            image.putpixel((along, line + 1), WOOD[1])
            image.putpixel((line + 1, along), WOOD[2 + int(rng.random() < 0.3)])
    litter = palette("423a22 4f4729 5c5331 6a603a 786d45")
    for _ in range(75):
        x, y, shade, across = rng.randrange(16), rng.randrange(16), 1 + rng.randrange(3), rng.random() < 0.5
        for step in range(3):
            at = ((x + step * across) % 16, (y + step * (not across)) % 16)
            image.putpixel(at, litter[min(4, shade + (step == 1))])
            image.putpixel(((at[0] + (not across)) % 16, (at[1] + across) % 16), litter[shade - 1])
    return image


def tempered(image, light, dark):
    """Clay with grains in it."""
    rng = random.Random("temper")
    result = image.copy()
    for i in range(26):
        result.putpixel((rng.randrange(16), rng.randrange(16)), light if i % 2 else dark)
    return result


def lamp_shade():
    """A pane of mica: thin, smoky and a little cracked, so you see the flame through it."""
    image = Image.new("RGBA", (16, 16))
    rng = random.Random("shade")
    thick = noise(rng, 4, 2)
    for x in range(4, 12):
        for y in range(5, 11):
            edge = x in (4, 11) or y == 5
            alpha = 170 if edge else round(50 + 70 * thick(x, y))
            image.putpixel((x, y), ((171, 156, 125) if edge else (222, 208, 174)) + (alpha,))
    for x, y in ((6, 7), (7, 8), (9, 6)):
        image.putpixel((x, y), (120, 104, 78, 130))
    return image


def lamp_shade_item():
    """The panes seen from the side, over the picture of the lamp."""
    image = Image.new("RGBA", (16, 16))
    for x in range(4, 12):
        for y in range(1, 6):
            edge = x in (4, 11) or y == 1
            image.putpixel((x, y), (171, 156, 125, 230) if edge else (222, 208, 174, 105 + 25 * ((x + y) % 3)))
    return image


def hanging_lodestone(turn):
    """Seen from above and a little from the side: a long black stone on a thread. One end is polished bright. Turn 0 points up, and it goes round in 16."""
    colors = palette("121216 24252b 34363e 474a53 5f636d")
    bright = palette("a9adb8 d5d9e2")
    image = Image.new("RGBA", (16, 16))
    angle = math.tau * turn / 16
    ahead = (math.sin(angle), -math.cos(angle))
    middle = (7.5, 9.0)
    inside = {}
    for x in range(16):
        for y in range(16):
            dx, dy = x - middle[0], y - middle[1]
            along, across = dx * ahead[0] + dy * ahead[1], dx * -ahead[1] + dy * ahead[0]
            # Pointed at the bright end.
            wide = 2.7 if along < 1 else 2.7 - 0.36 * (along - 1)
            if abs(along) <= 6.4 and abs(across) <= wide:
                inside[x, y] = (along, dy - dx)
    for (x, y), (along, low) in inside.items():
        edge = any((x + a, y + b) not in inside for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1)))
        shade = 0 if edge else 1 if low > 2.5 else 2 if low > -1 else 3 if low > -3 else 4
        image.putpixel((x, y), bright[0 if edge else 1] if along > 3.4 else colors[shade])
    for y in range(0, 9):
        image.putpixel((7, y), PLANT[4 if y % 2 else 3])
    for x in (6, 7, 8):
        image.putpixel((x, 9), PLANT[2 if x == 7 else 3])
    return image


# Hides are drawn in hide_textures.py.
HIDE_COLORS = {
    "raw": "571d1b 7b302a 994438 b05b48 cb7d62",
    "fleshed": "7d4a35 9a6146 b07556 c28a68 d6a582",
    "bare": "8a6a3c a5844e ba9a60 cbae74 dfc791",
    "greased": "3f2412 583519 6e4624 835730 a87a4a",
    "tanned": "5f3a20 7a4f2f 91633d a5764c bd9064",
    "leather": "3f1b0d 5d2b16 75391e 8a4a29 a8653d",
}


FUR = palette("2a1d13 46321f 5a4229 6d5234 856745 a58a62")
# a-f fur from dark to light, l-n the leather inside and the seams.
FUR_CLOTHES = {
    "fur_hat": """
        ................
        ................
        ................
        .....aaaaaa.....
        ....adeeddca....
        ...aeffeeddca...
        ...aefeeddcca...
        ..aeedeedcdcba..
        ..adedddcdccba..
        ..aeeeeeddddca..
        ..afeffeeedeca..
        ..addaaaaaacba..
        ..adca....abca..
        ..acba....abba..
        ...aa......aa...
        ................""",
    "fur_coat": """
        ................
        ...aaa....aaa...
        ..aeefaaaafdca..
        .aeffeffffedcca.
        .aeeeeefeeddcba.
        .aedaedmldcacba.
        .aedaeemldcacba.
        .adcaedmldcabba.
        .aacaeemldcaaaa.
        ..aaaedmldca....
        ....aeemldca....
        ....aedmldca....
        ....aeemlcca....
        ....afffeeda....
        ....adeedcca....
        .....aaaaaa.....""",
    "fur_trousers": """
        ................
        ....aaaaaaaa....
        ....amlmlmla....
        ....aeeeddca....
        ....aefeedca....
        ....aeedddca....
        ....aeedadca....
        ....aedaadca....
        ....aeda.aca....
        ....aeda.aca....
        ....aeda.aca....
        ....aeda.aca....
        ....affa.aea....
        ....aeda.aca....
        ....aaaa.aaa....
        ................""",
    "fur_boots": """
        ................
        ................
        ................
        ................
        ..aaaa....aaaa..
        .affeea..aeffda.
        .aeefda..aeeeca.
        ..amla....amla..
        ..aeda....adca..
        ..aeda....adca..
        .aeeda....adcca.
        aeeeda....adccca
        aedcca....abccca
        alllla....alllla
        .aaaa......aaaa.
        ................""",
}
# Bleached, for the game to colour.
PALE_FUR = palette("6a625a 8f867c a89f94 c2b9ad d9d1c5 f0eadf")
BEDDING = palette("5a4526 7d6236 a08048 bb9a5c d2b678 7c5230")


def bedding():
    """Dry grass and old leaves in a heap: short stalks in every direction, darker between them."""
    rng = random.Random("bedding")
    image = Image.new("RGBA", (16, 16), BEDDING[1])
    for shade, count in ((0, 10), (2, 26), (3, 22), (5, 7), (4, 9)):
        for _ in range(count):
            x, y, slope = rng.randrange(16), rng.randrange(16), rng.choice((-1, 0, 0, 0, 1))
            for step in range(rng.randrange(2, 5)):
                image.putpixel(((x + step) % 16, (y + slope * (step // 2)) % 16), BEDDING[shade])
    return image


def leaf_bed():
    """The same heap with whole leaves on it, fallen in every direction and still a little green here and there."""
    rng = random.Random("leaf bed")
    image = bedding()
    for colors, count in ((palette("4b3318 7a4f24 9a6a33"), 6), (palette("5a3d1c 946429 b98a45"), 6), (palette("41431f 6a6a34 878646"), 3)):
        for _ in range(count):
            x, y = rng.randrange(16), rng.randrange(16)
            along, across = rng.choice((((1, 0), (0, 1)), ((0, 1), (1, 0)), ((1, 1), (1, 0)), ((1, -1), (0, 1))))
            # Dark below, light along the middle, one pixel of stalk.
            for step, side, shade in ((0, 0, 1), (1, 0, 2), (2, 0, 1), (1, 1, 0), (0, 1, 0), (1, -1, 1), (3, 0, 0)):
                image.putpixel(((x + along[0] * step + across[0] * side) % 16, (y + along[1] * step + across[1] * side) % 16), colors[shade])
    return image


def leaf_bed_edge():
    """Leaves and stalks that slid off the heap: seen from above, thick at the top and loose at the bottom."""
    rng = random.Random("leaf bed edge")
    heap = leaf_bed()
    image = Image.new("RGBA", (16, 16))
    for x in range(16):
        for y in range(rng.choice((2, 3, 3, 4, 5))):
            image.putpixel((x, y), heap.getpixel((x, y + 5)))
    for _ in range(5):
        x, y = rng.randrange(15), rng.randrange(4, 7)
        for step in range(2):
            image.putpixel((x + step, y), heap.getpixel((x, y + step)))
    return image


def wet(name, glints):
    """Water makes stone dark. On top it stands in the hollows and shines."""
    image = Image.open(TEXTURES / f"block/{name}.png").convert("RGBA").crop((0, 0, 16, 16))
    for x in range(16):
        for y in range(16):
            r, g, b, a = image.getpixel((x, y))
            image.putpixel((x, y), (int(r * 0.52), int(g * 0.55), int(b * 0.64), a))
    if glints:
        rng = random.Random("wet " + name)
        depth = noise(rng, 4, 4)
        where = sorted(((x, y) for x in range(2, 14) for y in range(2, 14)), key=lambda at: depth(*at))[-46:]
        for x, y in where:
            r, g, b, a = image.getpixel((x, y))
            shine = (x, y - 1) not in where
            image.putpixel((x, y), (168, 186, 196, a) if shine else (int(r * 0.8 + 18), int(g * 0.8 + 28), int(b * 0.8 + 40), a))
    return image


def pelt_bed():
    """Left: the pelts from above, foot of the bed at the top. Right: the rolled up pelt, bare skin, grass that sticks out and hair that hangs down."""
    rng = random.Random("pelt_bed")
    image = Image.new("RGBA", (32, 32))

    def fur(x0, y0, x1, y1, base, along=True):
        for x in range(x0, x1):
            for y in range(y0, y1):
                image.putpixel((x, y), FUR[base])
        for _ in range((x1 - x0) * (y1 - y0) // 5):
            x, y, shade = rng.randrange(x0, x1), rng.randrange(y0, y1), rng.choice((-1, -1, 1, 1))
            for step in range(rng.randrange(2, 4)):
                at = (x, y + step) if along else (x + step, y)
                if at[0] < x1 and at[1] < y1:
                    image.putpixel(at, FUR[base + shade])

    # Three pelts across the bed. Each lies over the next, with a ragged edge and a shadow under it.
    fur(0, 0, 16, 32, 3)
    fur(0, 0, 16, 21, 2)
    fur(0, 0, 16, 10, 3)
    for edge in (10, 21):
        for x in range(16):
            depth = (0, 1, 1, 0, 0, 1, 2, 1, 0, 0, 1, 0, 1, 1, 2, 1)[(x + edge) % 16]
            above = image.getpixel((x, edge - 2))
            for y in range(edge, edge + depth):
                image.putpixel((x, y), above)
            image.putpixel((x, edge + depth), FUR[1 if x % 5 else 0])
    fur(16, 0, 32, 10, 2, along=False)
    skin = palette(HIDE_COLORS["tanned"])
    blotches = noise(rng, 4, 4)
    for x in range(16, 32):
        for y in range(16, 20):
            image.putpixel((x, y), skin[1 if y in (16, 19) else 3 if blotches(x % 16, y % 16) < 0.6 else 2])
        for y in range(24, 24 + (3, 1, 2, 3, 2, 1, 3, 2, 0, 2, 3, 1, 2, 3, 1, 2)[x - 16]):
            image.putpixel((x, y), BEDDING[4 if y == 24 else rng.choice((2, 3, 3))])
        for y in range(29, 29 + (1, 2, 2, 1, 1, 2, 1, 2, 1, 1, 2, 2, 1, 1, 2, 1)[x - 16]):
            image.putpixel((x, y), FUR[3 if y == 29 else rng.choice((1, 2))])
    return image


# a-e leather, k-p cord.
WATERSKIN = """
        ................
        ...........aa...
        ..........aeca..
        ....nn....adca..
        ...m..nn.nlmla..
        ..l.....adca.n..
        ..m....addca.m..
        ..l...aeedcba.l.
        ..m..aeeddccbam.
        ...laeeddddcbal.
        ...aeeddddccbba.
        ...aeddddcccbba.
        ...adddcccccbba.
        ....adccccbbba..
        .....aabbbbaa...
        .......aaaa....."""


def worn_fur(legs, colors=FUR):
    """The layer that players wear, in the layout of vanilla's armour."""
    rng = random.Random("worn_fur")
    image = Image.new("RGBA", (64, 32))

    def fill(x0, y0, x1, y1, trim=()):
        for x in range(x0, x1):
            for y in range(y0, y1):
                image.putpixel((x, y), colors[3 if rng.random() < 0.6 else 2])
        for _ in range((x1 - x0) * (y1 - y0) // 7):
            x, y, shade = rng.randrange(x0, x1), rng.randrange(y0, y1), rng.choice((1, 1, 2, 4))
            for step in range(rng.randrange(1, 4)):
                if y + step < y1:
                    image.putpixel((x, y + step), colors[shade])
        for y in trim:
            for x in range(x0, x1):
                image.putpixel((x, y), colors[5 if rng.random() < 0.55 else 4])

    if legs:
        fill(4, 16, 8, 20)
        fill(0, 20, 16, 31, (30,))
        fill(16, 27, 40, 32)
        for x in range(16, 40):
            image.putpixel((x, 27), (125, 69, 38, 255))
        return image
    fill(8, 0, 16, 8)
    fill(0, 8, 32, 13, (12,))
    fill(0, 13, 7, 16)
    fill(17, 13, 32, 16)
    fill(20, 16, 36, 20, (18, 19))
    fill(16, 20, 40, 32, (20, 31))
    for y in range(21, 31):
        image.putpixel((23, y), (93, 53, 31, 255))
        if y % 3 == 0:
            image.putpixel((24, y), (190, 172, 130, 255))
    fill(44, 16, 48, 20)
    fill(40, 20, 56, 29, (28,))
    fill(8, 16, 12, 20)
    fill(0, 25, 16, 32, (25,))
    for x in range(16):
        image.putpixel((x, 31), (74, 43, 25, 255))
    return image


def pot_content(kind):
    """Seen from above; only the middle shows."""
    if kind == "salt":
        return layered("pot salt", palette("c9c6c0 d9d6d0 e6e4df f1f0ec fbfaf8"), (10, 20, 30, 25, 15), ((2, 2, 0.6), (1, 1, 0.6)))
    if kind == "dye":
        # Grey: the game gives it the colour of the dye.
        return layered("pot water", palette("a8a8a8 bdbdbd d0d0d0 e4e4e4 f8f8f8"), (12, 26, 34, 20, 8), ((8, 2, 0.6), (4, 1, 0.4)))
    if kind == "stew":
        image = layered("pot stew", palette("76461f 8b5728 9c6632 ad7740 bf8c52"), (12, 24, 32, 22, 10), ((4, 4, 0.5), (2, 1, 0.5), (1, 1, 0.3)))
    else:
        image = layered("pot water", palette("33607f 3d6f91 4a7da0 5c8eae 7ba8c2"), (12, 26, 34, 20, 8), ((8, 2, 0.6), (4, 1, 0.4)))
    if kind != "water":
        pieces = ((5, 5, "8a4a35 a8644a"), (9, 4, "b8742e d39548"), (6, 9, "7b8a3c 98a855"), (10, 8, "8a4a35 a8644a"), (8, 6, "b9a878 d6c79a"), (4, 11, "b8742e d39548"), (9, 11, "7b8a3c 98a855"))
        for x, y, colors in pieces:
            dark, light = palette(colors)
            image.putpixel((x, y), light)
            image.putpixel((x + 1, y), light)
            image.putpixel((x, y + 1), dark)
            image.putpixel((x + 1, y + 1), dark)
    return image


SALT = """
        ................
        ................
        ................
        .......cd.......
        ......cddd......
        .....bcddec.....
        .....ccdedd.....
        ....bcdedddc....
        ...bbcddedddc...
        ...bcdddddecdb..
        ..bbcdeddddddcb.
        ..abccddcddedcb.
        .aabbccbcdddccba
        ..aaabbabbccbba.
        ....aaaaaaabaa..
        ................"""


# Strips of meat, a split fish and a handful of shrivelled fruit. 0 is the outline, 5 the light.
STRIPS = """
        ................
        ..000.....000...
        ..0430...04430..
        ..03430..03430..
        ...0340...0340..
        ...03430..03430.
        ...02340..02340.
        ....0330...0330.
        ....03430..03430
        ....02350..02340
        ...02340..02340.
        ...0330...03320.
        ...0230...0230..
        ...0120...0120..
        ....00.....00...
        ................"""
SPLIT_FISH = """
        ................
        ............000.
        ...........0330.
        ..........03420.
        .......0000340..
        .....00435330...
        ....0454353200..
        ...045435432120.
        ..0454354321020.
        ..045354321000..
        .04543543210....
        .0453543210.....
        .013543210......
        .00132100.......
        ..000000........
        ................"""
FRUIT = """
        ................
        ................
        ................
        .....000........
        ....03420.000...
        ....0343003420..
        ....0232003430..
        .000.000002320..
        03420.0342000...
        0343003443000...
        0232003433034200
        .0000.022203443.
        ..0342000003332.
        ..03330..002220.
        ...000.....000..
        ................"""
PRESERVED = {
    "dried_meat": ("3a1712 5a2a1f 7a3d2c 91513a a7694c bd8562", STRIPS),
    "smoked_meat": ("24110c 3d1f15 5a2f1e 73422a 8b563a a4714f", STRIPS),
    "salted_meat": ("5a2a26 7f433c 9f5c50 b87a6a d2a797 efe4dc", STRIPS),
    "dried_fish": ("4a4234 6d6250 8f8268 a99c80 c3b799 ddd4ba", SPLIT_FISH),
    "salted_fish": ("4f5257 757a7e 9aa0a2 bac0c0 d6dad8 f1f2ee", SPLIT_FISH),
    "smoked_fish": ("3a2412 5a3a1e 7d542c 9b6f3c b98c50 d3ab6c", SPLIT_FISH),
    "dried_fruit": ("2e1218 4c1d26 6b2b33 85403f 9f5a4c b97d62", FRUIT),
}


WICKER = palette("3b2814 5a4022 7a5a31 967445 b08f5c c6a975")


def wicker():
    """Thin shoots, over one upright and under the next. A dark gap every fourth row keeps it from looking like a chequerboard."""
    image = Image.new("RGBA", (16, 16))
    rng = random.Random("wicker")
    for y in range(16):
        for x in range(16):
            over = (x // 2 + y) % 2 == 0
            shade = (4 if x % 2 == 0 else 3) if over else 2
            if y % 4 == 3:
                shade -= 1
            if over and rng.random() < 0.12:
                shade += rng.choice((-1, 1))
            image.putpixel((x, y), WICKER[shade])
    return image


def wicker_rim():
    image = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            image.putpixel((x, y), WICKER[(1, 3, 5, 4)[(x + y) % 4]])
    return image


def wicker_cage(mouth):
    """Rods along the trap and thinner ties across, with water between. The mouth has a hole in the middle instead."""
    image = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            if mouth and 6 <= x < 10 and 9 <= y < 13:
                continue
            if mouth and (x in (5, 10) and 8 <= y < 14 or y in (8, 13) and 5 <= x < 11):
                image.putpixel((x, y), WICKER[4 if y < 11 else 2])
            elif x % 2 == 1:
                image.putpixel((x, y), WICKER[(3, 4, 3, 2)[(x * 3 + y) // 2 % 4]])
            elif y % 5 == 2:
                image.putpixel((x, y), WICKER[1])
    return image


# base x, top x, height, leaves start
WILLOW_SHOOTS = {
    0: ((7, 6, 5), (8, 9, 6), (6, 4, 4), (9, 11, 4)),
    1: ((7, 6, 9), (8, 9, 10), (6, 3, 7), (9, 12, 7)),
    2: ((7, 6, 13), (8, 10, 12), (6, 2, 10), (9, 13, 10), (8, 8, 11)),
    3: ((7, 6, 16), (8, 10, 15), (6, 1, 13), (9, 14, 13), (7, 3, 15), (9, 12, 15)),
}
WILLOW_BARK = palette("4a3f20 645a2c 7d7338 928847")
WILLOW_LEAF = palette("33481c 415c26 517031 63823d 78964c")


def willow(age):
    image = Image.new("RGBA", (16, 16))
    rng = random.Random(f"willow {age}")
    for base, top, height in WILLOW_SHOOTS[age]:
        for step in range(height):
            part = step / 15
            # Straight up first, then leaning outwards.
            x = round(base + (top - base) * (step / max(1, height - 1)) ** 1.4)
            y = 15 - step
            if age > 0 and step > 2 and step % 2 == 0:
                for side in (-1, 1):
                    if 0 <= x + side < 16 and rng.random() < 0.95:
                        image.putpixel((x + side, y), WILLOW_LEAF[min(4, int(part * 3) + rng.randrange(2))])
                        if 0 <= x + 2 * side < 16 and y + 1 < 16 and rng.random() < 0.65:
                            image.putpixel((x + 2 * side, y + 1), WILLOW_LEAF[int(part * 3)])
            image.putpixel((x, y), WILLOW_BARK[min(3, int(part * 4))] if step < height - 2 or age == 0 else WILLOW_LEAF[4])
    # The stump they grow from.
    for x in range(6, 10):
        image.putpixel((x, 15), WILLOW_BARK[0 if x in (6, 9) else 1])
    return image


BUNCH = """
        ................
        ...........l.m..
        ........l.lm.bl.
        .......lb.mb.b.l
        ........mb.bbm..
        ......l.bbbbl...
        .......mcbbc.m..
        ........cbcb....
        .......ccbc.....
        ......wwbc......
        .....bvwwc......
        ....bcbvw.......
        ...bcbcb........
        ..bcbcb.........
        ..acab..........
        ................"""
GATHERING_BASKET = """
        ................
        .....00000......
        ...004433300....
        ..043.....330...
        ..04.......30...
        .043.......330..
        .04.........30..
        0555454545454440
        0434343434343430
        .04422443224410.
        .02244224422430.
        .04422443224410.
        .02244224422430.
        ..044224432210..
        ..002242243200..
        ....00000000...."""


# The wild forms of crops. Leaves from dark to light, then what tells them apart: a flower or a red stalk.
WILD_PLANTS = {
    # Fine leaves below, flat white flower heads on thin stalks.
    "wild_carrots": ("2f4a24 40612c 56793a 739550", "b9bfae dfe3d6 f7f8f1", """
        ................
        ....yzzy........
        ..xzzyzzzx......
        ...xyxyyx..xzy..
        .....c....yzyzzx
        .....b.....xyyx.
        .xzy.b......c...
        xzyzy.b.....b...
        .xyx..b....b....
        ..c...b....b.c..
        ..b.c.b.d.b.c...
        .d.b.cb..cb..d..
        ..c.bdbc.bc.c...
        d..cb.bbcb.b.cd.
        .bca.b.abab.ab..
        ..ab.ababa.aba.."""),
    # A low bush of broad leaves, with purple flowers around a yellow heart.
    "wild_potatoes": ("263d22 36552b 4a7038 658c4a", "6f5596 9a80c0 e2bd4a", """
        ................
        ................
        ......y.........
        .....yzy...y....
        ..y...x...yzy...
        .yzy..b....x....
        ..x.ccb.cc.b.cc.
        ..bcddcbddcbcddc
        .ccbcccbcbcabccb
        cddcbabcddcbcbb.
        bcdcbccbcdcbddc.
        .bbacddcabacdcb.
        .ccbcdcbccbabb..
        cddcabbacddcbcc.
        bccbaabbbccbacdb
        .bba.ab.abba.bb."""),
    # Shiny leaves on red stalks, and a thin spike of green flowers.
    "wild_beetroot": ("274426 365d2e 4b7a3a 6a9a4e", "5d1f33 862f48 a94a5f", """
        ................
        .......c........
        ......dc........
        .......yd.......
        ......cy........
        .......yc....cc.
        ..cc..dy....cddb
        .cddc..yc..cdycb
        .cdycb.y..bdycb.
        .bcdyc.yc.cdyb..
        ..bcyb.y.bcyb...
        .cc.yb.yb.yb.cc.
        cddycbyyb.ybcddc
        bcddyybycyyydycb
        .bbbcyyyyyyccbb.
        ....bbxyxyxbb..."""),
}


FLAX_GREEN = palette("35491f 47602a 5d7a36 769346 90aa5c")
FLAX_RIPE = palette("5e4a1f 7f672c a0843d bb9f53 d2ba70")
FLAX_RETTED = palette("3d3a2c 565240 706b54 8b866b a5a085")
FLAX_DRY = palette("6d5a35 927c4c b39c66 cfba83 e4d3a2")
FLAX_FLOWER = palette("4a62ab 6d88cf 9ab0e6")
# height, green or ripe, flowers or seed heads
FLAX_STAGES = {0: (4, 0, ""), 1: (7, 0, ""), 2: (10, 0, ""), 3: (13, 0, "bud"), 4: (13, 0, "flower"), 5: (14, 1, "seed")}


def flax_plant(stage):
    """Thin straight stalks with narrow leaves, branching only at the top."""
    height, ripe, top = FLAX_STAGES[stage]
    colors = FLAX_RIPE if ripe else FLAX_GREEN
    rng = random.Random("flax plant")
    image = Image.new("RGBA", (16, 16))
    for x in (1, 3, 5, 8, 10, 12, 14):
        tall = height - rng.randrange(3 if height > 5 else 2)
        lean = rng.choice((-1, 0, 0, 1))
        for step in range(tall):
            at = x + (lean if step > tall * 0.65 else 0)
            shade = min(4, 1 + step * 3 // max(1, tall))
            if 0 <= at < 16:
                image.putpixel((at, 15 - step), colors[shade])
                side = at + (1 if step % 4 == 1 else -1)
                if step % 2 == 1 and 0 <= side < 16 and step < tall - 1:
                    image.putpixel((side, 15 - step), colors[max(0, shade - 1)])
        head = x + lean
        y = 15 - tall
        if top == "flower" and 1 <= head < 15:
            for dx, dy, color in ((0, 0, 2), (-1, 0, 1), (1, 0, 1), (0, -1, 1), (0, 1, 0)):
                image.putpixel((head + dx, y + dy), FLAX_FLOWER[color])
        elif top == "seed" and 0 <= head < 15:
            for dx, dy, color in ((0, 0, 3), (1, 0, 1), (0, 1, 2), (1, 1, 0)):
                image.putpixel((head + dx, y + dy), FLAX_RIPE[color])
        elif top == "bud" and 0 <= head < 16:
            image.putpixel((head, y), FLAX_FLOWER[0])
    return image


BARE = {
    "oak": palette("57462f 6e5a3e 86714f 9b8661"),
    "dark_oak": palette("4a3826 5e4932 735b40 87704f"),
    "birch": palette("5f4d45 7b685e 968779 b1a79c"),
    "pale": palette("5a5650 736e67 8c8780 a39e96"),
}


def bare_leaves(name):
    """Twigs of a tree in winter. They branch off thin and run on into the next block."""
    colors = BARE[name]
    rng = random.Random(f"bare {name}")
    image = Image.new("RGBA", (16, 16))

    def twig(x, y, dx, dy, length, shade):
        for step in range(length):
            image.putpixel((int(x) % 16, int(y) % 16), colors[max(0, min(3, shade + rng.choice((0, 0, 0, 1))))])
            if shade < 3 and step > 1 and rng.random() < 0.3:
                side = rng.choice((-1, 1))
                twig(x + (dy != 0) * side, y - (dx != 0) * side, side if dy else dx, dy if dy else side, rng.randrange(2, 5), shade + 1)
            x += dx
            y += dy
            if rng.random() < 0.3:
                x, y = (x + rng.choice((-1, 1)), y) if dy else (x, y + rng.choice((-1, 1)))

    twig(4, 15, 0, -1, 14, 0)
    twig(15, 9, -1, 0, 8, 1)
    return image


def withered_crop():
    """Collapsed, brown and limp."""
    colors = palette("3b3020 524430 6b5a3f 82704f")
    rng = random.Random("withered crop")
    image = Image.new("RGBA", (16, 16))
    for x in (2, 6, 9, 13):
        side = rng.choice((-1, 1))
        height = rng.randrange(4, 7)
        for step in range(height):
            image.putpixel((x, 15 - step), colors[min(2, step // 2)])
        # The top hangs down again.
        for step, (dx, dy) in enumerate(((1, 0), (2, 0), (3, 1), (3, 2), (4, 3))[:rng.randrange(3, 6)]):
            image.putpixel(((x + side * dx) % 16, 16 - height + dy), colors[3 if step < 2 else 2])
        image.putpixel(((x - side) % 16, 14), colors[2])
        image.putpixel(((x - 2 * side) % 16, 15), colors[1])
    return image


SLEEPER = palette("3a2b18 4d3a21 62492a 755934")
BEAM = palette("6b5231 8a6d43 a5875a b89a6b c9ad7f")
BOARD = palette("453421 5b462c 705837 836841 947850 a2875d")


def sleeper(image, points, rng):
    """A thin round log with its bark on, lit from above."""
    for x, y, side in points:
        if 0 <= x < 16 and 0 <= y < 16:
            image.putpixel((x, y), SLEEPER[(3 if side == 0 else 1) - (rng.random() < 0.3)])


# The same colours as the sheet of hammered copper it is cut from.
STRIP = palette("8a4025 ab5733 c66f47 dd8a5c")


def topped(shades, rng):
    """A pixel of the copper strip on a beam: the lit edge, or the flat of it."""
    return STRIP[shades[1 if rng.random() < 0.6 else 0]]


def wooden_rail(copper=False):
    image = Image.new("RGBA", (16, 16))
    rng = random.Random("wooden rail")
    for y in (1, 5, 9, 13):
        left, right = rng.choice((0, 1)), rng.choice((14, 15))
        sleeper(image, [(x, y + side, side) for x in range(left, right + 1) for side in (0, 1)], rng)
    for y in range(16):
        for x, shades in ((2, (3, 4)), (3, (2, 3)), (4, (0, 1)), (11, (3, 4)), (12, (2, 3)), (13, (0, 1))):
            # A split beam is never quite even. Pegs hold it to the sleepers.
            image.putpixel((x, y), BEAM[shades[1 if rng.random() < 0.6 else 0]])
    if copper:
        # The strip leaves the shaded side of the beam bare, so it still reads as wood.
        for y in range(16):
            image.putpixel((2, y), topped((2, 3), rng))
            image.putpixel((3, y), topped((1, 2), rng))
            image.putpixel((11, y), topped((2, 3), rng))
            image.putpixel((12, y), topped((1, 2), rng))
    for y in (1, 5, 9, 13):
        for x in (3, 12):
            image.putpixel((x, y), STRIP[0] if copper else SLEEPER[0])
    return image


def wooden_rail_corner(copper=False):
    """The same track around the bottom right corner."""
    image = Image.new("RGBA", (16, 16))
    rng = random.Random("wooden corner")
    for degrees in (12, 34, 56, 78):
        angle = math.radians(degrees)
        for step in range(0, 29):
            radius = 1.5 + step * 0.5
            for side in (0, 1):
                x = 16 - radius * math.cos(angle) + side * math.sin(angle) * 0.9
                y = 16 - radius * math.sin(angle) + side * math.cos(angle) * 0.9
                sleeper(image, [(int(x), int(y), side)], rng)
    for y in range(16):
        for x in range(16):
            radius = math.hypot(16 - x - 0.5, 16 - y - 0.5)
            for outer in (14.0, 5.0):
                across = outer - radius
                if 0 <= across < 3:
                    shades = ((3, 4), (2, 3), (0, 1))[int(across)]
                    image.putpixel((x, y), BEAM[shades[1 if rng.random() < 0.6 else 0]])
                    if copper and across < 2:
                        image.putpixel((x, y), topped(((2, 3), (1, 2))[int(across)], rng))
    if copper:
        for degrees in (12, 34, 56, 78):
            angle = math.radians(degrees)
            for radius in (12.5, 3.5):
                image.putpixel((int(16 - radius * math.cos(angle)), int(16 - radius * math.sin(angle))), STRIP[0])
    return image


def mine_cart():
    """The skin of the cart. Every wall is boards laid along it, with darker posts at the corners."""
    image = Image.new("RGBA", (64, 64))
    rng = random.Random("mine cart")

    def boards(x0, y0, width, height, posts=(), base=3, size=3):
        for y in range(height):
            board = random.Random(f"{x0} {y0} {y // size}").choice((-1, 0, 0, 1))
            run = 0
            for x in range(width):
                if rng.random() < 0.18:
                    run = rng.choice((-1, 0, 0, 1))
                shade = base + board + run
                if y % size == size - 1:
                    shade = 1
                if x in posts:
                    shade = 2 if y % size else 1
                image.putpixel((x0 + x, y0 + y), BOARD[max(0, min(5, shade))])

    # The floor from above and below, and its edges.
    boards(0, 12, 44, 18, base=2)
    # Ends and sides: a thin rim on top, then the outer and the inner wall.
    boards(0, 0, 28, 2, base=5, size=9)
    boards(0, 2, 28, 9, posts=(0, 1, 2, 13, 14, 15, 16, 27))
    boards(0, 32, 44, 2, base=5, size=9)
    boards(0, 34, 44, 9, posts=(0, 1, 2, 11, 12, 21, 22, 23, 24, 43))
    # Wheels: a slice of a log, with rings and a hub.
    for left in (47, 53):
        for y in range(5):
            for x in range(5):
                corner = x in (0, 4) and y in (0, 4)
                ring = max(abs(x - 2), abs(y - 2))
                shade = (0, 4, 2)[ring] if not corner else 1
                image.putpixel((left + x, 1 + y), BOARD[shade])
    for x in range(46, 58):
        image.putpixel((x, 0), BOARD[2 + x % 2])
    for y in range(1, 6):
        image.putpixel((46, y), BOARD[1 + y % 2])
        image.putpixel((52, y), BOARD[1 + y % 2])
    return image


MINE_CART = """
................
........ee......
......eegfee....
....eeghhgffee..
..eeghhhhhhgffe.
.eehhhhhhhhhhee.
.deeehhhhhhheeca
.dddceehhheebcca
.cccdddceebbcbba
.dddcccdecccbcca
.ddddddcecbbccca
.cccdddcebcccbb.
..aaccccebccaa..
.acbaaccebaaaca.
.abca..aaaacbba.
..aa......aaaa..
"""


def stalks(name, colors, end=False):
    rng = random.Random(name)
    image = Image.new("RGBA", (16, 16))
    for y in range(16):
        shade = rng.randrange(1, 5)
        for x in range(16):
            if end:
                image.putpixel((x, y), colors[rng.choice((0, 2, 3, 4))])
            else:
                if rng.random() < 0.12:
                    shade = rng.randrange(1, 5)
                image.putpixel((x, y), colors[max(0, shade - 1) if x in (4, 5, 11) else shade])
    if not end:
        # The two strings around the sheaf.
        for y in range(16):
            image.putpixel((4, y), PLANT[1 + y % 2])
            image.putpixel((11, y), PLANT[1 + y % 2])
    return image


def rope_block():
    image = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            image.putpixel((x, y), FLAX_DRY[(0, 2, 4, 3)[(x + y) % 4]])
    return image


SHEAF = """
        ................
        ..........0.4.3.
        .......0.34.343.
        ........3432432.
        .......034234320
        ........32432310
        .......04324310.
        .......pq43210..
        ......3qpq210...
        .....3432qp.....
        ....3432431.....
        ..034324310.....
        .0343243210.....
        .03432432.0.....
        ..3432.31.......
        ....0..0........"""
FLAX_FIBRE = """
        ................
        ..........000...
        ........0044330.
        .......044343230
        ......0434433210
        .....0443432210.
        .....pqp33210...
        ....0qpqp210....
        ...044343310....
        ..0443434310....
        ..0434343210....
        .04343432310....
        .0434343210.....
        .0343.32.10.....
        ..03.0.3........
        ................"""
LINEN = """
        ................
        ................
        ...0000000000...
        ..044343434320..
        .04434343433210.
        .03343434343210.
        .04434343433210.
        .03343434343210.
        .00000000000210.
        .04444444443010.
        .03434343432010.
        .04343434343010.
        .03333333332000.
        .02222222221110.
        ..000000000000..
        ................"""
FLAX_SEEDS = """
        ................
        ................
        ................
        .......00.......
        ......0340......
        ......0230.00...
        ...00..00.0340..
        ..0340....0230..
        ..0230.00..00...
        ...00.0340......
        ......0230.00...
        ....00.00.0340..
        ...0340...0230..
        ...0230....00...
        ....00..........
        ................"""
FLAX_COMB = """
        ................
        .......w.w.w.w..
        .......w.v.w.v..
        ......wv.wvwv...
        .....wv.wvwv....
        ....0v0wvwv.....
        ...0330v0v......
        ....02330v......
        ....0.02330.....
        ...030.0233 0...
        ..0330...0230...
        .0330.....00....
        .020............
        ..0.............
        ................
        ................""".replace("3 0", "30")
SPINDLE = """
        ................
        .............00.
        ............0320
        ...........0320.
        ........0003200.
        .......0ghi200..
        ......0hihgi0...
        ......0ihigh0...
        .....00ghihg0...
        ....0ba0hgh0....
        ...0bcba0000....
        ....0bcb0.......
        ....030b0.......
        ...0320.0.......
        ..0320..........
        ..000..........."""
ROPE_COIL = """
        ................
        ....00000000....
        ...0342342340...
        ..034234234230..
        .0342000000342 0
        .0420......0230.
        .0340......0340.
        .0423000000420..
        .0342342342340..
        .0234234234230..
        .0423423423420..
        ..034234234200..
        ...00000002340..
        ..........0342 0
        ...........0340.
        ............00..""".replace(" 0", "0")


SPEAR_HEAD = """
        ................
        ............11..
        ..........1154..
        .........15540..
        ........155430..
        .......1554420..
        ......15544320..
        .....155443320..
        .....15443320...
        .....1443320....
        ....0344320.....
        ...01322200.....
        ..0132000.......
        ..02200.........
        ...00...........
        ................"""
ATLATL = """
        ................
        ..........bcd...
        ...........bdc..
        ...........0430.
        ..........04320.
        .........04320..
        ........04320...
        .......04320....
        ......04320.....
        .....04320......
        ....0pqp0.......
        ...0qpq0........
        ..0pqp0.........
        ..0430..........
        ..000...........
        ................"""
BONE = palette("5d5540 958b6e c0b797 ddd6bb f3efdd")
CHISEL = """
        ................
        ...........000..
        ..........04430.
        .........0453320
        ........04532210
        .......04532210.
        ......04532210..
        .....04532210...
        ....04532210....
        ...0453210......
        ..0453210.......
        ..045210........
        ..05210.........
        ..0100..........
        ................
        ................"""
BONE_NEEDLE = """
        ................
        .............0..
        ............030.
        ...........0430.
        ..........0430..
        .........0430...
        .........030....
        ........0430....
        .......0430.....
        ......0430......
        .....0430.......
        ....0430........
        ...03.30........
        ...0430.........
        ....00..........
        ................"""
BONE_AWL = """
        ................
        ............00..
        ...........0340.
        ..........04430.
        .........0443 0.
        ........0443 0..
        ........0330....
        .......0q0......
        ......0pq0......
        .....0cbp0......
        ....0cdb0.......
        ...0cdb0........
        ..0cdb0.........
        ..0bb0..........
        ...00...........
        ................""".replace(" 0", "0")
TALLY_BONE = """
        ................
        ...........00...
        ..........0430..
        ..........04400.
        .........0444430
        ........04443330
        .......0444300..
        ......044430....
        .....044430.....
        ....044430......
        .00044430.......
        0344430.........
        0333430.........
        .003430.........
        ...0330.........
        ....00.........."""
# One more cut for every sixteen notches: the picture gives an idea, the tooltip the number.
TALLY_CUTS = [[(9, 5), (10, 6)], [(7, 7), (8, 8)], [(5, 9), (6, 10)], [(10, 7), (8, 9)]]


def tally_bone(cuts):
    image = from_letters(dict(zip("01234", BONE)), TALLY_BONE)
    for cut in TALLY_CUTS[:cuts]:
        for at in cut:
            image.putpixel(at, BONE[1])
    return image


def spear(part, size):
    """Point up right in the inventory, up left in the hand, as vanilla does it. One pixel of a slanted line is 1.4 long."""
    image = Image.new("RGBA", (size, size))
    big = size == 32
    point = 11.0 if big else 6.0
    widest = 2.5 if big else 1.6
    for x in range(size):
        for y in range(size):
            along, across = (x + y) / 2, x - y
            shade = None
            if part == "point" and along < point:
                # A long leaf: slowly wider from a sharp tip, then quickly in to the binding.
                share = along / point
                half = widest * (share / 0.68 if share < 0.68 else 1.0 - 0.7 * (share - 0.68) / 0.32)
                if abs(across) / 2 <= half:
                    edge = abs(across) / 2 > half - 0.6
                    shade = (0 if across > 0 else 1) if edge else 5 if across < 0 else 4 if across == 0 else 3
            elif part == "handle" and point - 1 <= along and abs(across) <= 1:
                shade = 1 if across == 1 else 3 if across == -1 else 4 - (int(along) % 5 == 0)
                if along >= size - 1.5:
                    shade = 0
            elif part == "binding" and point - 0.5 <= along < point + (4 if big else 2) and abs(across) <= 1:
                shade = (4, 2, 3)[(int(along * 2) + across) % 3]
            if shade is not None:
                image.putpixel((x if big else size - 1 - x, y), GREY[shade])
    return image


def loaded_atlatl():
    """Strips for the model: shaft, stone and cord in grey, then wood, bone and grip."""
    image = Image.new("RGBA", (16, 16))
    for left, wide, colors in ((0, 2, GREY[3:5]), (2, 4, GREY[2:6]), (6, 2, GREY[2:4]), (8, 2, WOOD[2:5]), (10, 2, BONE[2:5]), (12, 2, PLANT[1:4])):
        for x in range(left, left + wide):
            for y in range(16):
                image.putpixel((x, y), colors[(x * 5 + y * (3 if left < 2 else 1) + y // 3) % len(colors)])
    return image


def needle_tea():
    image = water_bowl("tea")
    for x, y, color in ((6, 7, "c"), (7, 6, "e"), (8, 7, "d"), (9, 6, "f"), (10, 7, "c"), (9, 8, "d")):
        image.putpixel((x, y), NEEDLE_COLORS[color])
    return image


# The outline of a low heap: the first and last filled column of each row, from the top.
HEAP_ROWS = ((6, 9), (5, 11), (4, 12), (3, 12), (2, 13), (1, 14), (1, 14), (0, 15), (0, 15), (1, 14))
# Where the bits of a crushed chunk lie, and which of them are mineral.
CRUSHED_BITS = ((7, 4, 1), (11, 6, 0), (4, 7, 0), (8, 8, 1), (12, 9, 1), (2, 11, 1), (6, 12, 1), (10, 12, 0), (14, 12, 1))
GRIT_BITS = ((7, 4, 0), (10, 5, 1), (4, 6, 2), (7, 7, 1), (11, 8, 0), (2, 9, 0), (5, 9, 2), (8, 10, 0), (13, 10, 2), (1, 12, 1), (4, 12, 0),
             (7, 13, 2), (10, 12, 1), (13, 13, 0))


def heap(bits, kinds, top=3):
    """A heap of angular bits. Every pixel belongs to the nearest one, which is lit from the top left and dark below."""
    cells = {}
    for row, (first, last) in enumerate(HEAP_ROWS):
        for x in range(first, last + 1):
            y = top + row
            cells[x, y] = min(range(len(bits)), key=lambda i: (abs(bits[i][0] - x) + abs(bits[i][1] - y) + max(abs(bits[i][0] - x), abs(bits[i][1] - y)), i))
    image = Image.new("RGBA", (16, 16))
    for (x, y), owner in cells.items():
        def same(dx, dy):
            return cells.get((x + dx, y + dy)) == owner

        if (x, y + 1) not in cells or not same(0, 1) and not same(1, 0):
            shade = 0
        elif not same(0, 1) or not same(1, 0):
            shade = 2
        elif not same(0, -1) and not same(-1, 0):
            shade = 5
        elif not same(0, -1) or not same(-1, 0):
            shade = 4
        else:
            shade = 3
        image.putpixel((x, y), kinds[bits[owner][2]][shade])
    return image


def crushed(name, host):
    return heap(CRUSHED_BITS, (CHUNKS[host], CHUNKS[name]))


def grit():
    return heap(GRIT_BITS, (CHUNKS["granite"], CHUNKS["sandstone"], CHUNKS["basalt"]))


def dust(name):
    """A low heap, too fine to see grains in."""
    colors = CHUNKS[name]
    rng = random.Random(zlib.crc32(f"{name} dust".encode()))
    soft, fine = noise(rng, 4, 2), noise(rng, 1, 1)
    image = Image.new("RGBA", (16, 16))
    rows = HEAP_ROWS[1:]
    for row, (first, last) in enumerate(rows):
        for x in range(first, last + 1):
            # Lit from the top left, so it gets darker to the lower right.
            slope = 4.6 - 2.2 * (x - first) / (last - first) - 0.09 * row + 0.8 * soft(x, row) + 0.9 * fine(x, row) - 0.9
            edge = row == len(rows) - 1 or not rows[row + 1][0] <= x <= rows[row + 1][1] or x == last
            image.putpixel((x, row + 4), colors[1 if edge else max(2, min(5, round(slope)))])
    return image


def malachite():
    """Pebbles, with the bands you only see where they broke."""
    colors = CHUNKS["malachite"]
    image = Image.new("RGBA", (16, 16))
    for points, band in (
        ([(6, 2), (10, 2), (12, 5), (11, 8), (7, 8), (5, 5)], [(6, 5), (9, 4), (11, 5), (11, 6), (9, 5), (6, 6)]),
        ([(1, 9), (4, 6), (8, 8), (8, 12), (5, 14), (2, 13)], [(2, 10), (5, 9), (8, 10), (8, 11), (5, 10), (2, 11)]),
        ([(8, 10), (11, 7), (15, 9), (15, 13), (12, 15), (9, 14)], [(9, 11), (12, 10), (15, 11), (15, 12), (12, 11), (9, 12)]),
    ):
        x0, y0 = min(x for x, _ in points), min(y for _, y in points)
        top = [(x0 + 1, y0 + 1), (x0 + 5, y0 + 1), (x0 + 3, y0 + 3), (x0 + 1, y0 + 4)]
        image.alpha_composite(carve(colors, [(3, points), (4, top), (2, band)], 0.1, f"malachite{x0}"))
    return image


# Grown together cubes.
PYRITE_CRYSTALS = """
................
......2222......
....224555430...
...2455555443...
...3445554320...
...3334443210...
...3333322210...
.22333333222100.
24553333322210..
345554332221023.
334443321024553.
333332100455542.
333322103444321.
033221103333221.
.000100.0333210.
.........00000.."""


def bits_of(colors, shapes):
    """A few loose pieces, each with a lit top left and a dark lower right side."""
    image = Image.new("RGBA", (16, 16))
    for i, facets in enumerate(shapes):
        image.alpha_composite(carve(colors, facets, 0.06, f"bits{i}"))
    return image


def quartz():
    """Pointed crystals."""
    colors = CHUNKS["quartz"]

    def crystal(x, y, w, h):
        half = w // 2
        return [(4, [(x, y + 3), (x + half, y), (x + half, y + h), (x, y + h - 1)]), (2, [(x + half, y), (x + w, y + 3), (x + w, y + h - 1), (x + half, y + h)])]

    return bits_of(colors, [crystal(9, 5, 5, 9), crystal(2, 7, 4, 7), crystal(5, 1, 6, 13)])


def calcite():
    """Breaks into slanted blocks."""
    colors = palette("6d675b 989284 b9b4a6 d2cec2 e4e1d8 f7f5ef")

    def block(x, y, w, h):
        return [(3, [(x, y + 2), (x + w, y + 2), (x + w, y + h), (x, y + h)]), (5, [(x, y + 2), (x + 2, y), (x + w + 2, y), (x + w, y + 2)]),
                (2, [(x + w, y + 2), (x + w + 2, y), (x + w + 2, y + h - 2), (x + w, y + h)])]

    return bits_of(colors, [block(6, 2, 6, 6), block(1, 7, 5, 6), block(8, 8, 5, 6)])


def mica():
    """Thin shiny sheets that lie on each other like pages."""
    colors = palette("3a3329 5e5443 85785f ab9c7d cdbf9f ece2c8")
    sheets = [[(shade, [(x, y + 3), (x + 5, y), (x + 10, y + 2), (x + 9, y + 5), (x + 4, y + 7)])] for x, y, shade in ((4, 8, 2), (2, 5, 3), (3, 2, 4))]
    return bits_of(colors, sheets)


def magnetite():
    """Black, with the eight sides of a double pyramid."""
    colors = palette("121216 1e1f24 2c2d34 3d3f47 565963 7d818c")

    def crystal(x, y, r):
        return [(4, [(x, y - r), (x, y), (x - r, y)]), (2, [(x, y - r), (x + r, y), (x, y)]), (3, [(x - r, y), (x, y), (x, y + r)]), (1, [(x, y), (x + r, y), (x, y + r)])]

    return bits_of(colors, [crystal(11, 5, 4), crystal(12, 11, 4), crystal(5, 8, 5)])


WASHING_PAN = """
................
................
................
....33333333....
..334444444433..
.34221111111243.
3421000000112233
3310001111112223
3311111222222233
2331222222222332
1233322222333321
.12333333333321.
..112222222211..
....00000000....
................
................
"""


def sluice(kind):
    """Rough boards, dark and wet on the inside."""
    colors = {"board": WOOD[1:] + palette("b08f5c"), "bed": palette("2f2413 3c2e18 4a3a20 584627 675331")}[kind]
    return layered(f"sluice {kind}", colors, (10, 24, 34, 24, 8), ((8, 1, 0.8), (16, 4, 0.5), (2, 1, 0.25)))


def crushing_stone():
    """Granite, worn smooth and pale by the blows."""
    colors = ROCKS["granite"]
    image = rock("granite")
    rng = random.Random(41)
    for x in range(16):
        for y in range(16):
            far = ((x - 7.5) ** 2 + (y - 7.5) ** 2) ** 0.5
            if far < 4.4 + rng.random():
                image.putpixel((x, y), colors[min(len(colors) - 1, 3 + (rng.random() < 0.3) - (rng.random() < 0.18))])
    return image


BARK = palette("2c2113 3f301c 524027 665133 7a6240")
CUT_WOOD = palette("6b5230 8a6d41 a88852 bd9d64 cfb27a")
EMBER = palette("5a1f0c 8f3410 c9581a ee8a2c ffc45c")
COAL = palette("121110 1b1a19 262422 33302d 45413c")


def woodpile(end, lit):
    """Three rows of logs, stacked so tightly that only slits stay open. Lit, the slits glow."""
    rng = random.Random(7)
    image = Image.new("RGBA", (16, 16))
    bark, wood = (COAL, [COAL[1], COAL[2], COAL[3], COAL[4], COAL[4]]) if lit else (BARK, CUT_WOOD)
    for y in range(16):
        row, dy = min(y // 5, 2), y - 5 * min(y // 5, 2)
        for x in range(16):
            slit = EMBER[1 + rng.randrange(4)] if lit and rng.random() < 0.8 else BARK[0] if not lit else COAL[0]
            if end:
                log = min(x // 5, 2)
                dx = x - 5 * log
                if dx == 5 or dy == 5 or dx in (0, 4) and dy in (0, 4):
                    color = slit
                elif dx in (0, 4) or dy in (0, 4):
                    color = bark[3 if dx == 0 or dy == 0 else 1]
                elif dx == 2 and dy == 2:
                    color = wood[2]
                else:
                    color = wood[4 if dx + dy < 4 else 3 if dx + dy == 4 else 2]
                    if rng.random() < 0.2:
                        color = wood[2]
            elif dy == 4 or dy == 5:
                color = slit
            else:
                shade = (3, 3, 2, 1)[dy] - (rng.random() < 0.25) + (dy == 0 and rng.random() < 0.3)
                color = bark[max(0, shade)]
            image.putpixel((x, y), color)
    if not end and not lit:
        # A log ends here and the next one begins.
        for row, x in ((0, 11), (1, 4), (2, 13)):
            for dy in range(4):
                image.putpixel((x, row * 5 + dy), BARK[0])
                image.putpixel((x + 1, row * 5 + dy), CUT_WOOD[2 - (dy == 3)])
    return image


def charcoal_heap():
    """Black sticks that kept the grain of the wood, broken across."""
    image = layered("charcoal", COAL, (20, 26, 28, 18, 8), ((8, 1, 0.8), (4, 2, 0.5), (1, 1, 0.3)))
    for x, y, length in ((2, 2, 5), (9, 4, 6), (4, 8, 5), (11, 10, 4), (1, 13, 6), (9, 14, 5)):
        for dx in range(length):
            image.putpixel(((x + dx) % 16, y), COAL[4 if dx < length - 1 else 3])
            image.putpixel(((x + dx) % 16, (y + 1) % 16), COAL[0])
    return image


DAUB = palette("6b4f36 7d5e41 8e6d4d 9d7b59 ac8a66 bb9a76")


def daub():
    """Clay with chopped straw in it, smoothed by hand."""
    image = layered("daub", DAUB, (6, 18, 30, 28, 14, 4), ((8, 4, 0.9), (4, 2, 0.4), (2, 1, 0.3)))
    straw = palette("c4a86c a88c54")
    for x, y, slant in ((2, 3, 0), (9, 1, 1), (12, 6, 0), (5, 8, 1), (1, 12, 0), (10, 12, 1), (7, 14, 0)):
        for i in range(3):
            image.putpixel(((x + i) % 16, (y + (i // 2) * slant) % 16), straw[i == 2])
    return image


def kiln_front(state):
    """An arch at the bottom to feed the fire through, with soot above it."""
    image = daub()
    for x in range(16):
        for y in range(5, 16):
            reach = 4 if y > 9 else 3 if y > 8 else 2 if y > 7 else 0
            off = x - 7.5
            if abs(off) < reach:
                image.putpixel((x, y), COAL[0] if y < 14 else COAL[1])
            elif abs(off) < reach + 1 and y > 6 or y == 7 and abs(off) < 2:
                image.putpixel((x, y), DAUB[0])
            elif y < 8 and abs(off) < 3 and (x + y) % 2:
                image.putpixel((x, y), DAUB[1])
    if state == "_fueled":
        for y, row in ((12, "..abcbca"), (13, ".abbcaab"), (14, "acbbabca"), (15, "bbacabbc")):
            for i, char in enumerate(row):
                if char != ".":
                    image.putpixel((4 + i, y), (BARK[2], BARK[4], CUT_WOOD[2])["abc".index(char)])
    if state == "_lit":
        flames = ("........", "...3....", "..243...", ".2354.2.", ".34553.3", "34555443", "35555554", "24333342")
        for y, row in enumerate(flames):
            for i, char in enumerate(row):
                if char != "." and image.getpixel((4 + i, 8 + y))[:3] in (COAL[0][:3], COAL[1][:3]):
                    image.putpixel((4 + i, 8 + y), EMBER[int(char) - 1])
    return image


def kiln_inside(lit):
    """The grate the charge stands on: holes in a clay floor, black with soot."""
    image = layered("kiln floor", palette("33261c 403024 4d3b2c 5b4735"), (20, 34, 30, 16), ((4, 4, 0.7), (2, 2, 0.5)))
    for x in range(4, 13, 3):
        for y in range(4, 13, 3):
            for dx in range(2):
                for dy in range(2):
                    if x + dx < 13 and y + dy < 13:
                        image.putpixel((x + dx, y + dy), EMBER[4 - dx - dy] if lit else COAL[0])
    return image


HAMMERED_COPPER = """
................
................
.......33333....
....333455543...
...34555444432..
..3455444344321.
..34543444443321
.34544443444432 1
.34444444434432 1
.3443444444332 1.
.2344443443321 1.
..23344444321 1..
..12233333211 1..
...1122222111 ...
.....111111 .....
................"""

BLOWPIPE = """
................
.............cd.
............cde.
...........bde..
..........cdb...
.........cde....
........cde.....
.......bde......
......cdb.......
.....cde........
....cde.........
...pde..........
..pqp...........
.pqp............
.pp.............
................"""


def save(image, path):
    target = TEXTURES / f"{path}.png"
    target.parent.mkdir(parents=True, exist_ok=True)
    image.save(target)


def main():
    for name in ROCKS:
        save(rock(name), f"block/{name}")
    for name, host in {"hematite": "sandstone", "native_copper": "basalt", "malachite": "basalt", "pyrite": "granite"}.items():
        save(crushed(name, host), f"item/crushed_{name}")
    save(grit(), "item/grit")
    for name in ROCKS:
        save(dust(name), f"item/{name}_dust")
    save(malachite(), "item/malachite")
    for small in (quartz, calcite, mica, magnetite):
        save(small(), f"item/{small.__name__}")
    save(drawn(CHUNKS["pyrite"], PYRITE_CRYSTALS), "item/pyrite_crystals")
    save(from_letters(dict(zip("abcde", palette("4f2720 6b352b 854538 9c5848 b27160"))), SALT), "item/red_ochre")
    save(from_letters(dict(zip("abcde", palette("9a9890 bdbbb2 d6d4cb e9e7df f8f7f2"))), SALT), "item/lime")
    save(drawn(WOOD, WASHING_PAN), "item/washing_pan")
    for end in (False, True):
        for lit in (False, True):
            save(woodpile(end, lit), f"block/woodpile_{'end' if end else 'side'}{'_lit' if lit else ''}")
    save(charcoal_heap(), "block/charcoal_heap")
    # Charred along the grain, and cracked.
    save(layered("charred wood", CHAR, (24, 34, 28, 14), ((2, 8, 0.8), (1, 4, 0.5), (4, 2, 0.4))), "block/charred_wood")
    save(daub(), "block/kiln_side")
    for state in ("", "_fueled", "_lit"):
        save(kiln_front(state), f"block/kiln_front{state}")
    save(layered("kiln soot", palette("3a2b1f 4a3828 5c4733 6f573f"), (18, 32, 32, 18), ((8, 4, 0.8), (4, 2, 0.4), (2, 1, 0.3))), "block/kiln_soot")
    save(kiln_inside(False), "block/kiln_grate")
    save(kiln_inside(True), "block/kiln_grate_lit")
    save(drawn(palette("5a2716 8a4025 ab5733 c66f47 dd8a5c f2b088"), "\n".join(row.replace(" ", "")[:16].ljust(16, ".") for row in HAMMERED_COPPER.strip().split("\n"))), "item/hammered_copper")
    save(from_letters(dict(zip("bcde", palette("4d5a2a 6f7f3c 93a155 b9c27c"))) | dict(zip("pq", palette("744029 a86a4b"))), BLOWPIPE), "item/blowpipe")
    save(sluice("board"), "block/sluice_board")
    save(sluice("bed"), "block/sluice_bed")
    save(crushing_stone(), "block/crushing_stone")
    for name in ROCKS:
        save(soil(name), f"block/{name}_soil")
    # Rust in the earth above iron, and a few crusted bits of rock above copper.
    save(stained_soil("sandstone", palette("693c23 7b492a 8c5834 9a6740 a7774f"), 95), "block/iron_stained_soil")
    save(stained_soil("basalt", palette("32473d 3f574b 4d685a 5d796a 6e8a79"), 42), "block/copper_stained_soil")
    for name in CHUNKS:
        save(loose(name), f"block/loose_{name}")
        save(chunk(name), f"item/{name}_chunk")
    for name, text in PARTS.items():
        save(drawn(GREY, text), f"item/{name}")
    save(axe_head(), "item/axe_head")
    for name in BARE:
        save(bare_leaves(name), f"block/bare_{name}")
    save(withered_crop(), "block/withered_crop")
    save(wooden_rail(), "block/wooden_rail")
    save(wooden_rail_corner(), "block/wooden_rail_corner")
    save(wooden_rail(True), "block/copper_topped_rail")
    save(wooden_rail_corner(True), "block/copper_topped_rail_corner")
    save(mine_cart(), "entity/mine_cart")
    save(from_letters(dict(zip("abcdefgh", palette("33261a 5b462c 72593a 87693f a88c60 8f744a 4a3826 382a1b"))), MINE_CART), "item/mine_cart")
    save(fibre(), "item/plant_fibre")
    for name, (colors, text) in PLAIN.items():
        save(drawn(colors, text), f"item/{name}")
    save(from_letters(NEEDLE_COLORS, NEEDLES), "item/conifer_needles")
    save(from_letters(BARK_COLORS, BARK_STRIPS), "item/bark")
    save(from_letters(dict(zip("abcde", palette("3a3833 b9b5aa d6d2c8 e8e5dc f6f4ee"))) | dict(zip("xyz", palette("b98a5e cda277 deb890"))), BARK_STRIPS), "item/birch_bark")
    save(from_letters(BAST_COLORS, BAST), "item/lime_bast")
    for wood, colors in STAVES.items():
        save(stave(colors), f"item/{wood}_stave")
    for name, bend, pull in (("", 2.5, None), ("_pulling_0", 3.0, 8.5), ("_pulling_1", 3.5, 10.5), ("_pulling_2", 4.0, 12.5)):
        save(bow(STAVES["yew"], bend, pull), f"item/yew_bow{name}")
    for stage, loop in SNARE_LOOPS.items():
        save(from_letters(dict(zip("klmnop", PLANT[1:] + PLANT[-1:])), loop), f"block/snare_{stage}")
    save(from_letters(dict(zip("abcde", WOOD)) | dict(zip("klmnop", PLANT)), SNARE), "item/snare")
    save(stick(False), "block/trap_stick")
    # Tinted by the game: the shadow of a post.
    save(Image.new("RGBA", (16, 16), (255, 255, 255, 255)), "block/shade")
    save(stick(False).transpose(Image.Transpose.ROTATE_90), "block/trap_bar")
    save(stick(True), "block/trap_tip")
    save(pit_cover(), "block/pit_cover")
    bands = ((16, 2, 0.8), (4, 2, 0.35), (2, 1, 0.3))
    for state, colors in (("wet", "626a71 6e767c 798187 858c91 93999c"), ("dry", "9b978f a6a29a b0ada4 bab7ae c5c2b9")):
        clay = layered(f"clay {state}", palette(colors), (8, 24, 36, 24, 8), bands)
        save(clay, f"block/clay_{state}")
        save(tempered(clay, *palette("c9c3b4 45423d" if state == "wet" else "ece7da 6f6a61")), f"block/clay_{state}_tempered")
    save(layered("pottery", palette("744029 844b31 92573a 9f6343 ad7150"), (8, 24, 36, 24, 8), bands), "block/pottery")
    for kind in ("water", "raw", "stew", "salt", "dye"):
        save(pot_content(kind), f"block/pot_{kind}")
    for kind in ("meat", "vegetable", "hearty"):
        save(water_bowl(f"stew_{kind}"), f"item/stew_{kind}")
    save(from_letters(dict(zip("abcde", palette("8f8b86 b3afa9 d0cdc7 e6e4df fbfaf8"))), SALT), "item/salt")
    save(Image.new("RGBA", (16, 16), PLANT[3]), "block/snare_cord")
    for name, (colors, text) in PRESERVED.items():
        save(from_letters(dict(zip("012345", palette(colors))), "\n".join(row[:16].ljust(16, ".") for row in text.split())), f"item/{name}")
    save(wicker(), "block/wicker")
    save(wicker_rim(), "block/wicker_rim")
    save(wicker_cage(False), "block/wicker_cage")
    save(wicker_cage(True), "block/wicker_mouth")
    for age in WILLOW_SHOOTS:
        save(willow(age), f"block/willow_{age}")
    save(from_letters(dict(zip("abc", WILLOW_BARK[:1] + WILLOW_BARK[2:])) | dict(zip("lm", WILLOW_LEAF[2:4])) | dict(zip("vw", PLANT[1:5:2])), BUNCH), "item/willow_shoots")
    save(from_letters(dict(zip("012345", WICKER)), GATHERING_BASKET), "item/gathering_basket")
    for name, (leaves, signs, text) in WILD_PLANTS.items():
        save(from_letters(dict(zip("abcd", palette(leaves))) | dict(zip("xyz", palette(signs))), text), f"block/{name}")
    for stage in FLAX_STAGES:
        save(flax_plant(stage), f"block/flax_{stage}")
    ties = {"p": PLANT[1], "q": PLANT[3]}
    for name, colors in {"flax": FLAX_GREEN, "retted_flax": FLAX_RETTED, "dried_flax": FLAX_DRY}.items():
        save(from_letters(dict(zip("01234", colors)) | ties, SHEAF), f"item/{name}")
    for name, colors in {"stalks": FLAX_GREEN, "retted": FLAX_RETTED}.items():
        save(stalks(name, colors), f"block/flax_{name}")
        save(stalks(name, colors, True), f"block/flax_{name}_end")
    hank = palette("7d6a45 b39e70 cdba8b e0d1a6 f1e6c4")
    save(from_letters(dict(zip("01234", hank)) | {"p": FLAX_DRY[0], "q": FLAX_DRY[2]}, FLAX_FIBRE), "item/flax_fibre")
    save(from_letters(dict(zip("01234", palette("7a7059 a99e82 c4ba9d d8cfb4 e8e1ca"))), LINEN), "item/linen")
    save(from_letters(dict(zip("0234", palette("33200f 6d4526 8d6035 b2844f"))), FLAX_SEEDS), "item/flax_seeds")
    save(from_letters(dict(zip("0123", WOOD)) | {"w": palette("ece6d3")[0], "v": palette("b8ae93")[0]}, FLAX_COMB), "item/flax_comb")
    save(from_letters(dict(zip("0123", WOOD)) | dict(zip("ghi", hank[2:])) | dict(zip("abc", palette("744029 92573a ad7150"))), SPINDLE), "item/spindle")
    save(from_letters(dict(zip("01234", FLAX_DRY)) | {"0": palette("4d3f22")[0]}, ROPE_COIL), "item/rope")
    save(rope_block(), "block/rope")
    save(drawn(GREY, SPEAR_HEAD), "item/spear_head")
    save(from_letters(dict(zip("01234", WOOD)) | dict(zip("bcd", BONE[1:4])) | dict(zip("pq", PLANT[2:5:2])), ATLATL), "item/atlatl")
    save(loaded_atlatl(), "item/atlatl_loaded")
    save(drawn(GREY, CHISEL), "item/chisel")
    save(soot(), "effect/soot")
    save(embers(), "effect/embers")
    for part in ("handle", "point", "binding"):
        save(spear(part, 16), f"item/spear_{part}")
        save(spear(part, 32), f"item/spear_{part}_in_hand")
    save(from_letters(dict(zip("01234", BONE)), BONE_NEEDLE), "item/bone_needle")
    save(from_letters(dict(zip("01234", BONE)) | dict(zip("pq", PLANT[2:5:2])) | dict(zip("bcd", WOOD[1:4])), BONE_AWL), "item/bone_awl")
    for cuts in range(1, 5):
        save(tally_bone(cuts), f"item/tally_bone_{cuts}")
    for name, text in FUR_CLOTHES.items():
        save(from_letters(dict(zip("abcdef", FUR)) | dict(zip("lm", palette("7d4526 b8754a"))), text), f"item/{name}")
        save(from_letters(dict(zip("abcdef", PALE_FUR)) | dict(zip("lm", palette("8f867c c2b9ad"))), text), f"item/{name}_dyed")
    save(from_letters(dict(zip("abcdef", FUR)) | {"0": FUR[0]} | dict(zip("12345", FUR[1:])), PLAIN["raw_hide"][1]), "item/pelt")
    save(from_letters(dict(zip("abcde", palette(HIDE_COLORS["leather"]))) | dict(zip("klmnop", PLANT)), WATERSKIN), "item/waterskin")
    save(bedding(), "block/pelt_bed_bedding")
    save(pelt_bed(), "block/pelt_bed")
    save(leaf_bed(), "block/leaf_bed")
    save(leaf_bed_edge(), "block/leaf_bed_edge")
    for stone, suffix in (("sandstone", ""), ("granite", "_granite"), ("basalt", "_basalt")):
        save(wet("loose_" + stone, False), "block/wet_boulder" + suffix)
        save(wet(stone, True), "block/wet_boulder_top" + suffix)
    save(worn_fur(False), "entity/equipment/humanoid/fur")
    save(worn_fur(True), "entity/equipment/humanoid_leggings/fur")
    save(worn_fur(False, PALE_FUR), "entity/equipment/humanoid/fur_dyed")
    save(worn_fur(True, PALE_FUR), "entity/equipment/humanoid_leggings/fur_dyed")
    for kind in MARKS:
        save(mark(kind, False), f"block/tracks_{kind}")
        save(mark(kind, True), f"block/tracks_{kind}_faded")
    save(layered("antler", ANTLER[2:], (14, 42, 38, 6), ((8, 2, 0.6), (4, 1, 0.5))), "block/antler")
    save(from_letters(ANTLER_LETTERS, ANTLER_ITEM), "item/antler")
    save(from_letters(ANTLER_LETTERS | dict(zip("pq", (PLANT[4], PLANT[2]))), ANTLER_HAMMER), "item/antler_hammer")
    save(from_letters(ANTLER_LETTERS, MOOSE_ANTLER), "item/moose_antler")
    save(from_letters(ANTLER_LETTERS | dict(zip("nmo", palette("9c7a4b 7a5c36 4f3a21"))) | dict(zip("pq", (PLANT[4], PLANT[2]))), ANTLER_SPADE), "item/antler_spade")
    save(moose_antler_block(), "block/moose_antler")
    horn = palette("d2bd98 b89f79")
    save(animal_egg("moose", palette("1f1712 2c211a 3b2d23 4c3b2e 5f4b3a"), (4,), "dark", [(x, y, palette("75604c")[0]) for x in (6, 7, 8, 9) for y in (10, 11, 12)] + [(6, 12, palette("16110f")[0]), (9, 12, palette("16110f")[0])],
        [(x, y, horn[y % 2]) for x, y in ((0, 0), (2, 0), (0, 1), (1, 1), (2, 1), (4, 0), (4, 1), (1, 2), (2, 2), (3, 2), (4, 2), (3, 3), (4, 3), (15, 0), (13, 0), (15, 1), (14, 1), (13, 1), (11, 0), (11, 1), (14, 2), (13, 2), (12, 2), (11, 2), (12, 3), (11, 3))]), "item/moose_spawn_egg")
    save(from_letters(dict(zip("abcdef", palette("4a0d12 7c1a1f 9c2a2b b8443d cf6e5c e3a18a"))), HAUNCH), "item/venison")
    save(from_letters(dict(zip("abcdef", palette("2e1810 55301f 6b3f28 825134 9a6844 b58660"))), HAUNCH), "item/cooked_venison")
    save(from_letters(dict(zip("abcde", palette("553220 704528 8b5631 a0683c b47c4a"))) | dict(zip("mn", (ANTLER[2], ANTLER[4]))) | dict(zip("po", palette("d3be98 e2d2b0")))
        | dict(zip("k", palette("16110f"))), DEER_EGG), "item/red_deer_spawn_egg")
    save(from_letters(dict(zip("abcd", palette("261e1a 382c25 4a3b30 6f5b48"))) | dict(zip("st", palette("66504f 8a706c"))) | dict(zip("gikyp", palette("8b7a63 f3ead2 16110f e4c496 000000"))),
        BOAR_EGG), "item/wild_boar_spawn_egg")
    save(from_letters(dict(zip("abcdefg", palette("5c2a26 8a4a3e b57862 cf9a80 e2b79c f0d0b8 e8dcc4"))), FOWL), "item/fowl")
    save(from_letters(dict(zip("abcdefg", palette("3a1f10 63371a 8a5226 a96c33 c48a48 dcab69 e8dcc4"))), FOWL), "item/cooked_fowl")
    save(from_letters(dict(zip("abcdefg", palette("4f1518 7c2a2a a24440 bd625a d08579 e2aa9b e8dcc4"))), SMALL_GAME), "item/small_game")
    save(from_letters(dict(zip("abcdefg", palette("2e1810 55301f 72442a 8a5836 a5724a c29164 e8dcc4"))), SMALL_GAME), "item/cooked_small_game")
    save(from_letters(dict(zip("abcdef", palette("5e6456 8b917c a9af97 c3c8b0 d8dcc8 edf0e2"))), EGG), "item/wild_egg")
    save(from_letters(dict(zip("abcdef", palette("4a3322 7c5a3c a37d56 bf9a6e d5b68c ead6b4"))), EGG), "item/roasted_egg")
    save(from_letters(ANTLER_LETTERS | dict(zip("cdef", palette("a8977a cbbd9d e3d9bf f7f1de"))), TUSK), "item/boar_tusk")
    straw = palette("3d2d1c 6d5230 957446 bd9a63")
    save(from_letters(dict(zip("abcd", straw)), NEST_ITEM), "item/nest")
    save(layered("nest", straw + palette("d3b57e"), (10, 26, 32, 22, 10), ((8, 1, 0.8), (4, 2, 0.5), (1, 1, 0.3))), "block/nest")
    save(layered("wild egg shell", palette("a9af97 c3c8b0 cfd4bd d8dcc8"), (12, 30, 34, 24), ((2, 2, 0.6), (1, 1, 0.4))), "block/wild_egg")
    save(layered("scratched earth", palette("3a2a1c 4d3826 604832 77593d 8e6d4b"), (12, 26, 32, 20, 10), ((2, 2, 0.6), (1, 1, 0.8))), "block/squirrel_store")
    dark = palette("16110f")[0]
    ear = lambda c, tip: [(x, y, tip if y == 0 else c) for x in (5, 6, 9, 10) for y in (0, 1)]
    beak = lambda c, d, low=0: [(7, 10, c), (8, 10, c), (7, 11, d), (8, 11, d)] + ([(6, 11, d), (9, 11, d)] if low else [])
    for name, look in {
        "hare": (palette("4f3a28 6f5238 8f6d4a a9865e c2a279"), (2,), "dark", [(7, 10, dark), (8, 10, dark), (6, 11, palette("d8bf98")[0]), (9, 11, palette("d8bf98")[0])], ear(palette("8f6d4a")[0], dark)),
        "squirrel": (palette("5c2814 7e3a1c 9f4e26 bb6634 d28049"), (2,), "dark", [(7, 10, dark), (8, 10, dark), (7, 12, palette("e2d2b0")[0]), (8, 12, palette("e2d2b0")[0]), (6, 12, palette("e2d2b0")[0]), (9, 12, palette("e2d2b0")[0])], ear(palette("9f4e26")[0], palette("5c2814")[0])),
        "partridge": (palette("4a3522 7a5737 918c83 a4582a bd7138"), palette("7a5737"), "dark", beak(*palette("635b52 4a443e")), ()),
        "wood_pigeon": (palette("3f4856 5f6a7a 73808f 8893a2 9aa5b2"), palette("6a5d86"), "dark", beak(*palette("d3b845 b89a2c")), ()),
        "duck": (palette("0c3324 0f3d2c 17583e 257a55 3f9c72"), (3,), "dark", beak(*palette("d3b845 b89a2c"), 1), ()),
        "goose": (palette("4c443a 74695c 8b8071 a39786 bcb1a0"), (2,), "dark", beak(*palette("dd8a35 c56a1e"), 1), ()),
    }.items():
        save(animal_egg(name, *look), f"item/{name}_spawn_egg")
    save(from_letters(dict(zip("abcdefg", palette("3f1214 5e1a1c 7a2426 933334 a94a47 d9c3a8 efe2cb"))), BEAR_MEAT), "item/bear_meat")
    save(from_letters(dict(zip("abcdefg", palette("24130c 3f2415 55301c 6b3f25 835333 b08a5a cfae7c"))), BEAR_MEAT), "item/cooked_bear_meat")
    save(from_letters(dict(zip("abcdef", palette("1d1713 33291f 4c3e2f 6b5943 927c5e bda683"))), CLAW_ITEM), "item/claw")
    round_ears = lambda c, inner: [(3, 1, c), (4, 1, c), (3, 2, c), (4, 2, inner), (11, 1, c), (12, 1, c), (11, 2, inner), (12, 2, c)]
    tufts = lambda c, tip: [(4, 0, tip), (4, 1, c), (4, 2, c), (5, 2, c), (11, 0, tip), (11, 1, c), (11, 2, c), (10, 2, c)]
    muzzle = lambda c: [(x, y, c) for x in (6, 7, 8, 9) for y in (10, 11)] + [(7, 10, dark), (8, 10, dark)]
    for name, look in {
        "brown_bear": (palette("2f1f16 442c1d 5a3b26 704c31 8a6442"), (4,), "dark", muzzle(palette("ab8a66")[0]), round_ears(palette("5a3b26")[0], palette("2f1f16")[0])),
        "lynx": (palette("5a4029 7d5c3b a07c52 b8946a d0b189"), (1,), "dark", muzzle(palette("e6dac2")[0]) + [(5, 12, palette("e6dac2")[0]), (10, 12, palette("e6dac2")[0])], tufts(palette("a07c52")[0], dark)),
        "wolverine": (palette("1c1512 2c211b 3e2e25 523d30 6b5140"), palette("b0946a"), "dark", [(7, 10, dark), (8, 10, dark)], round_ears(palette("3e2e25")[0], palette("1c1512")[0])),
    }.items():
        save(animal_egg(name, *look), f"item/{name}_spawn_egg")
    save(needle_tea(), "item/needle_tea")
    save(water_bowl("honey"), "item/honey_bowl")
    save(from_letters(POULTICE_COLORS, POULTICE), "item/poultice")
    save(from_letters(dict(zip("abcde", WOOD)) | dict(zip("klmnop", PLANT)), SPLINT), "item/splint")
    for state in ("", "_lit", "_burnt"):
        save(torch(state), f"block/torch{state}")
    save(fat_lamp(True), "item/fat_lamp")
    save(fat_lamp(False), "item/fat_lamp_empty")
    save(lamp_shade_item(), "item/fat_lamp_shade")
    save(lamp_wick(False), "block/lamp_wick")
    save(lamp_wick(True), "block/lamp_wick_lit")
    save(lamp_shade(), "block/lamp_shade")
    for turn in range(16):
        save(hanging_lodestone(turn), f"item/hanging_lodestone_{turn}")
    save(layered("lamp fat", FAT, (12, 30, 38, 20), ((4, 4, 0.6), (2, 2, 0.4))), "block/lamp_fat")
    save(rotten_food(), "item/rotten_food")
    save(dough(), "item/dough")
    save(heap(GRIT_BITS, (COMPOST, palette("352a24 41342c 4c3d33 57473b 635244 716154"), COMPOST)), "item/compost")
    save(from_letters(dict(zip("abcde", palette("a8967a c9b999 ddd0b3 ebe1c9 f7f1e2"))), SALT), "item/flour")
    for kind in (kind for kind in IN_BOWL if kind not in ("tea", "honey")):
        save(water_bowl(kind), f"item/water_bowl_{kind}")
    for name, text in FIRE_TOOLS.items():
        save(fire_tool(text), f"item/{name}")


if __name__ == "__main__":
    main()
