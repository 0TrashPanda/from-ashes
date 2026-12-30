"""The moose, for animals.py. A giant on long pale legs: all the weight is in front, under a hump that is higher than anything else. The
back falls away to light hindquarters, the nose hangs over the mouth, and the bull carries two thick bowls on its head."""
from shaping import *

BULL = palette("17100c 1e1510 271c15 31241b 3c2d22 48372a 564334 675240 7a634e 8e7760")
COW = palette("231811 2e2017 3a291d 473324 553e2d 634a37 735744 846751 967963 a88c74")
CALF = palette("3c2214 4c2c1a 5e3821 70452a 825435 936340 a4744e b3855e")
LEG = palette("473d33 584d41 6a5e50 7c7061 8e8272 9d9181 aca190")
MUZZLE = palette("30261f 3f332a 504237 625346 756556 887767")
ANTLER = palette("57432f 6d563d 846b4d 9a8160 b09774 c4ad89 d7c39f e7d8b8")
VELVET = palette("382a22 463529 544133 634e3e 735d4b 846d59")
HOOF = palette("120e0c 1c1714 28211c")
EYE = palette("0d0a08")[0]
GLINT = palette("8d6a49")[0]

BODY = (0, -5, 0)
FRONT, HIND = (4.8, -1, -12), (4.2, -3, 11.5)


def on(middle, pivot, *boxes, turn=(0, 0, 0), **children):
    """A part whose place is given in the whole animal, not in the part that it hangs on."""
    return part([p - m for p, m in zip(pivot, middle)], *boxes, turn=turn, **children)


def tufts(wide, long, *heights):
    """A mane: solid locks of different heights behind each other, that lean back."""
    each = long / len(heights)
    return [box((-wide / 2 + 0.5 * (i % 2), -h, i * each - long / 2), (wide - i % 2, math.ceil(h) + 1, math.ceil(each)), -0.05, "tuft") for i, h in enumerate(heights)]


def shovel(level):
    """The left one. A round beam to the side, then a bowl of two thick plates that rises to the outside, with short points on its edge
    and a smaller hand to the front. All of it is solid, so it is as broad from the side as it is from the front."""
    def point(pivot, long, turn, wide=2):
        return part(pivot, box((0, -1, -wide / 2), (long, 2, wide), -0.3, "point"), turn=turn)

    rim = part((6, 0, 0), box((-0.5, -1, -6), (5, 2, 14), 0, "palm"), turn=(0, 0, -30),
        left_point_1=point((3.6, 0, -4.6), 4, (0, 24, -14)),
        left_point_2=point((4, 0, -1), 4, (0, 6, -20)),
        left_point_3=point((4, 0, 2.7), 4, (0, -10, -20)),
        left_point_4=point((3.6, 0, 6.2), 4, (0, -32, -14)))
    palm = part((5, 0, 0.5), box((0, -1, -5), (6, 2, 14), 0, "palm"), turn=(-24, 0, -14), left_rim=rim,
        left_point_5=point((4.5, 0, 8), 5, (0, -62, -10)))
    hand = part((4, 0, -1), box((-2, -1, -7), (5, 2, 7), -0.1, "palm"), turn=(-26, -14, -12),
        left_point_6=point((-1, 0, -6.4), 4, (0, 84, 0)), left_point_7=point((2, 0, -6.4), 5, (0, 66, 0)))
    return part((3, -3, -2), box((-0.5, -1.5, -1.5), (6, 3, 3), 0, "beam"), turn=(level, 0, 0), left_palm=palm, left_hand=hand)


def soft_shovel(level):
    """In summer: short, round and covered in skin."""
    return part((3, -3, -2), box((-0.5, -1.5, -1.5), (6, 3, 3), 0.2, "beam"), turn=(level, 0, 0),
        left_soft_palm=part((5, 0, 0), box((0, -1.5, -4), (6, 3, 9), 0, "soft"), turn=(-22, 0, -20),
            left_soft_rim=part((5.5, 0, 0.5), box((0, -1.5, -3), (3, 3, 7), 0, "soft"), turn=(0, 0, -26))),
        left_soft_hand=part((4, 0, -1), box((-1.5, -1.5, -5), (4, 3, 5), 0, "soft"), turn=(-20, -12, -10)))


