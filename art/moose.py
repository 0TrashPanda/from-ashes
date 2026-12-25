"""The moose, for animals.py. The largest animal of the cold woods: high shoulders, long pale legs, a hanging nose and antlers like shovels."""
from shaping import *

COAT = palette("1f1712 2c211a 3b2d23 4c3b2e 5f4b3a 766049")
COW_COAT = palette("2a1e16 3a2a1f 4d392a 614936 775b44 8d7158")
LEG = palette("6d6153 85786a 9c8f7e b0a593")
MUZZLE = palette("4a3a2d 5f4c3c 75604c 8b765f")
ANTLER = palette("5a4633 7d6549 9c8462 b89f79 d2bd98 e6d8ba")
EYE = palette("6e4a2c")[0]
VELVET = palette("43332a 584437 6e5746 836b57")

# The broad part of an antler from above. Down is to the back, right is away from the head.
PALM = """
    ......#....
    ...#..##..#
    ...##.##.##
    ..#####.##.
    ..########.
    .#########.
    .########..
    ##########.
    ###########
    #########..
    ##########.
    .##########
    ..########.
    ...########
    ....##..##.""".split()
BROW = """
    ..#..
    ..#.#
    #.###
    ###.#
    #####
    .###.
    .###.""".split()
# In summer: still round and covered in skin.
SOFT = """
    ...##....
    ..#####..
    .#######.
    .########
    #########
    #########
    .########
    ..######.
    ...###...""".split()


def shovel(velvet):
    """The left one: a short beam to the side, then a wide palm that leans up and out, and a small one to the front."""
    beam = box((0, -1, -1), (4, 2, 2), 0.1 if velvet else -0.1, "beam")
    if velvet:
        return part((2.6, -3, -1), beam, turn=(0, 6, -14),
            palm_velvet=part((3.5, 0, 0), box((0, -0.5, -5), (9, 1, 9), 0.2, "soft"), turn=(-12, 0, -24)))
    return part((2.6, -3, -1), beam, turn=(0, 6, -10),
        palm=part((3.4, 0, 0.5), box((0, -0.5, -8), (11, 1, 15), -0.2, "palm"), turn=(-10, 0, -26)),
        brow=part((3, 0, -0.5), box((-1.5, -0.5, -7), (5, 1, 7), -0.2, "brow"), turn=(-30, -6, -8)))


def moose_parts():
    front = part((3.3, 3, -10.5), box((-2, -3, -2.5), (4, 12, 5), 0, "thigh"),
        left_front_shin=part((0, 9, 0), box((-1.5, 0, -1.5), (3, 12, 3), 0, "shin")))
    hind = part((3.1, 2, 10.5), box((-2, -4, -3), (4, 11, 7), 0, "thigh"),
        left_hind_shin=part((0, 7, 2), box((-1.5, 0, -1.5), (3, 15, 3), 0, "shin")))
    head = part((0, -1.5, -9), box((-3, -4, -6), (6, 8, 8), 0, "skull"), box((-2.5, -3, -13), (5, 6, 7), 0, "face"),
        # The nose hangs over the lower lip.
        box((-3, -3.4, -17), (6, 8, 5), 0, "nose"), box((-2, 2, -15), (4, 2, 7), 0, "lip"), turn=(60, 0, 0),
        **pairs(left_ear=part((2.6, -3, 1), box((0, -1.5, -0.5), (6, 3, 1), 0, "ear"), turn=(0, 26, -36)),
            left_antler=shovel(False), left_velvet=shovel(True)))
    neck = part((0, -3, -15), box((-3, -4.5, -10), (6, 10, 13), 0, "neck"), turn=(-20, 0, 0), head=head,
        bell=part((0, 5, -6), box((-1, 0, -1.5), (2, 4, 3), 0, "bell"), turn=(16, 0, 0)),
        # Bulls have a longer one.
        mane=part((0, 5, -6), box((-1, 3, -1), (2, 6, 2), 0.15, "bell"), turn=(16, 0, 0)))
    return {
        "body": part((0, -3, 0), box((-6, -7, -17), (12, 13, 15), 0, "chest"), box((-5.5, -6, -2), (11, 11, 18), 0, "loin"),
            box((-4, -10, -15), (8, 4, 11), 0, "hump"), box((-5, -8.5, -16), (10, 3, 16), 0, "shoulder"), neck=neck,
            hackles=part((0, -9, -9), box((-1, 0, -6), (2, 3, 12), 0, "hackles")),
            tail=part((0, -4, 16), box((-1, 0, -0.5), (2, 3, 1), 0, "tail"), turn=(12, 0, 0))),
        **pairs(left_front_leg=front, left_hind_leg=hind),
    }


