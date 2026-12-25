"""Hare, squirrel and birds, for animals.py. All birds are one shape with other sizes, and so are all chicks."""
from shaping import *

# ---------------------------------------------------------------- hare


HARE = palette("4f3a28 6f5238 8f6d4a a9865e c2a279 d8bf98")
SNOW_HARE = palette("a9a6a4 c4c2c0 d8d6d4 e6e5e3 f1f0ee fbfaf8")


def hare_parts():
    front = part((1.1, 19.5, -3.5), box((-0.5, -0.5, -0.5), (1, 5, 1), 0.2, "leg"))
    hind = part((2, 18.5, 3), box((-0.5, -2, -2), (2, 5, 4), 0, "thigh"),
        left_hind_shin=part((0.5, 3, 1.5), box((-1, 1.5, -5), (2, 1, 5), 0, "foot"), box((-0.5, -1, -1), (1, 3, 1), 0, "leg")))
    head = part((0, -1.5, -4), box((-1.5, -3, -3), (3, 3, 4), 0.1, "skull"), box((-1, -1.7, -4.2), (2, 2, 2), 0, "muzzle"), turn=(6, 0, 0),
        **pairs(left_ear=part((0.8, -2.8, 0), box((-1, -5, -0.5), (2, 5, 1), 0, "ear"), turn=(-16, 0, 10))))
    return {
        "body": part((0, 18, 0), box((-2, -2, -4.5), (4, 5, 5), 0, "chest"), box((-2, -3, 0), (4, 6, 5), 0.3, "rump"), head=head,
            tail=part((0, -1.5, 5), box((-1, -1, -0.5), (2, 2, 2), 0, "tail"), turn=(20, 0, 0))),
        **pairs(left_front_leg=front, left_hind_leg=hind),
    }


def hare_coat(fur, ear_tip, eye=DARK[0]):
    def coat(s):
        if s.name == "ear":
            if s.row == 0 and s.face != "bottom":
                return ear_tip
            return PALE[2] if s.face == "front" and fur is HARE else fur[1 if s.face == "back" else 3]
        if s.name == "tail":
            return DARK[2] if s.face == "top" and fur is HARE else SNOW_HARE[5]
        if s.box == "muzzle":
            return DARK[2] if s.face == "front" and s.row == 0 else fur[5] if s.face in ("front", "bottom") or s.row == 1 else fur[3]
        if s.box == "skull":
            if s.face == "side" and s.row == 1 and -2.4 < s.lz < -0.6:
                return eye if s.lz < -1.4 else PALE[3]
            return fur[(2 if s.face == "top" else 3) + (s.hair > 0.6)]
        if s.box in ("leg", "foot"):
            return fur[3 + (s.hair > 0.5)]
        if s.face == "bottom" or s.y > 20.2 and s.box in ("chest", "rump"):
            return fur[5]
        return fur[(1 if s.face == "top" else 2) + (s.hair > 0.4) + (s.hair > 0.8)]
    return coat


HARE_POSES = {
    "graze": {"body": [10, 0, 0, 0, 0.5, 0], "head": [34, 0, 0, 0, 0.8, 0], "left_ear": [-24, 0, 0], "right_ear": [-24, 0, 0], "left_front_leg": [-14, 0, 0], "right_front_leg": [-14, 0, 0]},
    # Sits up, ears high.
    "alert": {"body": [-38, 0, 0, 0, -1.0, 1.5], "head": [36, 0, 0], "left_ear": [14, 0, -4], "right_ear": [14, 0, 4], "left_front_leg": [-20, 0, 0, 0, -3.5, 1.5], "right_front_leg": [-20, 0, 0, 0, -3.5, 1.5]},
    "dead": {"head": [10, -20, 0], "left_front_leg": [-34, 0, 0], "right_front_leg": [-14, 0, 0], "left_hind_leg": [30, 0, 0], "right_hind_leg": [16, 0, 0], "left_hind_shin": [50, 0, 0], "right_hind_shin": [40, 0, 0],
             "left_ear": [-40, 0, 0], "right_ear": [-50, 0, 0]},
}

