"""The clay vessels: the cooking pot, the jar, the jug and the bowl, all squares with cut corners in a few steps. With what is in the pot, except fat (tallow.py),
and the sticks it hangs from.
Run from the project folder: python art/cooking_pot.py

The textures are drawn by hand in few colours, like vanilla's cauldron: light on the lip and the shoulder, dark in the neck and at the foot.
"""
import json
import math
import random

from PIL import Image, ImageOps

from generate_textures import from_letters, layered, palette, save, tempered
from mesh import MODELS, Mesh, full, mix, outline, rgb, shade

BLOCK = "from-ashes:block/"
# From the middle to the side: the foot, the belly, the neck and the lip. How high each of them ends.
FOOT, BELLY, NECK, LIP = 5, 6, 5, 6
FOOT_TOP, BELLY_TOP, NECK_TOP, TOP = 1, 5, 6, 7
# The surface of what is in it: as high as the neck, one pixel below the edge of the lip. A hair more, or the two would flicker.
FULL = 6.1
INSIDE = 5

# From the lip down to the foot. The outer columns are for the cut corners, s and S are soot.
SIDE = """
        ccddddcccbbccccd
        bbcccccddddccbbb
        aabbbbaaaabbbaaa
        bcccddddcccccbbc
        bbbccccccdddccbb
        aabbbbcccbbbbbaa
        aaaabbbbaaaabbaa
        ccddddcccbbccccd
        bbcccccddddccbbb
        cdddccdddeeddccc
        aazzzaaazzzzaaaz
        ccdddcddeeeddccb
        bcccddddccccdccb
        bbccccbbcccccsbb
        sbssbbbsssbbsssb
        SSssSSSSsSSSssSS"""
CLAY = {"wet": "626a71 6e767c 798187 858c91 93999c", "dry": "9b978f a6a29a b0ada4 bab7ae c5c2b9", "fired": "744029 844b31 92573a 9f6343 ad7150"}


# The others, from the top down, for each height the tones that alternate there. The jar has a line scratched around it.
ROWS = {
    "jar": "ede dcd ede cbc zaz ede eded dcdd aaba dcdc cdcc ccbc bcbc bbab aaza",
    "jug": "ede bab cbc bcb ded edde dcdd ccdc bcbc bbab aaza",
    "bowl": "edde dcdc cbcb abab aaza",
}
TEMPER = {"wet": "c9c3b4 45423d", "dry": "ece7da 6f6a61"}


def rows(name, tones):
    """In streaks of a few pixels, as fingers leave them."""
    rng = random.Random(sum(map(ord, name)))
    image = Image.new("RGBA", (16, 16), tones["b"])
    lines = ROWS[name].split()
    for i, letters in enumerate(lines):
        x = 0
        while x < 16:
            tone = rng.choice(letters)
            for _ in range(rng.randint(2, 4)):
                if x < 16:
                    image.putpixel((x, 16 - len(lines) + i), tones[tone])
                x += 1
    return image


def textures():
    for state, colors in CLAY.items():
        tones = dict(zip("abcde", palette(colors)))

        def darker(part, to=(30, 24, 24)):
            return tuple(round(c) for c in mix(tones["a"][:3], to, part)) + (255,)

        tones |= {"z": darker(0.25), "y": darker(0.4), "x": darker(0.52), "s": darker(0.5) if state == "fired" else tones["a"], "S": darker(0.72) if state == "fired" else darker(0.2)}
        made = {"pot_side": from_letters(tones, SIDE)} | {f"{name}_side": rows(name, tones) for name in ROWS}
        rng = random.Random(3)
        top, inner = Image.new("RGBA", (16, 16)), Image.new("RGBA", (16, 16))
        for x in range(16):
            for y in range(16):
                dx, dy = abs(x - 7.5), abs(y - 7.5)
                out = max(dx, dy, (dx + dy) - 3)
                # The lip is light, the ledge of the neck inside it is dark.
                top.putpixel((x, y), tones[rng.choice("ddded" if out > 4.6 else "aaaba")])
                inner.putpixel((x, y), tones[rng.choice("zzzaz" if out > 3.6 else "zyyzy" if out > 2 else "yxyyx")])
        # The walls inside, from the lip down.
        wall = Image.new("RGBA", (16, 16))
        for y in range(16):
            letters = ("ccbcc", "bbabb", "zazzz", "zzyzz", "yzyyz", "yyyxy", "xyxxy", "xxxxx")[y % 8]
            for x in range(16):
                wall.putpixel((x, y), tones[rng.choice(letters)])
        made |= {"pot_top": top, "pot_floor": inner, "pot_inside": wall}
        for name, image in made.items():
            save(image, f"block/{name}_{state}")
            if state in TEMPER:
                # Once more upside down, or the low vessels would get almost no grit.
                grit = tempered(ImageOps.flip(tempered(image, *palette(TEMPER[state]))), *palette(TEMPER[state])) if "side" in name else ImageOps.flip(tempered(image, *palette(TEMPER[state])))
                save(ImageOps.flip(grit), f"block/{name}_{state}_tempered")


