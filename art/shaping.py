"""The workshop for the shapes in art/animals.py: parts and boxes, laying them out on a texture, painting them, and pictures of the
result. Read the explanation at the top of animals.py first."""
import json
import math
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


def names(parts):
    return {name for key, piece in parts.items() for name in (key, *names(piece["parts"]))}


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


def soft(x, y, z, *seed):
    """A number from 0 to 1 that changes slowly from place to place, about once per unit."""
    ix, iy, iz = math.floor(x), math.floor(y), math.floor(z)
    fx, fy, fz = (f * f * (3 - 2 * f) for f in (x - ix, y - iy, z - iz))
    total = 0.0
    for dx, wx in ((0, 1 - fx), (1, fx)):
        for dy, wy in ((0, 1 - fy), (1, fy)):
            for dz, wz in ((0, 1 - fz), (1, fz)):
                total += wx * wy * wz * chances(ix + dx, iy + dy, iz + dz, *seed)
    return total


def blotch(s, spots, seed, ragged=0.26):
    """How deep a place is inside the nearest marking: above 0 it is inside, and just below 0 it is at the border. Markings are lumps in
    space, so they run over the edges of the boxes. Never paint a marking per face or per box: that gives rectangles.

    spots: places on the resting animal with a radius, (x, y, z, r). The seed gives them another outline."""
    bend = [4.4 * (soft(s.x / 2.6, s.y / 2.6, s.z / 2.6, seed, axis) - 0.5) for axis in "xyz"]
    here = (s.x + bend[0], s.y + bend[1], s.z + bend[2])
    rough = ragged * 2 * (chances(round(s.x * 2), round(s.y * 2), round(s.z * 2), seed) - 0.5)
    return max(1 - math.dist(here, spot[:3]) / spot[3] for spot in spots) + rough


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
        self.front = b["from"][2]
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


# ---------------------------------------------------------------- colours that several animals share


PALE = palette("a88f6b bfa780 d3be98 e2d2b0")
DARK = palette("16110f 261d19 352a23 45372d")
WHITE_OF_EYE = palette("f6f0e2")[0]
CLEAR = (0, 0, 0, 0)


# ---------------------------------------------------------------- writing it all down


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


def stride(moment, parts):
    a = 32 * math.sin(moment)
    if "left_leg" in parts:
        return {"left_leg": [a, 0, 0], "right_leg": [-a, 0, 0]}
    return {"left_front_leg": [a, 0, 0], "right_front_leg": [-a, 0, 0], "left_hind_leg": [-a, 0, 0], "right_hind_leg": [a, 0, 0]}


def views(name, texture, parts, poses, image, extra):
    antlers, velvet = ["left_antler", "right_antler"], ["left_velvet", "right_velvet"]
    flight, folded = ["left_flight", "right_flight"], ["left_wing", "right_wing"]
    stag = "left_antler" in names(parts) and texture.endswith("_male")
    side, height = lies(parts)
    long = max(b["from"][2] + b["size"][2] for b in parts["body"]["boxes"]) - min(b["from"][2] for b in parts["body"]["boxes"])
    young = extra.get("scale", 1) < 1

    def look(pose=(), hidden=(velvet if stag else antlers + velvet + ["mane"]) + flight, **how):
        return picture({"parts": parts, "poses": poses}, image, pose, hidden, zoom=min(20, 150 / (long + 4 + height * 0.3)), **{"scales": {"head": extra["head"]} if young else None, **how})

    yield look(yaw=90, pitch=5)
    yield look(yaw=0, pitch=5)
    yield look(yaw=40)
    yield look(yaw=150, pitch=20)
    yield look([("graze", 1)], yaw=70)
    yield look([("alert", 1)], yaw=30)
    yield look([(stride(1.2, parts), 1)], yaw=80)
    yield look([("dead", 1)], yaw=60, pitch=30, roll=90, lift=side, aside=-height)
    if "charge" in poses:
        yield look([("charge", 1)], yaw=50)
    if "kick" in poses:
        yield look([("kick", 1)], yaw=60)
    if "fly" in poses:
        up = {"left_flight": [0, 0, -25], "right_flight": [0, 0, 25], "left_flight_tip": [0, 0, -15], "right_flight_tip": [0, 0, 15]}
        yield look([("fly", 1), (up, 1)], folded, yaw=40, pitch=-15)
        yield look([("fly", 1), (up, -0.5)], folded, yaw=60, pitch=35)
    if "sleep" in poses:
        yield look([("sleep", 1)], yaw=60)
    if stag:
        yield look([("call", 1)], yaw=60)
        yield look(yaw=30, hidden=antlers)
        yield look(yaw=30, hidden=antlers, scales=dict.fromkeys(velvet, 0.5))


def make(animals, pictures):
    """name: parts, poses, width of the texture, coats by the name of their texture, and what else the game has to know."""
    for name, (build, poses, width, coats, *more) in animals.items():
        extra = more[0] if more else {}
        parts = build()
        used = lay_out(parts, width, 256)
        height = next(h for h in (32, 64, 128, 256) if used <= h)
        target = ASSETS / f"animal_models/{name}.json"
        target.parent.mkdir(parents=True, exist_ok=True)
        target.write_text(json.dumps({"texture": [width, height], "lies": lies(parts), **extra, "parts": written(parts), "poses": poses}, indent=1) + "\n", encoding="utf-8", newline="\n")
        for texture, coat in coats.items():
            image = paint(parts, coat, width, height)
            path = ASSETS / f"textures/entity/animal/{texture}.png"
            path.parent.mkdir(parents=True, exist_ok=True)
            image.save(path)
            if pictures:
                sheet(list(views(name, texture, parts, poses, image, extra)), 4, Path(pictures) / f"{texture}.png")
