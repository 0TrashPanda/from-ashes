"""Redraws vanilla's crops in the hand of the wild plants. Run from the project root: python art/crop_textures.py

A field is many separate plants, not a carpet: each stage starts as tufts with ground between them, and what is ripe
differs from what is not by its colour as well as by its height.
"""
import random
import re

from generate_textures import WILD_PLANTS, from_letters, palette
from generate_textures import save as save_ours
from plant_textures import WOODY, ball, blank, dot, stalk, stamp
from vanilla_textures import save

BLADE = palette("29483a 38604a 4b7a5a 64936b 82ab7d")
TURNING = palette("5c6a30 7a8640 9c9d4c bcb75c d6cb78")
STRAW = palette("5f461f 80622c a3803e bc9a52 cfb06a")

# Old wheat: narrow ears in long awns. They nod when they are ripe.
EAR = """
    w.w.w
    .wzw.
    wzyw.
    .zyxw
    wzyx.
    .zyx.
    ..y.."""
RIPE_EAR = """
    ...w.w.
    ..w.w.w
    ..wzyw.
    .wzyxw.
    .zyxw..
    .zyx...
    ..y...."""

SLIM_EAR = """
    ..w.w
    ..zyw
    .wzy.
    .zyw.
    .zy..
    ..y.."""


def fan(image, x, blades, colors):
    """Blades from one point. Each is (how far it bends aside, how tall it is)."""
    for bend, tall in sorted(blades, key=lambda blade: -abs(blade[0])):
        steps = max(tall, abs(bend) + 1)
        for step in range(steps):
            part = step / max(1, steps - 1)
            shade = 1 + round(part * 2.2) + (bend < 0) * (part > 0.3)
            dot(image, round(x + bend * part ** 1.7), 15 - round((tall - 1) * part), colors[min(4, shade)])