BASE = {"wet": "clay_wet", "dry": "clay_dry", "fired": "pottery"}
# For each step half its width, its corner, and how high it ends.
STEPS = {
    "jar": ((4, 2, 2), (5, 2, 9), (4, 2, 10), (3, 1, 11), (4, 2, 13), (1, 0.5, 15)),
    "jug": ((3, 1, 1), (4, 2, 6), (3, 1, 7), (2, 1, 10), (3, 1, 11)),
    "bowl": ((2, 1, 1), (3, 1, 2), (4, 2, 5)),
}


def boxed(mesh, x0, y0, z0, x1, y1, z1, light, top="#top"):
    sides = [(x0, z0), (x0, z1), (x1, z1), (x1, z0)][::-1]
    mesh.wall("#side", sides, y0, y1, light=light)
    mesh.cover(top, sides, y1, light=light)
    mesh.cover("#side", sides, y0, up=False, light=light)


def vessel(name, state, item=None):
    """The jar, the jug and the bowl: steps on top of each other, and a hollow in the last one."""
    def textures_of(more):
        return {"side": f"{BLOCK}{name}_side_{state}{more}", "top": f"{BLOCK}{BASE[state]}{more}", "floor": f"{BLOCK}pot_floor_{state}{more}",
                "inside": f"{BLOCK}pot_inside_{state}{more}", "particle": f"{BLOCK}{BASE[state]}{more}"}

    mesh = Mesh(textures_of(""))
    light = full if item else shade
    low, before = 0, None
    for half, corner, high in STEPS[name]:
        shape = outline(half, corner)
        mesh.wall("#side", shape, low, high, light=light)
        if before is None:
            mesh.cover("#floor", shape, 0, up=False, light=light)
        elif before[0] > half:
            mesh.rim("#top", outline(*before), shape, low, light=light)
        else:
            mesh.rim("#side", shape, outline(*before), low, up=False, light=light)
        low, before = high, (half, corner)
    if name == "jar":
        mesh.cover("#top", outline(*before), low, light=light)
    else:
        inner, floor = (outline(3, 1), 2) if name == "bowl" else (outline(2, 1), 8)
        mesh.rim("#top", outline(*before), inner, low, light=light)
        mesh.wall("#inside", inner, floor, low, inward=True, light=light, lower=low - 8)
        mesh.cover("#floor", inner, floor, light=light)
    if name == "jug":
        # The handle, from the neck out and down to the belly.
        for part in ((10, 8, 7.5, 14, 9, 8.5), (13, 4, 7.5, 14, 8, 8.5), (12, 4, 7.5, 13, 5, 8.5)):
            boxed(mesh, *part, light)
    mesh.save(f"item/{item}" if item else f"block/pottery/{name}_{state}")
    if state in TEMPER and not item:
        temper(f"{name}_{state}", textures_of("_tempered"))


