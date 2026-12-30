"""The moose, for animals.py. A giant on long, thin, pale legs: all the weight is in front, under a hump that is higher than anything else.
The belly rises and the back falls towards light hindquarters, the nose hangs over the mouth, and the bull carries two bowls of bone."""
from shaping import *

BULL = palette("15100c 1c1510 241b14 2d2219 372a1f 433326 503e2f 5e4a39 6d5745 7d6653 8e7762")
COW = palette("241a13 2f2219 3b2b20 483528 564031 644c3b 735946 836753 947762 a58872 b59a84")
CALF = palette("4a2a19 5a3420 6a3f27 7a4a2e 8a5636 99633f a7714a b48059 c08f69")
LEG = palette("4a4036 5a4f43 6b5f51 7c6f60 8d8070 9d9080 ac9f8f baae9f")
MUZZLE = palette("2b221c 3a2f27 4a3d33 5b4c40 6c5b4d 7d6b5c 8e7c6c 9f8d7d")
ANTLER = palette("5f4a34 77603f 90764f a68b63 b99f78 cab38e d9c5a4 e6d6ba f1e6d0")
VELVET = palette("4a392e 5a4638 6b5443 7b624e 8b715b 9b806a")
HOOF = palette("14100e 1f1916 2c2520")
BLACK = palette("0b0807")[0]
GLINT = palette("9a8672")[0]
IRIS = palette("3c281c")[0]

BODY = (0, -5, 0)
FRONT, HIND = (4.6, -1, -11), (4.0, -4, 10)


def on(middle, pivot, *boxes, turn=(0, 0, 0), **children):
    """A part whose place is given in the whole animal, not in the part that it hangs on."""
    return part([p - m for p, m in zip(pivot, middle)], *boxes, turn=turn, **children)


def mass(at, size, cut, name, blunt=False):
    """A rounded lump: boxes inside each other, the widest the lowest, so that it has no hard corners. A blunt one has a flat end."""
    x, y, z = at
    w, h, d = size
    steps = {1: ((0, 1), (1, 0)), 2: ((0, 2), (1, 1), (2, 0)), 3: ((0, 3), (1, 1.5), (3, 0)), 4: ((0, 4), (1, 2), (2, 1), (4, 0))}[cut]
    # Each a little shorter than the next, so that no two ends lie in the same plane.
    order = steps if blunt else reversed(steps)
    return [box((x + i, y + j, z + (0.15 if blunt else 0.5) * k), (w - 2 * i, math.floor(h - 2 * j), d - (0 if blunt else k)), 0, name) for k, (i, j) in enumerate(order)]


def tufts(wide, long, *heights):
    """A mane: solid locks of different heights behind each other."""
    each = long / len(heights)
    return [box((-wide / 2 + 0.5 * (i % 2), -h, i * each - long / 2), (wide - i % 2, math.ceil(h) + 1, math.ceil(each)), -0.05, "tuft") for i, h in enumerate(heights)]


# ---------------------------------------------------------------- antlers


def flute(number, turn, height, inner, outer, bend, long):
    """One ray of the palm: it starts at the beam, bends up towards the edge, and most run out into a point that gets thinner. The rays
    lie over each other like the fingers of a hand, so that no edge runs along the whole palm."""
    tip = {}
    if long:
        tip = {f"left_point_{number}": part((outer[0] - 0.8, 0, 0), box((-1, -1, -1), (3, 2, 2), -0.2, "point"), turn=(0, 0, -10),
            **{f"left_tip_{number}": part((1.8, 0, 0), box((-0.6, -0.5, -0.5), (max(1, long - 2), 1, 1), 0.2, "tip"), box((long - 2.8, -0.5, -0.5), (2, 1, 1), -0.12, "end"), turn=(0, 0, -12))})}
    return {f"left_flute_{number}": part((0, height, 0), box((0, -1, -inner[1] / 2), (inner[0], 2, inner[1]), -0.2, "flute"), turn=turn,
        **{f"left_edge_{number}": part((inner[0] - 0.7, 0, 0), box((0, -0.5, -outer[1] / 2), (outer[0], 1, outer[1]), 0.22, "edge"), turn=(0, 0, -bend), **tip)})}


