"""Textures of campfires: what lies in them, what glows and what is left. Run from the project folder: python art/fire_textures.py

The game bends them around logs and sticks and colours the tinder, so tinder and lumps are drawn in light greys. Everything
that lies flat has a ragged round edge, because a fireplace has no corners.
"""
import math
import random
from pathlib import Path

from PIL import Image

TEXTURES = Path(__file__).resolve().parent.parent / "src/main/resources/assets/from-ashes/textures"


def palette(text):
    return [tuple(int(c[i:i + 2], 16) for i in (0, 2, 4)) + (255,) for c in text.split()]


ASH = palette("4a4745 6d6a67 8b8885 a5a29e bcb9b4 d0cdc8")
COAL = palette("120f0f 1c1818 272221 342d2b 433a37")
GLOW = palette("6d1c0a a8330d d9541a f2832a fdb74a ffe08a")
# In the cracks of burning wood: a dull red, and orange only where it is hottest.
CRACK = palette("3f1008 5e180a 80240c a83a12")
BLUE_SMOKE = (168, 186, 206)
TWIG = palette("3f2f1f 543f2a 6a5136 7f6343 947653")
GREY = palette("8d8d8d a6a6a6 bfbfbf d9d9d9 f0f0f0")


def blob(rng, radius, ragged):
    """How far inside a ragged round spot each pixel lies; below zero is outside."""
    waves = [(rng.uniform(0.4, 1.0) * ragged / n, rng.uniform(0, math.tau), n) for n in (2, 3, 5, 7)]

    def inside(x, y):
        dx, dy = x - 7.5, y - 7.5
        turn = math.atan2(dy, dx)
        return radius + sum(a * math.sin(n * turn + p) for a, p, n in waves) - math.hypot(dx, dy)

    return inside


def ash():
    """Light grey in the middle, thinner and darker at the edge, with a few black crumbs."""
    rng = random.Random(3)
    image = Image.new("RGBA", (16, 16))
    inside = blob(rng, 6.7, 0.9)
    lumps = [(rng.uniform(3, 13), rng.uniform(3, 13), rng.uniform(-1.2, 1.2)) for _ in range(14)]
    for x in range(16):
        for y in range(16):
            depth = inside(x, y)
            if depth < 0 or depth < 1 and rng.random() < 0.35:
                continue
            shade = 1.2 + min(depth, 4) * 0.75 + sum(s * math.exp(-((x - a) ** 2 + (y - b) ** 2) / 2.5) for a, b, s in lumps)
            image.putpixel((x, y), ASH[max(0, min(5, round(shade)))])
    for _ in range(11):
        x, y = rng.randrange(3, 13), rng.randrange(3, 13)
        for dx in range(rng.choice((1, 2, 2))):
            if image.getpixel((x + dx, y))[3]:
                image.putpixel((x + dx, y), COAL[rng.randrange(1, 4)])
    return image


def embers():
    """Lumps that glow in the cracks and are grey on top."""
    rng = random.Random(8)
    image = Image.new("RGBA", (16, 16))
    inside = blob(rng, 6.2, 1.1)
    seeds = [(rng.uniform(1, 15), rng.uniform(1, 15), rng.randrange(1, 5)) for _ in range(34)]
    for x in range(16):
        for y in range(16):
            depth = inside(x, y)
            if depth < 0:
                continue
            near = sorted((math.hypot(x - a, y - b), heat) for a, b, heat in seeds)[:2]
            crack = near[1][0] - near[0][0] < 0.8
            heat = near[0][1] + (1 if depth > 3 else 0)
            if crack:
                image.putpixel((x, y), GLOW[min(5, heat)])
            elif rng.random() < 0.75:
                image.putpixel((x, y), COAL[2] if heat < 2 else GLOW[max(0, min(5, heat - 2))])
    return image


def char():
    """Charred wood breaks into little blocks."""
    rng = random.Random(5)
    image = Image.new("RGBA", (16, 16))
    for x in range(16):
        for y in range(16):
            image.putpixel((x, y), COAL[2 + (rng.random() < 0.3)])
    for column in range(4):
        y = rng.randrange(4)
        while y < 17:
            for dx in range(4):
                image.putpixel((column * 4 + dx, y % 16), COAL[0])
                image.putpixel((column * 4 + dx, (y + 1) % 16), COAL[4 if dx < 3 else 3])
            y += rng.choice((4, 5, 6))
        for y in range(16):
            if rng.random() < 0.85:
                image.putpixel((column * 4 + 3, y), COAL[0])
    return image