def moose_parts(bull):
    lift, drop = -14, 50
    level = -(lift + drop)
    head = part((0, -2.5, -12), box((-4, -4, -7), (8, 9, 9), 0, "skull"), box((-3, -3.2, -14), (6, 7, 8), 0, "face"),
        box((-2, 3, -17), (4, 3, 11), 0, "jaw"), turn=(drop, 0, 0),
        # A nose like a loaf, that bends down over the mouth.
        nose=part((0, -3.2, -12), box((-3.5, -0.6, -6), (7, 8, 7), 0, "nose"), turn=(9, 0, 0),
            lip=part((0, 0, -5.4), box((-3, -0.2, -3), (6, 9, 4), 0, "lip"), turn=(16, 0, 0))),
        **pairs(left_ear=part((3.2, -3, 1.5), box((0, -2, -0.5), (7, 4, 1), 0, "ear"), turn=(0, 30, -24)),
            **({"left_antler": shovel(level), "left_velvet": soft_shovel(level)} if bull else {})))
    beard = {
        "bell": part((0, 5.5, -8), box((-1.5, 0, -2.5), (3, 6, 5), 0, "bell"), turn=(-lift, 0, 0),
            bell_tip=part((0, 5.5, 0), box((-1, 0, -1.5), (2, 5, 3), 0, "bell_tip"), turn=(8, 0, 0))),
    } if bull else {"bell": part((0, 4.5, -8), box((-1, 0, -1.5), (2, 4, 3), 0, "bell_tip"), turn=(-lift, 0, 0))}
    w = 1 if bull else 0
    neck = on(BODY, (0, -8.5, -17), box((-4 - w, -6 - w, -11), (8 + 2 * w, 12 + 2 * w, 15), 0.15, "neck"), box((-4, -5.5, -14), (8, 10, 4), -0.3, "neck"),
        turn=(lift, 0, 0), head=head, crest=part((0, -6 - w, -3), *tufts(4 + w, 15, *((0.6, 1, 0.8, 1.6, 1.2) if bull else (0.6, 1, 0.8, 1.2, 1))), turn=(-3, 0, 0)), **beard)

    if bull:
        ribs = box((-7.5, -8, -19), (15, 19, 16), 0, "trunk")
        torso = dict(
            withers=on(BODY, (0, -11, -9), box((-6.5, -4.6, -8.5), (13, 8, 21), 0, "trunk"), turn=(-11, 0, 0)),
            hump=on(BODY, (0, -13.9, -10), box((-4.5, -3.6, -6.5), (9, 6, 15), 0, "hump"), turn=(-15, 0, 0),
                hackles=part((0, -1.4, 0), *tufts(5, 14, 1.4, 2.2, 1.6, 2.4, 1.2))),
            barrel=on(BODY, (0, -4, 2), box((-7, -8.5, -8), (14, 17, 16), 0, "trunk"), turn=(-6, 0, 0)),
            rump=on(BODY, (0, -4, 11.5), box((-6, -7, -6), (12, 13, 12), 0, "trunk"), turn=(-14, 0, 0),
                tail=part((0, -5, 6), box((-1.5, 0, -0.5), (3, 4, 2), 0, "tail"), turn=(18, 0, 0))),
            brisket=on(BODY, (0, -3, -19), box((-5, -6, -3), (10, 11, 5), 0, "trunk"), turn=(8, 0, 0)),
            **pairs(left_shoulder=on(BODY, (6.1, -4, -12), box((-2, -8, -4.5), (4, 15, 10), 0, "shoulder"), turn=(8, 0, 0))))
    else:
        ribs = box((-6, -7, -18), (12, 16, 15), 0, "trunk")
        torso = dict(
            withers=on(BODY, (0, -11, -9), box((-4.5, -4.5, -7.5), (9, 7, 19), 0, "trunk"), turn=(-11, 0, 0),
                hackles=part((0, -2.4, 0), *tufts(4, 14, 1.2, 2, 1.4, 2, 1))),
            barrel=on(BODY, (0, -4.5, 3), box((-6.5, -7.5, -8), (13, 15, 16), 0, "trunk"), turn=(-4, 0, 0)),
            rump=on(BODY, (0, -4, 11.5), box((-5.5, -7, -6), (11, 13, 12), 0, "trunk"), turn=(-12, 0, 0),
                tail=part((0, -5, 6), box((-1.5, 0, -0.5), (3, 4, 2), 0, "tail"), turn=(18, 0, 0))),
            brisket=on(BODY, (0, -3, -18), box((-4, -6, -2), (8, 10, 4), 0, "trunk"), turn=(8, 0, 0)),
            **pairs(left_shoulder=on(BODY, (4.6, -4, -12), box((-2, -7, -4), (4, 14, 9), 0, "shoulder"), turn=(8, 0, 0))))

    inwards = 0 if bull else 1
    front = part((FRONT[0] - inwards, *FRONT[1:]), box((-2.5, -3, -3.5), (5, 15, 7), 0, "thigh"),
        left_front_shin=part((0, 12, 0), box((-2, -1, -2), (4, 13, 4), -0.2, "shin"), box((-2, 11, -3), (4, 2, 5), 0.1, "hoof")))
    hind = part((HIND[0] - 0.7 * inwards, *HIND[1:]), box((-2.5, -4, -5), (5, 12, 10), 0, "thigh"), box((-2, 7, -1), (4, 7, 6), 0, "thigh"),
        left_hind_shin=part((0, 13, 2.5), box((-2, -1, -2), (4, 14, 4), -0.3, "shin"), box((-2, 12, -3), (4, 2, 5), 0.1, "hoof")))
    return {"body": part(BODY, ribs, neck=neck, **torso), **pairs(left_front_leg=front, left_hind_leg=hind)}