def palm():
    """A bowl of seven rays, of which no two are equally long, and a small hand of three that reaches forward over the face."""
    return dict(
        left_palm=part((4.4, 0, 0.4), turn=(24, 0, -14),
            **flute(1, (-6, 58, -2), -0.1, (5, 4), (3, 3), 30, 3), **flute(2, (-4, 36, -4), 0.15, (6, 4), (4, 4), 26, 5), **flute(3, (-2, 15, -5), -0.05, (7, 5), (4, 4), 24, 4),
            **flute(4, (2, -5, -5), 0.2, (7, 5), (5, 4), 28, 5), **flute(5, (3, -25, -5), 0, (7, 4), (4, 4), 25, 3), **flute(6, (5, -46, -3), 0.25, (6, 4), (4, 3), 27, 5), **flute(7, (6, -70, -1), 0.05, (5, 4), (2, 3), 24, 3)),
        left_hand=part((3.6, 0, -0.6), turn=(-14, -8, -12), **flute(8, (0, 104, 0), 0.1, (4, 3), (2, 2), 16, 4), **flute(9, (0, 78, 0), -0.1, (5, 3), (2, 3), 20, 5), **flute(0, (0, 52, 0), 0.2, (4, 3), (2, 2), 18, 2)))


def shovel(level):
    """The left one: a round beam to the side, then the bowl, which opens to the front and rises to the outside."""
    return part((3, -3, -1.5), box((-0.5, -1.5, -1.5), (6, 3, 3), 0, "beam"), turn=(level, 0, 0), **palm())


def soft_ray(number, turn, long, wide, knob):
    """Thick and round, and it ends in a knob instead of a point."""
    return {f"left_soft_ray_{number}": part((0, 0, 0), box((0, -1, -wide / 2), (long, 2, wide), 0.3 + 0.06 * (number % 2), "soft"), turn=turn,
        **{f"left_soft_edge_{number}": part((long - 0.8, 0, 0), box((0, -1, -wide / 2 + 0.5), (3, 2, wide - 1), 0.2, "soft"), box((2, -1, -1), (knob, 2, 2), 0.05, "knob"), turn=(0, 0, -26))})}


def soft_shovel(level):
    """In summer: short, thick, round and covered in skin."""
    return part((3, -3, -1.5), box((-0.5, -1.5, -1.5), (6, 3, 3), 0.2, "beam"), turn=(level, 0, 0),
        left_soft_palm=part((4.4, 0, 0.2), turn=(24, 0, -16),
            **soft_ray(1, (-5, 44, -3), 4, 4, 2), **soft_ray(2, (-2, 14, -5), 6, 4, 3), **soft_ray(3, (2, -16, -5), 6, 4, 2), **soft_ray(4, (5, -48, -3), 5, 4, 3)),
        left_soft_hand=part((3.6, 0, -0.6), turn=(-14, -8, -10), **soft_ray(5, (0, 86, 0), 4, 3, 2)))


def shed_antler():
    """The block of one that has fallen off, made of the same rays, lying on its back: a model with elements, and its texture."""
    size = 64
    parts = {"left_antler": part((0, 0, 0), box((-1.5, -1.5, -1.5), (7, 3, 3), 0, "beam"), box((-2, -2, -2), (2, 4, 4), -0.2, "beam"), turn=(-16, 0, 12), **palm())}
    lay_out(parts, size, size)
    image = paint(parts, antler_coat, size, size)
    small, elements = 0.82, []
    sides = {"top": "up", "bottom": "down", "front": "south", "back": "north"}

    def visit(level, chain):
        for piece in level.values():
            here = chain + [(piece["pivot"], piece["rotation"], 1.0)]
            # Up is down in an animal, so the whole is turned around x.
            place = [small * c * f for c, f in zip(placed((0, 0, 0), here), (1, -1, -1))]
            x, y, z = ([a - b for a, b in zip(placed(axis, here), placed((0, 0, 0), here))] for axis in ((1, 0, 0), (0, 1, 0), (0, 0, 1)))
            angles = [math.degrees(a) for a in (math.atan2(y[2], z[2]), math.asin(x[2]), -math.atan2(x[1], x[0]))]
            for b in piece["boxes"]:
                low = [small * (a - b["grow"]) for a in b["from"]]
                high = [small * (a + w + b["grow"]) for a, w in zip(b["from"], b["size"])]
                skins, first = {}, True
                for face, u, v, w, h, *_ in faces(b):
                    if face == "side":
                        face, first = ("west" if first else "east"), False
                    uv = [16 * c / size for c in ((u, v + h, u + w, v) if face == "bottom" else (u, v, u + w, v + h))]
                    skins[sides.get(face, face)] = {"uv": uv, "texture": "#antler"}
                elements.append((place, angles, [low[0], -high[1], -high[2]], [high[0], -low[1], -low[2]], skins, [placed(c, here) for f in faces(b) for c in f[5:]]))
            visit(piece["parts"], here)

    visit(parts, [])
    ends = [[small * c * f for c, f in zip(p, (1, -1, -1))] for e in elements for p in e[5]]
    lowest = [min(p[i] for p in ends) for i in range(3)]
    highest = [max(p[i] for p in ends) for i in range(3)]
    shift = [8 - (lowest[0] + highest[0]) / 2, 0.05 - lowest[1], 8 - (lowest[2] + highest[2]) / 2]
    tidy = lambda numbers: [round(n, 3) for n in numbers]
    model = {"ambientocclusion": False, "textures": {"antler": "from-ashes:block/moose_antler", "particle": "from-ashes:block/moose_antler"}, "elements": [
        {"from": tidy(a + c + m for a, c, m in zip(low, place, shift)), "to": tidy(a + c + m for a, c, m in zip(high, place, shift)),
            "rotation": {"origin": tidy(c + m for c, m in zip(place, shift)), **dict(zip("xyz", tidy(angles)))}, "faces": skins}
        for place, angles, low, high, skins, _ in elements]}
    return model, image