def lamp():
    """The fat in the bowl of a lamp, and the panes of mica on its rim. The bowl is the one to eat from, and pottery_models.py makes the wick."""
    for lumps, height in ((1, 2.4), (2, 3.2), (3, 4)):
        fat = Mesh({"fat": f"{BLOCK}lamp_fat", "particle": f"{BLOCK}lamp_fat"})
        fat.cover("#fat", outline(3, 1), height)
        fat.save(f"block/lamp/fat_{lumps}")
    panes = Mesh({"pane": f"{BLOCK}lamp_shade", "particle": f"{BLOCK}lamp_shade"})
    ring = outline(3.5, 1.5)
    for (x0, z0), (x1, z1) in zip(ring, ring[1:] + ring[:1]):
        wide = math.hypot(x1 - x0, z1 - z0) / 2
        points = [(x0, 10.5, z0), (x0, 4.5, z0), (x1, 4.5, z1), (x1, 10.5, z1)]
        for way in (1, -1):
            panes.quad("#pane", points, [(8 - wide, 5), (8 - wide, 11), (8 + wide, 11), (8 + wide, 5)], [full(None)] * 4, ((z1 - z0) * way, 0, (x0 - x1) * way), "translucent")
    panes.save("block/lamp/shade")


def temper(name, names):
    """The same shape with grit in the clay."""
    model = {"parent": f"from-ashes:block/pottery/{name}", "textures": names}
    (MODELS / f"block/pottery/{name}_tempered.json").write_text(json.dumps(model, indent=1) + "\n", newline="\n")


def pot(state, item=False):
    names = {name: f"{BLOCK}pot_{name}_{state}" for name in ("side", "top", "floor", "inside")}
    mesh = Mesh(names | {"particle": f"{BLOCK}pot_side_{state}"}, "from-ashes:item/low_block" if item else "minecraft:block/block")
    light = full if item else shade
    low = 0
    for half, high in ((FOOT, FOOT_TOP), (BELLY, BELLY_TOP), (NECK, NECK_TOP), (LIP, TOP)):
        mesh.wall("#side", outline(half), low, high, light=light)
        low = high
    mesh.cover("#floor", outline(FOOT), 0, up=False, light=light)
    mesh.rim("#floor", outline(BELLY), outline(FOOT), FOOT_TOP, up=False, light=light)
    mesh.rim("#top", outline(BELLY), outline(NECK), BELLY_TOP, light=light)
    mesh.rim("#top", outline(LIP), outline(NECK), NECK_TOP, up=False, light=light)
    mesh.rim("#top", outline(LIP), outline(INSIDE), TOP, light=light)
    # Inside: down from the lip, over the ledge of the neck, to the floor.
    mesh.wall("#inside", outline(INSIDE), NECK_TOP, TOP, inward=True, light=light)
    mesh.rim("#top", outline(INSIDE), outline(4), NECK_TOP, light=light)
    mesh.wall("#inside", outline(4), BELLY_TOP, NECK_TOP, inward=True, light=light)
    mesh.wall("#inside", outline(INSIDE), FOOT_TOP, BELLY_TOP, inward=True, light=light)
    mesh.cover("#floor", outline(INSIDE), FOOT_TOP, light=light)
    # The ears that the cords go around.
    for x in (1, 13):
        ear = [(x, 7), (x, 9), (x + 2, 9), (x + 2, 7)][::-1]
        mesh.wall("#side", ear, 3, 5, light=light)
        mesh.cover("#top", ear, 5, light=light)
        mesh.cover("#side", ear, 3, up=False, light=light)
    mesh.save((f"item/{'cooking' if state == 'fired' else 'unfired'}_pot") if item else f"block/pottery/pot_{state}")
    if state in TEMPER and not item:
        temper(f"pot_{state}", {name: f"{texture}_tempered" for name, texture in names.items()} | {"particle": f"{BLOCK}pot_side_{state}_tempered"})


def content(texture, **more):
    return Mesh({"content": f"{BLOCK}{texture}", "particle": f"{BLOCK}{texture}"} | {name: BLOCK + other for name, other in more.items()})


# Pieces of food in the stew: meat, roots and greens.
STEW = """
        ................
        ................
        ................
        .....m...g......
        ....mMm.....r...
        .....m..rr..R...
        ...g....RR....g.
        ..........mm....
        ...rr....mMMm...
        ...RR..g..mm....
        ............g...
        ....g..mM.......
        .......Mm..rr...
        .....r.....RR...
        ................
        ................"""


