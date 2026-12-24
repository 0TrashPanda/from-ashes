"""Shapes, poses and coats of our own animals. Run from the project root: python art/animals.py

Writes assets/from-ashes/animal_models/<name>.json, which the game reads, and the textures that fit on them. With a folder as
argument it also draws a sheet of pictures per animal there, so that a shape can be judged without starting the game.

A model is a tree of parts. Sizes are pixels, 16 to a block. As in the game, y points down with the ground at 24, the animal looks
towards -z and its left is +x. A part turns around its pivot: first x, then y, then z. Coats are painted by a function that is asked
for the colour at a spot on the body, so patterns run on from box to box.

The rules for coats, taken from vanilla: few colours, short clumps instead of loose noise, light belly, dark along the back, and
one or two signs by which you know the animal from far away. Everything is original.
"""
import json
import math
import sys
import zlib
from pathlib import Path

from PIL import Image, ImageDraw

ASSETS = Path(__file__).resolve().parent.parent / "src/main/resources/assets/from-ashes"


def palette(text):
    return [tuple(int(c[i:i + 2], 16) for i in (0, 2, 4)) + (255,) for c in text.split()]


# ---------------------------------------------------------------- shapes


def box(at, size, grow=0.0, name=""):
    return {"from": list(at), "size": list(size), "grow": grow, "name": name}


def part(pivot, *boxes, turn=(0, 0, 0), **children):
    return {"pivot": list(pivot), "rotation": list(turn), "boxes": list(boxes), "parts": children}


def mirrored(source):
    """The same part on the other side, with the same piece of texture."""
    x, y, z = source["pivot"]
    rx, ry, rz = source["rotation"]
    boxes = [{**b, "from": [-b["from"][0] - b["size"][0], *b["from"][1:]], "twin": b} for b in source["boxes"]]
    return {"pivot": [-x, y, z], "rotation": [rx, -ry, -rz], "boxes": boxes,
            "parts": {name.replace("left", "right"): mirrored(child) for name, child in source["parts"].items()}}


def pairs(**left):
    """Adds the right half of parts that are named left_..."""
    both = {}
    for name, half in left.items():
        both[name] = half
        both[name.replace("left", "right")] = mirrored(half)
    return both


def all_boxes(parts):
    for piece in parts.values():
        yield from piece["boxes"]
        yield from all_boxes(piece["parts"])


def lay_out(parts, width, height):
    """Gives every box its place on the texture, the tallest first."""
    own = [b for b in all_boxes(parts) if "twin" not in b]
    x = y = row = 0
    for b in sorted(own, key=lambda b: -(b["size"][2] + b["size"][1])):
        w, h, d = b["size"]
        if x + 2 * (w + d) > width:
            x, y, row = 0, y + row, 0
        if y + d + h > height:
            raise ValueError("texture too small")
        b["uv"] = [x, y]
        x += 2 * (w + d)
        row = max(row, d + h)
    for b in all_boxes(parts):
        if "twin" in b:
            b["uv"] = b["twin"]["uv"]
    return y + row


# ---------------------------------------------------------------- the same arithmetic as in the game


def turned(point, angles):
    x, y, z = point
    rx, ry, rz = (math.radians(a) for a in angles)
    y, z = y * math.cos(rx) - z * math.sin(rx), y * math.sin(rx) + z * math.cos(rx)
    x, z = x * math.cos(ry) + z * math.sin(ry), -x * math.sin(ry) + z * math.cos(ry)
    x, y = x * math.cos(rz) - y * math.sin(rz), x * math.sin(rz) + y * math.cos(rz)
    return x, y, z


def placed(point, chain):
    """From inside a part to the model. The chain goes from the outermost part inwards."""
    for pivot, angles, size in reversed(chain):
        point = turned([c * size for c in point], angles)
        point = tuple(p + c for p, c in zip(point, pivot))
    return point


def faces(b):
    """Name, texture corner, width and height, and the corners top left, top right, bottom left and bottom right."""
    x0, y0, z0 = b["from"]
    w, h, d = b["size"]
    g = b["grow"]
    x1, y1, z1 = x0 + w + g, y0 + h + g, z0 + d + g
    x0, y0, z0 = x0 - g, y0 - g, z0 - g
    if "twin" in b:
        x0, x1 = x1, x0
    u, v = b["uv"]
    yield "top", u + d, v, w, d, (x0, y0, z1), (x1, y0, z1), (x0, y0, z0), (x1, y0, z0)
    yield "bottom", u + d + w, v, w, d, (x0, y1, z1), (x1, y1, z1), (x0, y1, z0), (x1, y1, z0)
    yield "side", u, v + d, d, h, (x0, y0, z1), (x0, y0, z0), (x0, y1, z1), (x0, y1, z0)
    yield "front", u + d, v + d, w, h, (x0, y0, z0), (x1, y0, z0), (x0, y1, z0), (x1, y1, z0)
    yield "side", u + d + w, v + d, d, h, (x1, y0, z0), (x1, y0, z1), (x1, y1, z0), (x1, y1, z1)
    yield "back", u + d + w + d, v + d, w, h, (x1, y0, z1), (x0, y0, z1), (x1, y1, z1), (x0, y1, z1)