# ---------------------------------------------------------------- bodies


def moose_head(bull, level):
    n = 0 if bull else 1
    ear = part((3.2 - n / 2, -2.4, 1.6), box((0, -1.5, -0.5), (6, 3, 1), 0, "ear"), box((1, -2, -0.45), (4, 4, 1), -0.05, "ear"), turn=(0, 34, 2) if bull else (0, 30, -24))
    eye = part((3.9 - n / 2, -1.1, -5), box((-0.5, -1, -1), (1, 2, 2), 0.05, "eye"), box((-0.7, -1.8, -1.4), (1, 1, 3), 0.1, "brow"))
    return part((0, -2.5, -11.5), *mass((-4 + n / 2, -4, -6.5), (8 - n, 9, 8), 1, "skull"), *mass((-3, -3.4, -13), (6, 8, 8), 1, "face"),
        box((-2, 3, -16), (4, 2, 11), 0, "jaw"), turn=(52, 0, 0),
        # Like a loaf: it swells, bends down, and hangs over the mouth.
        nose=part((0, -3.4, -11.5), box((-3.5 + n / 2, 0.6, -4.4), (7 - n, 7, 6), 0, "nose"), box((-2.5 + n / 2, -0.4, -4.4), (5 - n, 8, 6), 0, "nose"), turn=(10, 0, 0),
            lip=part((0, 0, -4.4), box((-3.5 + n / 2, 0.7, -3), (7 - n, 5, 4), 0.1, "lip"), box((-2.5 + n / 2, -0.4, -3.12), (5 - n, 3, 4), 0, "lip"), box((-3 + n / 2, 4, -2.5), (6 - n, 4, 4), 0, "lip"), turn=(15, 0, 0))),
        **pairs(left_ear=ear, left_eye=eye, **({"left_antler": shovel(level), "left_velvet": soft_shovel(level)} if bull else {})))


def moose_legs(bull):
    n = 0 if bull else 1
    def leg_front():
        return part((FRONT[0] - n, *FRONT[1:]), *mass((-2.5, -4, -3.5), (5, 11, 8), 1, "arm"), box((-2, 5, -2.5), (4, 5, 5), 0, "arm"), box((-1.5, 8, -2), (3, 4, 4), 0.1, "arm"),
            left_front_shin=part((0, 12, 0), box((-1.5, -1.5, -2), (3, 4, 4), 0.25, "knee"), box((-1.5, 2, -1.5), (3, 8, 3), -0.15, "shin"),
                box((-1.5, 9.4, -1.5), (3, 2, 3), 0.15, "fetlock"), box((-2, 11, -3), (4, 2, 5), -0.1, "hoof")))
    def leg_hind():
        return part((HIND[0] - 0.8 * n, *HIND[1:]), *mass((-2.5, -4, -5), (5, 12, 11), 1, "haunch"), box((-2, 6, -1.5), (4, 5, 6), 0.1, "haunch"), box((-1.5, 10, 0.5), (3, 4, 4), 0.2, "haunch"),
            left_hind_shin=part((0, 13, 3), box((-1.5, -1.5, -1), (3, 4, 4), 0.2, "hock"), box((-1.5, 2, -1), (3, 10, 3), -0.15, "shin"),
                box((-1.5, 11.4, -1), (3, 2, 3), 0.15, "fetlock"), box((-2, 13, -2.5), (4, 2, 5), -0.1, "hoof")))
    return pairs(left_front_leg=leg_front(), left_hind_leg=leg_hind())