def glow():
    """The cracks of the same wood, lit from inside. Thin: they break off, never lie side by side, and nothing glows between them."""
    rng = random.Random(5)
    image = Image.new("RGBA", (16, 16))
    dark = char()
    heat = [[rng.random() for _ in range(4)] for _ in range(4)]
    for x in range(16):
        for y in range(16):
            a = heat[y // 4][x // 4]
            if a < 0.25 or dark.getpixel((x, y)) != COAL[0] or rng.random() > 0.45 + 0.4 * a:
                continue
            beside = any(image.getpixel(((x + dx) % 16, (y + dy) % 16))[3] for dx, dy in ((-1, -1), (-1, 1)))
            if not beside:
                image.putpixel((x, y), CRACK[min(3, int(a * 3.6))])
    return image


def stick():
    rng = random.Random(2)
    image = Image.new("RGBA", (16, 16))
    for x in range(16):
        shade = rng.choice((1, 2, 2, 3))
        for y in range(16):
            if rng.random() < 0.2:
                shade = max(1, min(3, shade + rng.choice((-1, 1))))
            image.putpixel((x, y), TWIG[4 if rng.random() < 0.06 else 0 if rng.random() < 0.05 else shade])
    return image


def lump():
    rng = random.Random(4)
    image = Image.new("RGBA", (16, 16))
    seeds = [(rng.uniform(0, 16), rng.uniform(0, 16), rng.randrange(5)) for _ in range(18)]
    for x in range(16):
        for y in range(16):
            image.putpixel((x, y), GREY[min(seeds, key=lambda s: math.hypot(min(abs(x - s[0]), 16 - abs(x - s[0])), min(abs(y - s[1]), 16 - abs(y - s[1]))))[2]])
    return image


def strips(seed, count, length, width, bend):
    """Thin things on a heap: grass, bark or leaves, depending on how long and wide they are."""
    rng = random.Random(seed)
    image = Image.new("RGBA", (16, 16))
    for i in range(count):
        turn = rng.uniform(0, math.tau)
        x, y = 7.5 + rng.uniform(-3, 3), 7.5 + rng.uniform(-3, 3)
        reach = length * rng.uniform(0.7, 1.2)
        x, y = x - math.cos(turn) * reach / 2, y - math.sin(turn) * reach / 2
        shade = min(4, 1 + i * 4 // count)
        for step in range(int(reach * 2)):
            turn += bend * rng.uniform(-0.3, 1.0) / 4
            x, y = x + math.cos(turn) / 2, y + math.sin(turn) / 2
            for side in range(width):
                px, py = round(x - math.sin(turn) * side), round(y + math.cos(turn) * side)
                if 0 <= px < 16 and 0 <= py < 16:
                    image.putpixel((px, py), GREY[max(0, shade - side)])
    return image


def fluff():
    rng = random.Random(6)
    image = Image.new("RGBA", (16, 16))
    for _ in range(9):
        a, b, r = rng.uniform(4, 12), rng.uniform(4, 12), rng.uniform(1.4, 2.6)
        for x in range(16):
            for y in range(16):
                if math.hypot(x - a, y - b) < r + rng.uniform(-0.6, 0.4):
                    image.putpixel((x, y), GREY[max(0, min(4, round(3.4 - (x - a + y - b) * 0.5)))])
    return image


def thin_smoke(seed):
    """A soft bluish puff. The game makes it thinner still."""
    rng = random.Random(seed)
    image = Image.new("RGBA", (16, 16))
    inside = blob(rng, 6.0, 1.4)
    for x in range(16):
        for y in range(16):
            depth = inside(x, y)
            if depth > 0:
                image.putpixel((x, y), BLUE_SMOKE + (round(230 * min(1.0, depth / 5)),))
    return image


def charred_wood():
    """Two pieces of a split log across each other: black and cracked, with brown wood where they broke."""
    rng = random.Random(12)
    image = Image.new("RGBA", (16, 16))
    for x0, y0, step, length in ((1, 11, -0.7, 13), (2, 3, 0.7, 12)):
        for along in range(length):
            top = round(y0 + step * along) - 1
            for side in range(4):
                edge = side == 3 or along == 0
                shade = 0 if edge else 4 - side - (rng.random() < 0.3)
                color = COAL[max(0, shade)]
                if along % 4 == 3 and side < 3:
                    color = COAL[0]
                if along >= length - 2 and side < 3:
                    color = TWIG[(4, 3, 2)[side]] if along == length - 1 else TWIG[(2, 1, 0)[side]]
                image.putpixel((x0 + along, top + side), color)
    return image


def ash_item():
    """A small heap, lit from the top left."""
    rng = random.Random(9)
    image = Image.new("RGBA", (16, 16))
    top = [16, 13, 12, 11, 9, 8, 7, 6, 6, 7, 8, 9, 10, 12, 13, 16]
    for x in range(16):
        for y in range(top[x], 15):
            depth = y - top[x]
            edge = depth == 0 or y == 14 or x in (1, 14)
            light = 4.6 - depth * 0.35 - max(0, x - 7) * 0.3 + rng.uniform(-0.7, 0.7)
            image.putpixel((x, y), ASH[0] if edge and (x > 7 or y == 14) else ASH[1] if edge else ASH[max(1, min(5, round(light)))])
    for x, y in ((5, 11), (9, 9), (11, 12), (7, 13), (4, 13)):
        image.putpixel((x, y), COAL[2])
        image.putpixel((x + 1, y), COAL[3])
    return image


for name, image in {
    "block/fire_ash": ash(), "block/fire_embers": embers(), "block/fire_char": char(), "block/fire_glow": glow(), "block/fire_stick": stick(), "block/fire_lump": lump(),
    "block/fire_grass": strips(1, 26, 9, 1, 0.5), "block/fire_bark": strips(7, 9, 8, 3, 0.5), "block/fire_litter": strips(3, 30, 3, 2, 0.2), "block/fire_fluff": fluff(),
    "item/wood_ash": ash_item(), "item/charred_wood": charred_wood(), **{f"particle/thin_smoke_{i}": thin_smoke(20 + i) for i in range(3)},
}.items():
    image.save(TEXTURES / f"{name}.png")
