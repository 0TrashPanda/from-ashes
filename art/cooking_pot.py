"""The cooking pot: built by hand, so it is round and nowhere quite even. With what is in it, except fat (tallow.py), and the sticks it hangs from.
Run from the project folder: python art/cooking_pot.py
"""
import math
import random

from mesh import Mesh, lit, mix, rgb, wobble

BLOCK = "from-ashes:block/"
# Height and radius, from the foot to the rim, and down again on the inside.
OUTSIDE = ((0.0, 3.3), (0.9, 4.75), (2.6, 5.95), (4.6, 6.05), (6.3, 5.2), (7.1, 5.15), (7.9, 5.65))
RIM = ((7.9, 5.65), (8.4, 5.5), (8.4, 4.95))
INSIDE = ((8.4, 4.95), (7.1, 4.7), (5.0, 5.2), (2.4, 5.1), (0.9, 3.8), (0.9, 0.0))
SIDES = 12
# How high the food stands, and how far it reaches: just into the wall, so that there is never a gap.
FULL = 7.1
REACH = 4.9
SOOT = (38, 31, 28)

belly = wobble(3, 0.12)
lip = wobble(8, 0.13, (1, 3, 4))
smoke = wobble(21, 0.9, (2, 3, 7))


def uneven(turn, height):
    high = max(0.0, (height - 6.0) / 2.35)
    return lip(turn) * high, belly(turn) * min(1.0, height / 2)


def clay(mesh, soot, item=False):
    """An item is lit by the game as well, so its own light is only half as strong."""
    dark = (0.94, 0.92, 0.92) if item else (0.50, 0.47, 0.47)

    def outside(point, normal, ring, turn):
        color = lit((255, 255, 255), normal, dark)
        if soot:
            # Licked by the flames from below, higher in some places than in others.
            black = 1.0 - (point[1] - 0.6 - smoke(turn)) / 4.6
            color = mix(color[:3], SOOT, (0.30 if item else 0.86) * max(0.0, min(1.0, black))) + (255,)
        return color

    def inside(point, normal, ring, turn):
        light = (0.74 if item else 0.40) + (0.26 if item else 0.50) * max(0.0, point[1] / 8.0) ** 1.5
        return tuple(255 * light * c for c in (1.0, 0.96, 0.95)) + (255,)

    for profile, color, inward in ((OUTSIDE, outside, False), (RIM, lambda p, n, r, t: lit((255, 255, 255), n, (0.6, 0.57, 0.57)), False), (INSIDE, inside, True)):
        mesh.lathe("#clay", profile, color, sides=SIDES, wide=3.0, facets=not inward, uneven=lambda turn, ring, p=profile: uneven(turn, p[ring][0]), top=13.0 if inward else 16.0)
    # The foot, for whoever sees it hang.
    mesh.lathe("#clay", ((0.0, 0.0), (0.0, 3.3)), lambda p, n, r, t: (SOOT if soot else (120, 114, 114)) + (255,), sides=SIDES, flat=True)
    # Lugs that the cords go through.
    for side in (-1, 1):
        path = [(8 + side * out, up, 8.0) for out, up in ((5.2, 5.1), (6.5, 5.45), (6.5, 6.7), (5.0, 7.0))]
        mesh.stick("#clay", path, lambda part: 0.62 - 0.12 * math.sin(part * math.pi), lambda part, at: (250, 250, 250), sides=5, ends=False, dark=dark)


def surface(mesh, texture, color, height=lambda reach, turn: FULL, rings=(0.0, 0.35, 0.7, 1.0), layer="cutout", tint=-1, reach=REACH):
    """What is in the pot from above. `color(reach, turn)` gives rgba."""
    profile = [(0.0, reach * ring) for ring in reversed(rings)]
    mesh.lathe(texture, profile, lambda p, n, ring, turn: color(rings[len(rings) - 1 - ring], turn), uneven=lambda turn, ring: (height(rings[len(rings) - 1 - ring], turn), 0.0),
               layer=layer, tint=tint, flat=True, sides=SIDES)


def shore(reach, turn):
    """A little darker under the wall."""
    light = 255 * (1.0 - 0.28 * reach ** 4)
    return light, light, light, 255


def content(texture):
    return Mesh({"content": f"{BLOCK}{texture}", "food": f"{BLOCK}wax", "particle": f"{BLOCK}{texture}"})