def moose_parts(bull):
    lift = -14 if bull else -18
    level = -(lift + 52)
    if bull:
        beard = part((0, 6.6, -8), *mass((-2, 0, -3), (4, 6, 6), 1, "bell"), turn=(-lift, 0, 0), bell_tip=part((0, 5, 0), box((-1, 0, -1.5), (2, 6, 3), 0, "bell_tip"), turn=(8, 0, 0)))
        neck = on(BODY, (0, -8.5, -15), *mass((-5.5, -7, -10), (11, 14, 14), 3, "neck"), *mass((-4, -5.5, -13.5), (8, 11, 6), 1, "neck"), turn=(lift, 0, 0),
            head=moose_head(True, level), crest=part((0, -6.6, -3), *tufts(4, 14, 0.8, 1.3, 1, 1.8, 1.2), turn=(-2, 0, 0)), bell=beard)
        return {"body": part(BODY, *mass((-7.5, -9, -19), (15, 20, 15), 4, "ribs"), neck=neck,
            hump=on(BODY, (0, -9.2, -9.5), *mass((-6.5, -7.6, -8), (13, 11, 19), 3, "hump"), turn=(-20, 0, 0), hackles=part((0, -6, -1), *tufts(5, 13, 1.2, 2, 1.5, 2.2, 1.1))),
            barrel=on(BODY, (0, -4, 1), *mass((-7, -8.6, -8), (14, 16, 15), 4, "ribs"), turn=(-4, 0, 0)),
            belly=on(BODY, (0, 2, -6), *mass((-5, -3, -3), (10, 7, 16), 2, "belly"), turn=(17, 0, 0)),
            rump=on(BODY, (0, -4.5, 9.5), *mass((-6, -7, -6), (12, 13, 13), 3, "rump"), turn=(-14, 0, 0), tail=part((0, -4.5, 6), box((-1.5, 0, 0), (3, 5, 2), 0, "tail"), turn=(20, 0, 0))),
            brisket=on(BODY, (0, -2, -18), *mass((-4.5, -6, -4), (9, 13, 7), 2, "ribs"), turn=(10, 0, 0)),
            **pairs(left_shoulder=on(BODY, (6.4, -5, -11), *mass((-2, -7, -4.5), (4, 15, 9), 1, "shoulder"), turn=(12, 0, 0)))), **moose_legs(True)}
    neck = on(BODY, (0, -7.5, -14), *mass((-4, -5.5, -10), (8, 11, 14), 2, "neck"), box((-3.5, -4.5, -13), (7, 9, 5), 0, "neck"), turn=(lift, 0, 0),
        head=moose_head(False, 0), crest=part((0, -5, -3), *tufts(3, 13, 0.5, 0.9, 0.7, 1.1, 0.8), turn=(-2, 0, 0)), bell=part((0, 4, -8), box((-1, 0, -1), (2, 4, 2), 0, "bell_tip"), turn=(-lift, 0, 0)))
    return {"body": part(BODY, *mass((-5.5, -7.5, -17), (11, 16, 13), 3, "ribs"), neck=neck,
        hump=on(BODY, (0, -8.6, -9), *mass((-4.5, -5.6, -7), (9, 9, 17), 2, "hump"), turn=(-17, 0, 0), hackles=part((0, -4.4, -1), *tufts(4, 12, 1, 1.7, 1.2, 1.8, 1))),
        barrel=on(BODY, (0, -4, 1), *mass((-5.5, -7, -8), (11, 13, 15), 3, "ribs"), turn=(-2, 0, 0)),
        belly=on(BODY, (0, 1.5, -6), *mass((-4, -3, -3), (8, 6, 15), 2, "belly"), turn=(15, 0, 0)),
        rump=on(BODY, (0, -4.5, 9.5), *mass((-5, -6.4, -6), (10, 12, 12), 3, "rump"), turn=(-14, 0, 0), tail=part((0, -4, 5.4), box((-1.5, 0, 0), (3, 4, 2), 0, "tail"), turn=(20, 0, 0))),
        brisket=on(BODY, (0, -2, -16.5), *mass((-3.5, -5, -3), (7, 11, 6), 2, "ribs"), turn=(10, 0, 0)),
        **pairs(left_shoulder=on(BODY, (4.5, -4.5, -11), *mass((-2, -6, -4), (4, 13, 8), 1, "shoulder"), turn=(12, 0, 0)))), **moose_legs(False)}


# ---------------------------------------------------------------- coats