def strands(s):
    """Long hair that hangs down: runs of a few pixels, one beside the other. From -1 to 1."""
    across = math.floor(s.z if s.face == "side" else s.x + 60)
    along = s.z if s.face in ("top", "bottom") else s.y
    if s.face in ("top", "bottom"):
        across = math.floor(s.x + 60)
    return 2 * chances(across, math.floor((along + 5 * chances(across, "from")) / 4)) - 1


def shade(colors, tone, s, rough=0.045):
    return colors[max(0, min(len(colors) - 1, int(len(colors) * (tone + rough * strands(s)))))]


def rises(value, low, high):
    x = max(0.0, min(1.0, (value - low) / (high - low)))
    return x * x * (3 - 2 * x)


def edge(s):
    """Light on the edges that look up, dark on those that look down, so that every muscle stands out by itself."""
    if s.face in ("top", "bottom"):
        return 0.0
    return 0.07 * (s.row == 0) - 0.05 * (s.row >= s.h - 2)


def antler_coat(s):
    grain = chances(math.floor(s.lz / 2), math.floor(s.lx / 3), s.name, "grain") - 0.5
    if s.within("velvet"):
        return VELVET[max(0, min(5, int(3 + 2 * grain + (s.face == "top") - 2 * (s.face == "bottom"))))]
    out = {"beam": 1.6 + 0.2 * s.lx, "palm": 4.1 if s.within("rim") else 3.4, "point": 4.6 + 0.5 * s.lx}[s.box]
    # Dark in the bowl, pale where it was rubbed against trees.
    return ANTLER[max(0, min(7, int(out + 1.3 * grain + 0.8 * (s.face in ("front", "back")))))]


