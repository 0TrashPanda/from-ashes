"""Draws the ground: rocks, minerals and soils. Run from the project root: python art/ground_textures.py

A cliff shows hundreds of blocks at once. One texture repeats, and mixed or turned textures show their edges. So each kind of ground is one
seamless picture of 8 by 8 blocks, and the game shows the part that belongs at a block's place (GroundTextures.java). Beds, cracks and flecks run on
from block to block.

The varieties of a rock share one drawing of it, sometimes in other colours, and the same mineral sits in the same places, so they also fit each other.
The colours and the shapes of the flecks come from generate_textures.py.
"""
import functools
import math
import random
import zlib

from PIL import Image

from generate_textures import FLECKS, MINERALS, ROCKS, SOILS, SPREAD, TEXTURES, earth, palette, shade_of

BLOCKS = 8
SIZE = 16 * BLOCKS
CELLS = [(x, y) for y in range(SIZE) for x in range(SIZE)]

# Shares of the colours from dark to light, and layers of noise as (cell width, cell height, weight). The largest make calm, wide patches.
ROCK_LOOKS = {
    "limestone": ((3, 13, 27, 32, 19, 6), ((64, 16, 0.3), (16, 8, 0.3), (8, 4, 0.35), (4, 2, 0.7), (2, 1, 0.9), (1, 1, 0.3))),
    "sandstone": ((4, 14, 26, 30, 19, 7), ((64, 8, 0.35), (32, 4, 0.4), (8, 4, 0.4), (8, 2, 0.6), (4, 1, 0.9), (2, 1, 0.4), (1, 1, 0.35))),
    "granite": ((6, 15, 26, 27, 17, 9), ((32, 32, 0.15), (8, 8, 0.15), (2, 2, 0.45), (2, 1, 0.35), (1, 1, 0.8))),
    "basalt": ((6, 18, 28, 26, 16, 6), ((32, 32, 0.25), (8, 8, 0.25), (4, 4, 0.4), (4, 2, 0.5), (2, 2, 0.6), (2, 1, 0.3), (1, 1, 0.35))),
}

def seeded(name):
    return random.Random(zlib.crc32(name.encode()))


def noise(rng, cell_x, cell_y):
    """Smooth noise that continues at the other side."""
    w, h = SIZE // cell_x, SIZE // cell_y
    grid = [[rng.random() for _ in range(w)] for _ in range(h)]

    def ease(t):
        return t * t * (3 - 2 * t)

    def at(x, y):
        x0, y0 = x // cell_x, y // cell_y
        tx, ty = ease(x % cell_x / cell_x), ease(y % cell_y / cell_y)
        a, b = grid[y0 % h], grid[(y0 + 1) % h]
        top = a[x0 % w] * (1 - tx) + a[(x0 + 1) % w] * tx
        low = b[x0 % w] * (1 - tx) + b[(x0 + 1) % w] * tx
        return top * (1 - ty) + low * ty

    return at


def field(name, layers, bend=0):
    rng = seeded(name + " ground")
    parts = [(noise(rng, w, h), weight) for w, h, weight in layers]
    values = {}
    for x, y in CELLS:
        sx = (x + round(bend * math.sin(2 * math.pi * y / 64))) % SIZE
        values[x, y] = sum(layer(sx, y) * weight for layer, weight in parts)
    return values


def painted(values, colors, shares):
    """The darkest share of the pixels gets the first colour, and so on."""
    image = Image.new("RGBA", (SIZE, SIZE))
    ordered = sorted(values, key=values.get)
    done, limits = 0, []
    for share in shares:
        done += share / sum(shares) * len(ordered)
        limits.append(done)
    color = 0
    for i, pos in enumerate(ordered):
        while color < len(colors) - 1 and i >= limits[color]:
            color += 1
        image.putpixel(pos, colors[color])
    return image


def rock(name, colors=None):
    shares, layers = ROCK_LOOKS[name]
    return painted(field(name, layers, bend=6 if name == "basalt" else 0), colors or ROCKS[name], shares)


def soil(name):
    return earth(name, SIZE)


def stain_field(name):
    """Where the crust is thickest: in patches, not all over."""
    rng = seeded(name + " stain")
    patches, clumps, fine = noise(rng, 16, 16), noise(rng, 4, 4), noise(rng, 2, 2)
    return {pos: 1.0 * patches(*pos) + 0.9 * clumps(*pos) + 0.6 * fine(*pos) + 0.35 * rng.random() for pos in CELLS}


