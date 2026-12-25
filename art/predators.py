"""Brown bear, lynx and wolverine, for animals.py."""
from shaping import *

# ---------------------------------------------------------------- brown bear


BEAR = palette("2f1f16 442c1d 5a3b26 704c31 8a6442 a37f58")
BEAR_SNOUT = palette("6b4f37 8f6f4f ab8a66")
NOSE = palette("120e0d 2a211d")
CLAW = palette("cbbd9d 8f7e63")


def bear_leg(x, y, z, front):
    long = 24 - y
    return part((x, y, z), box((-2.5, -2, -2.5), (5, long + 1, 5), 0, "leg"),
        box((-2.5, long - 2, -4), (5, 2, 2), 0.05, "paw"))


def bear_parts():
    ears = pairs(left_ear=part((3, -3.6, -1), box((-1.5, -2, -0.5), (3, 3, 1), 0, "ear"), turn=(0, -14, 22)))
    head = part((0, -1.5, -10), box((-4, -4, -6), (8, 8, 7), 0, "skull"), box((-2, 0, -10), (4, 4, 5), 0, "snout"), turn=(12, 0, 0), **ears)
    return {
        "body": part((0, 11, 0), box((-6, -6, -10), (12, 13, 11), 0, "chest"), box((-5.5, -5, 0), (11, 12, 11), 0, "loin"),
            # The hump by which you know a brown bear.
            box((-3.5, -7.5, -8.5), (7, 3, 7), 0, "hump"), head=head,
            tail=part((0, -3, 11), box((-1, -1, -0.5), (2, 3, 2), 0, "tail"), turn=(20, 0, 0))),
        **pairs(left_front_leg=bear_leg(3.3, 15, -6.5, True), left_hind_leg=bear_leg(3, 15, 7.5, False)),
    }


def bear_coat(young=False):
    def coat(s):
        if s.name == "ear":
            return BEAR[1] if s.face == "front" and 0 < s.row and 0 < s.col < s.w - 1 else BEAR[3 - (s.hair > 0.6)]
        if s.box == "snout":
            if s.face == "front":
                return NOSE[s.row > 0] if s.row < 2 and 0 < s.col < s.w - 1 else BEAR_SNOUT[1]
            if s.face == "side" and s.row == s.h - 1:
                return BEAR[1]
            return NOSE[0] if s.face == "top" and s.lz < (-3.9 if young else -8.9) and s.side < 1 else BEAR_SNOUT[(1 if s.face == "top" else 0) + (s.hair > 0.45)]
        if s.box == "skull":
            if s.face == "side" and s.row == (1 if young else 3) and s.lz - s.front < 2 and s.lz - s.front > (0 if young else 1):
                return NOSE[0]
            if s.face == "front" and s.side > 1.4 and s.row == (1 if young else 3) and s.side < 2.6 and not young:
                return NOSE[0]
            return BEAR[(2 if s.face == "top" else 3) + (s.hair > 0.55) + (s.hair > 0.9)]
        if s.box == "paw":
            # Long pale claws.
            return CLAW[0 if s.col % 2 == 0 else 1] if s.face == "front" and s.row == s.h - 1 else BEAR[0 + (s.hair > 0.5)]
        if s.box == "leg":
            return BEAR[(0 if s.y > 20 else 1) + (s.hair > 0.45)]
        if s.box == "hump":
            return BEAR[3 + (s.hair > 0.4) + (s.hair > 0.85)]
        if young and s.box == "trunk" and blotch(s, [(0, 18, -6, 3.4)], 4, 0.4) > 0:
            # Cubs often have a pale collar.
            return PALE[1 + (s.hair > 0.5)]
        hair = clumps(s.side if s.face != "top" else s.x + 40, s.y, s.z, 4.0, 2.0)
        light = blotch(s, [(5, 6, -6, 6.5), (-5, 6, -6, 6.5), (0, 5, -5, 6)], 2, 0.5) > 0
        return BEAR[min(5, max(0, 1 + (hair > 0.35) + (hair > 0.8) + light - (s.y > 15)))]
    return coat


