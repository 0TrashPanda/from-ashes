"""Fat that melts in the cooking pot, the cake it sets into, and what belongs to it: textures and models.
Run from the project folder: python art/tallow.py

In the pot the look alone tells how far it is: heaped pale cubes, shiny soft lumps, gold with pale scraps, clear deep gold, and
a solid cream top.
"""
from generate_textures import from_letters, layered, palette, pot_content, save
from pottery_models import box
from pottery_models import save as save_model

RAW = palette("b79c6c d3bf8e e4d5a6 efe5c0 f8f2da")
CREAM = palette("cfc4a8 ded5bd e9e2ce f1ecdd f8f5ea")
GOLD = palette("a8701f bd8429 cf9835 deac47 efc86a")
DEEP_GOLD = palette("8f5a14 a56b1a b87c22 c98f30 e6b752")
WOOD = palette("4a3420 6e4f30 8d6a42 a98455 c39d6b")
CRISP = palette("4a2a16 7a4a24 a06a34 c08c4c dcb274")
# Rows of (left, top, width, depth) in the texture, as seen from above.
LUMPS = ((4, 4, 3, 2), (8, 4, 3, 3), (5, 7, 2, 2), (8, 8, 3, 2), (4, 10, 3, 2), (10, 10, 2, 2))
FLECKS = ((5, 5), (6, 5), (9, 4), (10, 7), (7, 8), (5, 10), (6, 10), (9, 11), (10, 11))
# Cubes of raw fat above the water: (x, z, size, height).
CUBES = ((4.2, 4.3, 2.4, 1.2), (6.9, 4.1, 2.2, 1.7), (9.4, 4.6, 2.4, 1.1), (4.4, 7.0, 2.3, 1.6), (7.0, 6.6, 2.6, 2.4), (9.8, 7.3, 2.1, 1.7),
         (4.1, 9.6, 2.2, 1.0), (6.6, 9.5, 2.4, 1.5), (9.3, 9.6, 2.4, 1.2))

TALLOW = """
        ................
        ................
        ................
        ................
        .......0000.....
        .....0044440....
        ...00444443310..
        ..0444444332210.
        .04444433322210.
        .03333332222110.
        .0222222221110..
        .022222221100...
        ..0111111100....
        ...0000000......
        ................
        ................"""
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


def lumps(image):
    """Soft, round and wet: a light on top and a shadow in the water."""
    for left, top, width, depth in LUMPS:
        for x in range(width):
            for y in range(depth):
                image.putpixel((left + x, top + y), RAW[4 if x == 0 and y == 0 else 1 if y == depth - 1 else 3])
    return image


def flecks(image):
    for i, pos in enumerate(FLECKS):
        image.putpixel(pos, palette("e9d3a0 d9b980")[i % 2])
    return image


def liquid(name, colors):
    return layered(name, colors, (10, 24, 38, 20, 8), ((8, 2, 0.6), (4, 1, 0.4)))


def letters(colors, text):
    return from_letters(dict(zip("01234", colors)), text)


def surface(name, texture):
    top = {"from": [4, 7.5, 4], "to": [12, 7.5, 12], "faces": {"up": {"uv": [4, 4, 12, 12], "texture": "#content"}}}
    save_model(f"block/pottery/{name}", [top], {"content": f"from-ashes:block/{texture}", "particle": f"from-ashes:block/{texture}"})
    return top


def cake(pieces):
    """Four slices of two pieces. Pieces go from the east side, the front one of a slice first."""
    whole, half = divmod(pieces, 2)
    boxes = []
    if whole:
        # The foot is a little narrower, like the pot.
        boxes += [box(4.5, 0, 4.5, 4 + 2 * whole - (0.5 if whole == 4 else 0), 1, 11.5, "#tallow"), box(4, 1, 4, 4 + 2 * whole, 5, 12, "#tallow")]
    if half:
        boxes.append(box(4 + 2 * whole, 0 if whole < 4 else 1, 4.5, 6 + 2 * whole, 5, 8, "#tallow"))
    save_model(f"block/tallow_cake_{pieces}", boxes, {"tallow": "from-ashes:block/tallow", "particle": "from-ashes:block/tallow"})


def main():
    save(layered("raw fat", RAW, (6, 18, 34, 28, 14), ((4, 2, 0.6), (2, 2, 0.4))), "block/raw_fat")
    save(layered("tallow", CREAM, (5, 18, 36, 28, 13), ((4, 4, 0.6), (4, 2, 0.4))), "block/tallow")
    save(lumps(pot_content("water")), "block/pot_soft_fat")
    save(flecks(liquid("golden fat", GOLD)), "block/pot_golden_fat")
    save(liquid("clear fat", DEEP_GOLD), "block/pot_clear_fat")
    outline = palette("6b6046")
    save(letters(outline + CREAM[1:], TALLOW), "item/tallow")
    save(letters(palette("7a5f3a") + RAW[:3] + RAW[4:], SCRAPS), "item/fat_scraps")
    save(letters(CRISP, SCRAPS), "item/cracklings")
    save(letters(WOOD, SPOON), "item/wooden_spoon")

    water = {"from": [4, 7.5, 4], "to": [12, 7.5, 12], "faces": {"up": {"uv": [4, 4, 12, 12], "texture": "#water"}}}
    cubes = [box(x, 7, z, round(x + size, 2), 7.5 + height, round(z + size, 2), "#fat") for x, z, size, height in CUBES]
    save_model("block/pottery/pot_fat", [water] + cubes, {"water": "from-ashes:block/pot_water", "fat": "from-ashes:block/raw_fat", "particle": "from-ashes:block/raw_fat"})
    for kind in ("soft_fat", "golden_fat", "clear_fat"):
        surface(f"pot_{kind}", f"pot_{kind}")
    surface("pot_tallow", "tallow")
    for pieces in range(1, 9):
        cake(pieces)


if __name__ == "__main__":
    main()