def rises(value, low, high):
    x = max(0.0, min(1.0, (value - low) / (high - low)))
    return x * x * (3 - 2 * x)


def near(value, middle, wide):
    return math.exp(-((value - middle) / wide) ** 2)


def strands(s):
    """Long hair that hangs down and back, a little different from one lock to the next. From -1 to 1."""
    fine = soft(s.x * 0.8 + 50, s.y * 0.35, s.z * 0.8 + 0.3 * s.y, "hair")
    return 1.4 * (fine - 0.5) + 0.6 * (chances(round(s.x * 2), round(s.y * 2), round(s.z * 2), "grain") - 0.5)


def shade(colors, tone, s, rough=0.07):
    return colors[max(0, min(len(colors) - 1, int(len(colors) * (tone + rough * strands(s)))))]


def antler_coat(s):
    # From place to place, not per box: the grain runs over the seams between the rays.
    grain = soft(s.x * 0.45, s.y * 0.45, s.z * 0.45, "bone") + 0.5 * soft(s.x * 1.1, s.y * 1.1, s.z * 1.1, "fine") - 0.75
    if s.within("velvet"):
        return VELVET[max(0, min(5, int(3 + 2.6 * grain + (s.box == "knob") + 0.4 * (s.face == "bottom"))))]
    # Brown at the beam, bone further out, and rubbed pale at the edge and the points. The game draws the lower side darker.
    out = {"beam": 0.4 * s.lx - 2, "flute": s.lx, "edge": s.lx + 6.3, "point": s.lx + 10, "tip": s.lx + 13, "end": 16}[s.box]
    tone = 2.2 + 0.36 * out + (0.8 if s.face == "bottom" else 0)
    if s.box in ("flute", "edge") and s.face in ("front", "back") or s.box == "flute" and s.face == "side":
        # The narrow sides and ends of the rays, or the light would draw every seam.
        tone -= 1.6
    return ANTLER[max(0, min(8, int(tone + 2.6 * grain)))]


def eye_coat(s, fur):
    if s.box == "brow":
        return fur[6 if s.face == "top" else 5]
    return GLINT if s.face == "side" and s.row == 0 and s.lz < 0 else IRIS if s.face == "side" and s.row == 1 and s.lz > 0 else BLACK


def head_coat(s, fur):
    if s.name == "eye":
        return eye_coat(s, fur)
    if s.name == "ear":
        if s.face == "front":
            return LEG[3 + (s.hair > 0.5)] if 0 < s.row < s.h - 1 and 0 < s.col < s.w - 1 else fur[3]
        return fur[5 if s.face == "top" else 4]
    under = rises(s.ly, -1, 5)
    if s.box == "skull":
        # Paler skin around the eye, so that you find it in the dark face.
        ring = 0.32 * near(s.lz, -5, 2.4) * near(s.ly, -0.9, 2) * (s.face == "side")
        return shade(fur, 0.52 - 0.18 * under + ring, s)
    if s.box == "face":
        return shade(fur, 0.56 - 0.2 * under + 0.06 * (s.face == "top"), s)
    if s.box == "jaw":
        return shade(MUZZLE, 0.26, s)
    # The brown of the face runs out into the soft grey of the nose.
    if s.box == "nose":
        grey = rises(-s.lz + 1.2 * strands(s), 0, 5)
        return shade(MUZZLE, 0.62 - 0.045 * s.ly, s, 0.05) if 0.3 + 0.2 * strands(s) < grey else shade(fur, 0.55 - 0.03 * s.ly, s)
    if s.ly > 6.4:
        return MUZZLE[0]
    nostril = 2.2 < s.ly < 5 and (s.face == "front" and s.side > 1 + 0.3 * (s.ly - 2) or s.face == "side" and s.lz < -1.4 and s.ly > 2.8)
    if nostril:
        return BLACK if s.ly > 3 else MUZZLE[1]
    if s.face == "top":
        # What you see from the front: the grey gets darker towards the sides and the nostrils.
        return shade(MUZZLE, 0.68 - 0.045 * s.side + 0.03 * s.lz, s, 0.04)
    return shade(MUZZLE, 0.74 - 0.05 * s.ly, s, 0.05)