# ---------------------------------------------------------------- squirrel


SQUIRREL = palette("5c2814 7e3a1c 9f4e26 bb6634 d28049 e29c66")
SQUIRREL_WINTER = palette("4a3530 654a42 7f6158 97796d ae9184 c4a99c")


def squirrel_parts():
    front = part((0.9, 21.5, -2.2), box((-0.5, -0.5, -0.5), (1, 3, 1), 0, "leg"))
    hind = part((1.3, 21, 1.2), box((-0.5, -1.5, -1), (1, 3, 3), 0.1, "thigh"), left_hind_shin=part((0, 2, 0.5), box((-0.5, 0, -2), (1, 1, 3), 0, "foot")))
    head = part((0, -0.8, -2.8), box((-1.5, -2.2, -2.6), (3, 3, 3), 0, "skull"), box((-0.5, -0.4, -3.4), (1, 1, 1), 0.1, "muzzle"), turn=(4, 0, 0),
        **pairs(left_ear=part((1, -2, -0.6), box((-0.5, -2, -0.5), (1, 2, 1), 0, "ear"), turn=(0, 0, 14))))
    tail = part((0, -0.6, 2.8), box((-1, -5, -1), (2, 6, 2), 0.1, "brush"), turn=(-24, 0, 0),
        tail_tip=part((0, -4.5, 0), box((-1.5, -4, -1), (3, 4, 3), 0, "brush"), turn=(-30, 0, 0)))
    return {
        "body": part((0, 21, 0), box((-1.5, -1.8, -3), (3, 3, 6), 0.1, "trunk"), head=head, tail=tail),
        **pairs(left_front_leg=front, left_hind_leg=hind),
    }


def squirrel_coat(fur):
    def coat(s):
        if s.name == "ear":
            return fur[0] if s.row == 0 else fur[2]
        if s.box == "brush":
            return fur[1 + int(2.99 * clumps(s.side, s.ly, s.lz, 1.0, 2.0))]
        if s.box == "muzzle":
            return DARK[1] if s.face == "front" else PALE[3]
        if s.box == "skull":
            if s.face == "side" and s.row == 1 and -2 < s.lz < -1:
                return DARK[0]
            return PALE[3] if s.face == "bottom" or s.face == "front" and s.row == 2 else fur[3 if s.face != "top" else 2]
        if s.box in ("leg", "foot"):
            return fur[2]
        if s.face in ("bottom", "front"):
            return PALE[3]
        return fur[(2 if s.face == "top" else 3) + (s.hair > 0.7)]
    return coat


SQUIRREL_POSES = {
    # Sits up and eats from its hands.
    "graze": {"body": [-50, 0, 0, 0, -0.6, 0.6], "head": [58, 0, 0], "tail": [52, 0, 0], "left_front_leg": [-58, 0, 0, 0, -2.6, 0.4], "right_front_leg": [-58, 0, 0, 0, -2.6, 0.4]},
    "alert": {"body": [-30, 0, 0, 0, -0.4, 0.4], "head": [24, 0, 0], "tail": [36, 0, 0], "left_front_leg": [-10, 0, 0, 0, -1.8, 0.4], "right_front_leg": [-10, 0, 0, 0, -1.8, 0.4]},
    # Flat against a trunk, which is in front of it.
    "climb": {"body": [-86, 0, 0, 0, -2.0, -0.5], "head": [50, 0, 0], "tail": [30, 0, 0], "left_front_leg": [-80, 0, 0, 0, -4.6, 0.6], "right_front_leg": [-80, 0, 0, 0, -4.6, 0.6],
              "left_hind_leg": [-70, 0, 0, 0, 0, 0.5], "right_hind_leg": [-70, 0, 0, 0, 0, 0.5]},
    "dead": {"head": [10, -14, 0], "tail": [-50, 0, 0], "left_front_leg": [-36, 0, 0], "right_front_leg": [-10, 0, 0], "left_hind_leg": [36, 0, 0], "right_hind_leg": [14, 0, 0]},
}