def between(corners, s, t):
    a, b, c, d = corners
    return tuple((a[i] * (1 - s) + b[i] * s) * (1 - t) + (c[i] * (1 - s) + d[i] * s) * t for i in range(3))


def chances(*key):
    """Always the same number from 0 to 1 for the same key."""
    return zlib.crc32(repr(key).encode()) % 10_007 / 10_007


def clumps(x, y, z, long=3.0, tall=1.0):
    """Hair: short runs along the body, a little shifted in every row."""
    row = math.floor(y / tall)
    return chances(row, math.floor((z + 2.7 * chances(row, "shift")) / long), math.floor(x / 2.0))


def plain(name):
    return name.replace("left_", "").replace("right_", "")


class Spot:
    """What a coat is asked about: a place on the resting animal (x, y, z) and inside its own part (lx, ly, lz)."""

    def __init__(self, path, b, face, col, row, w, h, model, local):
        self.path, self.name, self.box, self.face = path, plain(path[-1]), b["name"], face
        self.col, self.row, self.w, self.h = col, row, w, h
        self.x, self.y, self.z = model
        self.lx, self.ly, self.lz = local
        self.side = abs(self.x)
        self.hair = clumps(self.side if face != "top" else self.x + 40, self.y, self.z)

    def within(self, name):
        return any(plain(p) == name for p in self.path)


def paint(parts, coat, width, height):
    image = Image.new("RGBA", (width, height))

    def visit(level, chain, path):
        for name, piece in level.items():
            here = chain + [(piece["pivot"], piece["rotation"], 1.0)]
            for b in piece["boxes"]:
                if "twin" in b:
                    continue
                for face, u, v, w, h, *corners in faces(b):
                    for col in range(w):
                        for row in range(h):
                            local = between(corners, (col + 0.5) / w, (row + 0.5) / h)
                            image.putpixel((u + col, v + row), coat(Spot(path + (name,), b, face, col, row, w, h, placed(local, here), local)))
            visit(piece["parts"], here, path + (name,))

    visit(parts, [], ())
    return image


# ---------------------------------------------------------------- pictures to judge by


SHADE = {"top": 1.0, "bottom": 0.6, "front": 0.88, "back": 0.88, "side": 0.8}


def picture(model, texture, pose=(), hidden=(), scales=None, yaw=35, pitch=12, zoom=9, size=(440, 380), roll=0, lift=0, aside=0):
    """pose: pairs of a pose and its weight. A pose is a name, or a turn and shift per part."""
    offsets = {}
    for name, weight in pose:
        for key, values in (model["poses"][name] if isinstance(name, str) else name).items():
            old = offsets.setdefault(key, [0.0] * 6)
            for i, value in enumerate(values):
                old[i] += value * weight

    quads = []
    pixels = texture.load()

    def seen(p):
        x, y, z = p
        y -= 24
        if roll:
            a = math.radians(roll)
            x, y = x * math.cos(a) - y * math.sin(a), x * math.sin(a) + y * math.cos(a)
        x, y = x + aside, y - lift
        a, b = math.radians(yaw), math.radians(pitch)
        x, z = x * math.cos(a) - z * math.sin(a), x * math.sin(a) + z * math.cos(a)
        y, z = y * math.cos(b) - z * math.sin(b), y * math.sin(b) + z * math.cos(b)
        far = 90 / (90 + z)
        return size[0] / 2 + x * zoom * far, size[1] * 0.86 + y * zoom * far, z

    def visit(level, chain):
        for name, piece in level.items():
            if name in hidden:
                continue
            move = offsets.get(name, [0.0] * 6)
            here = chain + [([p + m for p, m in zip(piece["pivot"], move[3:])], [r + m for r, m in zip(piece["rotation"], move[:3])], (scales or {}).get(name, 1.0))]
            for b in piece["boxes"]:
                for face, u, v, w, h, *corners in faces(b):
                    ends = [placed(c, here) for c in corners]
                    for col in range(w):
                        for row in range(h):
                            color = pixels[u + col, v + row]
                            if color[3] == 0:
                                continue
                            points = [seen(between(ends, (col + i) / w, (row + j) / h)) for i, j in ((0, 0), (1, 0), (1, 1), (0, 1))]
                            quads.append((-sum(p[2] for p in points) / 4, [(p[0], p[1]) for p in points], tuple(int(c * SHADE[face]) for c in color[:3])))
            visit(piece["parts"], here)

    visit(model["parts"], [])
    image = Image.new("RGB", size, (150, 178, 205))
    draw = ImageDraw.Draw(image)
    draw.rectangle((0, int(size[1] * 0.86) - 40, size[0], size[1]), fill=(112, 143, 82))
    for _, points, color in sorted(quads, key=lambda q: q[0]):
        draw.polygon(points, fill=color, outline=color)
    return image