def leg_coat(s, fur, tone):
    if s.box == "hoof":
        return HOOF[0] if s.face == "front" and s.col in (1, 2) else HOOF[2] if s.row == 0 and s.face != "bottom" else HOOF[1]
    # The dark of the body runs out into the pale legs in long points, further down on the outside.
    pale = rises(s.y + 3 * strands(s) + (2.5 if s.face == "side" and s.side < 4 else 0), 3, 12)
    if 0.8 * chances(math.floor(s.z), math.floor(s.x), s.face, "mix") < 1.9 * pale - 0.45:
        light = 0.62 - 0.16 * (s.face == "back") - 0.2 * (s.face == "top")
        if s.box in ("knee", "hock"):
            light += 0.1 if s.row < 2 else -0.06
        if s.box == "fetlock":
            light -= 0.1
        if s.box == "shin" and s.row == 0:
            light -= 0.1
        return shade(LEG, light - 0.12 * rises(s.y, 17, 23), s, 0.08)
    return shade(fur, tone, s)


def moose_coat(bull):
    fur = BULL if bull else COW

    def coat(s):
        if s.within("antler") or s.within("velvet"):
            return antler_coat(s)
        if s.within("head"):
            return head_coat(s, fur)
        if s.box == "bell_tip":
            return CLEAR if s.face == "bottom" or s.face != "top" and s.row > s.h - 1 - 3 * chances(s.col, s.face, "tuft") else shade(fur, 0.2, s)
        if s.box == "tuft":
            return shade(fur, (0.7 if s.face == "top" else 0.62) - 0.08 * s.row, s)
        if s.box == "tail":
            return fur[3]
        # Lit from above: grey on the hump, brown on the sides, nearly black under the belly and between the legs.
        up = rises(-s.y, -8, 16)
        tone = 0.13 + 0.36 * up + 0.16 * rises(-s.y, 9, 18) * (1 - rises(s.z, -4, 12))
        if s.side > 2.5 and s.name != "neck":
            # The masses of the shoulder, the ribs and the haunch, and the hollows between them.
            tone += 0.13 * near(s.y, -6, 6) * near(s.z, -11.5, 4) + 0.05 * near(s.y, -4, 5) * near(s.z, 0, 4) + 0.11 * near(s.y, -5, 5) * near(s.z, 10.5, 4)
            tone -= 0.1 * near(s.z, -5.2 + 0.25 * s.y, 1.3) * rises(-s.y, -4, 4) + 0.09 * near(s.z, 5 - 0.2 * s.y, 1.4) * rises(-s.y, -3, 3)
        if s.name == "neck":
            tone += 0.06 - 0.14 * rises(s.ly, 0, 7)
        if s.box in ("arm", "haunch", "knee", "hock", "shin", "fetlock", "hoof"):
            return leg_coat(s, fur, tone)
        # A cow is pale behind, below the tail.
        if not bull and s.face == "back" and s.side < 2.6 and s.y > -8:
            return shade(LEG, 0.5, s)
        return shade(fur, tone, s)
    return coat


# ---------------------------------------------------------------- poses


def rearing(angle):
    """The whole body turns around the hips, and the front legs go up with it."""
    def moved(place):
        rel = [p - h for p, h in zip(place, (0, HIND[1], HIND[2]))]
        return [round(new - old, 2) for new, old in zip(turned(rel, (angle, 0, 0)), rel)]
    return [angle, 0, 0, *moved(BODY)], moved((0, *FRONT[1:]))


BACK, REACH = rearing(-38)


def moose_poses(bull):
    flat = {"left_ear": [10, -64, 20 if bull else 40], "right_ear": [10, 64, -20 if bull else -40], "hackles": [0, 0, 0, 0, -1.6, 0]}
    return {
        # Its legs are too long and its neck too short to reach the ground without bending them.
        "graze": {"neck": [62, 0, 0, 0, 2, 0], "head": [-12, 0, 0], "body": [9, 0, 0, 0, 2, 0], "left_front_leg": [-24, 0, -7, 0, 2, 0], "right_front_leg": [16, 0, 7, 0, 2, 0],
                  "left_front_shin": [10, 0, 0], "left_ear": [0, 14, 10], "right_ear": [0, -14, -10]},
        "alert": {"neck": [-15, 0, 0, 0, -1, 0], "head": [2, 0, 0], "left_ear": [0, -46, -20], "right_ear": [0, 46, 20]},
        # Head low with the nose out, so that you see both shovels in full, ears flat and the hair on its back up: go away, slowly.
        "charge": {"neck": [27, 0, 0, 0, 2, -1], "head": [-33, 0, 0], "body": [4, 0, 0], "left_front_leg": [-10, 0, 0], "left_front_shin": [14, 0, 0], **flat},
        "kick": {"body": BACK, "neck": [24, 0, 0], "head": [6, 0, 0], "left_front_leg": [-84, 0, 0, *REACH], "right_front_leg": [-58, 0, 0, *REACH],
                 "left_front_shin": [24, 0, 0], "right_front_shin": [70, 0, 0], "left_hind_leg": [6, 0, 0], "right_hind_leg": [-10, 0, 0], "right_hind_shin": [8, 0, 0], **flat},
        "call": {"neck": [-2, 0, 0], "head": [-40, 0, 0], "left_ear": [0, -26, 14], "right_ear": [0, 26, -14]},
        # In deep water it holds its nose up.
        "wade": {"neck": [-24, 0, 0, 0, -2, 1], "head": [-14, 0, 0]},
        # The head of a bull turns onto its cheek, so that one antler lies on the ground instead of in it.
        "dead": {"neck": [10, 8, 0] if bull else [20, -2, 0], "head": [-33.3, 6.3, -47.5] if bull else [-10, -4, 0], **({} if bull else {"left_ear": [10, -64, 40]}), "left_front_leg": [-22, 0, 0], "right_front_leg": [8, 0, -10], "left_front_shin": [34, 0, 0],
                 "right_front_shin": [14, 0, 0], "left_hind_leg": [-6, 0, 0], "right_hind_leg": [18, 0, -8], "left_hind_shin": [12, 0, 0], "right_hind_shin": [4, 0, 0]},
    }