BEAR_POSES = {
    "graze": {"head": [26, 0, 0, 0, 3.4, -0.5], "body": [6, 0, 0, 0, 0.8, 0], "left_front_leg": [-12, 0, 0], "right_front_leg": [6, 0, 0]},
    # Stands up to see who is there. It is not angry yet.
    "alert": {"body": [-62, 0, 0, 0, -5.5, 6.0], "head": [58, 0, 0, 0, -2.0, -0.5], "left_front_leg": [-30, 0, 0, 0, -13.0, 5.5], "right_front_leg": [-30, 0, 0, 0, -13.0, 5.5],
              "left_hind_leg": [0, 0, -4, 0, 0, 1.0], "right_hind_leg": [0, 0, 4, 0, 0, 1.0], "left_ear": [0, -10, 0], "right_ear": [0, 10, 0]},
    # Head low, ears flat: now it is.
    "charge": {"head": [22, 0, 0, 0, 2.6, -1.0], "body": [5, 0, 0], "left_ear": [-50, 0, 10], "right_ear": [-50, 0, -10]},
    "rest": {"body": [0, 0, 0, 0, 5.4, 0], "head": [8, 24, 0, 0, 3.4, 1.0], "left_front_leg": [-84, 0, 0, 0, 6.2, -1.0], "right_front_leg": [-84, 0, 0, 0, 6.2, -1.0],
             "left_hind_leg": [-84, 0, 0, 0, 6.2, -1.0], "right_hind_leg": [-84, 0, 0, 0, 6.2, -1.0]},
    "dead": {"head": [4, -14, 0], "left_front_leg": [-26, 0, 0], "right_front_leg": [10, 0, -16], "left_hind_leg": [16, 0, 0], "right_hind_leg": [-8, 0, -16]},
}


def cub_parts():
    def leg(z):
        return part((1.8, 20, z), box((-1.5, -1, -1.5), (3, 5, 3), 0, "leg"))
    head = part((0, -1.5, -4), box((-2.5, -3, -3.5), (5, 5, 5), 0.1, "skull"), box((-1.5, -0.5, -5.5), (3, 2, 2), 0, "snout"), turn=(8, 0, 0),
        **pairs(left_ear=part((2.1, -2.7, -0.5), box((-1, -1.5, -0.5), (2, 2, 1), 0.1, "ear"), turn=(0, -14, 26))))
    return {
        "body": part((0, 17, 0), box((-3, -3, -5), (6, 6, 10), 0, "trunk"), head=head, tail=part((0, -2, 5), box((-0.5, -0.5, -0.5), (1, 1, 1), 0, "tail"))),
        **pairs(left_front_leg=leg(-3.2), left_hind_leg=leg(3.4)),
    }


CUB_POSES = {
    "graze": {"head": [24, 0, 0, 0, 1.6, 0], "body": [8, 0, 0]},
    "alert": {"body": [-56, 0, 0, 0, -1.6, 2.2], "head": [50, 0, 0], "left_front_leg": [-30, 0, 0, 0, -4.6, 2.4], "right_front_leg": [-30, 0, 0, 0, -4.6, 2.4]},
    "rest": {"body": [0, 0, 0, 0, 3, 0], "head": [10, 24, 0, 0, 1.4, 0], "left_front_leg": [-84, 0, 0, 0, 2.6, 0], "right_front_leg": [-84, 0, 0, 0, 2.6, 0],
             "left_hind_leg": [-84, 0, 0, 0, 2.6, 0], "right_hind_leg": [-84, 0, 0, 0, 2.6, 0]},
    "dead": {"head": [6, -14, 0], "left_front_leg": [-24, 0, 0], "right_hind_leg": [18, 0, -10]},
}

# ---------------------------------------------------------------- lynx


LYNX = palette("6a5039 86684a a5845f bd9d76 d2b78f e4d2b2")
LYNX_WINTER = palette("6d665d 8a8379 a59e92 bab4a8 cfcabf e4e1d8")
LYNX_SPOT = palette("3b2a1f 5b4330")
AMBER = palette("d9a13a")[0]


