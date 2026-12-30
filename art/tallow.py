"""Fat that melts in the cooking pot, the cake it sets into, and what belongs to it: textures and models.
Run from the project folder: python art/tallow.py

In the pot the look alone tells how far it is: a heap of cut fat; half melted lumps in cloudy water, with rings of fat on it; a yellow broth that simmers;
gold with brown scraps and foam; clear and deep, down to the bottom of the pot; and white, sunken and dull when it has set.
"""
import math
import random

from PIL import Image

from cooking_pot import BLOCK, FULL, REACH, surface
from generate_textures import from_letters, layered, palette, save
from mesh import Mesh, lit, mix, rgb, wobble

RAW = palette("b08f7c d9b7a0 eeddc6 f6ebd6 fdf8ea")
CREAM = palette("b39b6e d9c598 eadbb4 f4e9ca fcf6e2")
WOOD = palette("4a3420 6e4f30 8d6a42 a98455 c39d6b")
SCRAP = palette("4f3018 7d5229 a5753d c69a5c e2c48b")
CRISP = palette("3c1f10 6b3b1a 98592a bd7f3d dfae66")
WHITE = (255, 255, 255)
FAT = rgb("fbf3df")
WAX = rgb("f6e9c6")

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


def cake_side():
    """The top rows are against the wall of the pot, the lowest ones are a little darker."""
    image = grey(layered("tallow side", palette("000000 111111 222222 333333"), (12, 34, 36, 18), ((8, 1, 0.6), (4, 2, 0.5), (2, 1, 0.2))), 232, 255)
    rng = random.Random(15)
    for y, share in ((15, 0.6), (14, 0.5), (13, 0.3), (12, 0.1)):
        for x in range(16):
            if rng.random() < share:
                image.putpixel((x, y), rng.choice(palette("f3e8d2 f6eddb efe2c8")))
    return image


# The pot, seen from above ------------------------------------------------------------------------------------------------------------


def fat(particle):
    return Mesh({"raw": BLOCK + "raw_fat", "wax": BLOCK + "wax", "liquid": BLOCK + "fat_liquid", "particle": BLOCK + particle})


def spread(rng, count, reach, near=0.0, apart=1.0):
    """Places in the pot that keep away from each other."""
    found = []
    tries = 0
    while len(found) < count:
        tries += 1
        turn, out = rng.random() * math.tau, near + (reach - near) * math.sqrt(rng.random())
        at = 8 + math.cos(turn) * out, 8 + math.sin(turn) * out
        if all(math.dist(at, other) > apart * 0.995 ** tries for other in found):
            found.append(at)
    return found


def liquid(mesh, middle, edge, patches, much, alpha=255, level=FULL, layer="cutout", texture="#liquid"):
    """From one colour in the middle to another at the wall, with clouds of a third drifting through it."""
    drift = wobble(patches[0] + 77, 0.5, (1, 2, 3))

    def color(reach, turn):
        base = mix(middle, edge, reach ** 2.2)
        clouded = mix(base, patches[1], much * max(0.0, drift(turn + reach * 2.0) + 0.25))
        if alpha == 255:
            return clouded + (alpha,)
        # Where it climbs the wall a little, the light catches it: that shows how high it stands.
        return mix(clouded, rgb("ffe9ac"), 0.8 * reach ** 14) + (alpha + 110 * reach ** 14,)

    surface(mesh, texture, color, lambda reach, turn: level, (0.0, 0.3, 0.6, 0.86, 1.0) if alpha == 255 else (0.0, 0.3, 0.6, 0.84, 0.93, 1.0), layer)


def shine(mesh, rng, alpha, level=FULL):
    """The sky in something wet: a pale gleam along two sides."""
    for start, size, out in ((3.7, 1.5, 3.5), (0.7, 1.2, 3.4)):
        steps = 6
        for i in range(steps):
            for way in (-0.5, 0.5):
                corners = []
                for k, d in ((i, 0.0), (i, way), (i + 1, way), (i + 1, 0.0)):
                    t, much = start + size * k / steps, math.sin(math.pi * k / steps)
                    # Fades towards its edges, so that it is a gleam and not a thing.
                    corners.append(((8 + math.cos(t) * (out + d * much), level + 0.05, 8 + math.sin(t) * (out + d * much)), (255, 236, 178, 0 if d else alpha * much)))
                mesh.quad("#liquid", [p for p, _ in corners], [(p[0], p[2]) for p, _ in corners], [c for _, c in corners], (0, 1, 0), "translucent")


