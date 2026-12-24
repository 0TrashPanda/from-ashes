"""Redraws vanilla's crops in the hand of the wild plants. Run from the project root: python art/crop_textures.py

A field is many separate plants, not a carpet: each stage starts as tufts with ground between them, and what is ripe
differs from what is not by its colour as well as by its height.
"""
import re

from generate_textures import WILD_PLANTS, from_letters, palette
from generate_textures import save as save_ours
from plant_textures import blank, dot, stamp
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


def main():
    for name, draw, stages in (("wheat", wheat, 8), ("carrots", carrots, 4), ("potatoes", potatoes, 4), ("beetroots", beetroots, 4)):
        for stage in range(stages):
            save(draw(stage), f"block/{name}_stage{stage}")

    # Not vanilla's, but the same grass.
    for name, stage in (("wild_wheat_young", "young"), ("wild_wheat", "green"), ("wild_wheat_ripe", "ripe")):
        save_ours(wild_wheat(stage), f"block/{name}")


if __name__ == "__main__":
    main()
