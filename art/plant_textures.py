"""Draws the plants of the `plants` module. Run from the project root: python art/plant_textures.py

The rules are those of generate_textures.py. A herb is put together from stalks, leaves along them and a stamp on top, so
that all of them have the same hand. Fruit on a tree is a thin layer over the leaves, which take their colour from the biome.
"""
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
                dot(image, x - len(line) // 2 + column, y - len(rows) + 1 + row, colors["xyzw".index(char)])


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


def fruit_tree(name, leaf, blossom, unripe, fruit):
    """Each of the three is (colours, stamp, how many, how far apart)."""
    save(young_tree(name, leaf), f"block/{name}_sapling")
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
    fruit_tree("apple", GREEN, ((white, pink), BLOSSOM, 20, 3), ((palette("55702c 7d9a3c a7c05a"),), SMALL, 5, 5),
        ((palette("7a1614 b8261e e8705a"), palette("8f2a18 c9452a f0a060")), ROUND, 5, 5))
    catkins = palette("9a7f2e cdb04a ecd982")
    hazel = palette("6b4422 9c6a35 cf9d5c 7d9a45")
    fruit_tree("hazel", LEAF, ((catkins,), CATKIN, 18, 2), ((palette("6f8a3c 93ab52 b9cc78"),), SMALL, 6, 4), ((hazel,), NUTS, 6, 4))
    save(from_letters(dict(zip("01234", GREEN)) | dict(zip("bcde", palette("5f3a1c 8f5c2c b98246 deb47a"))), HAZELNUTS), "item/hazelnuts")


if __name__ == "__main__":
    main()