def foam(mesh, rng, count, color, level=FULL, small=0.16, big=0.46):
    """Bubbles that gather against the wall, more of them on one side."""
    for i in range(count):
        turn = 2.4 + (rng.random() + rng.random() - 1.0) * math.pi * 1.1
        size = small + (big - small) * rng.random() ** 2
        out = 4.55 - size * 0.6 - 0.9 * rng.random() ** 2.5
        tone = mix(color, WHITE, 0.3 * rng.random())
        mesh.lump("#wax", (8 + math.cos(turn) * out, level - 0.05, 8 + math.sin(turn) * out), (size, size * 0.6, size), tone, rng, uneven=0.05, sides=6, dark=(0.82, 0.70, 0.46), shine=0.25, small=True)


def scraps(mesh, rng, places, level, sink, dark=0.0):
    for x, z in places:
        size = 0.38 + 0.38 * rng.random()
        color = mix(mix(rgb("8a4d1c"), rgb("cf9448"), rng.random()), rgb("5a3310"), dark)
        mesh.lump("#wax", (x, level - sink * rng.random(), z), (size * 1.35, size * 0.6, size * 0.8), color, rng, uneven=0.35, sides=6, small=True, dark=(0.66, 0.52, 0.38), shine=0.12)


def stages():
    rng = random.Random(12)
    raw = fat("raw_fat")
    liquid(raw, rgb("a9b2a8"), rgb("6f7a76"), (1, rgb("ccc9b6")), 0.7, texture="#wax", level=FULL - 0.5)
    ring = [(3.1, i * math.tau / 9) for i in range(9)] + [(1.6, 0.5 + i * math.tau / 5) for i in range(5)]
    for out, turn in ring:
        turn += (rng.random() - 0.5) * 0.35
        raw.chunk("#raw", (8 + math.cos(turn) * out, 6.75 + 0.45 * rng.random(), 8 + math.sin(turn) * out), tuple(0.8 + 0.4 * rng.random() for _ in range(3)), FAT, rng)
    for i in range(6):
        turn, out = 0.4 + i * math.tau / 6 + (rng.random() - 0.5) * 0.4, 2.15 + 0.3 * rng.random()
        raw.chunk("#raw", (8 + math.cos(turn) * out, 8.05 + 0.4 * rng.random(), 8 + math.sin(turn) * out), tuple(0.75 + 0.45 * rng.random() for _ in range(3)), FAT, rng)
    for turn in (0.7, 3.0, 5.1):
        raw.chunk("#raw", (8 + math.cos(turn) * 0.95, 9.1 + 0.3 * rng.random(), 8 + math.sin(turn) * 0.95), tuple(0.7 + 0.35 * rng.random() for _ in range(3)), FAT, rng)
    raw.save("block/pottery/pot_fat")

    soft = fat("raw_fat")
    liquid(soft, rgb("c3bda5"), rgb("958f7c"), (2, rgb("ddd5b8")), 0.8, texture="#wax")
    lumps = spread(rng, 8, 3.5, apart=2.1)
    for i, (x, z) in enumerate(lumps):
        size = (1.55, 1.3, 1.15, 0.95, 0.85, 0.7, 0.6, 0.5)[i]
        soft.disc("#wax", (x, FULL + 0.04, z), size * 1.45, (240, 214, 140, 150), (250, 226, 150, 70), rng, uneven=0.2)
        soft.lump("#wax", (x, FULL - 0.1, z), (size, 0.35 + size * 0.28, size * (0.6 + 0.3 * rng.random())), mix(rgb("fbf1d8"), rgb("f3dba6"), 0.5 * rng.random()), rng, uneven=0.16, sides=9, dark=(0.78, 0.66, 0.48), shine=0.35)
    for x, z in spread(rng, 15, 4.2, apart=0.95):
        if all(math.dist((x, z), lump) > 1.2 for lump in lumps):
            soft.disc("#wax", (x, FULL + 0.06, z), 0.3 + 0.4 * rng.random(), (236, 200, 104, 130), (255, 240, 178, 215), rng, uneven=0.08)
    soft.save("block/pottery/pot_soft_fat")

    melting = fat("fat_liquid")
    liquid(melting, rgb("e6c071"), rgb("b98a42"), (3, rgb("f0dba6")), 0.9)
    left = spread(rng, 4, 2.9, apart=2.2)
    for x, z in left:
        size = 0.6 + 0.35 * rng.random()
        melting.lump("#wax", (x, FULL - 0.12, z), (size * 1.3, size * 0.32, size * 0.8), rgb("f6e2ac"), rng, uneven=0.25, sides=9, dark=(0.84, 0.72, 0.50), shine=0.3)
    for x, z in spread(rng, 9, 3.9, apart=1.3):
        if all(math.dist((x, z), lump) > 1.2 for lump in left):
            melting.disc("#wax", (x, FULL + 0.05, z), 0.45 + 0.55 * rng.random(), (236, 176, 60, 100), (255, 232, 150, 150), rng, uneven=0.1, sides=10)
    scraps(melting, rng, spread(rng, 5, 3.6, 1.0, 1.6), FULL - 0.05, 0.1)
    shine(melting, rng, 90)
    melting.save("block/pottery/pot_melting_fat")

    golden = fat("fat_liquid")
    # What shines through from below, and between that and the surface the scraps that sink.
    liquid(golden, rgb("e0a032"), rgb("9a5c18"), (4, rgb("efb94c")), 0.6, level=FULL - 1.9)
    scraps(golden, rng, spread(rng, 7, 3.4, apart=1.3), FULL - 0.9, 0.6, 0.25)
    liquid(golden, rgb("f8c860"), rgb("dca040"), (5, rgb("ffe08c")), 0.8, 128, layer="translucent")
    scraps(golden, rng, spread(rng, 9, 3.9, 0.6, 1.35), FULL + 0.02, 0.12)
    shine(golden, rng, 150)
    golden.save("block/pottery/pot_golden_fat")

    clear = fat("fat_liquid")
    liquid(clear, rgb("b06a14"), rgb("5a300c"), (6, rgb("c98222")), 0.5, level=2.6)
    liquid(clear, rgb("e09a22"), rgb("a8640f"), (7, rgb("f0b440")), 0.6, 120, layer="translucent")
    shine(clear, rng, 150)
    clear.save("block/pottery/pot_clear_fat")

    for name, count in (("golden", 32), ("clear", 11)):
        mesh = fat("fat_liquid")
        foam(mesh, random.Random(31), count, rgb("f4cf78"))
        mesh.save(f"block/pottery/pot_{name}_foam")

    # Set: it shrinks as it cools, so it lies lowest in the middle and still sticks to the wall.
    tallow = fat("wax")
    climbs, dent = wobble(9, 0.22), wobble(14, 0.10, (2, 3))

    def height(reach, turn):
        return FULL - 0.95 + 0.75 * reach ** 2 + (0.5 + climbs(turn)) * reach ** 10 + dent(turn) * reach * (1 - reach) * 2

    def color(reach, turn):
        # The hollow turns away from the light on one side; the thin film on the wall lets the clay through.
        slope = 0.22 * (1.0 + math.cos(turn - 0.9)) * reach ** 2 * (1.0 if reach < 0.88 else 0.3)
        tone = mix(rgb("eadcb6"), rgb("faf1d8"), min(1.0, reach * 1.15) ** 2)
        tone = mix(tone, rgb("c9b485"), slope)
        return (mix(tone, rgb("c39a6c"), 0.7) if reach > 0.99 else tone) + (255,)

    surface(tallow, "#marble", color, height, (0.0, 0.2, 0.4, 0.6, 0.78, 0.9, 0.96, 1.0))
    tallow.textures["marble"] = BLOCK + "tallow"
    tallow.save("block/pottery/pot_tallow")