def lynx_parts():
    front = part((1.8, 13, -5), box((-1.5, -1.5, -1.5), (3, 7, 3), 0, "thigh"), left_front_shin=part((0, 5, 0), box((-1, 0, -1), (2, 6, 2), 0.2, "shin"), box((-1.5, 4, -2), (3, 2, 4), 0, "paw")))
    hind = part((1.8, 12, 5.5), box((-1.5, -2, -2), (3, 7, 5), 0, "thigh"), left_hind_shin=part((0, 5, 1), box((-1, 0, -1), (2, 7, 2), 0.2, "shin"), box((-1.5, 5, -2.5), (3, 2, 4), 0, "paw")))
    ear = part((1.8, -3, -0.5), box((-1, -2.5, -0.5), (2, 3, 1), 0, "ear"), box((-0.5, -4.5, -0.5), (1, 2, 1), -0.2, "tuft"), turn=(0, -12, 14))
    head = part((0, -2, -8.5), box((-2.5, -3, -4), (5, 5, 5), 0.1, "skull"), box((-1.5, -0.5, -5.5), (3, 2, 2), 0, "snout"),
        # Whiskers that hang down like a beard.
        box((-3.5, -0.5, -2), (7, 4, 2), 0, "ruff"), turn=(6, 0, 0), **pairs(left_ear=ear))
    return {
        "body": part((0, 11, 0), box((-3, -3.5, -8), (6, 7, 9), 0, "chest"), box((-2.8, -4, 0), (6, 7, 9), -0.2, "loin"), head=head,
            tail=part((0, -3, 8.5), box((-1, 0, -1), (2, 4, 2), 0, "tail"), turn=(30, 0, 0))),
        **pairs(left_front_leg=front, left_hind_leg=hind),
    }


def spotted(s, seed, part_dark):
    """How deep a place is in one of the small uneven spots: above 0 it is dark, just below it is the border."""
    deep = -1.0
    cell = 2.6
    cx, cy, cz = (math.floor(v / cell) for v in (s.x + 40, s.y, s.z + 40))
    for dx in (-1, 0, 1):
        for dy in (-1, 0, 1):
            for dz in (-1, 0, 1):
                key = (cx + dx, cy + dy, cz + dz, seed)
                if chances(*key) < part_dark:
                    middle = [(c + 0.2 + 0.6 * chances(*key, axis)) * cell for c, axis in zip(key, "xyz")]
                    # Longer than high, and leaning one way or the other.
                    x, y, z = (a - b for a, b in zip((s.x + 40, s.y, s.z + 40), middle))
                    y += (chances(*key, "lean") - 0.5) * 1.6 * z
                    deep = max(deep, 0.55 + 0.6 * chances(*key, "r") + 0.35 * (s.hair - 0.5) - math.hypot(x, 1.2 * y, 0.8 * z))
    return deep


def lynx_coat(fur, young=False):
    def coat(s):
        if s.box == "tuft":
            return DARK[0] if s.row < 1 or s.hair > 0.3 else CLEAR
        if s.name == "ear":
            return DARK[1] if s.face == "back" and s.row > 0 else fur[5] if s.face == "front" and s.row > 0 else fur[2]
        if s.box == "ruff":
            if s.row >= s.h - int(2.5 * clumps(s.x + 40, 0, s.z, 1.0)) and s.face not in ("top", "bottom"):
                return CLEAR
            return DARK[2] if s.side > 2.4 and s.row == 1 else fur[5 - (s.hair > 0.6)]
        if s.box == "snout":
            if s.face == "front":
                return palette("a5645a")[0] if s.row == 0 and s.col == 1 else fur[5]
            return fur[5] if s.face != "top" else fur[3]
        if s.box == "skull":
            if s.face == "front" and s.row == 2 and s.side > 0.9:
                return DARK[0] if s.side < 1.9 else AMBER
            if s.face == "side" and s.row == 2 and s.lz - s.front < 1:
                return DARK[0]
            if s.face == "side" and s.row in (2, 3) and s.lz - s.front < 3:
                return fur[5]
            return fur[(2 if s.face == "top" else 3) + (s.hair > 0.6)] if not (s.face in ("top", "front") and s.row < 2 and s.col % 2 == 1 and s.hair > 0.5) else LYNX_SPOT[1]
        if s.name == "tail":
            # Stubby, with a black end.
            return DARK[0] if s.ly > 2.4 else fur[2 + (s.hair > 0.5)]
        if s.face == "bottom" and s.name == "body" or s.name == "body" and s.y > 13.4:
            return fur[5 - (s.hair > 0.6)]
        if s.box == "paw":
            return fur[4 + (s.hair > 0.5)]
        deep = spotted(s, 3, 0.35 if s.box in ("thigh", "shin") else 0.6)
        if deep > 0:
            return LYNX_SPOT[s.hair > 0.45]
        if deep > -0.4:
            return fur[0 if s.hair > 0.5 else 1]
        if s.box in ("shin", "thigh") and s.face == "side" and s.side < 1.5:
            return fur[5]
        return fur[(1 if s.face == "top" and s.side < 1.2 else 2) + (s.hair > 0.35) + (s.hair > 0.8)]
    return coat