# ---------------------------------------------------------------- calf: a short body on stilts, large ears and a short, blunt face


def calf_parts():
    middle = (0, 6, 0)
    front = part((1.9, 7, -4), *mass((-1.5, -2, -2), (3, 6, 4), 1, "arm"), box((-1, 3, -1), (2, 5, 2), 0.2, "arm"),
        left_front_shin=part((0, 8, 0), box((-1, -1, -1), (2, 2, 2), 0.3, "knee"), box((-1, 1, -1), (2, 7, 2), -0.1, "shin"), box((-1, 7.9, -1.6), (2, 1, 3), 0.1, "hoof")))
    hind = part((1.8, 6.5, 4), *mass((-1.5, -3.5, -2.6), (3, 8, 6), 1, "haunch"), box((-1, 4, -0.5), (2, 4, 3), 0.1, "haunch"),
        left_hind_shin=part((0, 8, 1.2), box((-1, -1, -0.8), (2, 2, 3), 0.15, "hock"), box((-1, 1, -0.8), (2, 8, 2), -0.1, "shin"), box((-1, 8.4, -1.6), (2, 1, 3), 0.1, "hoof")))
    head = part((0, -1, -5), *mass((-2.5, -2.5, -3.5), (5, 5, 5), 1, "skull"), turn=(40, 0, 0),
        nose=part((0, -1.7, -2.6), box((-2, 0.8, -2.4), (4, 3, 3), -0.1, "nose"), box((-1.5, 0.1, -2.4), (3, 4, 3), 0, "nose"), turn=(10, 0, 0),
            lip=part((0, 0.2, -2.4), box((-1.5, 0.9, -1.8), (3, 2, 3), 0.32, "nose"), box((-1, 0.1, -1.9), (2, 3, 3), 0.2, "nose"), box((-1, 3, -1.3), (2, 1, 2), 0.3, "chin"), turn=(20, 0, 0))),
        **pairs(left_ear=part((2, -1.8, 0.4), box((0, -1, -0.5), (5, 2, 1), 0, "ear"), box((1, -1.5, -0.45), (3, 3, 1), -0.05, "ear"), turn=(0, 28, -22)),
            left_eye=part((2.4, -0.7, -1.9), box((-0.5, -1, -0.5), (1, 1, 1), 0, "eye"))))
    return {
        "body": part(middle, *mass((-3, -4.3, -6.5), (6, 9, 8), 2, "ribs"),
            hump=on(middle, (0, 2.4, -3.4), *mass((-2, -1.4, -3.4), (4, 4, 8), 1, "ribs"), turn=(-13, 0, 0)),
            barrel=on(middle, (0, 5.4, 0.4), *mass((-3.5, -3.6, -3.6), (7, 8, 7), 2, "ribs"), turn=(-4, 0, 0)),
            belly=on(middle, (0, 8.6, -2), *mass((-2, -2, -2), (4, 3, 7), 1, "ribs"), turn=(12, 0, 0)),
            rump=on(middle, (0, 5, 4), *mass((-3, -3.2, -2.8), (6, 8, 6), 1, "rump"), turn=(-13, 0, 0)),
            **pairs(left_shoulder=on(middle, (2.3, 4.8, -4), *mass((-1.3, -3, -2.3), (3, 7, 5), 1, "ribs"), turn=(10, 0, 0))),
            neck=on(middle, (0, 4, -5), *mass((-2, -2.5, -5.5), (4, 6, 7), 1, "neck"), turn=(-26, 0, 0), head=head),
            tail=on(middle, (0, 3, 6), box((-1, 0, -0.5), (2, 2, 1), 0, "tail"), turn=(14, 0, 0))),
        **pairs(left_front_leg=front, left_hind_leg=hind),
    }