def wheat(age):
    image = blank()
    if age < 4:
        left, right = (
            (((-1, 2), (0, 4), (1, 3)), ((-1, 3), (1, 3))),
            (((-2, 4), (0, 6), (2, 5)), ((-2, 5), (0, 5), (2, 4))),
            (((-3, 5), (-1, 8), (1, 7), (3, 6)), ((-3, 6), (-1, 7), (1, 9), (3, 5))),
            (((-3, 7), (-1, 11), (1, 9), (3, 7)), ((-3, 7), (-1, 10), (1, 12), (3, 8))),
        )[age]
        fan(image, 4, left, BLADE)
        fan(image, 11, right, BLADE)
        return image

    colors = {6: TURNING, 7: STRAW}.get(age, BLADE)
    low = {4: 7, 5: 6, 6: 5, 7: 4}[age]
    fan(image, 4, ((-3, low), (3, low - 1)), colors)
    fan(image, 11, ((-3, low - 1), (3, low)), colors)
    ears = {5: palette("4f7c50 709a5e 93b571 a6bf88"), 6: palette("7e7f3a a09b48 bfb55e cbc585"), 7: palette("8f6222 b98a38 d8ae55 dcc07c")}.get(age)
    for x, tall, leaf in ((2, 12, 1), (7, 16, -1), (12, 13, 1)):
        stem = tall - (5 if ears else 1)
        for step in range(stem):
            dot(image, x, 15 - step, colors[1 if step < stem * 0.3 else 2 if step < stem * 0.75 else 3])
        for step, side in ((stem // 2, leaf), (stem - 2, -leaf)):
            # A narrow leaf that hangs over at its tip.
            for dx, dy, shade in ((1, 1, 3), (2, 1, 4), (3, 0, 3)):
                dot(image, x + side * dx, 15 - step - dy, colors[shade])
        if ears:
            stamp(image, x, 15 - stem + 1, ears, EAR if age == 5 else RIPE_EAR)
        else:
            dot(image, x, 15 - stem, colors[4])
            dot(image, x + leaf, 15 - stem + 1, colors[3])
    return image


def wild_wheat(stage):
    """The thin relative of the wheat on a field: a tuft of grass, and few ears on long stalks."""
    image = blank()
    ripe = stage == "ripe"
    colors = palette("5f5a2a 7f7638 a08f48 bba65a d0bd76") if ripe else BLADE
    fan(image, 5, ((-4, 5), (-1, 6), (2, 4)), colors)
    fan(image, 10, ((-2, 4), (1, 7), (4, 5)), colors)
    if stage == "young":
        return image
    ears = palette("8a5a24 b98236 dcb258 e6cd8c") if ripe else palette("4f7c50 709a5e 93b571 a6bf88")
    for x, bend, tall in ((5, -3, 8), (5, 2, 12), (10, 3, 9)):
        for step in range(tall):
            part = step / (tall - 1)
            dot(image, round(x + bend * part ** 1.5), 15 - step, colors[2 if part < 0.6 else 3])
        stamp(image, x + bend, 15 - tall + 1, ears, SLIM_EAR if bend > 0 else "\n".join(row[::-1] for row in SLIM_EAR.split()))
    return image


def carrots(stage):
    """Fine leaves, like those of the wild ones."""
    image = blank()
    colors = palette("2f4a24 40612c 56793a 739550 90ae68")
    leaves = (
        ((-3, 4), (0, 5), (3, 3)),
        ((-5, 6), (-2, 8), (2, 7), (5, 5)),
        ((-6, 7), (-3, 10), (0, 11), (3, 9), (6, 7)),
        ((-7, 8), (-5, 11), (-2, 13), (1, 12), (4, 13), (7, 9)),
    )[stage]
    for bend, tall in leaves:
        for step in range(tall):
            part = step / (tall - 1)
            x, y = round(7.5 + bend * part ** 1.4), 15 - step
            dot(image, x, y, colors[1 if part < 0.4 else 2])
            if step > 1 and step % 2 == 0 and part < 0.95:
                for side in (-1, 1):
                    dot(image, x + side, y - 1, colors[3 if side > 0 else 4])
                    if stage > 1 and 0.35 < part < 0.8:
                        dot(image, x + 2 * side, y - 2, colors[3])
    if stage >= 2:
        orange = palette("a4521c c8702a e2944a")
        for dy in range(1 if stage == 2 else 2):
            for dx in range(-1 - (stage == 3), 3):
                dot(image, 7 + dx, 15 - dy, orange[2 if dx < 0 else 1 if dx < 2 else 0])
    return image


def potatoes(stage):
    """The bush of the wild ones, from small to full. The flowers are gone and the leaves yellow when it is ready."""
    leaves, _, text = WILD_PLANTS["wild_potatoes"]
    colors = palette(leaves)
    bush = from_letters(dict(zip("abcd", colors)), re.sub("[xyz]", ".", text))
    image = blank()
    wide, tall = ((3, 4), (5.5, 7), (8.5, 9.5), (9, 9.5))[stage]
    for x in range(16):
        for y in range(7, 16):
            if ((x - 7.5) / wide) ** 2 + ((y - 15) / tall) ** 2 <= 1:
                dot(image, x, y, bush.getpixel((x, y)))
    if stage == 2:
        for x, y in ((4, 7), (9, 6), (13, 9)):
            stamp(image, x, y, palette("6f5596 9a80c0 e2bd4a"), ".y. yzy .x.")
    if stage == 3:
        yellow = palette("8f9140 b3a94e")
        for x, y in ((2, 10), (5, 8), (9, 7), (12, 9), (4, 12), (8, 11), (13, 12)):
            dot(image, x, y, yellow[0])
            dot(image, x + 1, y, yellow[1])
        tuber = palette("8a6a3a b08c50 d0b074")
        for x in (3, 7, 11):
            for dx, dy, shade in ((0, 1, 2), (1, 1, 2), (0, 0, 1), (1, 0, 1), (2, 0, 0), (-1, 0, 2)):
                dot(image, x + dx, 15 - dy, tuber[shade])
    return image


def beetroots(stage):
    """Shiny leaves on red stalks, and at last the top of the root."""
    image = blank()
    leaf = palette("274426 365d2e 4b7a3a 6a9a4e 88b268")
    red = palette("5d1f33 862f48 a94a5f")
    leaves = (
        ((-2, 4), (2, 3)),
        ((-4, 6), (0, 7), (4, 6)),
        ((-6, 7), (-2, 10), (3, 9), (6, 7)),
        ((-7, 8), (-4, 12), (0, 13), (4, 11), (7, 8)),
    )[stage]
    for bend, tall in leaves:
        for step in range(tall):
            part = step / (tall - 1)
            x, y = round(7.5 + bend * part ** 1.2), 15 - step
            broad = 0 if part < 0.4 or stage == 0 else 1
            for side in range(-broad, broad + 1):
                if side and part > 0.95:
                    continue
                dot(image, x + side, y, leaf[4 if side < 0 else 2 if side else 3])
            if part < 0.8:
                dot(image, x, y, red[1 if part < 0.5 else 2])
    if stage >= 2:
        for dy in range(1 if stage == 2 else 3):
            for dx in range(-1 - (stage == 3), 3 - (dy == 2)):
                dot(image, 7 + dx, 15 - dy, red[2 if dx < 0 else 1 if dx < 2 else 0])
    return image


# The ears of barley hang to one side, in awns longer than themselves.
BARLEY_EAR = """
    .....w.w
    ....w.w.
    ..yzww.w
    .yzyzww.
    .zyx.w.w
    .yx.w.w.
    .x......"""
# Millet has a heavy plume.
PLUME = """
    ..z.z..
    .zyzyz.
    zyzyzyz
    zyzyzyx
    yzyzyxy
    .yzyxyx
    ..xyxy.
    ...xyx.
    ....x.."""


def barley(stage, wild=False):
    """Shorter and paler than wheat, and all of its ears lean the same way."""
    image = blank()
    blade = palette("33522f 46683c 5f8450 7c9f68 9bb985")
    colors = (blade, blade, blade, blade, palette("7d7446 9c9160 b8ad7c cfc698 e2dbb6"))[stage]
    low = (((-1, 3), (1, 3)), ((-3, 5), (0, 7), (3, 5)), ((-4, 7), (-1, 10), (2, 9), (4, 6)), ((-3, 6), (3, 5)), ((-4, 4), (4, 4)))[stage]
    for x in (4, 11):
        fan(image, x, low, colors)
    if stage < 3:
        return image
    ears = palette("7f9a58 9fb873 bed08f d2dfae") if stage == 3 else palette("a58f52 cdbb80 e8dcae f3ecd0")
    for x, tall in ((3, 11), (8, 9)) if wild else ((1, 9), (5, 11), (9, 8), (12, 10)):
        for step in range(tall - 3):
            dot(image, x, 15 - step, colors[1 if step < 3 else 2])
        stamp(image, x + 2, 15 - tall + 4, ears, BARLEY_EAR)
    return image


def millet(stage):
    """Broad leaves like maize, and one heavy brown plume on each stalk."""
    image = blank()
    colors = palette("2f4f26 42692f 5a873e 77a553 98c073")
    if stage == 0:
        fan(image, 4, ((-2, 4), (2, 3)), colors)
        fan(image, 11, ((-2, 3), (2, 4)), colors)
        return image
    tall = (0, 8, 12, 13, 13)[stage]
    for number, x in enumerate((4, 11)):
        top = tall - 2 * number
        for step in range(top):
            dot(image, x, 15 - step, colors[1])
            dot(image, x + 1, 15 - step, colors[2 if stage < 4 else 3])
        for step in range(2, top - 1, 3):
            side = -1 if (step // 3 + number) % 2 else 1
            for out, rise in ((1, 0), (2, 1), (3, 2), (4, 2), (5, 1)):
                at = x + (1 if side > 0 else 0) + side * out
                dot(image, at, 15 - step - rise, colors[4 if out < 3 else 3])
                if out in (2, 3, 4):
                    dot(image, at, 16 - step - rise, colors[2])
        if stage >= 3:
            stamp(image, x + 1, 15 - top + 6, palette("6d8a3c 8fae52 b4c876") if stage == 3 else palette("6e3416 a35a24 d08a42"), PLUME)
    return image


def peas(stage):
    """Climbs on its own tendrils, with round leaves. White flowers, and then fat pods."""
    image = blank()
    colors = palette("2c5238 3f6d4a 578a60 78a87d 9cc49c")
    tall = (4, 9, 14, 14)[stage]
    for x, lean, high in ((3, 1, tall - 1), (8, -1, tall), (12, 1, tall - 2)):
        for step in range(high):
            at = x + lean * ((step // 2) % 2)
            dot(image, at, 15 - step, colors[1])
            if step % 3 == 1:
                for side in (-1, 1):
                    for dx, dy, shade in ((1, 0, 2), (2, 0, 2), (1, 1, 4), (2, 1, 3)):
                        dot(image, at + side * dx, 15 - step - dy, colors[shade])
        dot(image, x + 1, 15 - high, colors[4])
        dot(image, x + 2, 14 - high, colors[3])
    if stage == 2:
        for x, y in ((2, 5), (6, 9), (10, 3), (13, 7), (8, 13)):
            stamp(image, x, y, palette("d8a8c0 f3e6ea fffaf2"), ".zz yzy .x.")
    if stage == 3:
        for x, y in ((1, 9), (5, 14), (6, 7), (10, 11), (14, 8)):
            stamp(image, x, y, palette("6f9a2c a4cc48 d6ec8c"), ".y zy zx zy zx y.")
    return image


def lentils(stage):
    """Low and fine, hardly up to the knee, and brown when it is ready."""
    image = blank()
    colors = palette("3a5230 4f6d3e 6a8a52 8aa86e a9c28c") if stage < 3 else palette("5f4c2a 7f683a 9f8650 bba36b d0bd8a")
    tall = (3, 5, 8, 8)[stage]
    for x, bend, high in ((3, -2, tall - 1), (5, 1, tall), (8, -1, tall - 1), (10, 2, tall), (12, 1, tall - 2)):
        for step in range(high):
            at = round(x + bend * step / max(1, high - 1))
            dot(image, at, 15 - step, colors[1])
            if step % 2:
                for side in (-1, 1):
                    dot(image, at + side, 15 - step - 1, colors[3])
                    if stage > 1:
                        dot(image, at + 2 * side, 14 - step - 1, colors[2])
    if stage == 2:
        for x, y in ((2, 9), (6, 7), (11, 8), (14, 10)):
            dot(image, x, y, palette("c9c4e4")[0])
            dot(image, x, y + 1, palette("a49cc8")[0])
    if stage == 3:
        for x, y in ((1, 10), (4, 13), (6, 9), (9, 12), (12, 9), (14, 13)):
            stamp(image, x, y, palette("6d4420 a87038 dcae70"), "zy yx")
    return image


def yam(stage):
    """A vine with leaves like hearts. The root shows when it is ready."""
    image = blank()
    colors = palette("1f4a2c 2f6638 45834a 66a262 8fc084")
    heart = """
        .z.z.
        wzyzy
        zyxyy
        .yyx.
        ..x.."""
    spots = (((5, 14), (10, 13)), ((4, 14), (9, 11), (12, 15), (6, 8)), ((3, 14), (9, 13), (13, 10), (5, 9), (10, 6), (6, 4)), ((3, 13), (12, 13), (13, 9), (4, 8), (10, 5), (5, 4)))[stage]
    high = (3, 9, 14, 14)[stage]
    for step in range(high):
        dot(image, 7 + (step // 3) % 2, 15 - step, palette("5a4630 6f5a3e")[step % 2])
    for x, y in spots:
        stamp(image, x, y, colors[1:], heart)
    if stage == 3:
        root = palette("4a2f1e 6e4a30 93694a b98f6c")
        for dy, (left, right) in enumerate(((5, 11), (4, 11), (5, 10))):
            for x in range(left, right + 1):
                dot(image, x, 15 - dy, root[3 if x == left + 1 and dy else 0 if x == right else 1 + (x + dy) % 2])
    return image


def kale(ripe):
    """Low and wide. Its crinkled leaves are blue against the snow."""
    image = blank()
    colors = palette("1f3d3a 2f5650 48756a 6b9886 97bda6")
    rib = palette("a99ab0 c9bccb")
    leaves = ((-7, 5), (7, 5), (-5, 9), (5, 9), (-2, 12), (2, 11), (0, 8)) if ripe else ((-4, 4), (4, 4), (-2, 7), (2, 6))
    for number, (bend, tall) in enumerate(leaves):
        for step in range(tall):
            part = step / (tall - 1)
            x, y = round(7.5 + bend * part ** 1.2), 15 - step
            broad = 0 if part < 0.3 else 2 if ripe and part > 0.5 else 1
            for side in range(-broad, broad + 1):
                # The edge is crinkled.
                if abs(side) == broad and broad and (step + side + number) % 3 == 0:
                    continue
                dot(image, x + side, y, colors[4 if abs(side) == broad and broad and (step + number) % 2 else 3 if side < 0 else 2 if side == 0 else 1])
            if part < 0.7:
                dot(image, x, y, rib[1 if part > 0.3 else 0])
    return image


def grains(seed, colors, count, size=1.6):
    """A handful of grain."""
    rng = random.Random(seed)
    image = blank()
    spots = []
    for _ in range(900):
        if len(spots) == count:
            break
        x, y = rng.uniform(2.5, 13), rng.uniform(4, 13.5)
        if (x - 7.5) ** 2 + (1.4 * (y - 9)) ** 2 <= 36 and all((x - a) ** 2 + (y - b) ** 2 >= size * size * 3.6 for a, b in spots):
            spots.append((x, y))
    for x, y in sorted(spots, key=lambda spot: spot[1]):
        ball(image, x, y, size, size, colors)
    return image


def crop_items():
    image = blank()
    straw = palette("8d7f4a b8ab78 d8cfa2 ece4c4")
    for x, bend, tall in ((5, -2, 9), (7, 0, 10), (9, 2, 9)):
        for step in range(tall):
            dot(image, round(x + bend * (step / tall) ** 1.5), 15 - step, straw[1 if step % 2 else 2])
        stamp(image, x + bend + 1, 15 - tall + 3, palette("a58f52 cdbb80 e8dcae f3ecd0"), BARLEY_EAR)
    for x in range(5, 11):
        dot(image, x, 12, WOODY[2 if x < 8 else 1])
    save_ours(image, "item/barley")

    image = blank()
    for step in range(9):
        dot(image, 4 + step // 3, 15 - step, palette("5a873e 77a553")[step % 2])
        dot(image, 5 + step // 3, 15 - step, palette("42692f")[0])
    for x, y in ((8, 8), (6, 9), (10, 7)):
        stamp(image, x, y, palette("6e3416 a35a24 d08a42"), PLUME)
    save_ours(image, "item/millet")

    image = blank()
    pod = palette("3f6a22 5f8f30 85b347 aed068 d3e99a")
    for step in range(12):
        x, y = 2 + step, 4 + round(step * 0.75 + (step - 6) ** 2 * -0.05)
        for dy in range(-1 if 0 < step < 11 else 0, 4 if 1 < step < 10 else 3):
            dot(image, x, y + dy, pod[3 if dy == -1 else 1 if dy < 2 else 2 if dy == 2 else 0])
    for x, y in ((5, 6.5), (8, 9), (11, 11)):
        ball(image, x, y, 1.7, 1.7, pod[1:] + [palette("eef7c4")[0]])
    stalk(image, ((1, 3), (1, 2), (2, 2)), pod[0])
    save_ours(image, "item/peas")
    save_ours(grains("dried peas", palette("6d6a30 95924a b9b468 d5d08c ebe7b4"), 13, 1.7), "item/dried_peas")
    save_ours(grains("lentils", palette("4f2c16 7a4420 a8652f c98a4c e2b47c"), 18, 1.3), "item/lentils")
    save_ours(grains("kale seeds", palette("1c1714 352b26 54463e 75655a 97877a"), 14, 0.9), "item/kale_seeds")

    image = blank()
    blue = palette("1f3d3a 2f5650 48756a 6b9886 97bda6")
    for y in range(1, 13):
        half = (2, 4, 5, 6, 6, 6, 5, 5, 4, 3, 2, 1)[y - 1]
        for dx in range(-half, half + 1):
            if abs(dx) == half and y % 2:
                continue
            dot(image, 8 + dx, y, blue[4 if abs(dx) >= half - 1 and (dx + y) % 2 else 3 if dx < 0 else 1 if dx > 2 else 2])
    for y in range(3, 16):
        dot(image, 8, y, palette("a99ab0 c9bccb")[y % 2])
    for x, y in ((6, 5), (5, 4), (10, 5), (11, 4), (6, 9), (5, 8), (10, 9), (11, 8)):
        dot(image, x, y, palette("a99ab0")[0])
    save_ours(image, "item/kale")

    for name, skin, flesh in (("yam", "3d2616 5f3f27 83603f a5825a c4a37a", None), ("baked_yam", "2a180d 45291a 6b452a 8d6140 ab8058", "d99a4a f0c070")):
        image = blank()
        colors = palette(skin)
        for x, y, size in ((3.5, 11.5, 2.4), (6, 9.5, 3.1), (9, 7, 3.3), (11.5, 4.5, 2.5)):
            ball(image, x, y, size, size, colors)
        for x, y in ((4, 11), (6, 8), (8, 9), (10, 6), (11, 4)):
            dot(image, x, y, colors[1])
        if flesh:
            inside = palette(flesh)
            for step in range(5):
                dot(image, 5 + step, 10 - step, inside[1])
                dot(image, 6 + step, 10 - step, inside[0])
        save_ours(image, f"item/{name}")


def main():
    for name, draw, stages in (("wheat", wheat, 8), ("carrots", carrots, 4), ("potatoes", potatoes, 4), ("beetroots", beetroots, 4)):
        for stage in range(stages):
            save(draw(stage), f"block/{name}_stage{stage}")

    for name, draw, stages in (("barley", barley, 5), ("millet", millet, 5), ("peas", peas, 4), ("lentils", lentils, 4), ("yam", yam, 4)):
        for stage in range(stages):
            save_ours(draw(stage), f"block/{name}_stage{stage}")
    crop_items()
    save_ours(kale(False), "block/kale")
    save_ours(kale(True), "block/kale_ripe")

    # Not vanilla's, but the same grass.
    save_ours(barley(2), "block/wild_barley")
    save_ours(barley(4, wild=True), "block/wild_barley_ripe")
    for name, stage in (("wild_wheat_young", "young"), ("wild_wheat", "green"), ("wild_wheat_ripe", "ripe")):
        save_ours(wild_wheat(stage), f"block/{name}")


if __name__ == "__main__":
    main()