def head_coat(s, fur):
    if s.name == "ear":
        inside = s.face == "front" and 0 < s.row < s.h - 1 and s.lx < 6
        return LEG[2 + (s.hair > 0.5)] if inside else fur[3 if s.face != "top" else 5]
    if s.box == "skull":
        # Small, dark, and set high: a long face with little in it.
        if s.face == "side":
            z = math.floor(s.lz)
            if s.row == 3 and z in (-6, -5):
                return EYE if z == -6 else GLINT
            if s.row in (2, 4) and z in (-7, -6, -5, -4):
                return fur[6 if s.row == 2 else 1]
            if s.row == 3 and z in (-7, -4):
                return fur[1]
        return shade(fur, 0.5 - 0.03 * s.row + 0.08 * (s.face == "top"), s)
    if s.box == "face":
        return shade(fur, 0.5 - 0.035 * s.row + 0.12 * (s.face == "top") + 0.01 * (-s.lz - 7), s)
    if s.box == "jaw":
        return shade(MUZZLE, 0.3 + 0.03 * (-s.lz - 6) + 0.12 * (s.face == "front"), s)
    if s.box == "nose":
        # From the brown of the face into the grey of the nose.
        return shade(MUZZLE, 0.5 - 0.035 * s.row + 0.12 * (s.face == "top"), s) if s.lz < -2.5 + 1.2 * strands(s) else shade(fur, 0.58 - 0.035 * s.row, s)
    if s.face == "front":
        if s.row in (3, 4, 5) and s.col in (0, 1, 4, 5):
            return HOOF[0] if s.row != 3 or s.col in (1, 4) else MUZZLE[1]
        return shade(MUZZLE, 0.7 - 0.05 * s.row, s, 0.03)
    if s.face == "side":
        if s.row in (4, 5) and s.lz < -2:
            return HOOF[0]
        return shade(MUZZLE, 0.55 - 0.045 * s.row, s, 0.03) if s.row < s.h - 1 else MUZZLE[0]
    return MUZZLE[4 if s.face == "top" else 0]


def leg_coat(s, fur):
    if s.box == "hoof":
        split = s.face == "front" and s.col in (1, 2) and s.row == 1
        return HOOF[0] if split else HOOF[2] if s.row == 0 and s.face != "bottom" else HOOF[1]
    # The dark of the body runs out into the pale legs in long points.
    pale = rises(s.y + 2.2 * strands(s) + (1.5 if s.face == "side" and s.side < 4 else 0), 5, 11.5)
    if chances(s.col, s.row, s.face, s.name, "mix") < 1.6 * pale - 0.3:
        back = 0.12 * (s.face == "back")
        return shade(LEG, 0.38 + 0.32 * rises(s.y, 8, 17) - 0.15 * rises(s.y, 18, 23) - back, s, 0.06)
    return shade(fur, 0.27 + edge(s) + 0.08 * pale, s)


def moose_coat(bull):
    fur = BULL if bull else COW

    def coat(s):
        if s.within("antler") or s.within("velvet"):
            return antler_coat(s)
        if s.within("head"):
            return head_coat(s, fur)
        if s.name in ("front_leg", "hind_leg", "front_shin", "hind_shin"):
            return leg_coat(s, fur)
        if s.box in ("bell", "bell_tip"):
            if s.box == "bell_tip" and s.face not in ("top", "bottom") and s.row > s.h - 1 - 3 * chances(s.col, s.face, "tuft"):
                return CLEAR
            return CLEAR if s.box == "bell_tip" and s.face == "bottom" else shade(fur, 0.26 - 0.02 * s.row, s)
        if s.box == "tuft":
            return shade(fur, 0.7 - 0.09 * s.row if s.face != "top" else 0.74, s, 0.07)
        if s.name == "tail":
            return fur[2]
        # Grizzled on the hump, dark brown on the sides, nearly black on the chest and under the belly.
        up = rises(-s.y, -6, 17)
        grey = 0.2 * rises(-s.y, 9, 17) * (1 - rises(s.z, -4, 12))
        tone = 0.14 + 0.38 * up + grey + 0.05 * (s.face == "top") + edge(s)
        if s.box == "shoulder":
            tone += 0.05 - 0.004 * s.row
        if s.name == "neck":
            tone += 0.04 - 0.1 * rises(s.ly, 0, 8)
        # A cow is pale behind, below the tail.
        if not bull and s.face == "back" and s.side < 3.4 and s.y > -8:
            return shade(LEG, 0.45, s)
        # A soft hollow between the ribs and the hindquarters.
        tone -= 0.05 * math.exp(-((s.z - 8) / 2.5) ** 2) * (s.face == "side")
        return shade(fur, max(0.03, tone), s)
    return coat