def most(where, amount):
    """The spots with the highest values. Amount is in pixels per block."""
    return sorted(where, key=where.get)[-amount * BLOCKS * BLOCKS:]


def stained(name, stains, amount):
    image = soil(name)
    for pos in most(stain_field(name), amount):
        image.putpixel(pos, stains[min(shade_of(SOILS[name], image.getpixel(pos)), len(stains) - 1)])
    return image


def grass(name, bare):
    """Grass for on top of stained soil, in grey like vanilla's, because the biome and the season colour it. It is thin where the crust is thickest."""
    rng = seeded(name + " grass")
    image = Image.new("RGBA", (SIZE, SIZE))
    open_spots = set(most(stain_field(name), bare))
    for x, y in CELLS:
        if (x, y) not in open_spots:
            # The same brightness and grain as vanilla's grass, so the edge of a patch does not show.
            shade = round(min(195, max(112, rng.gauss(147, 17))))
            if (x, (y - 1) % SIZE) in open_spots:
                shade = shade * 4 // 5
            image.putpixel((x, y), (shade, shade, shade, 255))
    return image


def hanging(name, colors, low, high):
    """What hangs down over the sides, the same at every height."""
    rng = seeded(name + " side")
    image = Image.new("RGBA", (SIZE, SIZE))
    depth = low
    for x in range(SIZE):
        depth = rng.randint(low, high) if x % 2 == 0 or rng.random() < 0.6 else depth
        for row in range(BLOCKS):
            for y in range(depth):
                image.putpixel((x, 16 * row + y), colors[0] if y == depth - 1 else rng.choice(colors[1:]))
    return image


def stamps(name):
    """The single flecks out of the drawing, each as offsets from its middle."""
    left = {(x, y): char for y, row in enumerate(FLECKS[name].split()) for x, char in enumerate(row) if char != "."}
    result = []
    while left:
        todo, fleck = [next(iter(left))], {}
        while todo:
            x, y = todo.pop()
            if (x, y) in left:
                fleck[x, y] = left.pop((x, y))
                todo += [(x + dx, y + dy) for dx in (-1, 0, 1) for dy in (-1, 0, 1)]
        mx = round(sum(x for x, _ in fleck) / len(fleck))
        my = round(sum(y for _, y in fleck) / len(fleck))
        result.append({(x - mx, y - my): char for (x, y), char in fleck.items()})
    return result