# The cake ----------------------------------------------------------------------------------------------------------------------------

# Height and radius of the cake, which is the inside of the pot: round below, and with a soft edge above.
SHAPE = ((0.0, 2.9), (0.35, 3.75), (1.3, 4.55), (2.8, 4.95), (4.1, 4.85), (4.65, 4.6), (4.9, 4.15))
TOP = ((4.9, 4.15), (4.72, 3.2), (4.55, 1.8), (4.5, 0.0))


def cake(pieces, item=False):
    """Cut like a round cheese, one wedge after the other."""
    mesh = Mesh({"side": BLOCK + "tallow_side", "top": BLOCK + "tallow", "cut": BLOCK + "tallow_cut", "particle": BLOCK + "tallow"}, "from-ashes:item/cake_shape" if item else "minecraft:block/block")
    out, up = wobble(17, 0.13), wobble(23, 0.09, (1, 2, 5))
    dark = (0.93, 0.86, 0.72) if item else (0.80, 0.70, 0.52)

    def uneven(turn, height, radius):
        return up(turn) * max(0.0, (height - 3.0) / 1.9) * radius / 4.15, out(turn) * min(1.0, height / 1.3) * radius / 4.9

    # The first wedge goes from the side of whoever stands in the south.
    start = math.pi / 2
    end = start + math.tau * pieces / 8

    def side(point, normal, ring, turn):
        edge = 0.35 if ring >= 5 else 0.0
        # Browner towards the foot, where the last of the broth was.
        return lit(mix(mix(WAX, rgb("fffaf0"), edge), rgb("d9b47c"), 0.55 * max(0.0, 1.0 - point[1] / 2.6)), normal, dark)

    def top(point, normal, ring, turn):
        # Hollow in the middle, where a little less light gets.
        return lit(mix(rgb("fdf5de"), rgb("f3e5c0"), 0.55 if ring >= 2 else 0.15 * ring), (0, 1, 0), dark)

    mesh.lathe("#side", SHAPE, side, sides=2 * pieces, start=start, end=end, uneven=lambda turn, ring: uneven(turn, *SHAPE[ring]), top=16.0 - 0.0, wide=1.9)
    mesh.lathe("#top", TOP, top, sides=2 * pieces, start=start, end=end, uneven=lambda turn, ring: uneven(turn, *TOP[ring]), flat=True)
    # Scraps that were too heavy to float, stuck in its foot.
    rng = random.Random(44)
    for i in range(16):
        turn, high = start + math.tau * (i + 0.15 + 0.7 * rng.random()) / 16, 0.35 + 1.0 * rng.random() ** 1.5
        size, tone = 0.16 + 0.16 * rng.random(), mix(rgb("9a6330"), rgb("cfa468"), rng.random())
        reach = 3.65 + 0.85 * min(1.0, (high - 0.35) / 0.95)
        if turn < end - 0.08:
            mesh.lump("#cut", (8 + math.cos(turn) * reach, high, 8 + math.sin(turn) * reach), (size, size * 0.7, size), tone, rng, uneven=0.3, sides=6, small=True, dark=(0.8, 0.7, 0.55))
    if pieces < 8:
        for turn, way in ((start, 1), (end, -1)):
            normal = (math.sin(turn) * way, 0.0, -math.cos(turn) * way)

            def at(height, radius):
                rises, grows = uneven(turn % math.tau, height, radius)
                radius = radius + grows if radius else 0.0
                return 8 + math.cos(turn) * radius, height + rises, 8 + math.sin(turn) * radius

            face = lit(rgb("fbf0cf"), normal, (0.88, 0.80, 0.64))
            low = lit(rgb("eed9a8"), normal, (0.88, 0.80, 0.64))
            outline = [at(*p) for p in SHAPE] + [at(*p) for p in TOP[1:-1]]
            heights = [p[1] for p in outline]
            reach = [math.hypot(p[0] - 8, p[2] - 8) for p in outline]
            axis = at(*TOP[-1])[1]
            # Under the shoulder in level strips, and above it a fan along the hollow top.
            widest = len(SHAPE) - 3
            for i in range(len(SHAPE) - 1):
                points = [(8, heights[i], 8), outline[i], outline[i + 1], (8, heights[i + 1], 8)]
                if heights[i + 1] > axis:
                    points[3] = (8, axis, 8)
                if heights[i] > axis:
                    points[0] = (8, axis, 8)
                uvs = [(0, 16 - points[0][1]), (reach[i], 16 - heights[i]), (reach[i + 1], 16 - heights[i + 1]), (0, 16 - points[3][1])]
                tones = [mix(low, face, p[1] / 1.6)[:3] + (255,) for p in points]
                mesh.quad("#cut", points, uvs, tones, normal)
            rim = outline[len(SHAPE) - 1:]
            for a, b in zip(rim, rim[1:]):
                points = [(8, axis, 8), a, b, (8, axis, 8)]
                mesh.quad("#cut", points, [(math.hypot(p[0] - 8, p[2] - 8), 16 - p[1]) for p in points], [face] * 4, normal)
    mesh.save("item/tallow_cake" if item else f"block/tallow_cake_{pieces}")


