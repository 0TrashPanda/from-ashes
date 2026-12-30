"""Fat that melts in the cooking pot, the cake it sets into, and what belongs to it: textures and models.
Run from the project folder: python art/tallow.py

In the pot the look alone tells how far it is: a heap of cut fat; small chunks in cloudy water, with rings of fat on it; a yellow broth with the last bits;
gold with brown scraps and foam; pale and clear, with the pot showing through; and white and sunken when it has set. All surfaces are flat, with few colours.
"""
import math
import random

from PIL import Image

from cooking_pot import BLOCK, FULL, INSIDE
from generate_textures import from_letters, layered, palette, save
from mesh import Mesh, outline, rgb

RAW = palette("b08f7c d9b7a0 eeddc6 f6ebd6 fdf8ea")
CREAM = palette("b39b6e d9c598 eadbb4 f4e9ca fcf6e2")
WOOD = palette("4a3420 6e4f30 8d6a42 a98455 c39d6b")
SCRAP = palette("4f3018 7d5229 a5753d c69a5c e2c48b")
CRISP = palette("3c1f10 6b3b1a 98592a bd7f3d dfae66")
FAT = rgb("fbf3df")

SCRAPS = """
        ................
        ................
        ................
        .....000........
        ....03420.00....
        ...0343210420...
        ....0221034210..
        ..00.0001432100.
        .0430..032110430
        .034200.00003420
        ..0322100.043210
        ...01100420.0110
        .....0043210.00.
        ......0322100...
        .......0000.....
        ................"""
SPOON = """
        ................
        ..........0000..
        .........033430.
        ........0340342.
        ........0433330.
        ........0330340.
        ........0233310.
        .......0120000..
        ......0310......
        .....0310.......
        ....0310........
        ...0310.........
        ..0310..........
        .0310...........
        .010............
        ................"""
FAT_ICON = """
        ................
        ................
        ................
        .......0000.....
        ....0004344000..
        ...034443444320.
        ..0344413444310.
        ..034441334431..
        .0334413344331..
        .0233314443310..
        .0123334443210..
        ..01223333210...
        ...0112221100...
        ....00000000....
        ................
        ................"""
TALLOW_ICON = """
        ................
        ................
        ................
        ........000.....
        ......0044400...
        ....00444433300.
        ..00444443333210
        .044444333332210
        .033333333322210
        .02222233222110.
        .0222222211110..
        .012222211110...
        ..0111111000....
        ...0000000......
        ................
        ................"""