def contents():
    water = content("pot_water")
    water.cover("#content", outline(INSIDE), FULL)
    water.save("block/pottery/pot_water")
    dye = content("pot_dye")
    dye.cover("#content", outline(INSIDE), FULL, tint=0)
    dye.save("block/pottery/pot_dye")
    stew = layered("pot stew", palette("85522a 8f5b2f 986435 a16d3c"), (14, 32, 36, 18), ((4, 4, 0.5), (2, 1, 0.5), (1, 1, 0.2)))
    food = from_letters(dict(zip("mMrRgG", palette("7a3a26 9c4f3c cf8a3e b06f2c 8a9a4a 6d7d38"))), STEW)
    stew.paste(food, (0, 0), food)
    save(stew, "block/pot_stew")
    mesh = content("pot_stew")
    mesh.cover("#content", outline(INSIDE), FULL)
    mesh.save("block/pottery/pot_stew")

    rng = random.Random(5)
    raw = content("pot_water", food="wax")
    raw.cover("#content", outline(INSIDE), FULL)
    for i, out in enumerate((3.2, 1.0, 3.0, 2.2, 3.4, 3.2, 1.8, 3.3)):
        turn, color = 1.0 + i * 2.4, ("9c4f3c", "cf8a3e", "8a9a4a", "d6c08c")[i % 4]
        raw.chunk("#food", (8 + math.cos(turn) * out, FULL, 8 + math.sin(turn) * out), tuple(0.65 + 0.35 * rng.random() for _ in range(3)), rgb(color), rng)
    raw.save("block/pottery/pot_raw")

    # Salt that the sea left on the floor, heaped a little.
    salt = content("pot_salt")
    low = FOOT_TOP
    for half, corner, high in ((INSIDE, 2, 2), (3, 1, 3)):
        salt.wall("#content", outline(half, corner), low, high)
        salt.cover("#content", outline(half, corner), high)
        low = high
    salt.save("block/pottery/pot_salt")


