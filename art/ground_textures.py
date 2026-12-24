"""Draws the ground: rocks, minerals and soils. Run from the project root: python art/ground_textures.py

A cliff shows hundreds of blocks at once. One texture repeats, and mixed or turned textures show their edges. So each kind of ground is one
seamless picture of 8 by 8 blocks, and the game shows the part that belongs at a block's place (GroundTextures.java). Beds, cracks and flecks run on
from block to block.

The four amounts of a mineral share one picture of the rock and one order in which pixels turn into mineral, so they also fit each other.
The colours and the shapes of the flecks come from generate_textures.py.
"""
import math
import random
import zlib

from PIL import Image

from generate_textures import AMOUNTS, FLECKS, MINERALS, ROCKS, SOILS, SPREAD, TEXTURES, earth, palette, shade_of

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


def rock(name):
    shares, layers = ROCK_LOOKS[name]
    return painted(field(name, layers, bend=6 if name == "basalt" else 0), ROCKS[name], shares)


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


def minerals(name, host):
    """The rock with a trace, some, a lot, and mostly mineral. What is there at one amount is there at the next."""
    base = rock(host)
    colors = MINERALS[name]
    flecks = scattered(name)
    rng = seeded(name + " grown")
    patches, clumps, fine = noise(rng, 16, 8), noise(rng, 4, 2), noise(rng, 2, 1)
    wide, tall = SPREAD[name]
    all_pixels = {pos: char for fleck in flecks for pos, char in fleck.items()}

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
    grown = painted({pos: clumps(*pos) + 0.8 * fine(*pos) for pos in CELLS}, colors[:4], (14, 34, 34, 18))

    for amount in AMOUNTS:
        wanted = amount * BLOCKS * BLOCKS
        image = base.copy()
        if wanted <= len(all_pixels):
            # Only whole flecks.
            done = 0
            for fleck in flecks:
                if done >= wanted:
                    break
                for pos, char in fleck.items():
                    image.putpixel(pos, colors[int(char) - 1])
                done += len(fleck)
        else:
            chosen = set(order[:wanted])
            for x, y in chosen:
                rind = name == "flint" and any(((x + dx) % SIZE, (y + dy) % SIZE) not in chosen for dx, dy in ((0, -1), (0, 1), (-1, 0), (1, 0)))
                lit = (x, (y - 1) % SIZE) not in chosen and fine(x, y) > 0.55
                image.putpixel((x, y), colors[4] if rind or lit else grown.getpixel((x, y)))
        yield image


def save(image, name):
    target = TEXTURES / f"block/ground/{name}.png"
    target.parent.mkdir(parents=True, exist_ok=True)
    image.save(target)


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
    for name, host in {"flint": "limestone", "hematite": "sandstone", "native_copper": "basalt", "malachite": "basalt", "pyrite": "granite"}.items():
        for i, image in enumerate(minerals(name, host)):
            save(image, f"{name}_{host}_{i + 1}")


if __name__ == "__main__":
    main()