# ---------------------------------------------------------------- birds


def bird_parts(leg, body, neck, head, bill, tail, wing, flight, stoop=0, lean=0, web=False):
    """Sizes in pixels. body, head and bill: wide, high, long. neck: wide, high. tail: wide, long. wing: high and long when it is folded.
    flight: two parts of the open wing, and how deep it is. stoop: how far the neck leans forward. lean: how far the body stands up."""
    bw, bh, bl = body
    nw, nh = neck
    hw, hh, hd = head
    inner, outer, deep = flight
    shoulder = (bw / 2, -bh / 2 + 0.6, -bl / 2 + 1.2)
    foot = (3, 1, 3) if web else (2, 1, 3)
    crown = part((0, -nh, 0), box((-hw / 2, -hh + 0.6, -hd + nw / 2), head, 0, "skull"),
        box((-bill[0] / 2, -hh / 2 + 0.2, -hd + nw / 2 - bill[2]), bill, 0 if bill[1] > 1 else -0.1, "bill"), turn=(lean - stoop, 0, 0))
    return {
        "body": part((0, 24 - leg - bh / 2, 0), box((-bw / 2, -bh / 2, -bl / 2), body, 0, "trunk"), turn=(-lean, 0, 0),
            neck=part((0, -bh / 2 + 1.2, -bl / 2 + nw / 2 + 0.2), box((-nw / 2, -nh, -nw / 2), (nw, nh + 1, nw), 0.05, "neck"), turn=(stoop, 0, 0), head=crown),
            tail=part((0, -bh / 2 + 1, bl / 2 - 0.5), box((-tail[0] / 2, -0.5, 0), (tail[0], 1, tail[1]), 0, "tail"), turn=(-6, 0, 0)),
            **pairs(left_wing=part(shoulder, box((-0.4, 0, 0), (1, *wing), 0, "wing")),
                left_flight=part(shoulder, box((-0.5, -0.5, 0), (inner, 1, deep), -0.1, "flight"),
                    left_flight_tip=part((inner - 0.5, 0, 0), box((0, -0.5, 0.3), (outer, 1, deep - 1), -0.2, "flight_tip"))))),
        **pairs(left_leg=part((bw / 4, 24 - leg - 0.5, 0.4), box((-0.5, 0, -0.5), (1, leg, 1), 0, "leg"), box((-foot[0] / 2, leg - 0.4, -2.2), foot, -0.1, "foot"))),
    }


def bird_poses(long_neck=False, hisses=False):
    poses = {
        "graze": {"body": [16, 0, 0, 0, 0.3, 0], "neck": [64 if long_neck else 40, 0, 0, 0, 0.6, 0], "head": [-14 if long_neck else 16, 0, 0]},
        "alert": {"body": [-8, 0, 0], "neck": [-14, 0, 0, 0, -0.7, 0], "head": [14, 0, 0]},
        "fly": {"neck": [62 if long_neck else 26, 0, 0], "head": [-60 if long_neck else -26, 0, 0], "left_leg": [84, 0, 0, 0, -0.8, 1.0], "right_leg": [84, 0, 0, 0, -0.8, 1.0], "tail": [4, 0, 0]},
        "dead": {"neck": [30, 24, 0], "head": [20, 0, 0], "left_leg": [30, 0, 0], "right_leg": [54, 0, 0], "left_wing": [0, 0, -34]},
    }
    # On its eggs, legs away.
    poses["rest"] = {"body": [0, 0, 0, 0, 2.2, 0], "neck": [10, 0, 0, 0, 0.4, 0], "left_leg": [80, 0, 0, 0, -0.6, 0], "right_leg": [80, 0, 0, 0, -0.6, 0]}
    if hisses:
        poses["charge"] = {"body": [6, 0, 0], "neck": [66, 0, 0], "head": [-62, 0, 0], "left_wing": [0, -24, -56], "right_wing": [0, 24, 56]}
    return poses