def contents():
    water = content("pot_water")
    surface(water, "#content", shore)
    water.save("block/pottery/pot_water")
    dye = content("pot_dye")
    surface(dye, "#content", shore, tint=0)
    dye.save("block/pottery/pot_dye")

    rng = random.Random(5)
    pieces = (("9c4f3c", 2), ("cf8a3e", 2), ("8a9a4a", 2), ("d6c08c", 2))
    raw = content("pot_water")
    surface(raw, "#content", shore)
    stew = content("pot_stew")
    surface(stew, "#content", shore)
    for mesh, deep in ((raw, 0.0), (stew, 0.28)):
        spots = [(1.0 + i * 2.4, r) for i, r in enumerate((3.4, 1.2, 3.0, 2.2, 3.6, 3.2, 2.0, 3.5))]
        for i, (turn, out) in enumerate(spots):
            color = rgb(pieces[i % 4][0])
            if mesh is stew:
                color = mix(color, rgb("8a5426"), 0.35)
            size = 0.75 + 0.35 * rng.random()
            at = (8 + math.cos(turn) * out, FULL - deep, 8 + math.sin(turn) * out)
            mesh.lump("#food", at, (size, size * 0.65, size * (0.7 + 0.3 * rng.random())), color, rng, uneven=0.22, sides=6, dark=(0.6, 0.55, 0.55), shine=0.3)
    raw.save("block/pottery/pot_raw")
    stew.save("block/pottery/pot_stew")

    # Salt that the sea left: a crust that climbs up the wall.
    salt = content("pot_salt")
    crust = wobble(4, 0.25)
    surface(salt, "#content", lambda reach, turn: (255 * (0.93 - 0.25 * reach ** 3),) * 3 + (255,), lambda reach, turn: 1.7 + 0.9 * reach ** 3 + crust(turn) * reach, reach=5.3)
    for i in range(6):
        turn, out = i * 2.4, 0.8 + 0.5 * i
        salt.lump("#content", (8 + math.cos(turn) * out, 1.9, 8 + math.sin(turn) * out), (0.9, 0.55, 0.8), (245, 245, 245), rng, uneven=0.3, sides=6, dark=(0.75, 0.75, 0.78))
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

    # From the lug up, twice around the branch.
    cord = lambda part, at: (236, 226, 204)
    for side in (-1, 1):
        lug = (8 + side * 6.15, 6.35, 8.0)
        up = branch(8 + side * (5.6 + 0.3 * rng.random()))
        for z in (-0.28, 0.28):
            mesh.stick("#cord", [(lug[0], lug[1] - 0.7, 8 + z), (lug[0], lug[1] + 0.7, 8 + z * 1.6), (up[0] + z * 0.4, up[1] - 1.5, up[2] + z), (up[0] + z, up[1] - 0.2, up[2] + z * 2.2)],
                       lambda part: 0.22, cord, sides=3, ends=False, wide=1.0)
        for shift in (-0.3, 0.12):
            loop = [(up[0] + shift + 0.1 * math.sin(a), up[1] + 0.72 * math.cos(a), up[2] + 0.72 * math.sin(a)) for a in (math.tau * i / 5 for i in range(6))]
            mesh.stick("#cord", loop, lambda part: 0.21, cord, sides=3, ends=False, wide=1.0)
    mesh.save(f"block/pottery/pot_frame_{number + 1}")


def particles():
    """Bubbles are drawn pale: the game gives them the colour of what they come out of."""
    from PIL import Image

    from generate_textures import from_letters, save

    colors = {"o": (255, 255, 255, 200), "h": (255, 255, 255, 255), "i": (235, 235, 235, 70), "d": (170, 170, 170, 190)}
    frames = ("...... ...... ..oo.. ..dd.. ...... ......", "...... ..oo.. .ohio. .oiio. ..dd.. ......", ".oooo. ohhiio ohiiio oiiiio diiiid .dddd.", "o.oo.o ...... o....o o....o ...... d.dd.d")
    for i, text in enumerate(frames):
        save(from_letters(colors, text).crop((0, 0, 6, 6)), f"particle/pot_bubble_{i}")
    for i in range(3):
        rng = random.Random(60 + i)
        edge = wobble(60 + i, 0.9)
        image = Image.new("RGBA", (16, 16))
        for x in range(16):
            for y in range(16):
                depth = 6.2 + edge(math.atan2(y - 7.5, x - 7.5)) - math.hypot(x - 7.5, y - 7.5)
                if depth > 0:
                    image.putpixel((x, y), (246, 248, 250, round(235 * min(1.0, depth / 5.0) * (0.85 + 0.15 * rng.random()))))
        save(image, f"particle/steam_{i}")


def main():
    particles()
    for state, texture in (("wet", "clay_wet"), ("dry", "clay_dry"), ("fired", "pottery")):
        pot = Mesh({"clay": BLOCK + texture, "particle": BLOCK + texture})
        clay(pot, state == "fired")
        pot.save(f"block/pottery/pot_{state}")
        if state != "wet":
            pot = Mesh({"clay": BLOCK + texture, "particle": BLOCK + texture}, "from-ashes:item/low_block")
            clay(pot, state == "fired", item=True)
            pot.save(f"item/{'cooking' if state == 'fired' else 'unfired'}_pot")
    contents()
    for number in range(3):
        frame(number)


if __name__ == "__main__":
    main()