def letters(colors, text):
    return from_letters(dict(zip("01234", colors)), text)


def main():
    save(raw_fat(), "block/raw_fat")
    save(grey(layered("wax", palette("000000 111111 222222 333333"), (10, 30, 38, 22), ((4, 4, 0.6), (4, 2, 0.4), (2, 2, 0.2))), 232, 255), "block/wax")
    save(grey(layered("fat liquid", palette("000000 111111 222222 333333 444444"), (10, 24, 34, 22, 10), ((8, 4, 0.7), (4, 2, 0.4))), 222, 255), "block/fat_liquid")
    save(grey(layered("tallow top", palette("000000 111111 222222 333333 444444"), (6, 22, 38, 24, 10), ((4, 4, 0.7), (2, 4, 0.4), (2, 2, 0.2))), 224, 255), "block/tallow")
    save(cake_side(), "block/tallow_side")
    save(grey(layered("tallow cut", palette("000000 111111 222222"), (14, 42, 44), ((8, 2, 0.7), (4, 1, 0.4))), 242, 255), "block/tallow_cut")
    save(letters(RAW, FAT_ICON), "item/fat")
    save(letters(CREAM, TALLOW_ICON), "item/tallow")
    save(letters(SCRAP, SCRAPS), "item/fat_scraps")
    save(letters(CRISP, SCRAPS), "item/cracklings")
    save(letters(WOOD, SPOON), "item/wooden_spoon")
    stages()
    for pieces in range(1, 9):
        cake(pieces)
    cake(8, item=True)


if __name__ == "__main__":
    main()