def bird_coat(paint_body, bill, legs, eye_at=(1, 1)):
    """paint_body gets every spot but the bill, the legs and the eye."""
    def coat(s):
        if s.box == "bill":
            return bill[1 if s.face == "top" else 0]
        if s.box in ("leg", "foot"):
            return legs[1 if s.face == "top" else 0]
        if s.box == "skull" and s.face == "side" and s.row == eye_at[0] and int(s.lz - s.box_front) == eye_at[1]:
            return DARK[0]
        return paint_body(s)

    def with_front(s):
        s.box_front = -99 if s.box != "skull" else s.front
        return coat(s)
    return with_front


def barred(s, colors, width=2):
    """Feathers in rows with a pale edge, as on a goose or a hen."""
    along = math.floor(s.z + 40 + 0.5 * (math.floor(s.y) % 2))
    return colors[2 if along % (width + 1) == width else (s.hair > 0.55)]


MALLARD = {"green": palette("0f3d2c 17583e 257a55 3f9c72"), "breast": palette("4a261a 613524"), "flank": palette("a09c92 b4b0a5 c8c4b8"), "back": palette("5a4c3e 6e5f4f 83735f"),
           "rump": palette("17161a 24232a"), "blue": palette("2d4d9b 4569bd")}
HEN = palette("5b4630 6d5439 9c8159 846846 b9a077")
GOOSE = palette("62584d 74695c 9c907f 8b8071 a89c8a e9e5db")
PARTRIDGE = {"grey": palette("7c776f 918c83 aaa59b"), "face": palette("a4582a bd7138"), "back": palette("5d4128 7a5737 b08d62"), "shoe": palette("5a2a18 713822")}
PIGEON = {"grey": palette("5f6a7a 73808f 8893a2 9aa5b2"), "breast": palette("93727c a98690 bd9ca3"), "neck": palette("4f7a6c 6a5d86"), "dark": palette("23262d 353a44"), "white": palette("e2e4e6 f4f5f6")}


def wings(s, near, far, band=None):
    """The open wing: what covers it, the long feathers behind, and a band between them."""
    if s.face in ("side", "back", "front"):
        return far[0]
    deep = s.row if s.face == "top" else s.h - 1 - s.row
    if s.box == "flight_tip":
        return far[(s.col % 2)]
    return band[s.col % 2] if band and deep == 1 else far[s.col % 2] if deep < 1 else near[s.hair > 0.5]


def drake(s):
    m = MALLARD
    if s.box == "skull":
        return m["green"][(1 if s.face == "bottom" else 2) + (s.hair > 0.7)]
    if s.name == "neck":
        return PIGEON["white"][0] if -1.5 < s.ly < -0.4 else m["green"][1 + (s.hair > 0.5)]
    if s.box in ("flight", "flight_tip"):
        return wings(s, m["back"], m["rump"], m["blue"])
    if s.box == "wing":
        return m["blue"][s.col % 2] if s.row == s.h - 1 and 1 < s.col < s.w - 1 and s.face == "side" else m["back"][(s.hair > 0.4) + (s.row == 0)]
    if s.name == "tail":
        return PIGEON["white"][s.col % 2] if s.face != "top" else m["rump"][0]
    if s.z < -2:
        return m["breast"][s.hair > 0.5]
    if s.z > 2.6:
        return m["rump"][s.hair > 0.5]
    return m["back"][1 + (s.hair > 0.5)] if s.face == "top" else m["flank"][(s.hair > 0.3) + (s.hair > 0.75)]


def duck_hen(s):
    if s.box in ("flight", "flight_tip"):
        return wings(s, HEN[:2], HEN[:2], MALLARD["blue"])
    if s.box == "skull":
        return HEN[0] if s.face == "top" or s.face == "side" and s.row == 1 else HEN[4 if s.hair > 0.5 else 2]
    if s.box == "wing" and s.row == s.h - 1 and 1 < s.col < s.w - 1 and s.face == "side":
        return MALLARD["blue"][s.col % 2]
    return barred(s, (HEN[0], HEN[3], HEN[2]), 1)


