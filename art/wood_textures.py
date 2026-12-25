"""Draws our own woods: bark, boards and everything made of them. Run from the project root: python art/wood_textures.py

A wood is one line in WOODS. The boards of all woods are cut the same way, so that they fit together with vanilla's; what
sets a wood apart is its colour, how its grain runs, and its bark. Bark and boards are quiet: neighbouring shades, no
single pixel that shouts, and both go on at the edges.
"""
import random

from PIL import Image

from generate_textures import TEXTURES, from_letters, palette, save

GUI = TEXTURES.parents[1] / "minecraft/textures/gui"
IRON = palette("2a211b 4a3a2e")
INK = palette("2a1f16 3d2d20")

# Boards and bark from dark to light, six and five shades; how the bark is broken up, how the grain runs, and the door.
WOODS = {
    "walnut": (palette("33221a 43301f 533c29 614831 6d5339 7a6044"), palette("37322c 4a443c 5d564c 716a5e 857d70"), "ridges", "plain", "panels"),
    "olive": (palette("6f5226 937136 b18d4a c4a35c d2b46f dfc584"), palette("4f4c42 676357 7f7b6c 979281 aea997"), "gnarled", "swirls", "boards"),
    "fruitwood": (palette("70452f 8c5c40 a57253 b58162 c18f6e cd9d7b"), palette("41362d 574a3e 6e5f50 857564 9c8b78"), "scales", "plain", "window"),
    "sweet_cherry": (palette("5b2a1c 743a27 8a4932 9b583d a96749 b67757"), palette("35261f 48362d 5c473c 725b4d 8c7463"), "bands", "plain", "panels"),
    "date_palm": (palette("5c4426 775a34 8f7043 a08152 ae9061 bb9f70"), palette("3b2c1c 54402a 6e573b 88704f a08865"), "palm", "fibres", "boards"),
    "pine": (palette("82562a a5733a c18f50 cf9f5e daae6c e6bf80"), palette("4a3226 684a3a 886250 a57c62 bc967a"), "plates", "knots", "boards"),
    "beech": (palette("8a6248 ab8262 c39a7a cfa787 dab495 e5c3a7"), palette("6d716c 838883 999d97 a9aea6 bcc0b8"), "smooth", "flecks", "panels"),
    "ash": (palette("8a7b5c aa9c78 c6b994 d3c7a3 ddd2b0 e8dfc1"), palette("55564a 6e6f60 878877 9d9e8c b3b4a2"), "ridges", "lines", "window"),
    "willow": (palette("615a45 7e7760 979076 a59e84 b3ac92 c2bba2"), palette("3c372d 524b3e 6a6252 817968 979080"), "ridges", "plain", "boards"),
    "lime": (palette("a89276 c6b294 dccaad e5d5ba ecdec6 f4ead6"), palette("4d4842 645e56 7c756b 91897e a69e92"), "ridges", "plain", "panels"),
    "maple": (palette("93704f b59069 cda980 d9b791 e3c4a1 edd5b6"), palette("565049 6d665e 867e74 9b9388 b1a99d"), "ridges", "swirls", "window"),
    "alder": (palette("7c371c 9c4e2b b7633a c37145 ce8053 da9165"), palette("2f2d28 45423b 5b574e 706c61 858074"), "gnarled", "plain", "boards"),
    "yew": (palette("4f1f14 72321f 91462c a0533a af6245 d39a63"), palette("3a211b 56342a 72473a 8c5d4c a47663"), "plates", "lines", "panels"),
    "holm_oak": (palette("4a3020 68472f 835d40 936c4c a17a58 b88f6a"), palette("33302c 4a4640 5f5a52 736d63 8a8377"), "scales", "flecks", "panels"),
    "laurel": (palette("5a5a34 7c7c4c 97965f a6a46c b3b07a c8c491"), palette("3b3f3a 515650 656b62 767c71 8b9184"), "smooth", "swirls", "window"),
    "ebony": (palette("120f0e 1c1816 28221e 322b26 3e352e 52463b"), palette("1b1918 292624 383431 484440 5b5650"), "plates", "lines", "panels"),
}