def calf_coat(s):
    if s.box == "hoof":
        return HOOF[1]
    if s.name == "eye":
        return GLINT if s.face == "top" and s.lz < 0 else BLACK
    if s.name == "ear":
        return LEG[4] if s.face == "front" and 0 < s.col < s.w - 1 and (s.h == 2 or 0 < s.row < s.h - 1) else CALF[2]
    if s.box == "chin":
        return MUZZLE[1]
    if s.name == "lip":
        if 0.9 < s.ly < 2 and s.side > 0.9 and (s.face == "front" or s.face == "side" and s.lz < -1):
            return MUZZLE[0]
        return shade(MUZZLE, 0.7 - 0.05 * s.ly - 0.04 * s.side, s, 0.04)
    if s.name == "nose":
        # The red of the face runs out into the grey of the nose.
        grey = rises(-s.lz + 0.8 * strands(s), 0.2, 3)
        return tuple(round(a + (b - a) * round(3 * grey) / 3) for a, b in zip(shade(CALF, 0.66 - 0.05 * s.ly, s, 0.05), shade(MUZZLE, 0.62 - 0.05 * s.ly, s, 0.04)))
    if s.box == "skull":
        # Dark around the eyes, as calves have it.
        ring = 0.2 * near(s.lz, -1.9, 1.3) * near(s.ly, -0.8, 1.3) * (s.face == "side")
        return shade(CALF, 0.7 - 0.05 * s.ly - ring, s, 0.05)
    tone = 0.76 - 0.3 * rises(s.y, 1, 10) + 0.05 * near(s.z, -3.5, 2) + 0.05 * near(s.z, 4.5, 2) - 0.07 * near(s.z, 0.8, 1.2)
    if s.box in ("arm", "haunch", "knee", "hock", "shin"):
        # Paler and greyer further down, without a border.
        down = rises(s.y + strands(s), 9, 18)
        fur, leg = shade(CALF, tone if s.box in ("arm", "haunch") else tone + 0.06, s, 0.07), shade(LEG, 0.66 - 0.1 * (s.face == "back") - 0.24 * (s.face == "top"), s, 0.05)
        down = round(4 * down) / 4
        return tuple(round(a + (b - a) * down) for a, b in zip(fur, leg))
    color = shade(CALF, tone, s, 0.06)
    if s.face == "top":
        # The game draws what faces up much lighter. Towards the sides that would show every step of the round back as a bright line.
        dim = 1 - 0.46 * rises(s.side, 0.8, 2.6)
        return tuple(round(c * dim) for c in color[:3]) + (255,)
    if s.face in ("front", "back"):
        # And what faces forward darker, which would show the steps of the chest and the haunch as bars.
        return tuple(min(255, round(c * (1.22 if s.face == "front" else 1.08))) for c in color[:3]) + (255,)
    return color


CALF_POSES = {
    "graze": {"neck": [88, 0, 0, 0, 3, 0], "head": [-24, 0, 0], "body": [18, 0, 0, 0, 2.6, 0], "left_front_leg": [-30, 0, -10, 0, 2.6, 0], "right_front_leg": [24, 0, 10, 0, 2.2, 0]},
    "alert": {"neck": [-14, 0, 0], "head": [4, 0, 0], "left_ear": [0, -34, -12], "right_ear": [0, 34, 12]},
    "wade": {"neck": [-20, 0, 0], "head": [-14, 0, 0]},
    "dead": {"neck": [22, -4, 0], "head": [0, -4, 0], "left_ear": [10, -64, 40], "left_front_leg": [-20, 0, 0], "right_front_leg": [10, 0, -14], "right_hind_leg": [16, 0, -14], "left_hind_shin": [16, 0, 0]},
}

ANIMALS = {
    "moose": (lambda: moose_parts(False), moose_poses(False), 256, {"moose": moose_coat(False)}),
    "moose_male": (lambda: moose_parts(True), moose_poses(True), 256, {"moose_male": moose_coat(True)}),
    "moose_young": (calf_parts, CALF_POSES, 64, {"moose_young": calf_coat}),
}
