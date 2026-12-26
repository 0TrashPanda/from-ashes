"""Draws what people make of each rock: cobble, bricks, polished and carved stone, and pillars. Run from the project root: python art/masonry_textures.py

Everything takes its colours and grain from the picture of the rock in ground_textures.py, only calmer, so cut stone sits well next to the cliff it came
from. A rock added there gets its whole set, with a carving of its own if CARVINGS has one.
"""
import math
import random
import zlib

from PIL import Image

from generate_textures import ROCKS, TEXTURES
from ground_textures import SIZE as GROUND, mixed, rock

WIDTH = 16
CELLS = [(x, y) for y in range(WIDTH) for x in range(WIDTH)]
# How many pictures of the same stones there are, each with other tones. The game mixes them, so a wall does not repeat.
VARIANTS = 3

# Simple lines, as a flint point scratches them: a spiral, a deer, a sun and a bird. # is the groove.
CARVINGS = {
    "limestone": """
        ................
        ................
        ....########....
        ...#........#...
        ..#..######..#..
        ..#.#......#.#..
        ..#.#..##..#.#..
        ..#.#.#..#.#.#..
        ..#.#.#..#.#.#..
        ..#.#.##.#.#.#..
        ..#.#....#.#.#..
        ..#..####..#.#..
        ...#......#..#..
        ....######...#..
        .............#..
        ................""",
    "sandstone": """
        ................
        ..#..#..#.......
        ..#.#...#.#.....
        ...##...##......
        ....#...#.......
        .....###........
        ....##.#........
        ...#####........
        ......###.......
        ......########..
        ......########..
        ......########..
        ......#.#..#.#..
        ......#.#..#.#..
        .....#..#.#..#..
        ................""",
    "granite": """
        ................
        .......##.......
        ..#....##....#..
        ...#........#...
        .....######.....
        ....#......#....
        ....#..##..#....
        .##.#.#..#.#.##.
        .##.#.#..#.#.##.
        ....#..##..#....
        ....#......#....
        .....######.....
        ...#........#...
        ..#....##....#..
        .......##.......
        ................""",
    "basalt": """
        ................
        ................
        .........###....
        ........#..##...
        ........#...##..
        ........#..#....
        ...######..#....
        .##........#....
        #..###.....#....
        .##........#....
        ....#.....#.....
        .....#####......
        ......#..#......
        ......#..#......
        .....##.##......
        ................""",
}


def seeded(name):
    return random.Random(zlib.crc32(name.encode()))


