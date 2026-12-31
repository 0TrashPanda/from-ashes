"""Draws the plants of the `plants` module. Run from the project root: python art/plant_textures.py

The rules are those of generate_textures.py. A herb is put together from stalks, leaves along them and a stamp on top, so
that all of them have the same hand. Fruit on a tree is a thin layer over the leaves, which take their colour from the biome.
"""
import math
import random

from PIL import Image

from generate_textures import from_letters, palette, save, water_bowl

GREEN = palette("2b4522 3a5c2a 4c7636 659247 84ad5e")
COOL = palette("26453a 33604a 45785a 5f946f 82b18a")
LEAF = palette("29482a 376032 4a783e 62914e 82ac66")
OLIVE = palette("3d4524 55602f 6f7a3e 8b9552 a9b06d")
DRY = palette("4d3f28 6b5a38 877349 a28d5f bba87a")
WOODY = palette("3a2c1f 54402c 6d553b 856b4c a08663")

CLUSTER = """
    .yzy.
    yzyzx
    .xyx."""
STAR = """
    .y.
    yzy
    .x."""
SPIKE = """
    y
    zy
    yx
    zy
    yx"""

STARS = """
    x.y.x
    .yzy.
    x.y.x"""
FLAT = """
    .xyyyyx.
    yzyzzyzy
    ..xyyx.."""
TASSEL = """
    x.x
    yxy
    y.y"""
TALL_SPIKE = """
    y.
    yz
    xy
    zy
    yx
    zy
    yx
    xy"""

# What hangs in a tree.
ROUND = """
    .yy.
    yzyy
    yyyx
    .xx."""
SMALL = """
    zy
    yx"""
BLOSSOM = """
    .y.
    yzy
    .y."""
CATKIN = """
    z
    y
    z
    x"""
NUTS = """
    .wzw
    zyzy
    yxyx"""

PEAR = """
    .wv.
    .zy.
    .zy.
    zyyx
    zyyx
    .xx."""
CHERRIES = """
    ..v..
    .v.v.
    .v.v.
    zy.zy
    yx.yx"""
PLUM = """
    .yy.
    yzyx
    yzyx
    yyxx
    .xx."""
WALNUT = """
    .yy.
    yzyx
    yywx
    .xx."""
ACORNS = """
    .ww.
    wwww
    yzyx
    yyyx
    .yx."""
FIG = """
    ..w.
    .yy.
    yzyy
    yzyx
    yyyx
    .xx."""
DATES = """
    ..w..
    .wvw.
    yzwyz
    zxyzx
    yzxyz
    .xyx.
    ..z.."""
SPRAY = """
    ..x..
    .yzy.
    yzyzy
    z.z.z"""


def blank():
    return Image.new("RGBA", (16, 16))


def dot(image, x, y, color):
    if 0 <= x < 16 and 0 <= y < 16:
        image.putpixel((x, y), color)