# Their logs are thinner than a block, so the bark of the ends lies further in.
SLIM = ("date_palm",)
ROPE = palette("5a4a2c 8a7448 b39a66")


def blank(width=16, height=16):
    return Image.new("RGBA", (width, height))


def streaks(rng, width, height, shades, weights, long, across=False):
    """Runs of one shade along the grain, that go on at the edges."""
    grid = [[0] * width for _ in range(height)]
    lines, length = (width, height) if across else (height, width)
    for line in range(lines):
        at, start = 0, rng.randrange(length)
        while at < length:
            run = min(length - at, rng.randint(*long))
            shade = rng.choices(shades, weights)[0]
            for step in range(run):
                along = (start + at + step) % length
                if across:
                    grid[along][line] = shade
                else:
                    grid[line][along] = shade
            at += run
    return grid


def paint(grid, colors):
    image = blank(len(grid[0]), len(grid))
    for y, row in enumerate(grid):
        for x, shade in enumerate(row):
            image.putpixel((x, y), colors[max(0, min(len(colors) - 1, shade))])
    return image


def grain(rng, grid, kind):
    """What sets the boards of some trees apart, on top of the streaks."""
    height, width = len(grid), len(grid[0])
    if kind == "swirls":
        # Dark lines that wander, as in olive wood.
        for start in range(1, height, 4):
            y = start
            for x in range(width):
                if rng.random() < 0.3:
                    y += rng.choice((-1, 1))
                if rng.random() < 0.75:
                    grid[y % height][x] = 2 if rng.random() < 0.6 else 1
    elif kind == "fibres":
        # A palm has bundles of fibre instead of rings.
        for _ in range(width * height // 14):
            x, y = rng.randrange(width), rng.randrange(height)
            for step in range(rng.randint(1, 3)):
                grid[y][(x + step) % width] = 1
    elif kind == "lines":
        # The year rings, long and dark.
        for y in range(1, height, 2):
            x = rng.randrange(width)
            for step in range(width * 5 // 8):
                grid[(y + (step > width // 3)) % height][(x + step) % width] = 2
    elif kind == "knots":
        for x, y in ((4, 1), (12, 9), (3, 13)):
            if y < height:
                for dx, dy, shade in ((-1, 0, 2), (0, 0, 0), (1, 0, 1), (0, -1, 2), (0, 1, 2), (2, 0, 2)):
                    grid[(y + dy) % height][(x + dx) % width] = shade
    elif kind == "flecks":
        for _ in range(width * height // 18):
            x, y = rng.randrange(width), rng.randrange(height)
            grid[y][x] = grid[y][(x + 1) % width] = 2


def boards(name, colors, kind, width=16, height=16, tall=4):
    """Boards that lie, each with a shadow under it and a joint somewhere."""
    rng = random.Random(name + "boards" + str(width))
    grid = streaks(rng, width, height, (3, 4, 5), (3, 4, 2), (2, 6))
    grain(rng, grid, kind)
    for y in range(height):
        if y % tall == tall - 1:
            for x in range(width):
                grid[y][x] = 1 if (x * 7 + y * 3) % 11 > 2 else 2
        elif y % tall == 0:
            for x in range(width):
                grid[y][x] = min(5, max(3, grid[y][x]) + (x * 5 + y) % 3 // 2)
    for board in range(height // tall):
        for joint in range((board % 2) * 8 + 3, width, 16):
            for y in range(tall - 1):
                grid[board * tall + y][joint] = 2 if y else 1
    return paint(grid, colors)


def stripped(name, colors, kind):
    rng = random.Random(name + "stripped")
    grid = streaks(rng, 16, 16, (2, 3, 4, 5), (1, 4, 5, 2), (4, 11), across=True)
    turned = [list(row) for row in zip(*grid)]
    grain(rng, turned, kind)
    return paint([list(row) for row in zip(*turned)], colors)


def bark(name, colors, kind):
    rng = random.Random(name + "bark")
    grid = [[2] * 16 for _ in range(16)]
    if kind == "ridges":
        # Long ridges with deep furrows between them, that split and meet.
        grid = streaks(rng, 16, 16, (2, 3, 4), (4, 4, 1), (4, 9), across=True)
        for start in range(0, 16, 4):
            x = start
            for y in range(16):
                if y % 4 == 3:
                    x = start + rng.choice((0, 1))
                grid[y][x % 16] = 0
                grid[y][(x + 1) % 16] = max(1, grid[y][(x + 1) % 16] - 1)
    elif kind == "gnarled":
        grid = streaks(rng, 16, 16, (1, 2, 3, 4), (2, 4, 4, 1), (2, 5), across=True)
        for cx, cy in ((4, 4), (12, 11)):
            for y in range(-3, 4):
                for x in range(-2, 3):
                    away = (x / 2.2) ** 2 + (y / 3.2) ** 2
                    if away <= 1:
                        grid[(cy + y) % 16][(cx + x) % 16] = 0 if away < 0.15 else 3 if away > 0.6 else 1
    elif kind in ("scales", "plates"):
        # Small plates that come loose, each with light on its upper edge. On a pine they are long.
        wide, tall, flat = (3, 4, 0.5) if kind == "scales" else (2.6, 6.5, 0.14)
        seeds = []
        while len(seeds) < (13 if kind == "scales" else 10):
            x, y = rng.randrange(16), rng.randrange(16)
            if all(min(abs(x - a), 16 - abs(x - a)) / wide + min(abs(y - b), 16 - abs(y - b)) / tall >= 1.1 for a, b, _ in seeds):
                seeds.append((x, y, rng.choice((2, 3, 3))))
        for y in range(16):
            for x in range(16):
                near = sorted((((x - a + 8) % 16 - 8) ** 2 + ((y - b + 8) % 16 - 8) ** 2 * flat, shade, (y - b + 8) % 16 - 8) for a, b, shade in seeds)
                gap = near[1][0] ** 0.5 - near[0][0] ** 0.5
                grid[y][x] = 0 if gap < 0.35 else 1 if gap < 0.9 else near[0][1] + (near[0][2] < -1)
    elif kind == "bands":
        # Smooth, with rows of pores across.
        grid = streaks(rng, 16, 16, (2, 3), (3, 2), (4, 9))
        for y, x, long in ((1, 2, 5), (3, 10, 4), (6, 5, 6), (9, 13, 5), (11, 3, 4), (14, 8, 6)):
            for step in range(long):
                grid[y][(x + step) % 16] = 4 if step not in (0, long - 1) else 3
                grid[(y + 1) % 16][(x + step) % 16] = 1
    elif kind == "smooth":
        grid = streaks(rng, 16, 16, (2, 3, 4), (2, 5, 1), (3, 8))
        for y, x, long in ((4, 3, 4), (12, 9, 5)):
            for step in range(long):
                grid[y][(x + step) % 16] = 1
    elif kind == "palm":
        # The stumps of old leaves, one row between the other.
        for y in range(16):
            for x in range(16):
                row = y // 4
                along = (x + row % 2 * 4) % 8 - 3.5
                deep = y % 4
                edge = abs(along) + deep * 0.8
                grid[y][x] = 0 if edge > 4.4 else 1 if edge > 3.5 else 4 if deep == 0 else 3 if along < 0 else 2
    return paint(grid, colors)


def rings(name, colors, edge, kind, slim=0):
    """The end of a log: rings that are not quite square, with bark around them."""
    rng = random.Random(name + "rings")
    image = blank()
    for y in range(16):
        for x in range(16):
            dx, dy = abs(x - 7.5), abs(y - 7.5)
            away = max(dx, dy) * 0.75 + (dx + dy) * 0.17
            shade = (2 if int(away * 1.05) % 2 else 4) + (rng.random() < 0.2)
            if kind == "fibres":
                shade = 1 if rng.random() < 0.3 else 3 + (rng.random() < 0.4)
            image.putpixel((x, y), colors[shade])
    for step in range(slim, 16 - slim):
        for x, y in ((step, slim), (step, 15 - slim), (slim, step), (15 - slim, step)):
            image.putpixel((x, y), edge[(step * 5 + x + y) % 3 + 1])
    if kind != "fibres":
        for x, y in ((7, 7), (8, 8)):
            image.putpixel((x, y), colors[1])
    return image


def frame(image, box, light, dark):
    x0, y0, x1, y1 = box
    for x in range(x0, x1 + 1):
        image.putpixel((x, y0), light)
        image.putpixel((x, y1), dark)
    for y in range(y0, y1 + 1):
        image.putpixel((x0, y), light)
        image.putpixel((x1, y), dark)


def upright(name, colors, kind, width, height, wide=4):
    """Boards that stand, for doors."""
    return boards(name + "door", colors, kind, height, width, wide).transpose(Image.Transpose.ROTATE_90)


def door(name, colors, kind, style):
    image = upright(name, colors, kind, 16, 32)
    clear = (0, 0, 0, 0)
    if style == "boards":
        for top in (3, 15, 26):
            for y in range(3):
                for x in range(1, 15):
                    image.putpixel((x, top + y), colors[5 - y * 2] if y < 2 else colors[1])
    else:
        openings = [(3, 3, 12, 12)] if style == "window" else [(3, 3, 6, 8), (9, 3, 12, 8)]
        panels = [(3, 18, 12, 28)] if style == "window" else [(3, 12, 6, 28), (9, 12, 12, 28)]
        for x0, y0, x1, y1 in openings:
            for y in range(y0, y1 + 1):
                for x in range(x0, x1 + 1):
                    bar = style == "window" and (x in (7, 8) or y in (7, 8))
                    image.putpixel((x, y), colors[3 if x == 7 or y == 7 else 2] if bar else clear)
            frame(image, (x0 - 1, y0 - 1, x1 + 1, y1 + 1), colors[1], colors[4])
        for x0, y0, x1, y1 in panels:
            for y in range(y0, y1 + 1):
                for x in range(x0, x1 + 1):
                    image.putpixel((x, y), colors[3 + (x * 3 + y // 3) % 2])
            frame(image, (x0, y0, x1, y1), colors[1], colors[5])
    frame(image, (0, 0, 15, 31), colors[4], colors[1])
    for y in (4, 5, 27, 28):
        image.putpixel((0, y), IRON[y % 2])
    for y in (16, 17):
        image.putpixel((13, y), IRON[y % 2])
    small = blank()
    for y in range(14):
        for x in range(8):
            small.putpixel((x + 4, y + 1), image.getpixel((x * 2 + 1 if x < 7 else 15, min(31, y * 32 // 14 + 1))))
    frame(small, (4, 1, 11, 14), colors[3], colors[0])
    return image.crop((0, 0, 16, 16)), image.crop((0, 16, 16, 32)), small


def trapdoor(name, colors, kind, style):
    image = boards(name + "trapdoor", colors, kind)
    if style == "boards":
        for x in (3, 4, 11, 12):
            for y in range(1, 15):
                image.putpixel((x, y), colors[4 if x in (3, 11) else 2])
    else:
        for x0 in (3, 9):
            for y0 in (3, 9):
                for y in range(4):
                    for x in range(4):
                        image.putpixel((x0 + x, y0 + y), (0, 0, 0, 0))
                frame(image, (x0 - 1, y0 - 1, x0 + 4, y0 + 4), colors[1], colors[4])
    frame(image, (0, 0, 15, 15), colors[4], colors[1])
    return image


def sheet(source, width, height):
    """Something of 16 by 16 again and again."""
    image = blank(width, height)
    for y in range(0, height, 16):
        for x in range(0, width, 16):
            image.paste(source, (x, y))
    return image


def sign(name, colors, trunk, kind):
    image = boards(name + "sign", colors, kind, 32, 32)
    # The post has bark on it.
    image.paste(sheet(trunk, 16, 32).crop((0, 0, 4, 32)), (28, 0))
    large = blank(24, 26)
    large.paste(boards(name + "gui", colors, kind, 32, 16).crop((0, 0, 24, 12)), (0, 0))
    large.paste(trunk.crop((2, 0, 4, 14)), (11, 12))
    small = blank()
    small.paste(boards(name + "small", colors, kind).crop((0, 0, 14, 9)), (1, 1))
    frame(small, (1, 1, 14, 9), colors[5], colors[1])
    for y, words in ((3, (3, 4, 6, 7, 8, 10, 11, 12)), (6, (3, 4, 5, 7, 8, 10, 12))):
        for x in words:
            small.putpixel((x, y), INK[x % 2])
            if x % 3:
                small.putpixel((x, y + 1), INK[0])
    small.paste(trunk.crop((2, 0, 4, 5)), (7, 10))
    return image, large, small


def rope(image, points):
    for step, (x, y) in enumerate(points):
        image.putpixel((x, y), ROPE[2 - step % 2])
        image.putpixel((x + 1, y), ROPE[step % 2])


def hanging_sign(name, colors, wood, kind):
    """It hangs on ropes, not on chains: the recipe asks for them."""
    image = sheet(wood, 32, 32)
    for y in range(14):
        for x in range(20, 32):
            image.putpixel((x, y), (0, 0, 0, 0))
    image.paste(boards(name + "beam", colors, kind, 32, 16).crop((0, 0, 20, 14)), (0, 0))
    frame(image, (2, 16, 15, 25), colors[5], colors[1])
    frame(image, (18, 16, 31, 25), colors[5], colors[1])
    # From one point above to both corners, and the two ends that hang down straight.
    rope(image, [(25 - step, step) for step in range(6)])
    rope(image, [(25 + step, step) for step in range(6)])
    rope(image, [(23, y) for y in range(7, 13)])
    rope(image, [(29, y) for y in range(8, 12)])
    large = blank()
    large.paste(wood.crop((1, 0, 15, 10)), (1, 6))
    frame(large, (1, 6, 14, 15), colors[5], colors[1])
    small = blank()
    small.paste(wood.crop((0, 0, 14, 2)), (1, 1))
    small.paste(wood.crop((0, 0, 12, 9)), (2, 6))
    frame(small, (2, 6, 13, 14), colors[5], colors[1])
    for x in (3, 11):
        rope(large, [(x, y) for y in range(6)])
        rope(small, [(x, y) for y in range(3, 6)])
    for y, words in ((8, (4, 5, 7, 8, 9, 11)), (11, (4, 6, 7, 9, 10, 11))):
        for x in words:
            small.putpixel((x, y), INK[x % 2])
    return image, large, small


def shelf(name, colors, wood):
    """Front, back and the insides, where vanilla's model looks for them."""
    image = sheet(wood, 32, 32)
    for x0 in (0, 16):
        for y in (0, 3, 12, 15):
            for x in range(16):
                image.putpixel((x0 + x, y), colors[5 if y in (0, 12) else 1])
    for x in range(32):
        for y in range(16, 32):
            image.putpixel((x, y), colors[1 + ((x + y // 2) % 5 == 0)])
        image.putpixel((x, 16), colors[0])
        image.putpixel((x, 24), colors[0])
        for y in (23, 31):
            image.putpixel((x, y), colors[4])
    for x in range(1, 15):
        for y in range(4, 12):
            hole = x % 5 != 0
            image.putpixel((x, y), colors[1 if hole else 4])
    for x in (0, 15):
        for y in range(4, 12):
            image.putpixel((x, y), colors[3])
    return image


BOAT = """
    ................
    ....oo..........
    ...oeeo.........
    ..odcceoo.......
    .oeabbcceoo.....
    .oebaabbcceo....
    .odebaabbbdo....
    .oddeebaabeo.oo.
    ..odddeebeco.oeo
    ..oodddddeeoooeo
    ...oodddddddoeo.
    .....oodddddoo..
    .......oodoo....
    .........o......
    ................
    ................"""


def boat_item(colors, chest):
    image = from_letters({"o": colors[0], "a": colors[1], "b": colors[1], "c": colors[2], "d": colors[3], "e": colors[5]}, BOAT)
    if chest:
        for y in range(2, 9):
            for x in range(4, 10):
                edge = x in (4, 9) or y in (2, 8)
                image.putpixel((x, y), INK[0] if edge else colors[4 if y < 5 else 3])
        for x in range(4, 10):
            image.putpixel((x, 5), INK[1])
        image.putpixel((7, 5), palette("b9b3a4")[0])
    return image


def boat(name, colors, kind, chest):
    """The sheet of a boat is boards wherever the model looks, and below it the chest."""
    image = blank(128, 128 if chest else 64)
    image.paste(boards(name + "boat", colors, kind, 128, 64), (0, 0))
    if chest:
        dark = [colors[0]] + list(colors[:5])
        image.paste(boards(name + "chest", dark, kind, 64, 64), (0, 59))
        for x0, x1 in ((0, 11), (12, 23), (24, 35), (36, 47)):
            frame(image, (x0, 71, x1, 74), dark[0], dark[0])
            frame(image, (x0, 88, x1, 95), dark[0], dark[0])
        for y in range(59, 64):
            for x in range(6):
                image.putpixel((x, y), palette("b9b3a4")[0])
    return image


def main():
    for name, (colors, skin, broken, kind, style) in WOODS.items():
        trunk = bark(name, skin, broken)
        save(trunk, f"block/{name}_log")
        slim = 3 if name in SLIM else 0
        save(rings(name, colors, skin, kind, slim), f"block/{name}_log_top")
        bare = stripped(name, colors, kind)
        save(bare, f"block/stripped_{name}_log")
        save(rings(name, colors, [colors[1]] * 2 + [colors[2]] * 3, kind, slim), f"block/stripped_{name}_log_top")
        save(boards(name, colors, kind), f"block/{name}_planks")
        for image, part in zip(door(name, colors, kind, style), ("block/{}_door_top", "block/{}_door_bottom", "item/{}_door")):
            save(image, part.format(name))
        save(trapdoor(name, colors, kind, style), f"block/{name}_trapdoor")
        flat, large, small = sign(name, colors, trunk, kind)
        save(flat, f"block/{name}_sign")
        save(small, f"item/{name}_sign")
        hanging, large_hanging, small_hanging = hanging_sign(name, colors, bare, kind)
        save(hanging, f"block/{name}_hanging_sign")
        save(small_hanging, f"item/{name}_hanging_sign")
        for folder, image in (("signs", large), ("hanging_signs", large_hanging)):
            (GUI / folder).mkdir(parents=True, exist_ok=True)
            image.save(GUI / folder / f"from_ashes_{name}.png")
        save(shelf(name, colors, bare), f"block/{name}_shelf")
        for chest in (False, True):
            save(boat(name, colors, kind, chest), f"entity/{'chest_boat' if chest else 'boat'}/{name}")
            save(boat_item(colors, chest), f"item/{name}_{'chest_boat' if chest else 'boat'}")


if __name__ == "__main__":
    main()
