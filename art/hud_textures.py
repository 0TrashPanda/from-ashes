"""Draws the small pictures around the hotbar. Run from the project root: python art/hud_textures.py"""
from pathlib import Path

from generate_textures import drawn, palette
from PIL import Image

DIET = Path(__file__).resolve().parent.parent / "src/main/resources/assets/from-ashes/textures/gui/sprites/diet"
SPRITES = Path(__file__).resolve().parent.parent / "src/main/resources/assets/from-ashes/textures/gui/sprites/hud"
OUTLINE, GLASS, SHINE = palette("1b1b1f 6d7176 b9bfc4")
# Dark, middle and light tone of the liquid, and how many of the nine rows of the tube it fills.
LIQUIDS = {
    "freezing": ("2f5f9c 4f8fd0 a5d3f5", 1),
    "cold": ("386a94 5a95bd a3c9dd", 2),
    "chilly": ("4c7a86 74a3aa b3d0cf", 4),
    "comfortable": ("55773f 7da05c b5cc92", 5),
    "hot": ("9a5a26 cf8237 efb976", 7),
    "overheated": ("8f2f22 cf4a31 f2936f", 9),
}


def thermometer(liquid, rows):
    dark, middle, light = palette(liquid)
    image = Image.new("RGBA", (9, 14))
    for y in range(14):
        for x in range(9):
            tube = 3 <= x <= 5 and 1 <= y <= 9
            bulb = 2 <= x <= 6 and 9 <= y <= 12 and not (x in (2, 6) and y in (9, 12)) or 3 <= x <= 5 and 8 <= y <= 12
            if tube or bulb:
                filled = bulb and y >= 9 or y > 9 - rows
                shade = (light if x == 3 else middle if x == 4 else dark) if filled else (SHINE if x == 3 else GLASS)
                image.putpixel((x, y), shade)
    image.putpixel((3, 10), light)
    solid = {(x, y) for x in range(9) for y in range(14) if image.getpixel((x, y))[3]}
    for x in range(9):
        for y in range(14):
            if (x, y) not in solid and any((x + dx, y + dy) in solid for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                image.putpixel((x, y), OUTLINE)
    return image


def save(image, name):
    SPRITES.mkdir(parents=True, exist_ok=True)
    image.save(SPRITES / f"{name}.png")


def small(colors, text):
    rows = text.split()
    return drawn(colors, text).crop((0, 0, len(rows[0]), len(rows)))


# Nine by nine, for the inventory. The empty ones are the same shapes, pressed into the panel.
FOODS = {
    "meat": ("3b1d14 7b3f22 a8603a cf8a5c f0dfc4", """
        ..000....
        .03320...
        0343220..
        0332210..
        0222110..
        .021100..
        ..00.040.
        ......040
        .......0."""),
    "fruit": ("3d0f12 8f1f22 c5302f e8635a 5d7a34", """
        .....0...
        ....044..
        ..00040..
        .0322200.
        033222210
        032222110
        032221110
        .0221110.
        ..00000.."""),
    "vegetables": ("4a2408 b85a14 e07d22 f5a94e 4f7d33", """
        ......4.4
        .....444.
        ....0044.
        ...03240.
        ..032220.
        ..02110..
        .032100..
        .0210....
        .00......"""),
    "grain": ("4d3a12 9c7a28 c9a43c ecd277 7c6a30", """
        ......030
        ....0.320
        ...032210
        ...02310.
        .032210..
        .02310...
        ..210....
        .4.......
        4........"""),
}


# Eighteen by eighteen, like vanilla's. Dark outline, light from the top left.
EFFECTS = {
    "fever_down": ("2a2115 5b4a2a 8c7544 b89f63 e0cb91 fff3cc", """
        ..................
        ........000.......
        .......04430......
        .......0..30......
        .......04430......
        .......0..20......
        .......04420......
        .......0..20......
        .......04410......
        .......0..10..0...
        .......03310.040..
        ......0433210030..
        .....043322210020.
        .....043222110010.
        .....033221110030.
        ......0222110.020.
        .......00000...0..
        .................."""),
    "bleeding": ("2b0709 5e1214 8f1d1c bb2d28 dc6257 f4b3a6", """
        ..................
        ........00........
        .......0330.......
        .......0320.......
        ......033220......
        ......043220......
        .....04332210.....
        .....04332210.....
        ....0443322210....
        ....0453322210..0.
        ....0453322210.030
        ....0443322210.020
        ..0..04332210.0420
        .030..022110..0310
        .0320..0000....00.
        04321.............
        03210.............
        .000.............."""),
    "fracture": ("2e2a22 6d6552 a39a80 cfc6ab ece6d2 fffdf2", """
        ..................
        .............000..
        ............04430.
        ..........0004530.
        .........044444200
        ........044444320.
        ........04444200..
        .......0.04320....
        ......030.020.0...
        .....04420.0.020..
        ....0444430.0420..
        ...0444443204420..
        .000444320.0420...
        044444320...00....
        034443200.........
        .0344320..........
        ..034320..........
        ...0000..........."""),
    "deep_wound": ("2b0709 5e1214 8f1d1c bb2d28 dc9a7e f0c3a6", """
        ..................
        ..............00..
        ............00440.
        ..........0044130.
        .........04411210.
        .......004122110..
        ......0441232110..
        .....0412332114...
        ....041233211400..
        ...041233211400...
        ..04123321140.....
        ..0123321140......
        .041232114002.....
        .04121114020......
        .0411440.0320.....
        ..04400..0320.....
        ...00.....00......
        .................."""),
    "stomach_sickness": ("2a2410 565a22 7a8230 9fa844 c4cb6a e3e6a2", """
        ..................
        .......000........
        ......03420.......
        ......03320.......
        ......03320.......
        .......0320.00....
        .......0332034 0..
        .......033334430..
        ......0333444433 0
        .....03334454433 0
        ....033334544333 0
        ...0333344443322 0
        ..033333333332220.
        ..03223 3332222 0.
        ..0320022222110...
        ..0320.0000000....
        ...00.............
        .................."""),
    "infection": ("2b1216 7e2a35 b0414a d3757a c2bd62 eceeb0", """
        ..................
        ..................
        .......00000......
        .....0033333000...
        ....033322233330..
        ...03322111222330.
        ..033221144112230.
        ..03221144451122 0
        ..03221444554112 0
        .03322144554411220
        .03221144544411220
        .0322114444411223 0
        ..03221144411223 0
        ..03322111112233 0
        ...033322222333 0.
        ....00333333300...
        ......0000000.....
        .................."""),
    "chill": ("182a3a 2f5571 4d7f9f 7fb0c9 b3d7e6 eef8fc", """
        ..................
        .......0000.......
        ......054430......
        ......042030......
        ......042030......
        ......041130......
        ......042030......
        ......041130......
        ......042030......
        ......041130......
        .....0040.0300....
        ....04400 000330..
        ....0430221 0320..
        ....0432221 1320..
        ....0432211 1320..
        ....0033211 2200..
        ......00222 200...
        ........0000......"""),
    "scurvy": ("2b1512 7a2f2f b04c4c d47a74 c9b98a f0e6c4", """
        ..................
        ..................
        ....0000000000....
        ..00333333333300..
        .0332222222222330.
        .0322112211221220.
        .0210550055001120.
        .02055540554 0110.
        ..0555405540.00...
        ..0044005540..0...
        ....00.0440.......
        ..000...00..000...
        .05540.0000.05540.
        .0554005554005540.
        .0211055540112210.
        .0322112211222230.
        ..00333333333300..
        ....0000000000...."""),
    "mending": ("1c2812 34491f 4c6a2d 69893f 8aab58 b8d088", """
        ..................
        ............0000..
        .........000443 0.
        .......00444 5320.
        ......04444 53320.
        .....04444533320..
        ....044445333220..
        ....04445333220...
        ...04 4533322 0...
        ...0445333220.....
        ...045333220......
        ...05333220.......
        ...0533220........
        ...053000.........
        ..0420............
        .0420.............
        .020..............
        ..0..............."""),
}


def effect(colors, text):
    image = Image.new("RGBA", (18, 18))
    rows = [row.replace(" ", "")[:18] for row in text.strip("\n").splitlines()]
    for y, row in enumerate(rows):
        for x, char in enumerate(row):
            if char != ".":
                image.putpixel((x, y), colors[int(char)])
    return image


def main():
    target = SPRITES.parent.parent.parent / "mob_effect"
    target.mkdir(parents=True, exist_ok=True)
    for name, (colors, text) in EFFECTS.items():
        effect(palette(colors), text).save(target / f"{name}.png")
    DIET.mkdir(parents=True, exist_ok=True)
    for name, (colors, text) in FOODS.items():
        small(palette(colors), text).save(DIET / f"{name}.png")
        small(palette("6f6f6f 9a9a9a 9a9a9a a3a3a3 8f8f8f"), text).save(DIET / f"{name}_empty.png")
    for name, (liquid, rows) in LIQUIDS.items():
        save(thermometer(liquid, rows), f"body_{name}")
    save(small(palette("1b1b1f cf8237 efb976"), "..0.. .020. 02120 00100 .010. .000."), "body_warming")
    save(small(palette("1b1b1f 4f8fd0 a5d3f5"), ".000. .020. 00100 02120 .010. ..0.."), "body_cooling")
    save(small(palette("1b1b1f 386a94 5a95bd b9dcef"), "..0.. ..0.. .020. .030. 03210 02110 .000."), "body_wet")
    drop = """
        ....0....
        ...030...
        ...030...
        ..03210..
        ..03210..
        .0342210.
        .0322110.
        ..02110..
        ...000..."""
    full = small(palette("000000 2d5f9a 3f7fc0 6aa9e0 cfe9fa"), drop)
    save(full, "water_full")
    half = full.copy()
    half.paste((0, 0, 0, 0), (0, 0, 4, 9))
    save(half, "water_half")
    save(small(palette("000000 282828 282828 282828 282828"), drop), "water_empty")


if __name__ == "__main__":
    main()