def stamp(image, x, y, colors, text):
    """Puts a small drawing with its bottom middle at a point."""
    rows = text.split()
    for row, line in enumerate(rows):
        for column, char in enumerate(line):
            if char != ".":
                dot(image, x - len(line) // 2 + column, y - len(rows) + 1 + row, colors["xyzwv".index(char)])


def herb(seed, colors, stalks, leaves=2, every=2, up=False, top=None, stalk=None, bare=0):
    """`stalks` are (x, height, lean). `leaves` is how far they stick out, `bare` how much of the stalk has none."""
    rng = random.Random(seed)
    image = blank()
    stalk = stalk or colors
    tips = []
    for x, height, lean in stalks:
        # Neighbours do not have their leaves at the same height.
        turn = rng.randrange(every)
        for step in range(height):
            at = x + round(lean * step / max(1, height - 1))
            y = 15 - step
            if leaves and step >= bare and (step + turn) % every == every - 1 and step < height - 1:
                size = max(1, leaves - (step > height * 0.7))
                for side in (-1, 1):
                    for out in range(1, size + 1):
                        rise = (out if up else out // 2 - 1) if size > 1 else 0
                        dot(image, at + side * out, y - rise, colors[min(4, (3 if side < 0 else 2) + (out == size) * rng.choice((0, 1)))])
                        if size > 2 and out == 2:
                            dot(image, at + side * out, y - rise + 1, colors[1])
            dot(image, at, y, stalk[1 if step < height * 0.4 else 2])
        tips.append((x + lean, 15 - height))
    for x, y in tips:
        if top:
            stamp(image, x, y, *top)
    return image


def rosette(colors, blades, rib=None, wide=1):
    """Leaves that all come from the root. A blade is (tip x, tip y)."""
    image = blank()
    for tip_x, tip_y in blades:
        steps = 15 - tip_y
        for step in range(steps + 1):
            part = step / max(1, steps)
            x = round(7.5 + (tip_x - 7.5) * part ** 1.3)
            y = 15 - step
            broad = wide if 0.25 < part < 0.85 else 0
            for side in range(-broad, broad + 1):
                dot(image, x + side, y, colors[3 if side < 0 else 1 if side > 0 else 2])
            dot(image, x, y, (rib or colors)[2 if not rib else min(2, len(rib) - 1)] if part < 0.8 else colors[3])
    return image


def shrub(seed, leaf, twig=WOODY, berries=None, count=0, height=13, full=0.75, size=1):
    """A low woody bush: twigs, a cloud of leaves in clumps, and what hangs in it."""
    rng = random.Random(seed)
    image = blank()
    for x, lean, tall in ((5, -3, height - 3), (8, 0, height - 1), (10, 3, height - 3), (7, -1, height - 5)):
        for step in range(tall):
            dot(image, x + round(lean * step / tall), 15 - step, twig[1 + (step > tall // 2)])
    if leaf:
        for cell_y in range(16 - height, 14, 2):
            half = 7 - abs(cell_y - (16 - height * 0.55)) * 0.45
            for cell_x in range(0, 16, 2):
                if abs(cell_x + 0.5 - 7.5) <= half and rng.random() < full:
                    shade = rng.choice((1, 2, 2, 3))
                    for dx, dy, change in ((0, 0, 1), (1, 0, 0), (0, 1, 0), (1, 1, -1)):
                        if rng.random() < 0.9:
                            dot(image, cell_x + dx, cell_y + dy, leaf[max(0, min(4, shade + change))])
    spots = []
    for _ in range(400):
        if len(spots) == count:
            break
        x, y = rng.randrange(2, 13), rng.randrange(17 - height, 13)
        if all(abs(x - a) + abs(y - b) > size + 2 for a, b in spots) and abs(x - 7.5) <= 7 - abs(y - (16 - height * 0.55)) * 0.45:
            spots.append((x, y))
    for x, y in spots:
        if size == 1:
            dot(image, x, y, berries[2])
            dot(image, x + 1, y, berries[1])
            dot(image, x, y + 1, berries[1])
            dot(image, x + 1, y + 1, berries[0])
        else:
            stamp(image, x, y + 1, berries, STAR)
    return image


def merge(under, over):
    image = under.copy()
    image.alpha_composite(over)
    return image


def tea(colors):
    """The bowl of needle tea, with something else floating in it."""
    image = water_bowl("tea")
    for x, y, color in ((6, 7, 1), (7, 7, 2), (9, 6, 1), (10, 7, 0), (9, 8, 1)):
        image.putpixel((x, y), colors[color])
    return image


NETTLE_TOPS = """
    ................
    ......44........
    .....4334..44...
    ....433233.434..
    ..4.4323233433..
    .434.32123323...
    .43343221322....
    ..33233213244...
    ...322321233434.
    ....32232323234.
    .....321212232..
    ......3211232...
    .......1212.....
    ........11......
    ........01......
    ................"""
GARLIC_LEAVES = """
    ................
    ...........44...
    ..........4332..
    ....44...43321..
    ...4332.433221..
    ...43321433211..
    ...4332143321...
    ....43314321....
    ....4321321.....
    .....432321.....
    .....43221......
    ......3221......
    ......w22.......
    ......ww........
    .....vw.........
    ................"""
YARROW_FLOWERS = """
    ................
    .....xyyx.......
    ...xyzzyzyx.....
    ..yzyzzyzzyyx...
    ..xyzyzyzyzyx...
    ...xxyxxyxyx....
    ....1.12.1......
    .....1.1.1......
    ..3...121...3...
    .3232..1..2323..
    ..3232.1.2323...
    ....22212222....
    ..3.32.1.32.....
    ...3232123......
    .......1........
    .......0........"""
ROSE_HIPS = """
    ................
    .......1........
    ......1.1.......
    .....1...1......
    ....1....1......
    ...cdc...cdc....
    ..cefdb.cefdb...
    ..cfedbacfedba..
    ..bdddcabdddca..
    ..abcca.abcca...
    ...a0a..1a0a....
    ....cdc.1.......
    ...cefdb........
    ...bddcb........
    ....bca.........
    .....0.........."""
ACORN = """
    ................
    ..........1.....
    .........1......
    .....22331......
    ....2343432.....
    ...234343432....
    ...123232321....
    ...0111111110...
    ....cdeddcb.....
    ....cededcb.....
    ....cdeddcb.....
    ....bcdddca.....
    .....bcdca......
    ......bca.......
    .......a........
    ................"""
WILLOW_BARK = """
    ................
    ...........44...
    ....33....4321..
    ...3442..44321..
    ...34421.43210..
    ....3442443210..
    ....034443210...
    .....0344210....
    ......434421....
    .....4321344....
    ....43210.344...
    ...443210.0344..
    ...43210...0342.
    ..443210....021.
    ..32210.........
    ................"""


WOAD_LEAVES = """
    ................
    ..........444...
    .........43332..
    ...44...4332321.
    ..4332..4323321.
    .43323.43233210.
    .4323214323221..
    .4332314233210..
    ..433243223210..
    ..43234232210...
    ...4334323210...
    ....433232210...
    .....43w2210....
    ......4w210.....
    ......vw10......
    .......v........"""
WELD_STALKS = """
    ..z......z......
    .yzy..z..zy.....
    ..zx.yzy.yz..z..
    ..yz..zx.zy.yzy.
    ..zy..yz.yx..zx.
    ..yx..zy.z...yz.
    ..2x..yx2z..2zy.
    ..22..2x32.32yx.
    ...2..23.3222x..
    ...23.22.222.2..
    ....2322222.....
    .....00000......
    .....2211.......
    .....2211.......
    ....22.11.......
    ....2...1......."""
MADDER_ROOTS = """
    ................
    ......2..3......
    ...23.32.2.3....
    ....23232332....
    .....bdddcb.....
    ...bbcdcddcbb...
    ..bdcbcbcdbcdb..
    .bdb..bcbdb.bcb.
    .cb..bdb.bcb.bdb
    bcb..bcb..bdb.bc
    bb..bdb...bcb.bb
    b...bcb....bdb.b
    ....bb.....bcb..
    ...bb.......bb..
    ...b.........bb.
    ..............b."""


def hanging(seed, colors, text, count, apart):
    """What a tree bears, as a layer over its leaves. Several colours means that they alternate."""
    rng = random.Random(seed)
    image = blank()
    rows = text.split()
    wide, tall = len(rows[0]), len(rows)
    spots = []
    for _ in range(3000):
        if len(spots) == count:
            break
        x, y = rng.randrange(0, 17 - wide), rng.randrange(0, 17 - tall)
        if all(max(abs(x - a), abs(y - b)) >= apart for a, b in spots):
            spots.append((x, y))
    for number, (x, y) in enumerate(spots):
        stamp(image, x + wide // 2, y + tall - 1, colors[number % len(colors)], text)
    return image


def young_tree(seed, leaf, wood=WOODY, wide=5.5):
    """A thin stem with a small crown."""
    rng = random.Random(seed)
    image = blank()
    for y in range(5, 16):
        dot(image, 7, y, wood[2])
        dot(image, 8, y, wood[1])
    for x, y in ((6, 9), (5, 8), (9, 10), (10, 9), (11, 8)):
        dot(image, x, y, wood[2])
    for cell_y in range(0, 11, 2):
        for cell_x in range(0, 16, 2):
            if ((cell_x - 7) / wide) ** 2 + ((cell_y - 5) / 5.5) ** 2 <= 1 and rng.random() < 0.8:
                shade = rng.choice((1, 2, 2, 3))
                for dx, dy, change in ((0, 0, 1), (1, 0, 0), (0, 1, 0), (1, 1, -1)):
                    if rng.random() < 0.9:
                        dot(image, cell_x + dx, cell_y + dy, leaf[max(0, min(4, shade + change))])
    return image


def fruit_tree(name, leaves, blossom, unripe, fruit):
    """Each of the three is (colours, stamp, how many, how far apart)."""
    save(young_tree(name, leaves), f"block/{name}_sapling")
    for stage, layer in (("blossom", blossom), ("unripe", unripe), ("fruit", fruit)):
        save(hanging(name + stage, *layer), f"block/{name}_{stage}")


HAZELNUTS = """
    ................
    ................
    ......33........
    .....3423..33...
    ....342333342...
    ...23432343233..
    ...2323323232...
    ..bcddc22bcddc..
    ..cdeedcbcdeedc.
    ..cdeddcbcdeddc.
    ..bcddcbbcdddcb.
    ..bcddcb.bcdcb..
    ...bccb...bcb...
    ....bb.....b....
    ................
    ................"""


def seeds(seed, colors, count=11, long=2):
    """A handful of seeds, lying every way."""
    rng = random.Random(seed)
    image = blank()
    spots = []
    for _ in range(600):
        if len(spots) == count:
            break
        x, y = rng.randrange(2, 13), rng.randrange(3, 13)
        if all(abs(x - a) + abs(y - b) >= long + 2 for a, b in spots) and (x - 7) ** 2 + (y - 8) ** 2 <= 34:
            spots.append((x, y))
    for x, y in spots:
        dx, dy = rng.choice(((1, 0), (0, 1), (1, 1), (1, -1)))
        for step in range(long):
            dot(image, x + dx * step, y + dy * step + 1, colors[0])
        for step in range(long):
            dot(image, x + dx * step, y + dy * step, colors[2 if step == 0 else 1])
    return image


def foliage(seed, colors, shape, count):
    """Leaves with their own shape and colour, for a tree that is green all year. `shape` is a list of ways a leaf can lie."""
    rng = random.Random(seed)
    image = blank()
    for number in range(count):
        x, y, lie = rng.randrange(16), rng.randrange(16), rng.choice(shape)
        # The first ones are in the shade of the others.
        shade = min(3, 1 + number * 3 // count)
        for step, (dx, dy) in enumerate(lie):
            image.putpixel(((x + dx) % 16, (y + dy) % 16), colors[min(4, shade + (step == 0))])
    return image


def lie(*points):
    return list(points)


def forest():
    """The game colours these leaves by the season, so they are grey here. What sets them apart is their shape."""
    grey = palette("565656 747474 929292 b0b0b0 cccccc")
    down = lie((0, 0), (0, 1), (0, 2), (0, 3)), lie((0, 0), (0, 1), (1, 2), (1, 3)), lie((0, 0), (0, 1), (-1, 2), (-1, 3))
    oval = lie((0, 0), (1, 0), (0, 1), (1, 1), (2, 1)), lie((0, 0), (0, 1), (1, 1), (1, 2), (0, 2)), lie((1, 0), (0, 1), (1, 1), (0, 2))
    pairs = lie((0, 0), (1, 1), (2, 0), (3, 1), (4, 0)), lie((0, 0), (1, 1), (0, 2), (1, 3), (0, 4))
    heart = lie((0, 0), (2, 0), (0, 1), (1, 1), (2, 1), (1, 2)), lie((0, 0), (0, 2), (1, 0), (1, 1), (1, 2), (2, 1))
    star = lie((1, 0), (0, 1), (1, 1), (2, 1), (0, 3), (1, 2), (2, 3)), lie((0, 0), (2, 0), (1, 1), (0, 2), (2, 2), (1, 2))
    disc = lie((0, 0), (1, 0), (0, 1), (1, 1)), lie((0, 0), (1, 0), (2, 0), (0, 1), (1, 1), (2, 1), (1, 2))
    needles = lie((0, 0), (1, 1), (2, 2)), lie((0, 0), (-1, 1), (-2, 2)), lie((0, 0), (0, 1), (0, 2)), lie((0, 0), (1, 0), (2, 0))
    comb = lie((0, 0), (1, 0), (2, 0), (3, 0)), lie((0, 0), (1, 1), (2, 1), (3, 2))
    for name, shape, count, colors, wide in (
        ("pine", needles, 95, "2c4a2e 41633d 5a7f52 759a68 93b483", 3.5),
        ("beech", oval, 58, "33571f 4a7530 639345 7fae5c 9cc678", 5.5),
        ("ash", pairs, 46, "4a6a2c 65883e 82a656 9dbf6e b8d58a", 4.5),
        ("willow", down, 60, "5c6c40 788a56 95a86f b0c189 c9d6a4", 5.0),
        ("lime", heart, 42, "456f26 5e8f36 7bae4b 97c665 b3da84", 5.0),
        ("maple", star, 40, "2f5a24 447a34 5f9a4a 7ab465 97cb82", 5.5),
        ("alder", disc, 52, "24472a 38633a 50804e 6b9a66 88b281", 4.0),
        ("ebony", oval, 64, "142a18 20401f 30592a 457339 639250", 4.5),
        ("yew", comb, 72, "1c3320 2c4a2c 3f623c 557a4f 6f9266", 5.0),
    ):
        save(foliage(name, grey, shape, count), f"block/{name}_leaves")
        save(young_tree(name, palette(colors), wide=wide), f"block/{name}_sapling")


def ball(image, x, y, wide, tall, colors):
    """A round fruit with the light from the top left. It stands on its middle."""
    for py in range(16):
        for px in range(16):
            dx, dy = (px - x) / wide, (py - y) / tall
            away = dx * dx + dy * dy
            if away <= 1:
                light = 0.55 - 0.45 * (dx + dy) - 0.35 * away
                dot(image, px, py, colors[0] if away > 0.72 and dx + dy > 0.2 else colors[max(1, min(4, int(1 + light * 3.4)))])


def stalk(image, points, color):
    for x, y in points:
        dot(image, x, y, color)


def leaf(image, x, y, colors, side=1):
    """A small leaf that points away from the stalk."""
    for dx, dy, color in ((0, 0, 1), (1, 0, 2), (1, -1, 3), (2, -1, 3), (2, 0, 1), (3, -1, 2), (3, -2, 3), (4, -2, 2)):
        dot(image, x + side * dx, y + dy, colors[color])


def bowl_of(colors):
    """A bowl with something that is not water: the same surface in another colour."""
    image, empty = water_bowl("clean"), water_bowl("empty")
    surface = [(x, y) for x in range(16) for y in range(16) if image.getpixel((x, y)) != empty.getpixel((x, y))]
    shades = sorted({image.getpixel(at) for at in surface}, key=lambda color: sum(color[:3]))
    for at in surface:
        image.putpixel(at, colors[shades.index(image.getpixel(at)) * len(colors) // len(shades)])
    return image


def fruit_items():
    image = blank()
    pear = palette("5f5a1c 8d8a2e b5b03f d3cb5c ebe48f")
    ball(image, 7.5, 5.5, 2.6, 3.2, pear)
    ball(image, 7.5, 10, 4.6, 4.4, pear)
    stalk(image, ((7, 2), (8, 1), (8, 0)), WOODY[1])
    leaf(image, 9, 2, GREEN)
    save(image, "item/pear")

    image = blank()
    cherry = palette("4a0c12 7e1420 ae1f2c d4404a f09a92")
    stalk(image, ((9, 1), (8, 2), (7, 3), (6, 4), (5, 5), (5, 6), (10, 2), (10, 3), (11, 4), (11, 5), (11, 6), (11, 7)), GREEN[1])
    leaf(image, 9, 1, GREEN, -1)
    ball(image, 4.5, 9.5, 3.1, 3.1, cherry)
    ball(image, 11, 11, 3.1, 3.1, cherry)
    save(image, "item/cherries")

    image = blank()
    plum = palette("241433 3f2356 5e3a78 84609c b79cc4")
    ball(image, 7.5, 9, 4.8, 5.4, plum)
    stalk(image, ((9, 5), (9, 6), (9, 7), (10, 8), (10, 9), (10, 10), (9, 11)), plum[1])
    stalk(image, ((8, 3), (8, 2), (9, 1)), WOODY[1])
    leaf(image, 9, 3, GREEN)
    save(image, "item/plum")

    image = blank()
    nut = palette("4a3018 6f4a26 98693a bd9057 dcb983")
    for x, y in ((5, 6), (11, 7.5), (7, 11)):
        ball(image, x, y, 3.3, 3.1, nut)
        for step in (-2, -1, 0, 1, 2):
            dot(image, round(x) + (step % 2), round(y) + step, nut[1])
    save(image, "item/walnuts")

    image = blank()
    hull = palette("241a10 3b2b18 564223 6f6a34 8f9147")
    for x, y, wide in ((5, 7, 3.6), (10.5, 10, 3.8)):
        ball(image, x, y, wide, 3.4, hull)
        ball(image, x + 0.6, y - 0.6, wide * 0.55, 1.7, palette("1a120a 241a10 2f2214 3b2b18 4a381f"))
    ball(image, 11, 4.5, 2.4, 1.9, hull)
    save(image, "item/walnut_hulls")

    image = blank()
    fig = palette("2b1626 4a2640 6b3b57 8f5c74 c094a0")
    ball(image, 7.5, 10, 4.9, 4.2, fig)
    ball(image, 7.5, 6.5, 2.6, 3.0, fig)
    stalk(image, ((7, 3), (8, 3), (8, 2), (8, 1)), GREEN[2])
    stalk(image, ((5, 9), (5, 10), (6, 12), (9, 8), (10, 10), (9, 12)), fig[1])
    save(image, "item/fig")

    image = blank()
    olive = palette("33381a 525a28 747d38 98a050 c3c885")
    dark = palette("1d1622 32263a 4c3b54 6d5a74 9f90a4")
    for step in range(12):
        dot(image, 2 + step, 12 - round(step * 0.8), WOODY[2])
    leaves = palette("4a5a42 65775a 869878 a8b89a c4d0b6")
    leaf(image, 4, 8, leaves)
    leaf(image, 9, 11, leaves)
    leaf(image, 8, 3, leaves)
    for x, y, colors in ((4, 12.5, olive), (8.5, 11, dark), (12, 7.5, olive)):
        ball(image, x, y, 2.2, 2.5, colors)
    save(image, "item/olives")

    image = blank()
    salt = palette("c9c6bd e6e4dd fbfaf6")
    for x, y, colors in ((4.5, 6, olive), (10.5, 5, dark), (7.5, 9, olive), (3.5, 11, dark), (12, 10.5, olive)):
        ball(image, x, y, 2.4, 2.2, colors)
        dot(image, round(x), round(y) - 1, salt[2])
        dot(image, round(x) + 1, round(y) + 1, salt[1])
    for x, y in ((7, 4), (1, 8), (14, 7), (6, 13), (9, 13), (11, 14), (4, 14)):
        dot(image, x, y, salt[1])
    save(image, "item/salted_olives")
    save(bowl_of(palette("7d7a20 a9a22e cfc548 ece58c")), "item/oil")

    image = blank()
    date = palette("3d1c0c 6a3214 93501f ba7534 e0ab68")
    stalk(image, ((8, 0), (8, 1), (7, 2), (8, 2), (9, 2), (6, 3), (10, 3), (8, 3), (5, 4), (11, 4), (8, 4)), palette("c9a04a")[0])
    for x, y in ((4.5, 7), (11.5, 7), (8, 7), (6, 10.5), (10, 11), (8, 13)):
        ball(image, x, y, 1.9, 2.6, date)
    save(image, "item/dates")


def heather(colors, bloom):
    """Many stiff twigs. In bloom each is a small purple brush."""
    image = blank()
    for x, lean, tall in ((2, -1, 7), (4, 0, 10), (6, 1, 8), (8, -1, 11), (10, 0, 9), (12, 1, 10), (13, 2, 6)):
        for step in range(tall):
            at = x + round(lean * step / tall)
            dot(image, at, 15 - step, WOODY[2] if step < 3 else colors[1])
            if step >= 3:
                shades = bloom if bloom and step >= tall // 2 else colors[1:4]
                dot(image, at - 1 + 2 * (step % 2), 15 - step, shades[1 + step % 2])
                if bloom and step >= tall // 2:
                    dot(image, at, 15 - step, shades[step % 3])
    return image


def moss(seed, colors):
    """Pale curled lobes, hardly higher than a boot."""
    rng = random.Random(seed)
    image = blank()
    for x in range(1, 15):
        tall = rng.choice((2, 3, 4, 5)) - (x < 3 or x > 12)
        for step in range(tall):
            dot(image, x + (step > 1) * rng.choice((-1, 0, 1)), 15 - step, colors[min(4, 1 + step + rng.choice((0, 1)))])
        dot(image, x, 15, WOODY[1 + x % 2])
    return image


def aloe(colors):
    """Thick pointed leaves with teeth."""
    image = blank()
    for tip, tall in ((-7, 6), (7, 5), (-5, 11), (5, 10), (0, 14)):
        for step in range(tall):
            part = step / (tall - 1)
            x = round(7.5 + tip * part ** 0.9)
            half = 1 if 0.15 < part < 0.6 or tip == 0 and part < 0.8 else 0
            for side in range(-half, half + 1):
                dot(image, x + side, 15 - step, colors[3 if side < 0 else 1 if side else 2])
            if step % 3 == 2 and part < 0.8:
                dot(image, x + (2 if tip > 0 else -2), 15 - step, colors[4])
    return image


def cattail(leaf, head, fluffy=False):
    """Taller than anything else at the water, with its brown clubs."""
    image = blank()
    for x, lean, tall in ((3, -2, 11), (6, 1, 14), (9, -1, 12), (12, 2, 13), (10, 3, 9)):
        for step in range(tall):
            dot(image, x + round(lean * (step / tall) ** 2), 15 - step, leaf[1 + (step > tall * 0.4) + (step > tall * 0.8)])
    if head:
        for x, tall in ((5, 16), (11, 14)):
            for step in range(tall):
                dot(image, x, 15 - step, leaf[1])
            for step in range(tall - 6, tall - 1):
                dot(image, x, 15 - step, head[1])
                dot(image, x + 1, 15 - step, head[0])
                if fluffy and step % 2:
                    dot(image, x - 1, 15 - step, head[2])
                    dot(image, x + 2, 14 - step, head[2])
    return image


def berry_item(name, colors, spots, size):
    image = blank()
    for points in (((7, 1), (7, 2), (6, 3), (5, 4)), ((8, 3), (9, 4), (10, 5))):
        stalk(image, points, WOODY[2])
    leaf(image, 8, 4, GREEN)
    leaf(image, 6, 5, GREEN, -1)
    for x, y in spots:
        ball(image, x, y, size, size, colors)
        dot(image, round(x), round(y) - 1, colors[4])
    save(image, f"item/{name}")


def far_land():
    """The plants of the cold and the hot land, and of the water."""
    blue = palette("161b33 252d52 3a4678 5b6aa3 97a3cc")
    red = palette("5e0d14 97151e cc2a2c e65a4a f9a994")
    save(shrub("bilberry", LEAF, height=9, full=0.7), "block/bilberry")
    save(shrub("bilberry", LEAF, berries=palette("c97a86 e0a3a6 f2cfc8"), count=6, height=9, full=0.65), "block/bilberry_bloom")
    save(shrub("bilberry", LEAF, berries=blue[1:4], count=9, height=9, full=0.6), "block/bilberry_ripe")
    gloss = palette("1d3b20 2b5230 3f6e3c 5b8e4d 8fbb70")
    save(shrub("lingon", gloss, height=6, full=0.85), "block/lingonberry")
    save(shrub("lingon", gloss, berries=red[1:4], count=9, height=6, full=0.75), "block/lingonberry_ripe")
    dull = palette("2f3b28 435236 596b46 748759 93a472")
    save(heather(dull, None), "block/heather")
    save(heather(dull, palette("7a3f78 a55fa0 cf95c6 e8c4e0")), "block/heather_ripe")
    lichen = palette("6b6a4c 8a8a66 abab84 c6c6a2 dedfc4")
    save(moss("iceland moss", lichen), "block/iceland_moss")
    fleshy = palette("2f5a4a 447860 5f967a 86b89a d8dcb0")
    save(aloe(fleshy), "block/aloe")
    reed = palette("33502c 4a6b38 668a48 8bac62 abc684")
    dry = palette("6b5a38 877349 a28d5f bba87a cdbd92")
    club = palette("4a2a16 6e4222 e6dcc4")
    save(cattail(reed, None), "block/cattail")
    save(cattail(reed, club), "block/cattail_bloom")
    save(cattail(dry, club, True), "block/cattail_ripe")

    berry_item("bilberries", blue, ((5, 9), (10, 8), (7.5, 12), (12, 12)), 2.4)
    berry_item("lingonberries", red, ((4, 9), (8, 8), (11.5, 9), (6, 12.5), (10, 12.5)), 2.0)
    save(bunch(dull), "item/heather_twigs")
    image = blank()
    rng = random.Random("moss item")
    for y in range(4, 14):
        half = (3, 5, 6, 6, 6, 6, 5, 5, 4, 2)[y - 4]
        for x in range(8 - half, 8 + half):
            if rng.random() < 0.88:
                dot(image, x, y, lichen[min(4, max(0, 3 - (y - 4) // 4 + rng.choice((-1, 0, 1))))])
    save(image, "item/moss_handful")

    image = blank()
    pear = palette("5c1030 8d1c48 bf3a62 de6b80 f4aeb0")
    ball(image, 7.5, 9, 4.6, 5.6, pear)
    for x in range(5, 11):
        dot(image, x, 3, palette("6f8a3c 93ab52")[x % 2])
    for x, y in ((5, 7), (8, 6), (10, 9), (6, 11), (9, 12), (7, 9)):
        dot(image, x, y, palette("f6e9b8")[0])
    save(image, "item/prickly_pear")

    image = blank()
    for step in range(13):
        half = 0 if step > 10 else 1 if step > 6 else 2
        for side in range(-half, half + 1):
            dot(image, 2 + step + side, 14 - step, fleshy[3 if side < 0 else 1 if side > 0 else 2])
        if step % 3 == 1:
            dot(image, 1 + step - half, 14 - step, fleshy[4])
    for x, y in ((1, 14), (2, 14), (3, 14)):
        dot(image, x, y, palette("dff0c8")[0])
    save(image, "item/aloe_leaf")

    image = blank()
    root = palette("5a4228 846440 b3935e d8bf8c efdfb6")
    for x, y, wide in ((8, 5, 5.5), (7, 9, 5), (9, 12.5, 4.5)):
        ball(image, x, y, wide, 1.8, root)
    for x, y in ((3, 6), (4, 7), (12, 7), (13, 8), (3, 11), (2, 12), (5, 14), (13, 14)):
        dot(image, x, y, root[1])
    save(image, "item/cattail_roots")

    image = blank()
    down = palette("a99c80 cfc4aa e6dcc4 f3ecda faf6ea")
    for x, y, size in ((5, 9, 3.2), (10, 8, 3.6), (8, 11.5, 3), (7.5, 5.5, 2.4)):
        ball(image, x, y, size, size * 0.9, down)
    for x, y in ((1, 5), (13, 3), (14, 12), (3, 13)):
        dot(image, x, y, down[3])
    save(image, "item/cattail_fluff")

    image = blank()
    cake = palette("38190f 5a2c1a 7c4227 9c5f3b bd8557")
    ball(image, 7.5, 9.5, 6, 4, cake)
    for x, y, color in ((5, 8, red[2]), (9, 7, red[3]), (7, 10, red[2]), (11, 10, red[1]), (4, 11, blue[2]), (8, 12, cake[4]), (10, 8, cake[4])):
        dot(image, x, y, color)
    save(image, "item/pemmican")
    save(tea(lichen[2:]), "item/iceland_moss_tea")


def flowers():
    """What the flowers of vanilla are good for."""
    image = blank()
    skin = palette("4f2a14 7d4a22 a86d36 cd9553 e8c288")
    ball(image, 7.5, 9, 4.2, 4.2, skin)
    for x, y, color in ((7, 3, 2), (8, 4, 3), (7, 4, 3), (6, 5, 3), (7, 5, 4), (8, 5, 2), (9, 5, 1)):
        dot(image, x, y, skin[color])
    for x, y in ((5, 8), (5, 9), (6, 11), (9, 7), (10, 9), (9, 11)):
        dot(image, x, y, skin[1])
    for x, y in ((6, 14), (7, 13), (8, 14), (9, 13), (10, 14)):
        dot(image, x, y, palette("d9cdb0")[0])
    save(image, "item/tulip_bulb")
    save(tea(palette("7a1712 b52a1e d8432f")), "item/poppy_tea")
    save(tea(palette("a85a86 d284ae efb4d0")), "item/peony_tea")


def reed(stem, blade, plume, short=0):
    """Two blocks high: straight stems, long blades that hang to one side, and a plume that nods in the same wind. Upper half first."""
    rng = random.Random("reed")
    tall = Image.new("RGBA", (16, 32))

    def at(x, y, color):
        if 0 <= x < 16 and 0 <= y < 32:
            tall.putpixel((x, y), color)

    for number, (x, high) in enumerate(((2, 25), (5, 30), (8, 27), (11, 31), (14, 24))):
        high -= short
        for step in range(high):
            at(x, 31 - step, stem[1 if step % 7 else 0] if step < high * 0.7 else stem[2])
        for start in range(4 + number % 3, high - 4, 5):
            side = 1 if (start // 5 + number) % 2 else -1
            long = rng.randint(5, 7)
            for step in range(long):
                drop = -step if step < 3 else step - 5
                at(x + side * (step + 1) // 1, 31 - start + drop, blade[1 + (step > 1) + (step > 4)])
                if step < 3:
                    at(x + side * (step + 1), 32 - start + drop, blade[0])
        if plume:
            for step in range(8):
                for wide in range(-1 if 1 < step < 6 else 0, 2 if step < 7 else 1):
                    at(x + 1 + step // 4 + wide - (step < 2), 31 - high + 2 + step - 3, plume[rng.choice((0, 1, 1, 2))])
    return tall.crop((0, 0, 16, 16)), tall.crop((0, 16, 16, 32))


def warm_land(holm, bay):
    """What the warm trees give, and the reed that takes the place of sugar cane in the cold."""
    green = palette("41592c 55743a 6d8d4a 8fae66")
    dry = palette("7d6840 a08a58 bca672 d6c495")
    for name, stem, blade, plume, short in (
        ("green", green, green, None, 4),
        ("bloom", green, green, palette("5e3f55 7f5a72 a58197"), 0),
        ("ripe", dry, dry, palette("97886f c1b398 e2d8c2"), 0),
    ):
        upper, lower = reed(stem, blade, plume, short)
        save(upper, f"block/common_reed_{name}_top")
        save(lower, f"block/common_reed_{name}")
    image = blank()
    rng = random.Random("stubble")
    for x in range(1, 16, 2):
        for step in range(rng.randint(3, 6)):
            dot(image, x, 15 - step, dry[1 + (step % 3 == 0)])
    save(image, "block/common_reed_cut")

    image = blank()
    for lean in (-4, -2, 0, 2, 4):
        for step in range(15):
            x = round(7.5 + lean * (step - 5) / 9)
            dot(image, x, 15 - step, dry[1 + (step + lean) % 5 // 3])
            dot(image, x + 1, 15 - step, dry[0 if step < 10 else 2])
    for x in range(5, 12):
        dot(image, x, 10, palette("6e5a34")[0])
        dot(image, x, 9, palette("cdb98a")[0])
    save(image, "item/reeds")

    # Bundles from the top of the roof down, each layer over the next.
    rng = random.Random("thatch")
    image = blank()
    for y in range(16):
        for x in range(16):
            layer = (y + (x // 4 % 2)) % 8
            image.putpixel((x, y), dry[0] if layer == 7 else dry[max(0, min(3, rng.choice((1, 2, 2, 3)) - (layer == 6)))])
    for x in range(16):
        shade = rng.choice((0, 1, 1, 2))
        for y in range(16):
            if rng.random() < 0.5:
                image.putpixel((x, y), dry[shade + (y % 8 < 2)])
    save(image, "block/thatch")

    image = blank()
    nut = palette("4f2f16 7f5228 a8743c c99a5c e6c792")
    for x, y in ((5, 8.5), (10.5, 10)):
        ball(image, x, y + 1.5, 2.3, 3.6, nut)
        for px in range(-3, 4):
            for py in range(0, 3):
                if abs(px) < 3 - (py == 0):
                    dot(image, int(x + px), int(y - 3 + py), palette("4c5339 6b7350 8b9370")[(px + py) % 3])
        dot(image, int(x), int(y - 4), WOODY[1])
    save(image, "item/sweet_acorns")

    image = blank()
    for x, y, side in ((7, 14, 1), (7, 11, -1), (7, 8, 1), (7, 6, -1)):
        for step in range(6):
            for wide in range(-(1 < step < 5), 1 + (0 < step < 4)):
                dot(image, x + side * step, y - step + wide, bay[4 if wide == 0 and step % 2 else 3 if wide < 0 else 1])
    for step in range(13):
        dot(image, 7, 15 - step, WOODY[2])
    save(image, "item/laurel_sprig")

    image = blank()
    for x, y in ((5, 9), (9.5, 7.5), (8, 12)):
        ball(image, x, y, 2.5, 2.7, palette("0e0c14 1c1826 322b43 574e6e 9a91b3"))
    stalk(image, ((5, 6), (6, 5), (7, 4), (8, 4), (9, 5), (7, 3), (8, 2), (8, 6), (8, 7), (8, 8)), GREEN[1])
    leaf(image, 9, 3, bay)
    save(image, "item/laurel_berries")


def banana(flower=False, fruit=None, cut=False):
    """Twice as wide and high as a block: a thick juicy stem, and torn leaves that rise from its top and hang over."""
    rng = random.Random("banana")
    image = Image.new("RGBA", (32, 32))
    leaf = palette("245a1c 327826 45932f 62ad3e 94cf5e")
    stem = palette("4c5a2a 6d7a3a 8f9a52 b3b873")

    def at(x, y, color):
        if 0 <= x < 32 and 0 <= y < 32:
            image.putpixel((int(x), int(y)), color)

    top = 22 if cut else 13
    for tip, high, low, shade in (() if cut else ((-15, 5, 12, 1), (15, 4, 14, 1), (-14, 12, 3, 2), (14, 13, 1, 2), (-7, 10, -6, 3), (8, 7, -8, 3))):
        torn = [rng.random() < 0.22 for _ in range(40)]
        for step in range(31):
            part = step / 30
            # Up from the stem, over, and down to the tip.
            x = 15.5 + tip * part
            y = top + 1 - high * 2 * part * (1 - part) * 1.6 + low * part * part
            wide = 2.3 * min(1.0, part * 4) * min(1.0, (1.05 - part) * 3)
            for across in range(-4, 5):
                if abs(across) > wide or torn[step] and abs(across) > 1:
                    continue
                light = shade + (1 if across < 0 else 0) - (1 if across == 3 else 0)
                at(x + (across * 0.35 if abs(tip) > 9 else across), y + (across if abs(tip) > 9 else 0), leaf[max(0, min(4, light))])
            at(x, y, leaf[4])
    for y in range(top, 32):
        half = 1 + (y > 20) + (y > 28)
        for x in range(-half, half + 1):
            at(15 + x, y, stem[max(0, min(3, 2 - (x > 0) + (x == -half) - (y % 6 == 0)))])
    if cut:
        for x in range(13, 18):
            at(x, top, stem[3])
        for side in (-1, 1):
            for step in range(6):
                at(15 + side * (2 + step // 2), 30 - step, leaf[2 + step // 3])
    if flower or fruit:
        for step in range(5):
            at(18 + step // 2, 13 + step, stem[1])
        if fruit:
            for row in range(4):
                for finger in range(4 - row // 2):
                    x, y = 18 + finger + row % 2, 15 + row * 2
                    at(x, y, fruit[2])
                    at(x, y + 1, fruit[1])
                    at(x, y + 2, fruit[0])
        end = 24 if fruit else 18
        bud = palette("4a1c33 73304c 9c4a66")
        for dx, dy, tone in ((0, 0, 1), (1, 0, 0), (0, 1, 2), (1, 1, 1), (-1, 1, 1), (0, 2, 1), (1, 2, 0), (0, 3, 0)):
            at(20 + dx, end + dy, bud[tone])
    return image


def taro():
    """Shields on tall stalks, that hang from where the stalk meets them."""
    image = blank()
    colors = palette("1c4420 2a6029 3f7d36 5f9c49 98c878")
    stalk = palette("4a5a3a 6f6a4c 8c8460")
    for x, y, lean in ((3, 6, -2), (12, 5, 2), (7, 1, 0), (5, 9, -1), (11, 10, 1)):
        for step in range(15 - y - 2):
            dot(image, round(7.5 + (x - 7.5) * step / (13 - y)), 15 - step, stalk[1 + step % 2])
        for row, half in enumerate((1, 2, 2, 2, 1, 0)):
            for across in range(-half, half + 1):
                if row == 0 and across == 0:
                    continue
                dot(image, x + across, y + row, colors[1 if across > 0 else 2 if across < 0 else 4])
        dot(image, x - 1, y + 1, colors[3])
    return image


def rattan(top):
    """Long canes with hooked thorns, and feathered leaves. It goes on in the block above."""
    image = blank()
    cane = palette("3c4a1e 5c6a2c 7f8640 b0a862")
    leaf = palette("1f4a1c 2f6526 447f33 65a04a")
    canes = (5, 10) if not top else (5,)
    for x in canes:
        for y in range(16 if not top else 10):
            row = 15 - y
            bend = round(math.sin((row + x) / 16 * 2 * math.pi))
            dot(image, x + bend, row, cane[2 if row % 5 else 0])
            dot(image, x + bend + 1, row, cane[1 if row % 5 else 0])
            if row % 3 == 0:
                dot(image, x + bend + (2 if row % 2 else -1), row, cane[3])
    for x, y, side, long in (((5, 11, -1, 5), (10, 13, 1, 6), (5, 4, -1, 5), (10, 6, 1, 6)) if not top else ((5, 11, -1, 5), (6, 8, 1, 9), (5, 6, -1, 6), (6, 6, 1, 6), (6, 5, 0, 5))):
        for step in range(long):
            px = x + side * (step + 1)
            py = y - round(3 * math.sin(math.pi * min(1.0, (step + 1) / long) * 0.7)) if side else y - step
            dot(image, px, py, cane[1])
            if step % 2 == 0:
                dot(image, px + (side == 0), py - 1, leaf[3])
                dot(image, px + (side == 0) * 2, py - 2, leaf[2])
                dot(image, px - (side == 0), py + 1, leaf[1])
                dot(image, px - (side == 0) * 2, py + 2, leaf[0])
    return image


def jungle():
    yellow = palette("8a6a14 d3a826 f3d65a")
    save(banana(), "block/banana_plant")
    save(banana(flower=True), "block/banana_plant_bloom")
    save(banana(fruit=yellow), "block/banana_plant_ripe")
    save(banana(cut=True), "block/banana_plant_cut")
    save(taro(), "block/taro")
    save(rattan(False), "block/rattan")
    save(rattan(True), "block/rattan_top")
    image = blank()
    skin = palette("6e5210 b8901f e6c03c f8e07c")
    for number, shift in enumerate((0, 3, 6)):
        for step in range(11):
            x = 3 + shift + round(3.2 * math.sin(math.pi * step / 11)) - number
            y = 3 + step + (number == 1)
            for wide in range(3 if 1 < step < 9 else 2 if step < 10 else 1):
                dot(image, x + wide, y, skin[3 - wide] if step not in (0, 10) else skin[0])
    for x in range(4, 10):
        dot(image, x, 2, skin[0])
        dot(image, x, 3, skin[1])
    save(image, "item/bananas")
    green = palette("2c5a22 3f7a2b 57963a 78b04c a3cf6c")
    image = blank()
    for step in range(15):
        x, y = 1 + step, 14 - step
        half = min(4, step + 1, 15 - step)
        for side in range(-half, half + 1):
            if abs(side) > 1 and (step * 7 + side) % 9 == 0:
                continue
            dot(image, x + (side + 1) // 2, y + side // 2 + (side > 0), green[3 if side < 0 else 1 if side > 2 else 2])
        dot(image, x, y, green[4])
    save(image, "item/banana_leaves")
    image = blank()
    root = palette("3a2618 5a3d28 7c5a3e a07a58")
    for y in range(3, 15):
        half = (2, 3, 4, 5, 5, 5, 5, 5, 4, 4, 3, 1)[y - 3]
        for x in range(-half, half + 1):
            dot(image, 8 + x, y, root[0] if y % 3 == 0 else root[max(0, min(3, 2 - (x > 1) + (x < -1)))])
    for x, y in ((7, 2), (8, 1), (9, 2), (8, 0)):
        dot(image, x, y, palette("b088a0")[0] if y else green[3])
    save(image, "item/taro_root")
    baked = image.copy()
    flesh = palette("b9a4bd d9cadb f2e9f2")
    for y in range(5, 13):
        for x in range(5, 12):
            if abs(x - 8) + abs(y - 9) < 5:
                baked.putpixel((x, y), flesh[(x * 3 + y * 5) % 7 // 3] if abs(x - 8) + abs(y - 9) < 4 else root[0])
    save(baked, "item/baked_taro")
    image = blank()
    for x, y in ((10, 7), (5, 6)):
        for step in range(8):
            dot(image, x - step // 3, y + 1 + step, palette("7c7a4c")[0])
        for row, half in enumerate((1, 3, 3, 3, 2, 1, 0)):
            for across in range(-half, half + 1):
                if row or across:
                    dot(image, x + across, y - 4 + row, palette("1c4420 2a6029 3f7d36 5f9c49 98c878")[4 if across == 0 else 3 if across < 0 else 2])
    save(image, "item/taro_leaves")
    image = blank()
    cane = palette("6b5426 9a7c3c c9a95c e8cd86")
    for ring, (radius, tone) in enumerate(((6.2, 1), (5.2, 2), (4.2, 3), (3.3, 1))):
        for step in range(64):
            angle = step * math.pi / 32
            dot(image, round(7.5 + math.cos(angle) * radius), round(8 + math.sin(angle) * radius * 0.8), cane[max(0, min(3, tone - (math.sin(angle) > 0.5)))])
    for y in range(5, 12):
        dot(image, 2, y, cane[0])
        dot(image, 3, y, cane[3])
    save(image, "item/rattan")
    from generate_textures import TEXTURES
    ash = Image.open(TEXTURES / "item/ash_stave.png").convert("RGBA")
    dark = palette("171311 27211d 3a312a 57493d")
    for y in range(ash.height):
        for x in range(ash.width):
            r, g, b, a = ash.getpixel((x, y))
            if a:
                ash.putpixel((x, y), dark[min(3, (r + g + b) // 3 * 4 // 230)])
    save(ash, "item/ebony_stave")


HEAD = palette("2e2117 453322 5f482f 806341 a98d5e")
WITHERED = {
    # A capsule with its crown, and a smaller one beside it.
    "poppy": """
        ................
        ................
        ................
        ................
        ......BCB.......
        ......AD........
        .....BDCA.......
        .....BDCA.......
        ......BA..BB....
        .......b..DCA...
        .......c..BA....
        .......b..c.....
        ...dc..b..b.....
        ....cb.c.b......
        .....bbbbc.dc...
        ......abbcc.....""",
    # The head hangs from its bent stalk.
    "daisy": """
        ................
        ................
        ................
        ................
        ................
        .....cbb........
        ....Bb..c.......
        ...CDC..b.......
        ..BDCDB.b.......
        ...ABA..c..Bcb..
        ........b.CDB.c.
        .......bc..A..b.
        ..dc...b.....b..
        ....c..c...cb...
        .....bbb.cb.....
        .......abb......""",
    "tulip": """
        ................
        ................
        ................
        ................
        .....D...C......
        .....CD.CB......
        .....BDCDA......
        ......CDB.......
        .......A........
        .......c........
        ..cd...b..cd....
        .c..d..c.c..d...
        .b..cd.b.d..c...
        .....c.bcc..b...
        .....bcbb.......
        ......abb.......""",
    # The round head stays whole, as a cage of little stars.
    "allium": """
        ................
        ................
        ......D.C.......
        ....C.bDb.D.....
        .....DCBCb......
        ....DbBDBCD.....
        .....CDBDb......
        ....C.bCb.C.....
        ......C.D.......
        .......b........
        .......c........
        .......b........
        .......c........
        ..dc...b..cd....
        ....cb.bbc......
        ......bab.......""",
    # Many thin stalks with next to nothing on them.
    "sprigs": """
        ................
        ................
        ................
        ................
        ................
        ................
        .......CB.......
        ...D....c...D...
        ..Bb...Bb..Bb...
        ...cC...c...cB..
        ...bB..Bb..Cb...
        ....c...c...c...
        ....b..b...b....
        .d...c.b..c.....
        ..cb.b.b.b..d...
        ....bbbabbcc....""",
}
WITHERED_SUNFLOWER = ("""
        ................
        ......bccb......
        .....cb...cb....
        .....bc..ABbBA..
        .....cb.ABDCDBA.
        .....bc.BDCDCDB.
        .....cb.BCDCDCA.
        .....bc.ABDCDBA.
        .....cb..ABBAd..
        .....bc..d..c...
        .....cb.........
        ..dc..bc........
        .c..ccbc........
        .c....cb........
        ......bc........
        ......cb........""", """
        ......bc........
        ......cb..dc....
        ......bccc..c...
        ......cb....c...
        ......bc....b...
        ..cdc.cb........
        .c...cbc........
        .c....cb........
        .b....bc..dc....
        ......cbcc..c...
        ......bc....c...
        ......cb........
        ......bc........
        ...dcbbb........
        ..c...bb........
        ......ab........""")
WITHERED_BUSH = ("""
        ................
        .....C..........
        .....BC..C......
        ..C...b.DB......
        .CB...c..b..C...
        ..bb..b..c.CB...
        ...c..b.bb.b....
        .C.b.bc.c..c....
        .BCcb.b.b.bb.C..
        ...b..cb..c.bB..
        ...bb.b...bb....
        ....c.cb..c.....
        .d..b.b.cb..d...
        ..cbbbc.b..bc...
        ...c.b..b..c....
        ..b...c.b...c...""", """
        ..b...c.b...c...
        ..cb..b.c..b....
        ...b..cbb..c....
        ...cb.bc..bb....
        ....b.cb..c...d.
        .d..cbb..bb..c..
        ..cb.bc..c.cb...
        ...cbcb.bbb.....
        .....bbbc.......
        ......bcb.......
        ..dc..cb........
        ....bbbb..cd....
        ......bbbb......
        ......cb........
        .....bbbb.......
        .....abab.......""")


def withered():
    """What the cold leaves of a flower: dry stalks and seed heads. A few forms, which the flowers share."""
    colors = dict(zip("abcde", DRY)) | dict(zip("ABCDE", HEAD))
    for form, text in WITHERED.items():
        save(from_letters(colors, text), f"block/withered_{form}")
    for form, halves in (("sunflower", WITHERED_SUNFLOWER), ("bush", WITHERED_BUSH)):
        for half, text in zip(("top", "bottom"), halves):
            save(from_letters(colors, text), f"block/withered_{form}_{half}")
    save(from_letters(colors | dict(zip("TU", palette("8f8458 c9b98a"))), """
        ................
        ..........CD....
        ......CB..BCB...
        .....CDC..cB.CB.
        .....BCc.bc.CDC.
        .......c.cd.cB..
        .......bcb.cb...
        .......cdbcc....
        ......UcbcbT....
        ......TUTUT.....
        .....bcdcb......
        ....dbccbcd.....
        ....cbdc.cbd....
        ...dc.cb..cb....
        ...c..bd...c....
        ................"""), "item/dry_stalks")


# Below this row a winter flower is only leaves.
LEAVES = 13


def winter_flowers():
    """Low, because they bloom in thin snow. Without their flowers only the leaves are left."""
    flowers = {
        # Bells that hang from bent stalks, with a green mark at the rim. Their shaded edges set them off from the snow.
        "snowdrop": (palette("2a5230 3a6b3c 4f8548 6b9f5c 8bb878"), "6f889b 94abbd fcfffd 5f9a4c d6e1e9", """
            ................
            ................
            ................
            ......bbb.......
            .....b...d......
            .....b..xzy.....
            ..bb.b.xzzvy....
            ..d.bb.xzzvy....
            .xzy.c.xzzvybb..
            xzzvyc..xwyb..d.
            xzzvyc.d...b.xzy
            .xwy.c.db.cbxzvy
            ..d..cbdb.cbxzvy
            ..cd.cbdbccb.xwy
            ...cdcbdbccbd...
            ....bcbabcbbc..."""),
        # Each cup sits on a ruff of leaves.
        "winter_aconite": (palette("2f5a24 41752c 57913a 74ad4a 95c862"), "c48a10 edb81c ffdf3f fff6a8", """
            ................
            ................
            ................
            ................
            ................
            ................
            ................
            ................
            ................
            .......yz.......
            ..zy..yzwy......
            .yzwy.xyyx..zy..
            .xyyx.edce.yzwy.
            .edce..b...xyyx.
            ..b..d.bd..edce.
            ..ab..cba...bc.."""),
        # Wide open and pale, on leathery leaves.
        "christmas_rose": (LEAF, "c795a4 efd9dc fdf6f4 e6c23c", """
            ................
            ................
            ................
            ................
            ................
            ................
            .....yzy........
            ....yzzzy.......
            ....zwwzz.......
            ....yzwzy..yy...
            .....xyx..yzzy..
            ......b...xzzx..
            .dd...b.d..xb.dd
            ddccd.bdcd.bdccd
            .dbccbbcdbbccbd.
            ....abbaabba...."""),
    }
    for name, (green, petals, text) in flowers.items():
        flower = from_letters(dict(zip("abcde", green)) | dict(zip("xyzwv", palette(petals))), text)
        save(flower, f"block/{name}_ripe")
        leaves = from_letters(dict(zip("abcde", green)), "".join(char if char in "abcde\n " else "." for char in text))
        leaves.paste(blank().crop((0, 0, 16, LEAVES)), (0, 0))
        save(leaves, f"block/{name}")


DRIED_FLOWERS = """
    ................
    .cb.............
    .dcb..c.........
    ..dcbc..........
    ...dTT...zz.....
    ..c.TUd.zCzy....
    .c..cdcdyzyx....
    .....cdcdyx.zz..
    .....bcdcd.zCzy.
    ....zz.bcdcyzyx.
    ...zCzy.cdc.yx..
    ...yzyx.bdc.....
    ....yx.zz.c.....
    ......zCzy......
    ......yzyx......
    .......yx......."""


def dried_flowers():
    """Bunches with their heads down, as they hung on the rack, which turns things by an eighth. The colours are a little faded."""
    colors = {
        "white": "a59f8c cdc8b4 ece8da", "light_gray": "7d7c76 a5a59c c8c7bd", "yellow": "a07a1c d0a634 ecca62", "orange": "9a4c18 cc742a e49f54",
        "red": "6f1c17 a33428 c95c48", "pink": "a25f70 d08c9c e9bac0", "magenta": "743a6c a25c96 c68abc", "blue": "2f4274 4c67a4 7f95c6",
    }
    for name, faded in colors.items():
        letters = dict(zip("bcd", palette("66632f 87834a a8a266"))) | dict(zip("TUC", palette("a5803c d6b56c 5a4020"))) | dict(zip("xyz", palette(faded)))
        save(from_letters(letters, DRIED_FLOWERS), f"item/dried_{name}_flowers")


def bunch(colors):
    """Cut twigs, tied in the middle."""
    image = blank()
    purple = palette("7a3f78 a55fa0 cf95c6 e8c4e0")
    for lean in (-5, -3, -1, 1, 3, 5):
        for step in range(13):
            x = round(7.5 + lean * (step - 4) / 9)
            dot(image, x, 14 - step, WOODY[2] if step < 5 else colors[2])
            if step > 6:
                dot(image, x + (step + lean) % 2, 14 - step, purple[(step + lean) % 4])
    for x in range(6, 10):
        dot(image, x, 10, palette("c9b98a")[0])
    return image


def main():
    white = palette("b9bfae dfe3d6 f7f8f1")
    hip = palette("5c1510 8a2018 b5301f d1502f e88560")
    save(rosette(DRY, [(5, 13), (10, 13), (8, 12)], wide=0), "block/resting_herb")
    save(herb("nettle tops", GREEN, [(3, 6, 0), (7, 8, 0), (11, 7, 1), (13, 5, 0)], leaves=2), "block/nettles_young")
    # What stands in a meadow has to be told apart from a distance: by its height, its leaves and the colour of its top.
    stalks = [(3, 14, 0), (8, 16, 0), (12, 15, 0)]
    save(herb("nettle", GREEN, stalks, leaves=3, every=3), "block/nettles")
    tassels = herb("nettle", GREEN, stalks, leaves=3, every=3, stalk=palette("4a4a26 5f6130 777a3d 8f924d a5a75f"))
    for x, y in ((2, 5), (5, 8), (7, 3), (10, 5), (12, 4), (14, 7)):
        stamp(tassels, x, y, palette("6c7a34 8a9645 a3ab57"), TASSEL)
    save(tassels, "block/nettles_ripe")
    garlic = rosette(GREEN, [(0, 10), (3, 7), (8, 9), (12, 7), (15, 10)], wide=2)
    save(garlic, "block/wild_garlic")
    save(merge(garlic, herb("garlic", GREEN, [(5, 8, 0), (10, 9, 0)], leaves=0, top=(white, STARS))), "block/wild_garlic_ripe")
    cream = palette("b59c62 d8c48c eddfb2")
    yarrow = [(4, 9, 0), (11, 12, 0)]
    save(herb("yarrow", COOL, [(3, 6, 0), (7, 7, 0), (11, 8, 0), (14, 5, 0)], leaves=2, every=2, up=True), "block/yarrow")
    save(merge(herb("yarrow", COOL, [(3, 5, 0), (7, 6, 0), (14, 4, 0)], leaves=2, every=2, up=True),
        herb("yarrow", COOL, yarrow, leaves=2, every=2, up=True, bare=2, top=(cream, FLAT))), "block/yarrow_ripe")
    save(shrub("rose", None), "block/wild_rose_resting")
    save(shrub("rose", GREEN), "block/wild_rose")
    save(shrub("rose", GREEN, berries=palette("c07a8c e3a6b2 f3d9a0"), count=6, size=2), "block/wild_rose_bloom")
    save(shrub("rose", OLIVE, berries=palette("8c1410 c81e18 f0584a"), count=12, full=0.3), "block/wild_rose_ripe")

    save(from_letters(dict(zip("01234", COOL)), NETTLE_TOPS), "item/nettle_tops")
    save(from_letters(dict(zip("01234", GREEN)) | {"v": white[0], "w": white[1]}, GARLIC_LEAVES), "item/garlic_leaves")
    save(from_letters(dict(zip("0123", COOL)) | dict(zip("xyz", white)), YARROW_FLOWERS), "item/yarrow_flowers")
    save(from_letters({"0": WOODY[0], "1": GREEN[1]} | dict(zip("abcdf", hip)) | {"e": palette("f3b39a")[0]}, ROSE_HIPS), "item/rose_hips")
    save(from_letters(dict(zip("01234", WOODY)) | dict(zip("abcde", palette("54350f 7c531c a5762d c49a48 dfbf74"))), ACORN), "item/acorn")
    save(from_letters(dict(zip("01234", palette("3f3420 5f5132 7f7047 a0915f bfb17e"))), WILLOW_BARK), "item/willow_bark")
    save(tea(palette("7c1d15 b5301f d9654a")), "item/rose_hip_tea")
    save(tea(palette("5f5132 8a7a4d b3a470")), "item/willow_tea")
    save(tea(palette("8f8a5a c9c08c f0e8c0")), "item/yarrow_tea")
    save(tea(palette("6e1f14 9c3420 c25a38")), "item/madder_tea")
    save(bowl_of(palette("a8946a c4b188 d8c9a2 eadfc0")), "item/barley_water")


    yellow = palette("b89a22 dcc23a f3e173")
    blue_green = palette("2a4a3f 3a6351 507c64 6b987b 90b697")
    woad = rosette(blue_green, [(1, 9), (4, 6), (8, 8), (12, 6), (14, 10)])
    save(woad, "block/woad")
    save(merge(woad, herb("woad", GREEN, [(4, 11, 0), (8, 14, 0), (11, 12, 1)], leaves=1, every=3, up=True, top=(yellow, CLUSTER))), "block/woad_ripe")
    weld = [(3, 7, 0), (7, 8, 0), (10, 7, 1), (13, 5, 0)]
    save(herb("weld", GREEN, [(x, tall - 1, lean) for x, tall, lean in weld], leaves=2, every=2, up=True), "block/weld")
    save(herb("weld", GREEN, weld, leaves=2, every=2, up=True, top=(palette("7f8a2c a9b03a d3d45e"), TALL_SPIKE)), "block/weld_ripe")
    # Low and sprawling, with a few dark berries when the roots are ready.
    runner = palette("5c2a1c 7c3a24 9a4c2e b5643f cc8258")
    save(shrub("madder", LEAF, twig=runner, height=9, full=0.65), "block/madder")
    save(shrub("madder", OLIVE, twig=runner, berries=palette("240c12 47141f 8a2f3c"), count=6, height=9, full=0.6), "block/madder_ripe")
    save(from_letters(dict(zip("01234", blue_green)) | {"v": white[0], "w": white[1]}, WOAD_LEAVES), "item/woad_leaves")
    save(from_letters(dict(zip("0123", GREEN)) | dict(zip("xyz", palette("7f8a2c a9b03a d3d45e"))) | {"0": DRY[3]}, WELD_STALKS), "item/weld_stalks")
    save(from_letters(dict(zip("0123", GREEN)) | dict(zip("bcd", palette("7a2a1a ae4427 d97348"))), MADDER_ROOTS), "item/madder_roots")
    save(seeds("woad", palette("3a2a3e 5b4560 836a86"), long=3, count=8), "item/woad_seeds")
    save(seeds("weld", palette("1d1a14 38332a 676050"), long=1, count=16), "item/weld_seeds")
    save(seeds("madder", palette("1c1215 3d262a 6d4a4a"), count=9), "item/madder_seeds")


    pink = palette("d9a3ad f2d3d6 fdf6f0")
    fruit_tree("apple", GREEN, ((white, pink), BLOSSOM, 20, 3), ((palette("55702c 7d9a3c a7c05a"),), SMALL, 3, 6),
        ((palette("7a1614 b8261e e8705a"), palette("8f2a18 c9452a f0a060")), ROUND, 3, 7))
    catkins = palette("9a7f2e cdb04a ecd982")
    hazel = palette("6b4422 9c6a35 cf9d5c 7d9a45")
    fruit_tree("hazel", LEAF, ((catkins,), CATKIN, 18, 2), ((palette("6f8a3c 93ab52 b9cc78"),), SMALL, 4, 5), ((hazel,), NUTS, 4, 5))
    save(from_letters(dict(zip("01234", GREEN)) | dict(zip("bcde", palette("5f3a1c 8f5c2c b98246 deb47a"))), HAZELNUTS), "item/hazelnuts")

    # Every fruit has its own colour and shape, because the leaves are much the same.
    stem = [WOODY[1], GREEN[1]]
    snow = palette("dfe3d6 f7f8f1 e9e2a8")
    fruit_tree("pear", GREEN, ((snow,), BLOSSOM, 24, 3), ((palette("55702c 7d9a3c a7c05a"),), SMALL, 3, 6),
        ((palette("9a8f2a c9bd45 ece58a") + stem,), PEAR, 3, 6))
    rose = palette("e39ab4 f5c6d4 fdeef0")
    fruit_tree("cherry", LEAF, ((rose,), BLOSSOM, 26, 3), ((palette("6f8a3c 93ab52 b9cc78"),), SMALL, 4, 5),
        ((palette("8a1220 cc2230 f58a80") + [WOODY[1], GREEN[1]],), CHERRIES, 4, 6))
    fruit_tree("plum", GREEN, ((snow, white), SMALL, 26, 2), ((palette("55702c 7d9a3c a7c05a"),), SMALL, 3, 6),
        ((palette("35194d 5f3480 a585c4"),), PLUM, 4, 6))
    fruit_tree("walnut", LEAF, ((palette("7a8a2c a5b440 c9d46a c9d46a"),), CATKIN, 14, 3), ((palette("4a6a2a 6f9038 93b254"),), SMALL, 3, 6),
        ((palette("7a6a24 c3cf5a eef0a0 5a2f14"),), WALNUT, 4, 6))
    fruit_tree("fig", GREEN, ((palette("7d9a3c a7c05a c9dc86"),), SMALL, 5, 4), ((palette("55702c 7d9a3c a7c05a 4c7636"),), FIG, 3, 5),
        ((palette("4a2140 8f4a76 d9a0bd a7c05a"),), FIG, 4, 6))
    silver = palette("3f4c38 5a6a50 7a8b6c 9aab8a b9c8a8")
    along = [[(0, 0), (1, 0), (2, 0)], [(0, 0), (0, 1), (0, 2)], [(0, 0), (1, 1), (2, 2)], [(0, 0), (-1, 1), (-2, 2)]]
    save(foliage("olive", silver, along, 85), "block/olive_leaves")
    fruit_tree("olive", silver, ((palette("cfcba0 ebe8c6 f8f6e2"),), SMALL, 14, 3), ((palette("6f8a3c 93ab52 c4d48a"),), SMALL, 6, 4),
        ((palette("170f1e 2c1c38 6d5a86"), palette("231530 45305a 8a78a0")), SMALL, 11, 3))
    # Dark, small and stiff, with a pale side underneath.
    holm = palette("26331f 3a4a2c 4e6139 64774a 8b9a72")
    save(foliage("holm_oak", holm, [[(0, 0), (1, 0), (0, 1)], [(0, 0), (0, 1), (1, 1)], [(0, 0), (1, 0), (1, 1), (2, 1)]], 78), "block/holm_oak_leaves")
    fruit_tree("holm_oak", holm, ((palette("8a7a34 b8a54e d9cb7c"),), CATKIN, 16, 2), ((palette("5d7031 7d9041 a3b563"),), SMALL, 5, 4),
        ((palette("4f2f16 7f5228 a8743c 5e6a45"),), ACORNS, 5, 4))
    # Long and shining, all of them pointing up.
    bay = palette("23401f 33592a 4a7638 66944c 93b872")
    save(foliage("laurel", bay, [[(1, 0), (1, 1), (0, 2), (0, 3)], [(0, 0), (0, 1), (1, 2), (1, 3)], [(0, 0), (0, 1), (0, 2), (1, 1), (1, 2)]], 50), "block/laurel_leaves")
    fruit_tree("laurel", bay, ((palette("cdbf5c e8de8e f7f2c4"),), SMALL, 18, 2), ((palette("4a6a2a 6f9038 93b254"),), SMALL, 6, 4),
        ((palette("12101a 292338 5e5676"), palette("1c1826 383048 746b8c")), SMALL, 12, 3))
    warm_land(holm, bay)
    palm = palette("3a4a22 52662e 6e853c 8ea250 b4c270")
    fronds = [[(0, 0), (1, 1), (2, 2), (3, 3), (4, 4)], [(0, 0), (-1, 1), (-2, 2), (-3, 3), (-4, 4)], [(0, 0), (0, 1), (0, 2), (0, 3), (0, 4)]]
    save(foliage("date", palm, fronds, 42), "block/date_leaves")
    fruit_tree("date", palm, ((palette("d8c27a efe0a8 fbf4d4"),), SPRAY, 4, 5), ((palette("7a8a2c a5b440 c9d46a c9a04a a07a30"),), DATES, 3, 6),
        ((palette("8a3a10 cc6a1c f0a848 d8a83c a07a30"),), DATES, 3, 6))
    save(merge(rosette(palm, [(0, 9), (3, 4), (12, 4), (15, 9)], wide=1), rosette(palm, [(1, 13), (7, 1), (14, 13)], wide=1)), "block/date_sapling")
    fruit_items()
    forest()
    far_land()
    jungle()
    flowers()
    withered()
    winter_flowers()
    dried_flowers()


if __name__ == "__main__":
    main()