LYNX_POSES = {
    "graze": {"head": [34, 0, 0, 0, 5.0, 0], "body": [14, 0, 0, 0, 1.0, 0], "left_front_leg": [-22, 0, 0, 0, 1.2, -1], "right_front_leg": [-14, 0, 0, 0, 1.2, -1], "left_front_shin": [30, 0, 0], "right_front_shin": [22, 0, 0]},
    "alert": {"head": [-12, 0, 0, 0, -1.0, 0], "left_ear": [0, -14, -6], "right_ear": [0, 14, 6]},
    # Flat on the ground before it jumps.
    "charge": {"body": [2, 0, 0, 0, 4.6, 0], "head": [-4, 0, 0, 0, 1.6, -0.6], "left_ear": [-40, -20, 20], "right_ear": [-40, 20, -20],
               "left_front_leg": [-34, 0, 0, 0, 4.6, 0], "right_front_leg": [-46, 0, 0, 0, 4.6, 0], "left_front_shin": [70, 0, 0], "right_front_shin": [84, 0, 0],
               "left_hind_leg": [-40, 0, 0, 0, 4.6, 0], "right_hind_leg": [-40, 0, 0, 0, 4.6, 0], "left_hind_shin": [78, 0, 0], "right_hind_shin": [78, 0, 0]},
    "climb": {"body": [-84, 0, 0, 0, -1.0, -3.0], "head": [56, 0, 0], "left_front_leg": [-104, 0, 0, 0, -9.0, 1.0], "right_front_leg": [-120, 0, 0, 0, -9.0, 1.0],
              "left_hind_leg": [-40, 0, 0, 0, -1.0, -2.0], "right_hind_leg": [-60, 0, 0, 0, -1.0, -2.0]},
    "rest": {"body": [0, 0, 0, 0, 8.6, 0], "head": [6, 0, 0, 0, 0.5, 0], "left_front_leg": [-84, 0, 0, 0, 9.4, 0], "right_front_leg": [-84, 0, 0, 0, 9.4, 0],
             "left_hind_leg": [-80, 0, 0, 0, 8.6, 0], "right_hind_leg": [-80, 0, 0, 0, 8.6, 0], "left_hind_shin": [70, 0, 0], "right_hind_shin": [70, 0, 0]},
    "dead": {"head": [10, -18, 0], "left_front_leg": [-26, 0, 0], "right_front_leg": [10, 0, -14], "left_hind_leg": [18, 0, 0], "right_hind_leg": [-6, 0, -14], "left_front_shin": [30, 0, 0], "tail": [20, 0, 0]},
}


# ---------------------------------------------------------------- wolverine


WOLVERINE = palette("1c1412 2b1e19 3c2a21 50392c 6a4d3a")
BAND = palette("a07a4e bd9762 d3b27f")


def wolverine_parts():
    def leg(x, z):
        return part((x, 18, z), box((-1.5, -1.5, -1.5), (3, 7, 3), 0, "leg"), box((-1.5, 4.5, -3), (3, 1, 2), 0.05, "paw"))
    head = part((0, -0.5, -7), box((-2.5, -3, -4), (5, 5, 5), 0, "skull"), box((-1.5, -0.7, -6), (3, 3, 2), 0, "snout"), turn=(14, 0, 0),
        **pairs(left_ear=part((2, -2.6, -0.6), box((-1, -1.2, -0.5), (2, 2, 1), 0, "ear"), turn=(0, -10, 24))))
    return {
        "body": part((0, 16, 0), box((-3.5, -3.5, -7), (7, 7, 7), 0, "chest"), box((-4, -4.2, -1), (8, 8, 9), 0, "loin"), head=head,
            tail=part((0, -2.5, 7.8), box((-1.5, -1, 0), (3, 3, 7), 0, "tail"), turn=(-34, 0, 0))),
        **pairs(left_front_leg=leg(2.2, -4.5), left_hind_leg=leg(2.5, 5)),
    }