def cut_out(s, shape):
    """Whether there is antler here. The edges of the plate follow the shape too."""
    row = min(len(shape) - 1, max(0, math.floor(s.lz - s.front)))
    line = shape[row]
    left = {"palm": 0, "brow": -1.5, "soft": 0}[s.box]
    return line[min(len(line) - 1, max(0, math.floor(s.lx - left)))] == "#"


def antler_coat(s):
    if s.box == "soft":
        return VELVET[int(3.9 * s.hair)] if cut_out(s, SOFT) else CLEAR
    if s.within("velvet"):
        return VELVET[1 + (s.hair > 0.5)]
    if s.box == "beam":
        return ANTLER[1 + (s.hair > 0.5)]
    if not cut_out(s, PALM if s.box == "palm" else BROW):
        return CLEAR
    # Pale at the points, brown where it grew from.
    out = s.lx / 11 if s.box == "palm" else (-s.lz) / 9
    grain = chances(math.floor(s.lz / 2), math.floor(s.lx), "grain")
    return ANTLER[min(5, 2 + int(3.2 * out) + (grain > 0.7) - (grain < 0.12))]


def moose_coat(male, young=False):
    fur = COAT if male else COW_COAT

    def head(s):
        if s.name == "ear":
            edge = s.row in (0, s.h - 1) or s.lx > 5
            return fur[1 if edge else 3] if s.face != "front" else fur[2] if edge else LEG[1 + (s.hair > 0.5)]
        if s.box == "nose":
            if s.face == "front":
                # Two wide nostrils, low on a large nose.
                return DARK[0] if s.row in (4, 5) and s.col in (1, 4) else MUZZLE[1 + (s.hair > 0.5)]
            if s.face == "side" and s.lz < -16 and s.row in (4, 5):
                return DARK[1]
            return MUZZLE[(2 if s.face == "top" else 1) + (s.hair > 0.5)] if s.row < s.h - 1 or s.face == "top" else MUZZLE[0]
        if s.box == "lip":
            return LEG[0] if s.hair > 0.5 else MUZZLE[1]
        if s.box == "face":
            return fur[3 + (s.hair > 0.45)] if s.lz > -11 or s.hair < 0.3 else MUZZLE[1 + (s.hair > 0.6)]
        # Small eyes, high on a long head.
        if s.face == "side" and s.row == 2 and -5 < s.lz < -3:
            return DARK[0] if s.lz < -4 else EYE
        if s.face == "side" and s.row in (1, 3) and -5 < s.lz < -3:
            return fur[5]
        return fur[2 + (s.hair > 0.45) + (s.hair > 0.85)]

    def leg(s):
        if s.box == "shin":
            if s.y > 22 or s.face == "bottom":
                return DARK[s.col % 2]
            return LEG[(1 if s.face != "back" else 0) + (s.hair > 0.4) + (s.hair > 0.85)]
        # The dark of the body runs out into the pale legs, without a straight border.
        inside = s.face == "side" and s.side < 3
        fade = s.y + 3.5 * (s.hair - 0.5) + (3 if inside else 0)
        return LEG[0 + (s.hair > 0.6)] if fade > 9 else fur[4] if fade > 7 else fur[1 + (s.hair > 0.4) + (s.hair > 0.85)]

    def coat(s):
        if s.within("antler") or s.within("velvet"):
            return antler_coat(s)
        if s.within("head"):
            return head(s)
        if s.name in ("bell", "mane"):
            if s.name == "mane" and (s.face == "bottom" or s.face != "top" and s.row >= s.h - 1 - int(1.8 * s.hair)):
                return CLEAR
            return fur[1 + (s.hair > 0.5)]
        if s.name == "hackles":
            tall = 2 - int(2.6 * chances(math.floor(s.z), "up"))
            return CLEAR if s.face == "side" and s.row < tall or s.face == "top" else COAT[(s.hair > 0.5)]
        if s.name == "tail":
            return fur[2] if s.face == "back" else LEG[1]
        if s.name in ("front_leg", "hind_leg", "front_shin", "hind_shin"):
            return leg(s)
        if s.name == "neck":
            return fur[2 + (s.hair > 0.35) + (s.hair > 0.85) - (s.face == "bottom" and s.name == "neck")]
        # Long shaggy hair: greyer on the hump and along the back, nearly black on the belly.
        hair = clumps(s.side if s.face != "top" else s.x + 40, s.y, s.z, 5.0, 2.0)
        if s.face == "back" and s.side < 2.4 and not male:
            return LEG[1 + (hair > 0.5)] if s.y < -2 + 2 * hair else fur[2]
        grey = blotch(s, [(0, -13, -9, 7), (4, -11, -8, 6), (-4, -11, -8, 6), (0, -9, 2, 6), (0, -9, 9, 5)], 5, 0.5) > 0
        return fur[min(5, max(0, 1 + (hair > 0.3) + (hair > 0.8) + 2 * grey - (s.y > 0 + 2 * hair)))]
    return coat