def grey(image, low, high):
    """Colours that the models give, with only the grain from here."""
    result = Image.new("RGBA", image.size)
    shades = sorted({pixel for pixel in image.get_flattened_data()})
    for i, pixel in enumerate(image.get_flattened_data()):
        light = round(low + (high - low) * shades.index(pixel) / max(1, len(shades) - 1))
        result.putpixel((i % 16, i // 16), (light, light, light, 255))
    return result


def raw_fat():
    """Pale, with thin pink skins between."""
    image = layered("raw fat 2", palette("f1e6d0 f7efdc fcf6e8 fffcf4"), (14, 32, 36, 18), ((4, 2, 0.6), (2, 2, 0.5)))
    rng = random.Random(6)
    for start in (3, 11):
        y = start
        for x in range(16):
            y += rng.choice((-1, 0, 0, 0, 1))
            if rng.random() < 0.6:
                image.putpixel((x, y % 16), rng.choice(palette("f0d2c0 ecc8b4 f4decd")))
    return image


def on(image, colors, text):
    """Draws letters over a texture."""
    drawn = from_letters(colors, text)
    image.paste(drawn, (0, 0), drawn)
    return image


# The pot, seen from above. What is in it shows from the third pixel to the thirteenth ----------------------------------------------------

# A little fat on cloudy water.
RINGS = """
        ................
        ................
        ................
        .....o..........
        .........oi.....
        ....oo....o.....
        .....i......o...
        ................
        ...o.....o......
        .......oi...o...
        .......o........
        ............io..
        ....io......o...
        .....o...o......
        ................
        ................"""
# The same, melted together, with the first brown bits.
POOLS = """
        ................
        ................
        ................
        ......o.........
        .....oi.....o...
        ..........b.....
        ...o.....oo.....
        ...io.....i.....
        ................
        .......o....o...
        ......oio...oo..
        ................
        ....o......o....
        ....oo..b.......
        ................
        ................"""
BITS = """
        ................
        ................
        ................
        ................
        ......h....b....
        ....b...........
        ....B....h......
        ................
        .......bB....h..
        ................
        ...h.......b....
        ................
        .....b...h......
        .....Bb.........
        .........b......
        ................"""
GLINTS = """
        ................
        ................
        ................
        ................
        ......h.........
        .....h....h.....
        ................
        ..............h.
        ........hh......
        .......h........
        ...h............
        ...........h....
        ..........h.....
        ......h.........
        ................
        ................"""
# Foam against the wall, while it is hot.
FOAM = """
        ................
        ................
        ................
        .....ffFf.ffF...
        ....Ff..f...ff..
        ...ff........f..
        ...F.........F..
        ...ff...........
        ...f.........f..
        ...F........fF..
        ...ff........f..
        ....fF.....f....
        .....fFf.fFf....
        ................
        ................
        ................"""
LESS_FOAM = """
        ................
        ................
        ................
        .......fF.......
        ............f...
        ................
        ................
        ...f.........f..
        ...F............
        ................
        ............f...
        ....f......F....
        ......f.........
        ................
        ................
        ................"""


def liquids():
    save(layered("fat water", palette("7f8f90 8b9a99 98a5a1 a7b1aa"), (16, 34, 32, 18), ((8, 2, 0.6), (4, 1, 0.4))), "block/pot_fat_water")
    cloudy = layered("cloudy water", palette("97968a a5a395 b3b0a0 c0bca9"), (16, 34, 32, 18), ((8, 2, 0.6), (4, 1, 0.4)))
    save(on(cloudy, dict(zip("oi", palette("cfc297 dbcfa6"))), RINGS), "block/pot_soft_fat")
    broth = layered("broth", palette("cc9f45 d8ae54 e2bc64 e9c876"), (16, 34, 32, 18), ((4, 4, 0.6), (4, 2, 0.4)))
    save(on(broth, dict(zip("oibB", palette("eed28a f3dd9e b98a4c a8763c"))), POOLS), "block/pot_melting_fat")
    # Streaks like vanilla's honey.
    gold = layered("golden fat", palette("d79e3e dfa948 e6b352 ecbe60"), (16, 34, 32, 18), ((8, 4, 0.7), (4, 2, 0.3)), slant=1.0)
    save(on(gold, dict(zip("bBh", palette("b07a38 936029 f4d183"))), BITS), "block/pot_golden_fat")
    clear = layered("clear fat", palette("eda52c f3b43c f8c452"), (24, 46, 30), ((8, 4, 0.7), (4, 2, 0.3)), slant=1.0)
    # Half see-through, the glints a little less.
    clear.putalpha(128)
    clear = on(clear, {"h": palette("fad476")[0][:3] + (188,)}, GLINTS)
    save(clear, "block/pot_clear_fat")
    for name, text in (("golden", FOAM), ("clear", LESS_FOAM)):
        save(from_letters(dict(zip("fF", palette("f6e3ae fff6dc"))), text), f"block/pot_{name}_foam")
    save(layered("set tallow", palette("eadcb6 f2e7c8 f8f0d8 fdf8e8"), (12, 34, 38, 16), ((4, 4, 0.7), (2, 2, 0.3))), "block/pot_tallow")


def fat(texture):
    return Mesh({"raw": BLOCK + "raw_fat", "content": BLOCK + texture, "particle": BLOCK + texture})


def stages():
    rng = random.Random(12)
    raw = fat("pot_fat_water")
    raw.cover("#content", outline(INSIDE), FULL)
    ring = [(3.1, i * math.tau / 9) for i in range(9)] + [(1.6, 0.5 + i * math.tau / 5) for i in range(5)]
    for out, turn in ring:
        turn += (rng.random() - 0.5) * 0.35
        raw.chunk("#raw", (8 + math.cos(turn) * out, 5.75 + 0.45 * rng.random(), 8 + math.sin(turn) * out), tuple(0.8 + 0.4 * rng.random() for _ in range(3)), FAT, rng)
    for i in range(6):
        turn, out = 0.4 + i * math.tau / 6 + (rng.random() - 0.5) * 0.4, 2.15 + 0.3 * rng.random()
        raw.chunk("#raw", (8 + math.cos(turn) * out, 7.05 + 0.4 * rng.random(), 8 + math.sin(turn) * out), tuple(0.75 + 0.45 * rng.random() for _ in range(3)), FAT, rng)
    for turn in (0.7, 3.0, 5.1):
        raw.chunk("#raw", (8 + math.cos(turn) * 0.95, 8.1 + 0.3 * rng.random(), 8 + math.sin(turn) * 0.95), tuple(0.7 + 0.35 * rng.random() for _ in range(3)), FAT, rng)
    raw.save("block/pottery/pot_fat")

    # Half melted: the same chunks, smaller, and deep in the water.
    soft = fat("pot_soft_fat")
    soft.cover("#content", outline(INSIDE), FULL)
    for x, z, size in ((6.0, 9.6, 1.25), (9.6, 6.2, 1.15), (10.3, 10.6, 0.9), (4.9, 6.4, 0.85), (7.9, 7.7, 0.75), (7.6, 11.6, 0.7), (11.9, 8.2, 0.6)):
        soft.chunk("#raw", (x, FULL - 0.1, z), (size, size * 0.6, size * (0.75 + 0.3 * rng.random())), FAT, rng)
    soft.save("block/pottery/pot_soft_fat")
    melting = fat("pot_melting_fat")
    melting.cover("#content", outline(INSIDE), FULL)
    for x, z, size in ((9.4, 5.2, 0.8), (6.2, 10.6, 0.75), (10.6, 10.4, 0.55)):
        melting.chunk("#raw", (x, FULL - 0.1, z), (size, size * 0.6, size), rgb("f6e2ac"), rng)
    melting.save("block/pottery/pot_melting_fat")

    golden = fat("pot_golden_fat")
    golden.cover("#content", outline(INSIDE), FULL)
    golden.save("block/pottery/pot_golden_fat")
    clear = fat("pot_clear_fat")
    # Light falls through it, so the bottom of the pot is brighter than in an empty one.
    clear.textures["bottom"] = BLOCK + "pottery"
    clear.cover("#bottom", outline(4.9), 1.1)
    clear.cover("#content", outline(INSIDE), FULL, layer="translucent")
    clear.save("block/pottery/pot_clear_fat")
    for name in ("golden", "clear"):
        foam = fat(f"pot_{name}_foam")
        foam.cover("#content", outline(INSIDE), FULL + 0.1)
        foam.save(f"block/pottery/pot_{name}_foam")

    # Set: it shrinks as it cools, so it lies lower and leaves a rim on the wall.
    tallow = fat("pot_tallow")
    # A hair inside the neck of the pot, which would shine through otherwise.
    hollow = outline(3.9)
    tallow.rim("#content", outline(INSIDE), hollow, FULL)
    tallow.wall("#content", hollow, FULL - 1, FULL, inward=True)
    tallow.cover("#content", hollow, FULL - 1)
    tallow.save("block/pottery/pot_tallow")


# The cake ----------------------------------------------------------------------------------------------------------------------------

HIGH = 5
# Where the knife goes: four strips from the west, each in two halves, the southern one first.
CUTS = (3, 6, 8, 10, 13)
CAKE_SIDE = """
        dddddddddddddddd
        dddddddddddddddd
        dddddddddddddddd
        dddddddddddddddd
        dddddddddddddddd
        dddddddddddddddd
        dddddddddddddddd
        dddddddddddddddd
        dddddddddddddddd
        dddddddddddddddd
        dddddddddddddddd
        ddeddeeddedeeded
        cdcdddcddddcddcd
        bccdccbcccdccbcc
        bcbbccbbcbbcbbcb
        abxababbxbababxa"""
CAKE_CUT = """
        dddddddddddddddd
        dddddddddddddddd
        dddddddddddddddd
        dddddddddddddddd
        dddddddddddddddd
        dddddddddddddddd
        dddddddddddddddd
        dddddddddddddddd
        dddddddddddddddd
        dddddddddddddddd
        dddddddddddddddd
        deeeedeeeeeedeee
        eeeedeeeeedeeeee
        eedeeeeeddeeeeed
        dedddeeddedddeed
        cbdxcbcdcbxcdbcd"""


def cut(shape, axis, at, sign):
    """The part of an outline on one side of a line."""
    result = []
    for a, b in zip(shape, shape[1:] + shape[:1]):
        inside, next_inside = sign * (a[axis] - at) >= 0, sign * (b[axis] - at) >= 0
        if inside:
            result.append(a)
        if inside != next_inside and a[axis] != at and b[axis] != at:
            part = (at - a[axis]) / (b[axis] - a[axis])
            result.append(tuple(p + (q - p) * part for p, q in zip(a, b)))
    return result


def cake(pieces):
    """What the pot leaves, in its shape. It is cut straight, like vanilla's."""
    mesh = Mesh({name: f"{BLOCK}tallow_{name}" for name in ("side", "top", "cut")} | {"particle": BLOCK + "tallow_top"})
    gone = 8 - pieces
    south, north = CUTS[(gone + 1) // 2], CUTS[gone // 2]
    for start, sign in ((south, 1), (north, -1)):
        if start == CUTS[-1]:
            continue
        half = cut(cut(outline(INSIDE), 1, 8, sign), 0, start, 1)
        is_middle = lambda a, b: a[1] == b[1] == 8
        is_cut = lambda a, b: a[0] == b[0] == start != CUTS[0]
        mesh.wall("#side", half, 0, HIGH, skip=lambda a, b: is_middle(a, b) or is_cut(a, b))
        mesh.wall("#cut", half, 0, HIGH, skip=lambda a, b: not is_cut(a, b))
        mesh.cover("#top", half, HIGH)
        mesh.cover("#side", half, 0, up=False)
    if north < south:
        mesh.wall("#cut", [(south, 8), (north, 8)], 0, HIGH, skip=lambda a, b: a[0] < b[0])
    mesh.save(f"block/tallow_cake_{pieces}")


def cake_top():
    """Smooth, with a paler rim where it stuck to the pot."""
    image = layered("cake top", palette("efe3c2 f6edd3 fbf5e2"), (18, 50, 32), ((4, 4, 0.6), (2, 2, 0.4)))
    for x in range(16):
        for y in range(16):
            dx, dy = abs(x - 7.5), abs(y - 7.5)
            out = max(dx, dy, dx + dy - 3)
            if out > 3.6:
                image.putpixel((x, y), palette("fffcf2 fbf5e2")[(x * 5 + y * 3) % 4 == 0])
            elif out > 2.6:
                image.putpixel((x, y), palette("e6d8b2 efe3c2")[(x * 3 + y * 5) % 3 == 0])
    return image


CAKE_ICON = """
        ................
        ................
        ................
        ....00000000....
        ..004444444400..
        .044rrrrrrrr440.
        .04r33333333r40.
        .04r33333333r40.
        .044rrrrrrrr440.
        .01444444444410.
        .01114444441110.
        .01112222221110.
        ..011222b22110..
        ....00000000....
        ................
        ................"""


def letters(colors, text):
    return from_letters(dict(zip("01234", colors)), text)


def main():
    save(raw_fat(), "block/raw_fat")
    save(grey(layered("wax", palette("000000 111111 222222 333333"), (10, 30, 38, 22), ((4, 4, 0.6), (4, 2, 0.4), (2, 2, 0.2))), 232, 255), "block/wax")
    liquids()
    tones = dict(zip("abcdex", palette("c9a76c dcc28c ead8ac f4e8c8 fdf7e4 94622f")))
    save(from_letters(tones, CAKE_SIDE), "block/tallow_side")
    save(from_letters(tones, CAKE_CUT), "block/tallow_cut")
    save(cake_top(), "block/tallow_top")
    save(letters(RAW, FAT_ICON), "item/fat")
    save(letters(CREAM, TALLOW_ICON), "item/tallow")
    save(from_letters(dict(zip("01234rb", palette("b39b6e d3bf90 eadbb4 f8f0da fffaf0 f1e6c8 b98f5c"))), CAKE_ICON), "item/tallow_cake")
    save(letters(SCRAP, SCRAPS), "item/fat_scraps")
    save(letters(CRISP, SCRAPS), "item/cracklings")
    save(letters(WOOD, SPOON), "item/wooden_spoon")
    stages()
    for pieces in range(1, 9):
        cake(pieces)


if __name__ == "__main__":
    main()