def goose(s):
    if s.box in ("flight", "flight_tip"):
        return wings(s, (GOOSE[3], GOOSE[2]), (DARK[3], GOOSE[0]))
    if s.box == "skull" or s.name == "neck":
        return GOOSE[3 if s.face == "back" or s.face == "top" else 2] if s.hair > 0.25 else GOOSE[1]
    if s.name == "tail":
        return GOOSE[5] if s.row == 0 or s.face != "top" else GOOSE[0]
    if s.z > 3 and (s.y > 17.5 or s.face == "back"):
        return GOOSE[5]
    if s.box == "wing" or s.face == "top":
        return barred(s, (GOOSE[0], GOOSE[1], GOOSE[3]))
    return barred(s, (GOOSE[2], GOOSE[2], GOOSE[4]), 3)


def partridge(s):
    p = PARTRIDGE
    if s.box in ("flight", "flight_tip"):
        return wings(s, p["back"][1:], p["back"][:2])
    if s.box == "skull":
        return p["back"][1] if s.face == "top" else p["face"][s.hair > 0.5]
    if s.name == "tail":
        return p["face"][s.col % 2]
    if s.box == "wing" or s.face == "top":
        return barred(s, p["back"], 1)
    if s.face == "front" and s.y > 19 and s.side < 1.6 or s.face == "bottom" and s.z < 0:
        return p["shoe"][s.hair > 0.5]
    if s.face == "side" and s.z > -0.5 and int(s.z + 20) % 2 == 0:
        return p["face"][0]
    return p["grey"][(s.hair > 0.35) + (s.hair > 0.8)]


def pigeon(s):
    p = PIGEON
    if s.box in ("flight", "flight_tip"):
        return wings(s, p["grey"][1:3], p["dark"], p["white"])
    if s.box == "skull":
        return p["grey"][1 + (s.hair > 0.5)]
    if s.name == "neck":
        return p["white"][0] if s.face == "side" and s.row > 0 else p["neck"][s.hair > 0.5]
    if s.name == "tail":
        return p["dark"][0] if s.face == "back" or s.lz > 2.5 else p["grey"][1]
    if s.box == "wing":
        return p["white"][1] if s.row == s.h - 1 and s.face == "side" else p["dark"][1] if s.face == "side" and s.lz > 4 else p["grey"][1 + (s.hair > 0.6)]
    if s.face in ("front", "bottom") or s.z < -1 and s.face == "side":
        return p["breast"][(s.hair > 0.3) + (s.hair > 0.8)]
    return p["grey"][1 + (s.hair > 0.6)]


# ---------------------------------------------------------------- chicks


def chick_parts(big=False, web=False):
    size = (4, 4, 5) if big else (3, 3, 4)
    w, h, l = size
    return {
        "body": part((0, 22 - h / 2, 0), box((-w / 2, -h / 2, -l / 2), size, 0, "trunk"),
            neck=part((0, -h / 2 + 1, -l / 2 + 1), box((-1, -1, -1), (2, 2, 2), 0, "neck"),
                head=part((0, -1, 0), box((-1.5, -2.4, -2), (3, 3, 3), 0.1 if big else 0, "skull"), box((-1 if web else -0.5, -0.9, -3 - web), (2 if web else 1, 1, 1 + web), 0, "bill"))),
            tail=part((0, -h / 2 + 1, l / 2), box((-0.5, -0.5, 0), (1, 1, 1), 0, "tail")),
            **pairs(left_wing=part((w / 2, -h / 2 + 1, -l / 2 + 1.5), box((-0.5, 0, 0), (1, 1, 2), 0, "wing")))),
        **pairs(left_leg=part((w / 4, 21.5, 0), box((-0.5, 0, -0.5), (1, 2, 1), -0.1, "leg"), box((-1, 1.6, -1.8), (2, 1, 2), -0.1, "foot"))),
    }