def frame(number):
    """Two forked sticks beside the fire and a branch across them. Every frame stands a little turned, so that two in a row are still two."""
    rng = random.Random(40 + number)
    mesh = Mesh({"bark": f"{BLOCK}fire_stick", "end": f"{BLOCK}pole_end", "cord": f"{BLOCK}snare_cord", "particle": f"{BLOCK}fire_stick"})
    turn = (1.7, -1.5, 1.1)[number]
    # Lighter and darker wood.
    tones = [mix(rgb("fff4e4"), rgb("cdb9a4"), rng.random()) for _ in range(3)]

    def bark(tone):
        def color(part, at):
            return mix(tone, (74, 66, 62), 0.9 * (1.0 - (at[1] + 15.0) / 9.0))
        return color

    def bent(a, b, much, count=6):
        shifts = [(0.0, 0.0, 0.0)] + [tuple((rng.random() - 0.5) * much for _ in range(3)) for _ in range(count - 2)] + [(0.0, 0.0, 0.0)]
        return [tuple(p + (q - p) * i / (count - 1) + s for p, q, s in zip(a, b, shifts[i])) for i in range(count)]

    crotch = []
    for side in (-1, 1):
        foot = (8 + side * (7.5 + 0.3 * rng.random()), -16.4, 8 + side * turn * 1.35)
        fork = (8 + side * 7.35, 11.0 + 0.6 * rng.random(), 8 + side * turn)
        mesh.stick("#bark", bent(foot, fork, 0.75), lambda part: 0.68 - 0.16 * part, bark(tones[side]), roll=rng.random(), ends=False)
        for tine, tall in ((-1, 3.2 + rng.random()), (1, 2.3 + rng.random())):
            tip = (fork[0] + side * 0.3 * rng.random(), fork[1] + tall, fork[2] + tine * (1.15 + 0.35 * rng.random()))
            elbow = (fork[0], fork[1] + 0.9, fork[2] + tine * 0.75)
            mesh.stick("#bark", [fork, elbow, tip], lambda part: 0.5 - 0.14 * part, bark(tones[side]), roll=rng.random())
        crotch.append((fork[0], fork[1] + 1.35, fork[2]))
    left, right = crotch
    slope = [(b - a) / (right[0] - left[0]) for a, b in zip(left, right)]
    middle = [(rng.random() - 0.5) * 0.5 for _ in range(5)]

    def branch(x):
        i = max(0.0, min(3.999, (x - left[0]) / (right[0] - left[0]) * 4))
        bend = middle[int(i)] + (middle[int(i) + 1] - middle[int(i)]) * (i % 1)
        return x, left[1] + slope[1] * (x - left[0]) + bend, left[2] + slope[2] * (x - left[0]) + bend * 0.7

    out = 1.0 + 0.9 * rng.random(), 1.0 + 0.9 * rng.random()
    first, last = left[0] - out[0], right[0] + out[1]
    mesh.stick("#bark", [branch(first + (last - first) * i / 8) for i in range(9)], lambda part: 0.62 - 0.14 * part, lambda part, at: tones[0], roll=0.4)

    # Around the ear, up past the lip, and twice around the branch.
    cord = lambda part, at: (236, 226, 204)
    for side in (-1, 1):
        ear = 8 + side * 6.5
        up = branch(8 + side * (5.8 + 0.3 * rng.random()))
        mesh.stick("#cord", [(ear, 5.15, 6.85), (ear, 2.85, 6.85), (ear, 2.85, 9.15), (ear, 5.15, 9.15), (ear, 5.15, 6.85)], lambda part: 0.22, cord, sides=3, ends=False, wide=1.0)
        for z in (-0.28, 0.28):
            mesh.stick("#cord", [(ear, 5.1, 8 + z), (ear, 7.0, 8 + z), (up[0] + z * 0.4, up[1] - 1.5, up[2] + z), (up[0] + z, up[1] - 0.2, up[2] + z * 2.2)],
                       lambda part: 0.22, cord, sides=3, ends=False, wide=1.0)
        for shift in (-0.3, 0.12):
            loop = [(up[0] + shift + 0.1 * math.sin(a), up[1] + 0.72 * math.cos(a), up[2] + 0.72 * math.sin(a)) for a in (math.tau * i / 5 for i in range(6))]
            mesh.stick("#cord", loop, lambda part: 0.21, cord, sides=3, ends=False, wide=1.0)
    mesh.save(f"block/pottery/pot_frame_{number + 1}")


def particles():
    """Bubbles are drawn pale: the game gives them the colour of what they come out of."""
    colors = {"o": (255, 255, 255, 200), "h": (255, 255, 255, 255), "i": (235, 235, 235, 70), "d": (170, 170, 170, 190)}
    frames = ("...... ...... ..oo.. ..dd.. ...... ......", "...... ..oo.. .ohio. .oiio. ..dd.. ......", ".oooo. ohhiio ohiiio oiiiio diiiid .dddd.", "o.oo.o ...... o....o o....o ...... d.dd.d")
    for i, text in enumerate(frames):
        save(from_letters(colors, text).crop((0, 0, 6, 6)), f"particle/pot_bubble_{i}")
    # Steam: a few pale pixels, thinner at the edge.
    for i, text in enumerate(("..oo.... .ohho... ohhhhoo. ohhhhho. .ohhhhho ..ohhho. ...ohho. ....oo..", "...oo... ..ohho.. .ohhhho. ohhhhhho .ohhhhho .ohhhho. ..ohoo.. ...o....", "........ ..ooo... .ohhhoo. ohhhhhho ohhhhho. .ohhhho. ..ooho.. ....o...")):
        save(from_letters({"o": (246, 248, 250, 105), "h": (246, 248, 250, 205)}, text).crop((0, 0, 8, 8)), f"particle/steam_{i}")