MOOSE_POSES = {
    # Its legs are too long and its neck too short to reach the ground without bending them.
    "graze": {"neck": [62, 0, 0, 0, 3, 1], "head": [-16, 0, 0], "body": [9, 0, 0, 0, 1.5, 0], "left_front_leg": [-20, 0, -5, 0, 1.6, 0], "right_front_leg": [12, 0, 5, 0, 1.6, 0],
              "left_front_shin": [10, 0, 0], "left_ear": [0, 14, 10], "right_ear": [0, -14, -10]},
    "alert": {"neck": [-16, 0, 0, 0, -1, 0], "head": [2, 0, 0], "left_ear": [0, -40, -14], "right_ear": [0, 40, 14]},
    # Ears flat and the hair on its back up: go away, slowly.
    "charge": {"neck": [26, 0, 0, 0, 1, 0], "head": [-8, 0, 0], "body": [3, 0, 0], "left_ear": [-20, -62, 46], "right_ear": [-20, 62, -46], "hackles": [0, 0, 0, 0, -3.2, 0]},
    # Up on its hind legs and down with the front hoofs.
    "kick": {"body": [-30, 0, 0, 0, -7, 3], "neck": [22, 0, 0], "left_front_leg": [-78, 0, 0, 0, -10.5, -1], "right_front_leg": [-46, 0, 0, 0, -10.5, -1],
             "left_front_shin": [26, 0, 0], "right_front_shin": [66, 0, 0], "left_hind_leg": [8, 0, 0], "right_hind_leg": [-8, 0, 0], "left_ear": [-20, -62, 46],
             "right_ear": [-20, 62, -46], "hackles": [0, 0, 0, 0, -3.2, 0]},
    "call": {"neck": [2, 0, 0], "head": [-34, 0, 0], "left_ear": [0, -26, 14], "right_ear": [0, 26, -14]},
    "dead": {"neck": [22, -12, 0], "head": [-10, -22, 0], "left_front_leg": [-22, 0, 0], "right_front_leg": [8, 0, -14], "left_front_shin": [34, 0, 0], "right_front_shin": [14, 0, 0],
             "left_hind_leg": [-6, 0, 0], "right_hind_leg": [18, 0, -12], "left_hind_shin": [12, 0, 0], "right_hind_shin": [4, 0, 0]},
}