def rearing(angle):
    """The whole body turns around the hips, and the front legs go up with it."""
    def moved(place):
        rel = [p - h for p, h in zip(place, (0, HIND[1], HIND[2]))]
        return [round(new - old, 2) for new, old in zip(turned(rel, (angle, 0, 0)), rel)]
    return [angle, 0, 0, *moved(BODY)], moved((0, *FRONT[1:]))


BACK, REACH = rearing(-38)


def moose_poses(bull):
    flat = {"left_ear": [10, -64, 34], "right_ear": [10, 64, -34], "hackles": [0, 0, 0, 0, -2.4, 0]}
    return {
        # Its legs are too long and its neck too short to reach the ground without bending them.
        "graze": {"neck": [58, 0, 0, 0, 2, 0], "head": [-8, 0, 0], "body": [9, 0, 0, 0, 2, 0], "left_front_leg": [-24, 0, -7, 0, 2, 0], "right_front_leg": [16, 0, 7, 0, 2, 0],
                  "left_front_shin": [10, 0, 0], "left_ear": [0, 14, 10], "right_ear": [0, -14, -10]},
        "alert": {"neck": [-15, 0, 0, 0, -1, 0], "head": [2, 0, 0], "left_ear": [0, -46, -20], "right_ear": [0, 46, 20]},
        # Head low with the nose out, so that you see both shovels in full, ears flat and the hair on its back up: go away, slowly.
        "charge": {"neck": [27, 0, 0, 0, 2, -1], "head": [-33, 0, 0], "body": [4, 0, 0], "left_front_leg": [-10, 0, 0], "left_front_shin": [14, 0, 0], **flat},
        "kick": {"body": BACK, "neck": [24, 0, 0], "head": [6, 0, 0], "left_front_leg": [-84, 0, 0, *REACH], "right_front_leg": [-58, 0, 0, *REACH],
                 "left_front_shin": [24, 0, 0], "right_front_shin": [70, 0, 0], "left_hind_leg": [6, 0, 0], "right_hind_leg": [-10, 0, 0], "right_hind_shin": [8, 0, 0], **flat},
        "call": {"neck": [-2, 0, 0], "head": [-40, 0, 0], "left_ear": [0, -26, 14], "right_ear": [0, 26, -14]},
        "dead": {"neck": [20, -6 if bull else -12, 0], "head": [-10, -6 if bull else -22, 0], "left_front_leg": [-22, 0, 0], "right_front_leg": [8, 0, -10], "left_front_shin": [34, 0, 0],
                 "right_front_shin": [14, 0, 0], "left_hind_leg": [-6, 0, 0], "right_hind_leg": [18, 0, -8], "left_hind_shin": [12, 0, 0], "right_hind_shin": [4, 0, 0]},
    }


# ---------------------------------------------------------------- calf: all legs and ears, with a short face


