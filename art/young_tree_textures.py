"""Textures of the poles that young trees give: a peeled thin trunk, its end, and the two items. Run from the project folder."""
import random
from PIL import Image

TEXTURES = "src/main/resources/assets/from-ashes/textures/"
BARK = [(74, 58, 42), (92, 73, 53), (110, 89, 65), (127, 104, 77), (142, 119, 90)]
WOOD = [(148, 118, 76), (170, 139, 93), (188, 157, 108), (202, 173, 124)]
HAZEL = [(70, 50, 34), (98, 70, 46), (122, 90, 60), (143, 109, 74), (160, 128, 92)]
rng = random.Random(4)


def pole():
    """Two poles next to each other, each eight wide and round: light in the middle, dark at its edges."""
    image = Image.new("RGBA", (16, 16))
    round_shade = [0, 1, 2, 3, 3, 3, 2, 1]
    for half in range(2):
        for x in range(8):
            y = 0
            while y < 16:
                run = rng.randint(2, 6)
                tone = max(0, min(4, round_shade[x] + rng.choice((0, 0, 0, 1, -1))))
                for at in range(y, min(16, y + run)):
                    image.putpixel(((half * 8 + x + 4) % 16, at), BARK[tone] + (255,))
                y += run
        # Where a twig was cut off.
        x, y = half * 8 + rng.randint(2, 4), rng.randint(3, 11)
        for dx, dy, color in ((0, 0, WOOD[2]), (1, 0, WOOD[1]), (0, 1, BARK[0]), (1, 1, BARK[0])):
            image.putpixel(((x + dx + 4) % 16, y + dy), color + (255,))
    return image


def pole_end():
    image = Image.new("RGBA", (16, 16), BARK[1] + (255,))
    for x in range(8):
        for y in range(8):
            across, down = abs(x - 3.5), abs(y - 3.5)
            away = max(across, down) + 0.35 * min(across, down)
            color = BARK[1] if away > 3.9 else WOOD[2] if away > 2.9 else WOOD[1] if away > 1.9 else WOOD[3] if away > 0.8 else WOOD[0]
            image.putpixel((x + 4, y + 4), color + (255,))
    return image


def pole_item():
    image = Image.new("RGBA", (16, 16))
    for i in range(14):
        x, y = 1 + i, 14 - i
        for dx, dy, tone in ((1, 0, 0), (0, 1, 0), (0, 0, 2 if i % 4 else 1), (0, -1, 3 if i % 5 else 4)):
            if 0 <= x + dx < 16 and 0 <= y + dy < 16:
                image.putpixel((x + dx, y + dy), BARK[tone] + (255,))
    for x, y, tone in ((1, 13, 3), (1, 14, 2), (2, 14, 1), (7, 7, 3)):
        image.putpixel((x, y), WOOD[tone] + (255,))
    return image


def hazel_rods():
    """A bunch like the willow's, but brown and without leaves."""
    image = Image.new("RGBA", (16, 16))
    for (x0, y0), (x1, y1), tone in (((1, 11), (12, 1), 1), ((2, 13), (14, 2), 3), ((4, 14), (15, 4), 2), ((3, 14), (11, 0), 4)):
        for i in range(24):
            x, y = round(x0 + (x1 - x0) * i / 23), round(y0 + (y1 - y0) * i / 23)
            image.putpixel((x, y), HAZEL[tone] + (255,))
            if y + 1 < 16 and not image.getpixel((x, y + 1))[3]:
                image.putpixel((x, y + 1), HAZEL[0] + (255,))
    for x, y in ((6, 6), (7, 7), (8, 8), (9, 9)):
        image.putpixel((x, y), (164, 158, 98, 255))
    return image


for name, image in {"block/pole": pole(), "block/pole_end": pole_end(), "item/pole": pole_item(), "item/hazel_rods": hazel_rods()}.items():
    image.save(TEXTURES + name + ".png")