# Drawn icons for the clay vessels in the inventory. Set to False and run this script to see the models there again.
DRAWN_ICONS = True
POT_ICON = """
        ................
        ................
        ................
        ...1111111111...
        .11eeeddddccc00.
        .1edxxxxxxxxdc0.
        .1dxxyyyyyyxxb0.
        .1eeeddddddccb0.
        1d0aaaaaaaaaa0b0
        1c1eedddcccbb0a0
        .01eddddcccbba0.
        .00dcdccbbbaa00.
        ..00csccbbsa00..
        ....00000000....
        ................
        ................"""
JAR_ICON = """
        ......1110......
        ......1dc0......
        ...1111111100...
        ...1eeddddcb0...
        ...0bbbbaaaa0...
        ....0xxxxxx0....
        ..11eedddccc00..
        .1eeedddccccbb0.
        .1eddddcccccbb0.
        .1dddcccccbbba0.
        .1ddcccdccbbaa0.
        .1dccccbbbbbaa0.
        .01cccbbbbbaa00.
        ..00bbbbaaaa00..
        ....00000000....
        ................"""

JUG_ICON = """
        ................
        ...1111111......
        ..1dxxxxxc0.....
        ..1eddddcb0.....
        ...0aaaaa0000...
        ....1dcb01dcc0..
        ...11dcb00.0c0..
        ..1eedccbb0.0b0.
        .1eedddccbb00b0.
        .1edddcccbb0cb0.
        .1eddccccbbbb0..
        .1ddccccbbba0...
        .1dcccccbbaa0...
        ..0ccbbbbaa0....
        ...000000000....
        ................"""

# As the fired one in generate_textures.py, which is drawn there with everything that can be in it.
BOWL_ICON = """
        ................
        ................
        ................
        ................
        ................
        .....111111.....
        ...11xyyxxx11...
        ..1xxyaayxxxx0..
        ..1bbxxyyxxbb0..
        ..1ecbbbbbbca0..
        ...yeeeeeeca0...
        ....00ceec00....
        ......0000......
        ................
        ................
        ................"""


def icons():
    """The inventory shows the drawing; the hand, the ground and an item frame show the model."""
    outlines = {"dry": "5c5850 7a766c 4a4741 5f5b53", "fired": "3b1d12 5f2f20 2f160f 45241a"}
    items = (("cooking_pot", "fired", POT_ICON, "item/cooking_pot"), ("unfired_pot", "dry", POT_ICON, "item/unfired_pot"),
             ("jar", "fired", JAR_ICON, "item/jar"), ("unfired_jar", "dry", JAR_ICON, "item/unfired_jar"),
             ("jug", "fired", JUG_ICON, "item/jug"), ("unfired_jug", "dry", JUG_ICON, "item/unfired_jug"), ("unfired_bowl", "dry", BOWL_ICON, "item/unfired_bowl"))
    for name, state, text, model in items:
        dark = palette(outlines[state])
        tones = dict(zip("abcde", palette(CLAY[state]))) | dict(zip("01xy", dark))
        tones["s"] = dark[3] if state == "fired" else tones["a"]
        save(from_letters(tones, text), f"item/{name}")
        flat = {"parent": "minecraft:item/generated", "textures": {"layer0": f"from-ashes:item/{name}"}}
        (MODELS / f"item/{name}_icon.json").write_text(json.dumps(flat, indent=1) + "\n", newline="\n")
        shape = {"type": "minecraft:model", "model": f"from-ashes:{model}"}
        drawn = {"type": "minecraft:select", "property": "minecraft:display_context",
                 "cases": [{"when": "gui", "model": {"type": "minecraft:model", "model": f"from-ashes:item/{name}_icon"}}], "fallback": shape}
        (MODELS.parent / f"items/{name}.json").write_text(json.dumps({"model": drawn if DRAWN_ICONS else shape}, indent=1) + "\n", newline="\n")


def main():
    particles()
    icons()
    textures()
    for state in CLAY:
        pot(state)
        if state != "wet":
            pot(state, item=True)
    for name in STEPS:
        for state in CLAY:
            vessel(name, state)
        vessel(name, "dry", f"unfired_{name}")
    for name in ("jar", "jug"):
        vessel(name, "fired", name)
    lamp()
    contents()
    for number in range(3):
        frame(number)


if __name__ == "__main__":
    main()