def chick_coat(down, back, bill, legs):
    def body(s):
        dark = s.face == "top" and (s.side < 1.1 or s.hair > 0.8) or s.name in ("wing", "tail")
        return back[s.hair > 0.5] if dark else down[(s.hair > 0.4) + (s.hair > 0.85)]
    return bird_coat(body, bill, legs)


CHICK_POSES = {name: {key: turn for key, turn in pose.items() if "flight" not in key} for name, pose in bird_poses().items() if name not in ("fly", "rest")}

ORANGE = palette("c56a1e dd8a35")
YELLOW = palette("b89a2c d3b845")
HORN = palette("4a443e 635b52")
PINK_LEGS = palette("a35a52 be746a")

ANIMALS = {
    "hare": (hare_parts, HARE_POSES, 32, {"hare": hare_coat(HARE, DARK[0]), "hare_winter": hare_coat(SNOW_HARE, DARK[0])}, {"gait": "hop"}),
    "hare_young": (hare_parts, HARE_POSES, 32, {"hare_young": hare_coat(HARE, DARK[1])}, {"gait": "hop", "scale": 0.55, "head": 1.3}),
    "squirrel": (squirrel_parts, SQUIRREL_POSES, 32, {"squirrel": squirrel_coat(SQUIRREL), "squirrel_winter": squirrel_coat(SQUIRREL_WINTER)}, {"gait": "hop"}),
    "squirrel_young": (squirrel_parts, SQUIRREL_POSES, 32, {"squirrel_young": squirrel_coat(SQUIRREL)}, {"gait": "hop", "scale": 0.65, "head": 1.3}),
    "partridge": (lambda: bird_parts(2, (5, 5, 6), (2, 1), (3, 3, 3), (1, 1, 1), (3, 2), (3, 5), (5, 3, 4), 10, 14), bird_poses(), 32,
        {"partridge": bird_coat(partridge, HORN, HORN)}, {"flap": 1.5}),
    "partridge_young": (chick_parts, CHICK_POSES, 32, {"partridge_young": chick_coat(palette("b98f57 cda66c dcbb85"), palette("5d4128 7a5737"), HORN, HORN)}),
    "wood_pigeon": (lambda: bird_parts(2, (4, 4, 7), (2, 2), (2, 3, 3), (1, 1, 2), (3, 4), (3, 6), (6, 5, 4), 14, 20), bird_poses(), 32,
        {"wood_pigeon": bird_coat(pigeon, YELLOW, PINK_LEGS)}, {"flap": 1.1}),
    "wood_pigeon_young": (chick_parts, CHICK_POSES, 32, {"wood_pigeon_young": chick_coat(palette("8d8f8c a2a4a0 c2b98e"), palette("5f6a7a 73808f"), HORN, PINK_LEGS)}),
    "duck": (lambda: bird_parts(2, (5, 4, 8), (2, 3), (3, 3, 3), (2, 1, 2), (3, 2), (3, 6), (6, 5, 4), 10, 4, True), bird_poses(), 32,
        {"duck": bird_coat(duck_hen, ORANGE, ORANGE), "duck_male": bird_coat(drake, YELLOW, ORANGE)}, {"flap": 1.2}),
    "duck_young": (lambda: chick_parts(False, True), CHICK_POSES, 32, {"duck_young": chick_coat(palette("d9b23a e8c552 f2d873"), palette("4a3a20 604c2b"), HORN, HORN)}),
    "goose": (lambda: bird_parts(3, (6, 5, 11), (2, 7), (3, 3, 4), (2, 2, 3), (4, 3), (4, 9), (9, 8, 6), 8, 4, True), bird_poses(True, True), 64,
        {"goose": bird_coat(goose, ORANGE, ORANGE)}, {"flap": 0.6}),
    "goose_young": (lambda: chick_parts(True, True), CHICK_POSES, 32, {"goose_young": chick_coat(palette("c9b54c dbc866 e9da8b"), palette("6d6a3a 85814b"), HORN, HORN)}),
}