def wolverine_coat(young=False):
    def coat(s):
        w = WOLVERINE
        if s.name == "ear":
            return BAND[0] if s.row == 0 else w[1]
        if s.box == "snout":
            return NOSE[0] if s.face == "front" and s.row == 0 or s.face == "top" and s.row == s.h - 1 else w[(s.hair > 0.5)]
        if s.box == "skull":
            if s.face == "side" and s.row == 2 and s.lz - s.front < 1.2 or s.face == "front" and s.row == 2 and s.side > 1.4:
                return DARK[0]
            # A pale mask over the eyes.
            if s.row < 2 and s.face in ("front", "side") or s.face == "top" and s.lz - s.front < 1.6:
                return BAND[1 + (s.hair > 0.5)] if s.hair > 0.2 or s.row == 1 else BAND[0]
            return w[1 + (s.hair > 0.5)]
        if s.box == "paw":
            return CLAW[s.col % 2] if s.face == "front" else w[0]
        if s.name == "tail":
            return w[1 + int(2.99 * clumps(s.x + 40, s.ly, s.lz, 2.0))] if s.lz < 5 else w[0]
        if s.box in ("chest", "loin", "trunk"):
            # Two pale bands from the shoulders along the flanks, which meet at the tail.
            top = 17.3 - 3.2 * soft(s.z / 2.3, 0, s.x > 0, "band") - (0.2 * max(0, s.z - 2)) + (1.1 if young else 0)
            wide = 0.9 + 1.2 * soft(s.z / 2.2, 1, s.x > 0, "wide")
            inside = 1 - abs(s.y - top) / wide if s.face != "top" and s.z > -5.5 else -1
            if s.face == "back":
                inside = 1 - abs(s.y - 14.4 - (1.0 if young else 0)) / 1.5
            if inside + 0.5 * (s.hair - 0.5) > 0:
                return BAND[(inside > 0.3) + (s.hair > 0.6)]
            if inside > -0.55 and s.hair > 0.45:
                return w[4]
            return w[(2 if s.face == "top" else 1) + (s.hair > 0.4) + (s.hair > 0.85) - (s.y > 18)]
        return w[(s.hair > 0.45) + (s.y < 18)]
    return coat


WOLVERINE_POSES = {
    "graze": {"head": [30, 0, 0, 0, 2.6, 0], "body": [8, 0, 0, 0, 0.8, 0], "left_front_leg": [-14, 0, 0], "right_front_leg": [6, 0, 0]},
    "alert": {"body": [-50, 0, 0, 0, -2.5, 3.5], "head": [46, 0, 0, 0, -1.0, 0], "left_front_leg": [-34, 0, 0, 0, -8.0, 4.5], "right_front_leg": [-34, 0, 0, 0, -8.0, 4.5], "tail": [50, 0, 0]},
    # Back arched, tail up, all teeth.
    "charge": {"body": [-8, 0, 0, 0, -1.4, 0], "head": [14, 0, 0, 0, 1.5, -0.5], "tail": [64, 0, 0], "left_ear": [-40, 0, 0], "right_ear": [-40, 0, 0]},
    "rest": {"body": [0, 0, 0, 0, 3.6, 0], "head": [6, 20, 0, 0, 1.6, 0], "left_front_leg": [-84, 0, 0, 0, 4.4, 0], "right_front_leg": [-84, 0, 0, 0, 4.4, 0],
             "left_hind_leg": [-84, 0, 0, 0, 4.4, 0], "right_hind_leg": [-84, 0, 0, 0, 4.4, 0], "tail": [20, 30, 0]},
    "dead": {"head": [6, -16, 0], "left_front_leg": [-26, 0, 0], "right_front_leg": [10, 0, -14], "left_hind_leg": [20, 0, 0], "right_hind_leg": [-6, 0, -14], "tail": [30, 0, 0]},
}

ANIMALS = {
    "brown_bear": (bear_parts, BEAR_POSES, 128, {"brown_bear": bear_coat()}),
    "brown_bear_young": (cub_parts, CUB_POSES, 64, {"brown_bear_young": bear_coat(True)}),
    "lynx": (lynx_parts, LYNX_POSES, 64, {"lynx": lynx_coat(LYNX), "lynx_winter": lynx_coat(LYNX_WINTER)}),
    "lynx_young": (lynx_parts, LYNX_POSES, 64, {"lynx_young": lynx_coat(LYNX, True)}, {"scale": 0.5, "head": 1.35}),
    "wolverine": (wolverine_parts, WOLVERINE_POSES, 64, {"wolverine": wolverine_coat()}),
    "wolverine_young": (wolverine_parts, WOLVERINE_POSES, 64, {"wolverine_young": wolverine_coat(True)}, {"scale": 0.5, "head": 1.3}),
}