def sheet(pictures, columns, path):
    w, h = pictures[0].size
    image = Image.new("RGB", (w * columns, h * math.ceil(len(pictures) / columns)))
    for i, each in enumerate(pictures):
        image.paste(each, (i % columns * w, i // columns * h))
    image.save(path)


# ---------------------------------------------------------------- red deer


RED = palette("553220 704528 8b5631 a0683c b47c4a c4945f")
STAG_MANE = palette("43291b 563722 6a472c 7e5839")
PALE = palette("a88f6b bfa780 d3be98 e2d2b0")
DARK = palette("16110f 261d19 352a23 45372d")
ANTLER = palette("5a4633 77604a 957d62 b39e82 d6c8ae ece3d0")
VELVET = palette("4d3a2c 64503e 7a6550 8f7a63")
WHITE_OF_EYE = palette("f6f0e2")[0]


def antler(velvet):
    """The left one, seen from the head: a beam that sweeps back and out, then up, with tines to the front and a crown."""
    if velvet:
        return part((1.5, -4.5, 0.5), box((-0.5, -5, -0.5), (1, 5, 1), 0.25), turn=(-28, 0, 38),
            brow_velvet=part((0, -0.5, 0), box((-0.5, -0.5, -3), (1, 1, 3), 0.15), turn=(-22, -8, 0)),
            upper_velvet=part((0, -5, 0), box((-0.5, -4, -0.5), (1, 4, 1), 0.25), turn=(24, 0, -30)))
    return part((1.5, -4.5, 0.5), box((-0.5, -6, -0.5), (1, 6, 1), 0.1), turn=(-34, 0, 40),
        brow=part((0, -0.5, 0), box((-0.5, -0.5, -4), (1, 1, 4)), turn=(2, -12, 0),
            brow_tip=part((0, 0, -4), box((-0.5, -2, -0.5), (1, 2, 1)), turn=(8, 0, 0))),
        tray=part((0, -4.5, 0), box((-0.5, -0.5, -4), (1, 1, 4)), turn=(-20, -14, 0),
            tray_tip=part((0, 0, -4), box((-0.5, -2, -0.5), (1, 2, 1)), turn=(20, 0, 0))),
        upper=part((0, -6, 0), box((-0.5, -7, -0.5), (1, 7, 1)), turn=(36, 0, -34),
            crown_front=part((0, -6.5, 0), box((-0.5, -4, -0.5), (1, 4, 1)), turn=(30, 0, -10)),
            crown_back=part((0, -6.5, 0), box((-0.5, -4, -0.5), (1, 4, 1)), turn=(-26, 0, -4)),
            crown_side=part((0, -5, 0), box((-0.5, -4, -0.5), (1, 4, 1)), turn=(4, 0, 36))))


def deer_parts():
    front = part((2.3, 13, -5.5), box((-1.5, -2, -1.5), (3, 6, 3), 0, "thigh"),
        left_front_shin=part((0, 4, 0), box((-1, 0, -1), (2, 7, 2), 0, "shin")))
    hind = part((2.2, 12, 6.5), box((-1.5, -3, -2), (3, 7, 5), 0, "thigh"),
        left_hind_shin=part((0, 4, 1), box((-1, 0, -1), (2, 8, 2), 0, "shin")))
    head = part((0, -9.5, -0.5), box((-2.5, -4, -3.5), (5, 5, 5), 0, "skull"), box((-1.5, -2, -7.5), (3, 3, 4), 0, "muzzle"), turn=(-24, 0, 0),
        **pairs(left_ear=part((2.2, -3, 0), box((0, -1.5, -0.5), (4, 2, 1), 0, "ear"), turn=(0, 18, -24)),
            left_antler=antler(False), left_velvet=antler(True)))
    neck = part((0, -1.5, -7), box((-2, -10, -2.5), (4, 12, 4), 0, "neck"), box((-2, -3, -3), (4, 6, 5), 0.3, "root"), turn=(34, 0, 0), head=head,
        mane=part((0, 0, 0), box((-2.5, -8, -3.5), (5, 11, 6), 0.1, "mane")))
    return {
        "body": part((0, 9, 0), box((-4, -5, -9), (8, 10, 8), 0, "chest"), box((-3.5, -4.5, -1), (7, 9, 10), 0, "loin"), neck=neck,
            tail=part((0, -4, 9), box((-1, 0, -0.5), (2, 4, 1), 0, "tail"), turn=(14, 0, 0))),
        **pairs(left_front_leg=front, left_hind_leg=hind),
    }


def deer_coat(stag):
    def head(s):
        if s.name == "ear":
            edge = s.row == s.h - 1 or s.lx > 3
            return RED[1 if edge else 3] if s.face != "front" else RED[1] if edge else PALE[1 + (s.hair > 0.5)]
        if s.box == "muzzle":
            nose = s.lz < -6.5
            if s.face == "front":
                return DARK[0] if s.row == 0 or s.row == 1 and s.col == 1 else PALE[2]
            if s.face == "bottom" or s.face == "side" and s.row == 2:
                return PALE[2]
            return DARK[0 if s.face == "top" else 2] if nose else RED[2 if s.face == "top" else 3 + (s.hair > 0.6)]
        # The skull, with an eye of two pixels in a pale ring.
        if s.face == "side" and s.row < 3 and -3.2 < s.lz < -1:
            return PALE[0] if s.row != 1 else DARK[0] if s.lz < -2 else WHITE_OF_EYE
        if s.face == "bottom":
            return PALE[2]
        return RED[2 if s.face == "top" and s.side < 1 else 3 + (s.hair > 0.7)]

    def leg(s):
        if s.box == "shin":
            if s.y > 23 or s.face == "bottom":
                return DARK[s.col % 2]
            return RED[(1 if s.face == "front" else 2) + (s.hair > 0.65)]
        if s.name == "hind_leg" and s.face == "back" and s.row < 5:
            return PALE[1 + (s.hair > 0.5)]
        if s.face == "side" and s.side < 2:
            return PALE[0]
        return RED[2 + (s.hair > 0.35) + (s.hair > 0.85) - (s.y > 15)]

    def trunk(s):
        # A light patch around the tail with a dark edge, a dark line along the back, and a pale belly.
        if s.face == "back" and s.box == "loin":
            return RED[2] if s.row > 7 else DARK[3] if s.side > 2.5 else PALE[2 if s.hair > 0.4 else 1]
        if s.face == "bottom" or s.y > 12.4 and s.box == "loin":
            return PALE[1 + (s.hair > 0.5)]
        if s.face == "top":
            return RED[1 if s.side < 1 else 2 + (s.hair > 0.45)]
        if s.face == "front":
            return STAG_MANE[1 + (s.hair > 0.5)] if stag else RED[2 + (s.hair > 0.5)]
        return RED[2 + (s.y > 5.2) + (s.hair > 0.72) - (s.hair < 0.14)]

    def coat(s):
        if s.within("antler"):
            return ANTLER[4 + (s.hair > 0.5)] if s.y < -9 else ANTLER[min(4, 1 + int(max(0.0, -1 - s.y) / 3.5) + (s.hair > 0.6))]
        if s.within("velvet"):
            return VELVET[int(3.9 * s.hair)]
        if s.within("head"):
            return head(s)
        if s.name == "tail":
            return PALE[1] if s.face != "back" else RED[1]
        if s.name == "mane":
            # Long hair with a ragged lower edge, lighter to the head.
            hang = clumps(s.x + 40, 0, s.z, 1.0)
            if s.row >= s.h - 1 - int(2.4 * hang) and s.face not in ("top", "bottom"):
                return (0, 0, 0, 0)
            return STAG_MANE[min(3, int(2.6 * clumps(s.x + 40, s.y, s.z, 1.0, 3.0)) + (s.row < 3))]
        if s.name == "neck":
            if stag and (s.box == "root" or s.face == "front"):
                return STAG_MANE[int(3.9 * s.hair)]
            if s.face == "front":
                return PALE[0] if s.side < 1.2 else RED[3]
            return RED[1 if s.face == "back" and s.side < 1 else 3 + (s.hair > 0.7) - (s.hair < 0.2)]
        return trunk(s) if s.name == "body" else leg(s)
    return coat


# Turn around x, y and z in degrees, then a shift in pixels, on top of how the part is at rest.
DEER_POSES = {
    "graze": {"neck": [94, 0, 0, 0, 3.0, -0.5], "head": [-26, 0, 0], "body": [5, 0, 0, 0, 0.6, 0], "left_ear": [0, 14, 10], "right_ear": [0, -14, -10],
              "left_front_leg": [-14, 0, 0], "right_front_leg": [10, 0, 0], "left_front_shin": [6, 0, 0], "right_front_shin": [-4, 0, 0]},
    "alert": {"neck": [-24, 0, 0, 0, -0.5, 0], "head": [22, 0, 0], "left_ear": [0, -34, -18], "right_ear": [0, 34, 18], "tail": [34, 0, 0]},
    "call": {"neck": [6, 0, 0], "head": [-44, 0, 0], "left_ear": [0, -26, 14], "right_ear": [0, 26, -14]},
    "dead": {"neck": [30, -16, 0], "head": [12, -34, 0], "left_front_leg": [-24, 0, 0], "right_front_leg": [8, 0, -17], "left_front_shin": [38, 0, 0],
             "right_front_shin": [16, 0, 0], "left_hind_leg": [-6, 0, 0], "right_hind_leg": [20, 0, -15], "left_hind_shin": [14, 0, 0], "right_hind_shin": [4, 0, 0],
             "tail": [-10, 0, 0]},
}

# ---------------------------------------------------------------- fawn


FAWN = palette("5f3a24 7a4e2f 94633d a9764b bd8a5c")


def fawn_parts():
    front = part((1.6, 17, -3), box((-1, -1, -1), (2, 8, 2), 0, "leg"))
    hind = part((1.6, 16.5, 3.5), box((-1, -1.5, -1.5), (2, 4, 3), 0, "thigh"), left_hind_shin=part((0, 2.5, 0.5), box((-1, 0, -1), (2, 5, 2), 0, "leg")))
    head = part((0, -4.5, -0.5), box((-2, -4, -2.5), (4, 4, 4), 0.1, "skull"), box((-1, -2, -4.5), (2, 2, 2), 0, "muzzle"), turn=(-18, 0, 0),
        **pairs(left_ear=part((1.8, -3.2, 0), box((0, -1.5, -0.5), (3, 2, 1), 0, "ear"), turn=(0, 18, -30))))
    return {
        "body": part((0, 15, 0), box((-2.5, -3, -4.5), (5, 5, 10), 0, "trunk"),
            neck=part((0, -1, -3.5), box((-1.5, -5, -1.5), (3, 7, 3), 0, "neck"), turn=(26, 0, 0), head=head),
            tail=part((0, -2.5, 5.5), box((-1, 0, -0.5), (2, 3, 1), 0, "tail"), turn=(16, 0, 0))),
        **pairs(left_front_leg=front, left_hind_leg=hind),
    }


def fawn_coat(s):
    if s.name == "ear":
        return PALE[1] if s.face == "front" and s.row == 0 else FAWN[1 if s.row == s.h - 1 else 2]
    if s.box == "muzzle":
        if s.face == "front" and s.row == 0 or s.face == "top" and s.lz < -3.5:
            return DARK[0]
        return PALE[2] if s.face in ("front", "bottom") else FAWN[2]
    if s.box == "skull":
        if s.face == "side" and s.row in (1, 2) and -2.4 < s.lz < -0.4:
            return WHITE_OF_EYE if s.row == 1 and s.lz > -1.5 else DARK[0]
        return PALE[2] if s.face == "bottom" else FAWN[2 + (s.hair > 0.6 and s.face != "top")]
    if s.box in ("leg", "thigh"):
        return DARK[1] if s.y > 23 else PALE[2] if s.face == "back" and s.box == "thigh" else FAWN[2 + (s.hair > 0.5)]
    if s.name == "tail":
        return PALE[3] if s.face != "back" else FAWN[1]
    if s.face == "bottom":
        return PALE[2]
    if s.name == "neck":
        return PALE[1] if s.face == "front" and s.side < 1 else FAWN[2 + (s.hair > 0.6)]
    if s.face == "back":
        return PALE[2] if s.side < 1.6 else FAWN[1]
    # Rows of white spots, on both sides of a dark back.
    if s.face == "top":
        return PALE[3] if 1 < s.side < 2.1 and int(s.z + 20) % 3 == 0 else FAWN[1 if s.side < 1 else 2]
    if s.face == "side" and s.z > -4:
        if s.row in (1, 3) and (s.col + s.row) % 3 == 0:
            return PALE[3]
        if s.row == 4:
            return PALE[1]
    return FAWN[2 + (s.hair > 0.55)]


FAWN_POSES = {
    "graze": {"neck": [96, 0, 0, 0, 2.5, -0.5], "head": [-20, 0, 0], "body": [7, 0, 0, 0, 0.5, 0]},
    "alert": {"neck": [-20, 0, 0], "head": [18, 0, 0], "left_ear": [0, -30, -16], "right_ear": [0, 30, 16], "tail": [40, 0, 0]},
    "dead": {"neck": [30, -14, 0], "head": [10, -20, 0], "left_front_leg": [-20, 0, 0], "right_front_leg": [10, 0, -14], "right_hind_leg": [16, 0, -14], "left_hind_shin": [16, 0, 0]},
}

# ---------------------------------------------------------------- wild boar


BRISTLE = palette("2e241e 45362b 5a4737 6c5643 806851 98805f")
GRIZZLE = palette("8b7a63 a4937a")
SNOUT = palette("33261f 4c3a32 6b5349 86695c")
IVORY = palette("b5a888 dccfae f3ead2")
EYE_SHINE = palette("e4c496")[0]


def boar_parts():
    front = part((2.7, 17, -4.5), box((-1.5, -1, -1.5), (3, 8, 3), 0, "leg"))
    hind = part((2.4, 17, 6), box((-1.5, -2, -1.5), (3, 4, 4), 0, "thigh"), box((-1, 2, -0.5), (2, 5, 2), 0, "leg"))
    head = part((0, -1, -8), box((-3, -4, -5), (6, 7, 6), 0, "skull"), box((-2, -1.5, -10), (4, 4, 5), 0, "snout"), box((-2.5, -2, -11), (5, 4, 1), -0.25, "disc"),
        turn=(24, 0, 0),
        **pairs(left_ear=part((2.2, -3.6, -1), box((-1, -3, -0.5), (2, 3, 1), 0, "ear"), turn=(-20, -18, 20)),
            left_tusk=part((2, 1.8, -8), box((-0.5, -2.5, -0.5), (1, 3, 1), -0.05, "tusk"), turn=(-14, 0, 22))))
    return {
        "body": part((0, 13, 0), box((-4.5, -5, -8), (9, 10, 9), 0, "chest"), box((-4, -4, 1), (8, 8, 8), 0, "loin"),
            box((-1, -6.5, -8), (2, 2, 9), 0, "ridge"), box((-1, -5.5, 1), (2, 2, 6), 0, "ridge"), head=head,
            tail=part((0, -3, 9), box((-0.5, 0, -0.5), (1, 5, 1), 0, "tail"), turn=(14, 0, 0))),
        **pairs(left_front_leg=front, left_hind_leg=hind),
    }


def boar_coat(s):
    if s.box == "tusk":
        return IVORY[2 if s.row == 0 else 1 if s.row == 1 else 0]
    if s.box == "disc":
        if s.face == "front":
            return SNOUT[0] if s.row in (1, 2) and s.col in (1, 3) else SNOUT[3 if s.row == 0 else 2]
        return SNOUT[2]
    if s.box == "ridge":
        return BRISTLE[(s.hair > 0.4) + (s.hair > 0.8)]
    if s.name == "ear":
        return SNOUT[1] if s.face == "front" and s.row > 0 else BRISTLE[1 + (s.hair > 0.6)]
    if s.name == "tail":
        return BRISTLE[0 if s.ly > 3 else 2]
    if s.box == "snout":
        if s.face == "bottom" or s.face == "side" and s.row == 3:
            return SNOUT[1]
        return BRISTLE[(3 if s.face == "top" else 2) + (s.hair > 0.6)] if s.lz > -8.5 else SNOUT[1 + (s.hair > 0.5)]
    if s.box == "skull":
        if s.face == "side":
            if s.row == 2 and -4.8 < s.lz < -3:
                return EYE_SHINE if s.lz > -4 else DARK[0]
            # Grey cheeks, the mark of a wild one.
            if s.row > 3 and s.lz < 0:
                return GRIZZLE[s.hair > 0.6] if s.hair > 0.25 else BRISTLE[5]
        return BRISTLE[1 + (s.hair > 0.3) + (s.hair > 0.75)]
    if s.box in ("leg", "thigh"):
        return DARK[0] if s.y > 22.9 or s.face == "bottom" else BRISTLE[(0 if s.y > 18 else 2) + (s.hair > 0.55)]
    # The trunk: long bristles, dark on the shoulders and lighter behind them.
    hair = clumps(s.side if s.face != "top" else s.x + 40, s.y, s.z, 1.0, 3.0 if s.face != "top" else 1.0)
    return BRISTLE[max(0, 2 + (hair > 0.3) + (hair > 0.86) + (s.box == "loin" and hair > 0.5) - (s.y > 16) - (s.side < 1.2 and s.face == "top"))]


BOAR_POSES = {
    "graze": {"head": [24, 0, 0, 0, 2.6, 0.5], "body": [8, 0, 0, 0, 1.2, 0], "left_front_leg": [-14, 0, 0], "right_front_leg": [6, 0, 0]},
    "alert": {"head": [-20, 0, 0, 0, -0.5, 0], "left_ear": [16, -14, -8], "right_ear": [16, 14, 8], "tail": [50, 0, 0]},
    "charge": {"head": [18, 0, 0, 0, 1.5, -0.5], "body": [4, 0, 0], "left_ear": [-40, 0, 0], "right_ear": [-40, 0, 0], "tail": [90, 0, 0]},
    "dead": {"head": [-6, -14, 0], "left_front_leg": [-22, 0, 0], "right_front_leg": [12, 0, -22], "left_hind_leg": [10, 0, 0], "right_hind_leg": [-10, 0, -22], "tail": [-10, 0, 0]},
}

PIG_PINK = palette("b0695f c98079 dd958d eda79f f5bab2")
PALE_HAIR = palette("cfae8c dec3a2")
SPOTTED = palette("5a3a2a 74492f 8d5c3b a5724c bd8b62 d2a67c")


def patch(s, size, part):
    """Large blotches that run on over the whole body."""
    return chances(math.floor((s.y + 1.7 * chances("w", math.floor(s.z / size))) / size), math.floor((s.z + 40) / size), s.x > 0) < part


def half_tame_boar_coat(s):
    """Children of boars that were raised by hand: reddish, with the first pale spots."""
    wild = boar_coat(s)
    if wild not in BRISTLE:
        return wild
    tone = SPOTTED[BRISTLE.index(wild)]
    return PALE_HAIR[s.hair > 0.5] if s.box in ("chest", "loin", "thigh") and patch(s, 4, 0.22) else tone


def tame_boar_coat(s):
    """Grandchildren: pink with dark blotches, no bristles on the back and hardly any tusks."""
    if s.box == "ridge" or s.box == "tusk" and s.row < 2:
        return (0, 0, 0, 0)
    wild = boar_coat(s)
    if s.box in ("disc", "snout"):
        return SNOUT[0] if wild == SNOUT[0] else PIG_PINK[1 if s.box == "disc" else 2 + (s.hair > 0.5)]
    if wild in (EYE_SHINE, *IVORY):
        return wild
    if wild == DARK[0]:
        return wild if s.box == "skull" else PIG_PINK[0]
    if patch(s, 4, 0.3) and s.name != "tail":
        return SPOTTED[1 + (s.hair > 0.5)]
    return PIG_PINK[(1 if s.y > 18 or s.face == "bottom" else 2) + (s.hair > 0.35) + (s.hair > 0.85 and s.y < 18)]


# ---------------------------------------------------------------- piglet


STRIPE = palette("4a3222 6a4a30 8a6742 c39d69 dcbd8b")


def piglet_leg(z):
    return part((1.5, 21, z), box((-1, -1, -1), (2, 4, 2), 0, "leg"))


def piglet_parts():
    head = part((0, -0.5, -3.5), box((-2, -2.5, -4), (4, 4, 4), 0.2, "skull"), box((-1, -0.5, -6.5), (2, 2, 3), 0, "snout"), turn=(12, 0, 0),
        **pairs(left_ear=part((1.6, -2.2, -1), box((-1, -2, -0.5), (2, 2, 1), -0.1, "ear"), turn=(-16, -14, 26))))
    return {
        "body": part((0, 18, 0), box((-2.5, -3, -4), (5, 5, 8), 0, "trunk"), head=head,
            tail=part((0, -1.5, 4), box((-0.5, 0, -0.5), (1, 3, 1), 0, "tail"), turn=(20, 0, 0))),
        **pairs(left_front_leg=piglet_leg(-2.5), left_hind_leg=piglet_leg(3)),
    }


def piglet_coat(s):
    if s.box == "snout":
        return SNOUT[2 if s.row == 0 else 1] if s.face == "front" else STRIPE[1 + (s.lz > -5)]
    if s.box == "skull":
        if s.face == "side" and s.row == 1 and -3.6 < s.lz < -1.8:
            return DARK[0]
        return STRIPE[1 if s.face == "top" and s.side < 1 else 2 + (s.face == "side" and s.row == 3)]
    if s.name in ("ear", "tail"):
        return STRIPE[1]
    if s.box == "leg":
        return DARK[1] if s.y > 23 else STRIPE[2 - (s.hair > 0.6)]
    if s.face == "top":
        return STRIPE[0 if s.side < 0.6 else 4 if s.side < 1.6 else 1]
    if s.face == "side":
        return STRIPE[2 if s.row in (1, 3) and s.hair < 0.12 else (1, 4, 1, 3, 2)[s.row]]
    return STRIPE[2 + (s.face == "bottom")]


def half_tame_piglet_coat(s):
    wild = piglet_coat(s)
    if wild not in STRIPE:
        return wild
    # The stripes fade.
    return SPOTTED[(1, 2, 3, 4, 4)[STRIPE.index(wild)]]


def tame_piglet_coat(s):
    wild = piglet_coat(s)
    if wild == DARK[0]:
        return wild
    if s.box == "snout" and s.face == "front":
        return PIG_PINK[0]
    if s.box in ("trunk", "skull") and patch(s, 3, 0.25):
        return SPOTTED[2 + (s.hair > 0.5)]
    return PIG_PINK[2 + (s.hair > 0.35) + (s.face == "top")] if s.y < 23 else PIG_PINK[0]


PIGLET_POSES = {
    "graze": {"head": [28, 0, 0, 0, 1.5, 0], "body": [8, 0, 0, 0, 0.6, 0]},
    "alert": {"head": [-18, 0, 0], "tail": [60, 0, 0]},
    "dead": {"head": [0, -14, 0], "left_front_leg": [-20, 0, 0], "right_hind_leg": [16, 0, 0]},
}

# ---------------------------------------------------------------- all of them


# name: parts, poses, width of the texture, and coats by the name of their texture
ANIMALS = {
    "red_deer": (deer_parts, DEER_POSES, 64, {"red_deer": deer_coat(False), "red_deer_male": deer_coat(True)}),
    "red_deer_young": (fawn_parts, FAWN_POSES, 64, {"red_deer_young": fawn_coat}),
    "wild_boar": (boar_parts, BOAR_POSES, 64, {"wild_boar": boar_coat, "wild_boar_tame1": half_tame_boar_coat, "wild_boar_tame2": tame_boar_coat}),
    "wild_boar_young": (piglet_parts, PIGLET_POSES, 32, {"wild_boar_young": piglet_coat, "wild_boar_young_tame1": half_tame_piglet_coat, "wild_boar_young_tame2": tame_piglet_coat}),
}


def written(parts):
    """What the game needs to know, without our own names for the boxes."""
    def one(piece):
        out = {"pivot": piece["pivot"]}
        if any(piece["rotation"]):
            out["rotation"] = piece["rotation"]
        if piece["boxes"]:
            out["boxes"] = [{"uv": b["uv"], "from": b["from"], "size": b["size"]} | ({"grow": b["grow"]} if b["grow"] else {}) | ({"mirror": True} if "twin" in b else {})
                            for b in piece["boxes"]]
        if piece["parts"]:
            out["parts"] = written(piece["parts"])
        return out
    return {name: one(piece) for name, piece in parts.items()}


def lies(parts):
    """Pixels from the middle of the body to its side and to the ground."""
    body = parts["body"]
    return [max(b["from"][0] + b["size"][0] for b in body["boxes"]), 24 - body["pivot"][1]]


def stride(moment):
    a = 32 * math.sin(moment)
    return {"left_front_leg": [a, 0, 0], "right_front_leg": [-a, 0, 0], "left_hind_leg": [-a, 0, 0], "right_hind_leg": [a, 0, 0]}


def views(name, texture, parts, poses, image):
    antlers, velvet = ["left_antler", "right_antler"], ["left_velvet", "right_velvet"]
    stag = texture.endswith("male")
    side, height = lies(parts)

    def look(pose=(), hidden=velvet if stag else antlers + velvet + ["mane"], **how):
        return picture({"parts": parts, "poses": poses}, image, pose, hidden, zoom=13 if "young" in name else 8, **how)

    yield look(yaw=90, pitch=5)
    yield look(yaw=0, pitch=5)
    yield look(yaw=40)
    yield look(yaw=150, pitch=20)
    yield look([("graze", 1)], yaw=70)
    yield look([("alert", 1)], yaw=30)
    yield look([(stride(1.2), 1)], yaw=80)
    yield look([("dead", 1)], yaw=60, pitch=30, roll=-90, lift=side, aside=height)
    if "charge" in poses:
        yield look([("charge", 1), (stride(1), 1)], yaw=50)
    if stag:
        yield look([("call", 1)], yaw=60)
        yield look(yaw=30, hidden=antlers)
        yield look(yaw=30, hidden=antlers, scales=dict.fromkeys(velvet, 0.5))


def main(pictures):
    for name, (build, poses, width, coats) in ANIMALS.items():
        parts = build()
        used = lay_out(parts, width, 128)
        height = next(h for h in (32, 64, 128) if used <= h)
        target = ASSETS / f"animal_models/{name}.json"
        target.parent.mkdir(parents=True, exist_ok=True)
        target.write_text(json.dumps({"texture": [width, height], "lies": lies(parts), "parts": written(parts), "poses": poses}, indent=1) + "\n", encoding="utf-8", newline="\n")
        for texture, coat in coats.items():
            image = paint(parts, coat, width, height)
            path = ASSETS / f"textures/entity/animal/{texture}.png"
            path.parent.mkdir(parents=True, exist_ok=True)
            image.save(path)
            if pictures:
                sheet(list(views(name, texture, parts, poses, image)), 4, Path(pictures) / f"{texture}.png")


if __name__ == "__main__":
    main(sys.argv[1] if len(sys.argv) > 1 else None)