def calf_parts():
    middle = (0, 8, 0)
    front = part((2, 9, -5), box((-1.5, -2, -2), (3, 8, 4), 0, "thigh"),
        left_front_shin=part((0, 6, 0), box((-1, -1, -1), (2, 9, 2), 0, "shin"), box((-1, 7.9, -1.5), (2, 1, 3), 0.1, "hoof")))
    hind = part((2, 9, 6), box((-1.5, -2, -2.5), (3, 7, 5), 0, "thigh"),
        left_hind_shin=part((0, 5, 1), box((-1, -1, -1), (2, 10, 2), 0, "shin"), box((-1, 8.9, -1.5), (2, 1, 3), 0.1, "hoof")))
    head = part((0, -1, -6), box((-2.5, -2.5, -4), (5, 5, 5), 0, "skull"), turn=(46, 0, 0),
        nose=part((0, -1.8, -3.5), box((-2, 0, -5), (4, 4, 5), 0, "nose"), turn=(10, 0, 0)),
        **pairs(left_ear=part((2, -2, 0.5), box((0, -1.5, -0.5), (5, 3, 1), 0, "ear"), turn=(0, 28, -26))))
    return {
        "body": on((0, 0, 0), middle, box((-3.5, -5, -7), (7, 9, 8), 0, "trunk"), box((-3, -4.5, 0), (6, 8, 8), 0, "trunk"),
            hump=on(middle, (0, 3.5, -4), box((-2, -1.5, -3), (4, 3, 7), 0, "trunk"), turn=(-8, 0, 0)),
            neck=on(middle, (0, 5.5, -6), box((-2, -2.5, -6), (4, 6, 7), 0, "neck"), turn=(-22, 0, 0), head=head),
            tail=on(middle, (0, 5, 8), box((-1, 0, -0.5), (2, 2, 1), 0, "tail"), turn=(14, 0, 0))),
        **pairs(left_front_leg=front, left_hind_leg=hind),
    }


def calf_coat(s):
    if s.box == "hoof":
        return HOOF[1]
    if s.name == "ear":
        return LEG[3] if s.face == "front" and s.row == 1 and s.lx < 4 else CALF[2]
    if s.name == "nose":
        if s.face == "front":
            return HOOF[0] if s.row == 1 and s.col in (0, 3) else MUZZLE[3 - s.row // 2]
        return MUZZLE[2 + (s.face == "top")] if s.lz < -2 else CALF[3]
    if s.box == "skull":
        if s.face == "side" and s.row in (1, 2) and math.floor(s.lz) in (-3, -2):
            return EYE if s.row == 2 or math.floor(s.lz) == -3 else GLINT
        return shade(CALF, 0.6 - 0.04 * s.row, s)
    if s.box in ("thigh", "shin"):
        pale = rises(s.y + strands(s), 12, 18)
        return shade(LEG, 0.62, s) if chances(s.col, s.row, s.face, "mix") < pale else shade(CALF, 0.5, s)
    # One colour, darker along the back and below. No spots, unlike a fawn.
    tone = 0.62 - 0.2 * rises(s.y, 6, 12) - (0.16 if s.face == "top" and s.side < 1 else 0)
    return shade(CALF, tone, s, 0.05)


CALF_POSES = {
    "graze": {"neck": [84, 0, 0, 0, 2, 0], "head": [-24, 0, 0], "body": [16, 0, 0, 0, 1.6, 0], "left_front_leg": [-28, 0, -8, 0, 2, 0], "right_front_leg": [20, 0, 8, 0, 1.6, 0]},
    "alert": {"neck": [-14, 0, 0], "head": [4, 0, 0], "left_ear": [0, -34, -12], "right_ear": [0, 34, 12]},
    "dead": {"neck": [22, -14, 0], "head": [0, -20, 0], "left_front_leg": [-20, 0, 0], "right_front_leg": [10, 0, -14], "right_hind_leg": [16, 0, -14], "left_hind_shin": [16, 0, 0]},
}

ANIMALS = {
    "moose": (lambda: moose_parts(False), moose_poses(False), 256, {"moose": moose_coat(False)}),
    "moose_male": (lambda: moose_parts(True), moose_poses(True), 256, {"moose_male": moose_coat(True)}),
    "moose_young": (calf_parts, CALF_POSES, 64, {"moose_young": calf_coat}),
}