def calm(name, how, start=(0, 0)):
    """One block of the rock, with only part of its grain left."""
    whole = rock(name)
    pixels = [whole.getpixel((x, y)) for x in range(0, GROUND, 4) for y in range(0, GROUND, 4)]
    middle = tuple(sum(pixel[i] for pixel in pixels) // len(pixels) for i in range(4))
    return {(x, y): mixed(whole.getpixel(((start[0] + x) % GROUND, (start[1] + y) % GROUND)), middle, how) for x, y in CELLS}


def shaded(color, much):
    """Lighter above 0, darker below."""
    return mixed((255, 250, 240, 255) if much > 0 else (24, 20, 20, 255), color, abs(much))


def image_of(pixels):
    image = Image.new("RGBA", (WIDTH, WIDTH))
    for pos, color in pixels.items():
        image.putpixel(pos, tuple(color[:3]) + (255,))
    return image


def cobble(name, variant):
    """Loose, rounded stones of all sizes, with the dark between them."""
    grain = calm(name, 0.55, (16 * variant, 48))
    rng = seeded("cobble")
    # The same stones for every rock and variant, so that they always fit together.
    stones = [(3.0, 2.6, 3.5), (9.0, 2.2, 2.9), (14.1, 3.6, 2.7), (5.8, 8.0, 3.3), (11.6, 8.3, 3.1), (0.6, 8.6, 2.6), (3.0, 13.2, 2.8), (8.7, 13.5, 3.1), (14.0, 13.4, 3.0)]
    tones = seeded(f"{name} cobble {variant}")
    tone = [tones.uniform(-0.13, 0.13) for _ in stones]
    pixels = {}
    for x, y in CELLS:
        near = []
        for i, (cx, cy, wide) in enumerate(stones):
            dx = (x + 0.5 - cx + 8) % 16 - 8
            dy = (y + 0.5 - cy + 8) % 16 - 8
            near.append((math.hypot(dx, dy * 1.12) - wide, i, dx, dy))
        near.sort()
        first, stone, dx, dy = near[0]
        # Three stones close by push the edge back, so no stone has sharp corners.
        edge = first + 1.5 * sum(math.exp(first - other[0]) for other in near[1:3])
        if edge > 0.95:
            pixels[x, y] = shaded(ROCKS[name][0], -0.4 + rng.uniform(-0.05, 0.05))
        elif edge > 0.1:
            pixels[x, y] = shaded(grain[x, y], tone[stone] - (0.24 if dy > 0 else 0.08))
        else:
            # Lit from above.
            light = tone[stone] - 0.17 * dy / 3 - 0.05 * dx / 3 + (0.05 if first < -2 else 0)
            pixels[x, y] = shaded(grain[x, y], max(-0.4, min(0.3, light)))
    return image_of(pixels)


def bricks(name, variant):
    """Two rows of blocks, dressed by hand: no edge is quite straight."""
    grain = calm(name, 0.5, (16 * variant + 5, 16))
    joint = shaded(ROCKS[name][0], -0.28)
    tones = seeded(f"{name} bricks {variant}")
    # Where the upright joints are, a row each, and how the edge of a stone wavers there.
    joints = (4, 12)
    tone = {(row, side): tones.uniform(-0.07, 0.07) for row in range(2) for side in range(2)}
    worn = seeded("worn")
    chipped = {(row, k): worn.random() < 0.3 for row in range(2) for k in range(16)}
    pixels = {}
    for x, y in CELLS:
        row, up = divmod(y, 8)
        along = (x - joints[row]) % 16
        if up == 7 or along == 0:
            pixels[x, y] = joint
            continue
        # One stone is a full block long, from joint to joint.
        light = tone[row, 0]
        if up == 0 or along == 1:
            light += 0.13
        if up == 6 or along == 15:
            light -= 0.12
        if chipped[row, x] and up == 6:
            light -= 0.12
        pixels[x, y] = shaded(grain[x, y], light)
    return image_of(pixels)


def polished(name, variant=0):
    """Rubbed smooth: hardly any grain left, and a soft edge all around."""
    grain = calm(name, 0.32, (16 * variant + 40, 80))
    pixels = {}
    for x, y in CELLS:
        light = 0.09 if y == 0 or x == 0 and y < 15 else -0.13 if y == 15 or x == 15 else 0
        pixels[x, y] = shaded(grain[x, y], light)
    return image_of(pixels)


def chiseled(name):
    image = polished(name)
    lines = CARVINGS.get(name, CARVINGS["limestone"]).split()
    groove = {(x, y) for y, line in enumerate(lines) for x, char in enumerate(line) if char == "#"}
    for x, y in CELLS:
        if (x, y) in groove:
            image.putpixel((x, y), shaded(mixed(image.getpixel((x, y)), ROCKS[name][0], 0.35), -0.34))
        elif (x, y - 1) in groove:
            # The lower lip of the groove catches the light.
            image.putpixel((x, y), shaded(image.getpixel((x, y)), 0.17))
    return image


def pillar(name):
    """Shallow flutes from top to bottom."""
    grain = calm(name, 0.3, (24, 32))
    waves = (-0.24, 0.0, 0.1, 0.02)
    return image_of({(x, y): shaded(grain[x, y], waves[x % 4]) for x, y in CELLS})


def pillar_top(name):
    grain = calm(name, 0.3, (56, 8))
    pixels = {}
    for x, y in CELLS:
        ring = round(max(math.hypot(x - 7.5, y - 7.5), max(abs(x - 7.5), abs(y - 7.5)) * 0.9))
        light = -0.2 if min(x, y) == 0 and (x + y) % 4 == 0 or max(x, y) == 15 and (x + y) % 4 == 3 else -0.2 if ring == 6 else 0.07 if ring == 5 else -0.12 if ring == 2 else 0
        pixels[x, y] = shaded(grain[x, y], light)
    return image_of(pixels)


def whitewashed(image, name, variant=0):
    """Brushed with lime. It is thick on the stones and thin in the joints, so you still see how the wall was built."""
    rng = seeded(f"whitewash {name} {variant}")
    streaks = [rng.uniform(-0.05, 0.05) for _ in range(WIDTH)]
    pixels = {}
    for x, y in CELLS:
        color = image.getpixel((x, y))
        dark = 1 - sum(color[:3]) / 3 / 255
        much = 0.88 - 0.25 * max(0.0, dark - 0.45) + streaks[(y + x // 5) % WIDTH] + rng.uniform(-0.025, 0.025)
        pixels[x, y] = mixed((233, 229, 217, 255), color, max(0.0, min(0.95, much)))
    return image_of(pixels)


def mud_wall():
    """Mud smoothed by hand, with bits of straw in it."""
    rng = seeded("mud wall")
    pixels = {pos: shaded((142, 106, 79, 255), rng.uniform(-0.12, 0.12)) for pos in CELLS}
    for _ in range(7):
        x, y = rng.randrange(WIDTH), rng.randrange(WIDTH)
        for step in range(rng.randrange(2, 5)):
            pixels[(x + step) % WIDTH, (y + step // 2) % WIDTH] = shaded((142, 106, 79, 255), -0.45)
    return image_of(pixels)


def draw(name):
    pictures = {f"chiseled_{name}": chiseled(name), f"{name}_pillar": pillar(name), f"{name}_pillar_top": pillar_top(name)}
    for variant in range(VARIANTS):
        end = f"_{variant + 1}" if variant else ""
        pictures[f"{name}_cobble{end}"] = cobble(name, variant)
        pictures[f"{name}_bricks{end}"] = bricks(name, variant)
        pictures[f"whitewashed_{name}_cobble{end}"] = whitewashed(cobble(name, variant), name, variant)
        pictures[f"whitewashed_{name}_bricks{end}"] = whitewashed(bricks(name, variant), name, variant)
        pictures[f"polished_{name}{end}"] = polished(name, variant)
    return pictures


def main():
    whitewashed(mud_wall(), "mud").save(TEXTURES / "block/whitewashed_mud.png")
    for name in ROCKS:
        for file, picture in draw(name).items():
            picture.save(TEXTURES / f"block/{file}.png")


if __name__ == "__main__":
    main()