def apart(a, b):
    dx, dy = ((p - q + SIZE // 2) % SIZE - SIZE // 2 for p, q in zip(a, b))
    return math.hypot(dx, dy * 1.3)


def scattered(name):
    """Flecks all over the picture, never close together. The first ones are spread the furthest."""
    rng = seeded(name + " flecks")
    kinds, places, flecks = stamps(name), [], []
    for _ in range(4 * BLOCKS * BLOCKS):
        tries = [(rng.randrange(SIZE), rng.randrange(SIZE)) for _ in range(12)]
        place = max(tries, key=lambda spot: min((apart(spot, other) for other in places), default=0))
        if places and min(apart(place, other) for other in places) < 5:
            continue
        places.append(place)
        kind = rng.choice(kinds)
        flip = rng.choice((1, -1))
        flecks.append({((place[0] + flip * dx) % SIZE, (place[1] + dy) % SIZE): char for (dx, dy), char in kind.items()})
    return flecks


@functools.cache
def spread(name):
    """The flecks of a mineral, how far it grows from them, and its colours where it does."""
    flecks = scattered(name)
    rng = seeded(name + " grown")
    patches, clumps, fine = noise(rng, 16, 8), noise(rng, 4, 2), noise(rng, 2, 1)
    wide, tall = SPREAD[name]
    all_pixels = {pos for fleck in flecks for pos in fleck}

    # How far every pixel is from the nearest fleck.
    reach = 14
    far = dict.fromkeys(CELLS, 99.0)
    steps = [(dx, dy, math.hypot(dx / wide, dy / tall)) for dx in range(-reach, reach + 1) for dy in range(-reach, reach + 1)]
    for x, y in all_pixels:
        for dx, dy, distance in steps:
            pos = ((x + dx) % SIZE, (y + dy) % SIZE)
            if distance < far[pos]:
                far[pos] = distance
    order = sorted(CELLS, key=lambda pos: -9 if pos in all_pixels else far[pos] - 1.2 * patches(*pos) - 1.6 * clumps(*pos) - 0.6 * fine(*pos))
    grown = painted({pos: clumps(*pos) + 0.8 * fine(*pos) for pos in CELLS}, MINERALS[name][:4], (14, 34, 34, 18))
    return flecks, order, grown, fine


def with_mineral(image, name, amount):
    """Puts a mineral in a rock, in pixels per block. What is there in a poor rock is there in a richer one too. Returns where it is."""
    flecks, order, grown, fine = spread(name)
    colors = MINERALS[name]
    wanted = amount * BLOCKS * BLOCKS
    if wanted <= sum(map(len, flecks)):
        # Only whole flecks.
        chosen = set()
        for fleck in flecks:
            if len(chosen) >= wanted:
                break
            for pos, char in fleck.items():
                image.putpixel(pos, colors[int(char) - 1])
            chosen.update(fleck)
        return chosen
    chosen = set(order[:wanted])
    for x, y in chosen:
        rind = name == "flint" and any(((x + dx) % SIZE, (y + dy) % SIZE) not in chosen for dx, dy in ((0, -1), (0, 1), (-1, 0), (1, 0)))
        lit = (x, (y - 1) % SIZE) not in chosen and fine(x, y) > 0.55
        image.putpixel((x, y), colors[4] if rind or lit else grown.getpixel((x, y)))
    return chosen


def dots(image, name, amount, colors, among=None):
    """Loose grains of one or two pixels, spread evenly."""
    rng = seeded(name + " dots")
    places = sorted(among or CELLS)
    rng.shuffle(places)
    for x, y in places[:amount * BLOCKS * BLOCKS // 2]:
        image.putpixel((x, y), colors[rng.randrange(2, len(colors))])
        image.putpixel(((x + rng.choice((-1, 1))) % SIZE, y), colors[rng.randrange(0, 3)])


def rim(chosen):
    """The rock right around a mineral."""
    return {((x + dx) % SIZE, (y + dy) % SIZE) for x, y in chosen for dx, dy in ((0, -1), (0, 1), (-1, 0), (1, 0))} - chosen


def chalk():
    """Softer and whiter than limestone, with a nodule of flint here and there."""
    image = rock("limestone", palette("a8a59b b3b0a5 bdbaaf c6c3b8 cecbc0 d6d4ca"))
    with_mineral(image, "flint", 20)
    return image


def flinty_limestone():
    image = rock("limestone")
    with_mineral(image, "flint", 84)
    return image


def chert():
    """Beds of grey and brownish flint. Only thin seams of limestone are left between them."""
    beds = field("chert", ((64, 8, 0.7), (32, 4, 0.7), (16, 4, 0.4), (8, 2, 0.3), (4, 1, 0.15), (2, 1, 0.12)))
    image = painted(beds, palette("5b5a5e 656367 6e6b6c 787472 837e79 8e8881"), (10, 20, 24, 22, 15, 9))
    seams = field("chert seams", ((32, 4, 1.0), (8, 2, 0.35), (2, 1, 0.15)))
    middle = sorted(seams.values())[len(seams) // 2]
    limestone = rock("limestone")
    for pos in sorted(seams, key=lambda pos: abs(seams[pos] - middle))[:len(seams) * 24 // 100]:
        image.putpixel(pos, limestone.getpixel(pos))
    return image


def rusty_sandstone():
    image = rock("sandstone", palette("744030 834c39 915840 9e6548 aa7253 b68163"))
    with_mineral(image, "hematite", 38)
    return image


def banded_ironstone():
    """Layer upon layer: sand, red iron, and the darkest seams are magnetite."""
    rng = seeded("ironstone")
    wide, thin = noise(rng, 128, 8), noise(rng, 128, 2)
    bend, patches, fine, grain = noise(rng, 32, 32), noise(rng, 16, 4), noise(rng, 4, 1), noise(rng, 2, 1)

    def layer(x, y):
        level = (y + round(5 * bend(x, y))) % SIZE
        return 0.8 * wide(x, level) + 0.8 * thin(x, level) + 0.3 * patches(x, y) + 0.16 * fine(x, y) + 0.1 * grain(x, y)

    return painted({pos: layer(*pos) for pos in CELLS}, palette("3a3839 513a37 5f433d 6d4b42 7d5548 936a50 a07358 ac7e61"), (7, 11, 14, 13, 10, 13, 18, 14))


def quartz_veins(image, amount):
    """White seams that run through the rock at a slant and part around it."""
    rng = seeded("quartz veins")
    big, small, fine = noise(rng, 32, 32), noise(rng, 8, 8), noise(rng, 2, 2)

    def off(x, y):
        # The picture has to close, so the slant is one whole turn.
        place = (x + y) / 64 + 0.55 * big(x, y) + 0.12 * small(x, y)
        return abs(place - round(place)) + 0.05 * fine(x, y)

    chosen = sorted(CELLS, key=lambda pos: off(*pos))[:amount * BLOCKS * BLOCKS]
    shades = painted({pos: small(*pos) + fine(*pos) + 0.3 * rng.random() for pos in CELLS}, MINERALS["quartz"], (10, 22, 32, 24, 12))
    for pos in chosen:
        image.putpixel(pos, shades.getpixel(pos))
    return set(chosen)


def pyrite_vein():
    image = rock("granite")
    quartz_veins(image, 54)
    with_mineral(image, "pyrite", 96)
    return image


def bubbly_basalt():
    """Full of old gas bubbles. Some are empty, some are filled with copper or white calcite."""
    image = rock("basalt")
    rng = seeded("bubbles")
    with_mineral(image, "native_copper", 34)
    for kind, count, colors in (("empty", 5, palette("26272c 2d2e33 6b6b6c")), ("calcite", 1, [MINERALS["calcite"][i] for i in (0, 1, 2)])):
        for _ in range(count * BLOCKS * BLOCKS):
            x, y = rng.randrange(SIZE), rng.randrange(SIZE)
            for dx, dy, shade in ((0, 0, 0), (1, 0, 0), (0, 1, 1), (1, 1, 2)):
                image.putpixel(((x + dx) % SIZE, (y + dy) % SIZE), colors[shade])
    return image


def copper_lode():
    """Copper wherever it could get in, green where water reached it."""
    image = rock("basalt")
    copper = with_mineral(image, "native_copper", 106)
    crust = rim(copper)
    green = noise(seeded("lode crust"), 16, 16)
    for pos in sorted(crust, key=lambda pos: green(*pos))[-20 * BLOCKS * BLOCKS:]:
        image.putpixel(pos, MINERALS["malachite"][1 + (pos[0] * 7 + pos[1] * 3) % 4])
    dots(image, "lode calcite", 9, palette("77756f 858279 98948a a7a398"), set(CELLS) - copper)
    return image


def weathered_basalt():
    """Gone brown, and green along its cracks."""
    image = rock("basalt", palette("423d3b 4c4743 56504b 605a53 6a635b 747066"))
    with_mineral(image, "malachite", 54)
    dots(image, "weathered rust", 5, palette("6b4a38 7a5540 865f47"))
    return image


def green_copper_rock():
    """Crusts and bands of malachite, with dark basalt left between them and a glint of copper here and there."""
    crust = field("green copper", ((32, 16, 0.3), (16, 8, 0.75), (8, 4, 0.55), (4, 2, 0.25), (2, 1, 0.15)))
    order = sorted(CELLS, key=crust.get, reverse=True)
    green = order[:len(order) * 57 // 100]
    # Malachite grows in layers around a middle, so the shades follow the shape.
    fine = noise(seeded("green copper grain"), 2, 1)
    shades = painted({pos: math.sin(crust[pos] * 11) + 0.45 * fine(*pos) for pos in CELLS}, MINERALS["malachite"], (12, 22, 28, 24, 14))
    image = rock("basalt", palette("353536 3f3e3d 484643 524f49 5b574f 655f56"))
    for pos in green:
        image.putpixel(pos, shades.getpixel(pos))
    dots(image, "green copper glint", 7, MINERALS["native_copper"], set(CELLS) - set(green))
    return image


def mixed(color, other, part):
    return tuple(round(a * part + b * (1 - part)) for a, b in zip(color, other))


def sand_in_lime(amount):
    """Thin beds and pockets of sand in lime mud. The two pictures share the field, so more sand only makes the same beds thicker."""
    drift = field("sand in lime", ((64, 8, 0.7), (32, 4, 0.7), (16, 4, 0.5), (8, 2, 0.45), (4, 1, 0.3), (2, 1, 0.25), (1, 1, 0.12)))
    lime, sand = rock("limestone"), rock("sandstone")
    order = sorted(CELLS, key=drift.get, reverse=True)
    wanted = amount * len(order) // 100
    for i, pos in enumerate(order):
        # They stained each other, the most where they touch.
        far = min(1.0, abs(i - wanted) / (0.22 * len(order)))
        a, b = (sand, lime) if i < wanted else (lime, sand)
        lime.putpixel(pos, mixed(a.getpixel(pos), b.getpixel(pos), 0.66 + 0.24 * far))
    return lime


def sandy_limestone():
    return sand_in_lime(32)


def limy_sandstone():
    return sand_in_lime(66)


def pieces(name, cell, flat=1.25):
    """Broken pieces of all sizes. For every pixel: which piece, how far it is from the next one, and whether it is at its lit upper side."""
    rng = seeded(name + " pieces")
    across = SIZE // cell
    middles = {(cx, cy): ((cx + rng.random()) * cell, (cy + rng.random()) * cell, rng.uniform(0.7, 1.45), rng.uniform(-0.7, 0.7)) for cx in range(across) for cy in range(across)}
    result = {}
    for x, y in CELLS:
        near = []
        for dx in range(-2, 3):
            for dy in range(-2, 3):
                cx, cy = x // cell + dx, y // cell + dy
                px, py, wide, slant = middles[cx % across, cy % across]
                px, py = x + 0.5 - px - (cx - cx % across) * cell, y + 0.5 - py - (cy - cy % across) * cell
                # Corners instead of round pebbles.
                a, b = abs(px + slant * py), abs(py - slant * px) * flat
                near.append(((max(a, b) + 0.45 * min(a, b)) / wide, (cx % across, cy % across), py))
        near.sort()
        result[x, y] = near[0][1], near[1][0] - near[0][0], near[0][2]
    return result


def broken(name, kinds, ground, cell, gap):
    """Pieces of rocks in finer stuff. Kinds are pictures, each as often as it stands there."""
    rng = seeded(name + " kinds")
    where = pieces(name, cell)
    chosen = {piece: rng.choice(kinds) for piece in sorted({piece for piece, _, _ in where.values()})}
    wear = noise(rng, 2, 2)
    image = ground.copy()
    for pos in CELLS:
        piece, edge, up = where[pos]
        edge += 1.3 * (wear(*pos) - 0.5)
        if edge > gap and chosen[piece]:
            color = chosen[piece].getpixel(pos)
            if edge < gap + 1.0:
                color = mixed(color, (255, 250, 240, 255) if up < 0 else (30, 24, 20, 255), 0.88 if up < 0 else 0.8)
            image.putpixel(pos, color)
    return image


def broken_rock():
    grit = painted(field("grit", ((8, 8, 0.4), (4, 4, 0.4), (2, 2, 0.5), (1, 1, 0.6))), palette("5d524b 6c6058 7a6d64 877a70 94887d"), (12, 24, 32, 22, 10))
    # Dull with the grit that they were ground up with.
    granite, lime, sand = rock("granite"), *(Image.blend(rock(name), Image.new("RGBA", (SIZE, SIZE), (122, 109, 100, 255)), 0.3) for name in ("limestone", "sandstone"))
    return broken("broken rock", [granite, granite, granite, lime, lime, sand, sand], grit, 8, 1.1)


def gneiss():
    """The colours of granite, but in wavy bands."""
    rng = seeded("gneiss")
    wide, thin = noise(rng, 128, 8), noise(rng, 64, 4)
    bend, small, patches, fine, grain = noise(rng, 32, 32), noise(rng, 16, 16), noise(rng, 8, 2), noise(rng, 4, 1), noise(rng, 2, 1)

    def layer(x, y):
        level = (y + round(9 * bend(x, y) + 3 * small(x, y))) % SIZE
        return 0.5 * wide(x, level) + 0.75 * thin(x, level) + 0.35 * patches(x, y) + 0.3 * fine(x, y) + 0.2 * grain(x, y) + 0.22 * rng.random()

    return painted({pos: layer(*pos) for pos in CELLS}, ROCKS["granite"], ROCK_LOOKS["granite"][0])


def baked_granite():
    """Darker and finer than granite, with threads of basalt in its cracks."""
    looks = ((32, 32, 0.4), (16, 16, 0.3), (4, 4, 0.35), (2, 2, 0.35), (1, 1, 0.5))
    image = painted(field("baked", looks), palette("46403f 554b48 635652 6f615c 7c6e68 8a7d76"), (8, 20, 28, 24, 14, 6))
    cracks = field("baked cracks", ((32, 32, 1.0), (8, 8, 0.4), (2, 2, 0.12)), bend=5)
    middle = sorted(cracks.values())[len(cracks) // 2]
    basalt = rock("basalt")
    for pos in sorted(CELLS, key=lambda pos: abs(cracks[pos] - middle))[:len(CELLS) * 9 // 100]:
        image.putpixel(pos, basalt.getpixel(pos))
    return image


def basalt_with_granite():
    baked = painted(field("granite", ROCK_LOOKS["granite"][1]), palette("5d5653 746a67 857873 91847e 9b908b a8a09a"), ROCK_LOOKS["granite"][0])
    return broken("granite in basalt", [baked, None, None], rock("basalt"), 8, 1.2)


def crumbly(name):
    """Rock that is falling apart, with its own soil in the cracks."""
    earth_and_grit = Image.blend(soil(name), Image.new("RGBA", (SIZE, SIZE), ROCKS[name][0]), 0.25)
    return broken("crumbly " + name, [rock(name)] * 7 + [None], earth_and_grit, 6, 1.0)


VARIETIES = (chalk, flinty_limestone, chert, rusty_sandstone, banded_ironstone, pyrite_vein, bubbly_basalt, copper_lode, weathered_basalt,
             green_copper_rock, sandy_limestone, limy_sandstone, broken_rock, gneiss, baked_granite, basalt_with_granite)


def edges(image):
    """What of a picture runs over the edge of the block next to it: a ragged strip, for each side of a block. It is as deep as it is long, so it runs on
    from one block to the next. Every ground has the same strips, because only one of two lies over the other."""
    rng = seeded("edges")
    result = {}
    for side in ("top", "bottom", "left", "right"):
        level = side in ("top", "bottom")
        # Tongues along the beds are longer than high.
        layers = [(noise(rng, cell, 16), weight) for cell, weight in (((16, 0.5), (4, 0.7), (2, 0.5)) if level else ((16, 0.4), (4, 0.6), (2, 0.8)))]
        specks = noise(rng, 2, 2)
        strip = Image.new("RGBA", (SIZE, SIZE))
        for x, y in CELLS:
            along, across = (x, y) if level else (y, x)
            into = across % 16 if side in ("top", "left") else 15 - across % 16
            deep = 8.5 * sum(layer(along, across // 16 * 16) * weight for layer, weight in layers) / sum(weight for _, weight in layers) - 1.0
            if into < deep or into < deep + 3 and into > deep + 1 and specks(x, y) > 0.8:
                strip.putpixel((x, y), image.getpixel((x, y)))
        result[side] = strip
    return result


def save(image, name):
    target = TEXTURES / f"block/ground/{name}.png"
    target.parent.mkdir(parents=True, exist_ok=True)
    image.save(target)


def save_edges(image, name):
    for side, strip in edges(image).items():
        save(strip, f"edge/{name}_{side}")


def main():
    for name in ROCKS:
        save(rock(name), name)
        save(soil(name), f"{name}_soil")
    save(stained("sandstone", palette("693c23 7b492a 8c5834 9a6740 a7774f"), 70), "iron_stained_soil")
    save(stained("basalt", palette("32473d 3f574b 4d685a 5d796a 6e8a79"), 42), "copper_stained_soil")
    save(grass("sandstone", 72), "iron_stained_grass")
    save(grass("basalt", 75), "copper_stained_grass")
    save(hanging("grass", palette("6d6d6d 828282 949494 a5a5a5 b4b4b4"), 2, 4), "stained_grass_side")
    save(hanging("snow", palette("b9c6cc dbe5e8 e9f0f1 f3f7f7 fcfdfd"), 4, 6), "stained_snow_side")
    for name in [f"{kind}{end}" for kind in ROCKS for end in ("", "_soil")] + ["iron_stained_soil", "copper_stained_soil"]:
        save_edges(Image.open(TEXTURES / f"block/ground/{name}.png"), name)
    images = {variety.__name__: variety() for variety in VARIETIES} | {f"crumbly_{name}": crumbly(name) for name in ROCKS}
    for name, image in images.items():
        save(image, name)
        save_edges(image, name)
        # As an item, and in the bits that fly off, one block of it is enough.
        image.crop((16, 16, 32, 32)).save(TEXTURES / f"block/{name}.png")


if __name__ == "__main__":
    main()