# ---------------------------------------------------------------- calf


CALF = palette("4f2f1c 6b4227 855433 9c6841 b27e54")


def calf_parts():
    front = part((1.7, 11, -4), box((-1, -2, -1.5), (2, 7, 3), 0, "thigh"), left_front_shin=part((0, 5, 0), box((-1, 0, -1), (2, 8, 2), -0.1, "shin")))
    hind = part((1.7, 11, 4.5), box((-1, -2, -1.5), (2, 6, 4), 0, "thigh"), left_hind_shin=part((0, 4, 1), box((-1, 0, -1), (2, 9, 2), -0.1, "shin")))
    head = part((0, -1, -5), box((-2, -2.5, -3), (4, 5, 4), 0.1, "skull"), box((-1.5, -1.5, -7), (3, 4, 4), 0, "nose"), turn=(36, 0, 0),
        **pairs(left_ear=part((1.7, -2, 0), box((0, -1, -0.5), (4, 2, 1), 0, "ear"), turn=(0, 24, -34))))
    return {
        "body": part((0, 7.5, 0), box((-3, -4, -6), (6, 8, 7), 0, "chest"), box((-2.5, -3.5, 0), (5, 7, 7), 0.1, "loin"),
            neck=part((0, -2, -5), box((-1.5, -2, -5), (3, 5, 6), 0, "neck"), turn=(-34, 0, 0), head=head),
            tail=part((0, -3, 7), box((-0.5, 0, -0.5), (1, 2, 1), 0, "tail"), turn=(14, 0, 0))),
        **pairs(left_front_leg=front, left_hind_leg=hind),
    }


def calf_coat(s):
    if s.name == "ear":
        return PALE[0] if s.face == "front" and s.row == 0 and s.lx < 3 else CALF[1 + (s.hair > 0.6)]
    if s.box == "nose":
        if s.face == "front":
            return DARK[0] if s.row == 1 and s.col != 1 else MUZZLE[1]
        return MUZZLE[(2 if s.face == "top" else 1) + (s.hair > 0.6)] if s.lz < -4.5 else CALF[2]
    if s.box == "skull":
        if s.face == "side" and s.row in (1, 2) and -2.6 < s.lz < -0.8:
            return WHITE_OF_EYE if s.row == 1 and s.lz > -1.8 else DARK[0]
        return CALF[2 + (s.hair > 0.5)]
    if s.box == "shin":
        return DARK[1] if s.y > 22.4 or s.face == "bottom" else LEG[1 + (s.hair > 0.4)]
    if s.box == "thigh":
        return LEG[1] if s.y > 14 + 2 * s.hair else CALF[2 + (s.hair > 0.5)]
    # One colour with a dark line along the back. No spots, unlike a fawn.
    if s.face == "top" and s.side < 1:
        return CALF[1]
    return CALF[min(4, 2 + (s.hair > 0.4) + (s.hair > 0.85))] if s.face != "bottom" else CALF[2]


CALF_POSES = {
    "graze": {"neck": [84, 0, 0, 0, 2, 0], "head": [-14, 0, 0], "body": [12, 0, 0, 0, 1, 0], "left_front_leg": [-22, 0, -6, 0, 1.4, 0], "right_front_leg": [14, 0, 6, 0, 1.4, 0]},
    "alert": {"neck": [-14, 0, 0], "head": [4, 0, 0], "left_ear": [0, -34, -12], "right_ear": [0, 34, 12]},
    "dead": {"neck": [22, -14, 0], "head": [0, -20, 0], "left_front_leg": [-20, 0, 0], "right_front_leg": [10, 0, -14], "right_hind_leg": [16, 0, -14], "left_hind_shin": [16, 0, 0]},
}

ANIMALS = {
    "moose": (moose_parts, MOOSE_POSES, 128, {"moose": moose_coat(False), "moose_male": moose_coat(True)}),
    "moose_young": (calf_parts, CALF_POSES, 64, {"moose_young": calf_coat}),
}
