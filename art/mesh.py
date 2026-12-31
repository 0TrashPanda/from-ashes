"""What boxes cannot make: pots with cut corners, chunks thrown down anyhow and crooked sticks, written as loose quads for the game's own mesh model type.

Lengths are in sixteenths of a block. The light is in the colours of the quads, as strong as vanilla's: a side has one light and no gradient.
"""
import json
import math
from pathlib import Path

MODELS = Path(__file__).resolve().parent.parent / "src/main/resources/assets/from-ashes/models"
TAU = math.tau


def rgb(text):
    return tuple(int(text[i:i + 2], 16) for i in (0, 2, 4))


def mix(a, b, part):
    part = max(0.0, min(1.0, part))
    return tuple(x + (y - x) * part for x, y in zip(a, b))


def lit(color, normal, dark=(0.62, 0.60, 0.62), alpha=255):
    """Light from above, a little less from east and west than from north and south. In the shade a colour goes towards `dark` of itself."""
    nx, ny, nz = normal
    light = max(0.0, ny) ** 2 + (0.62 * nz * nz + 0.38 * nx * nx) * 1.0
    return tuple(c * (d + (1 - d) * min(1.0, light)) for c, d in zip(color, dark)) + (alpha,)


def shade(normal):
    """The light that vanilla gives the sides of a block. A cut corner is between two of them."""
    x, y, z = (abs(c) for c in normal)
    light = (1.0 if normal[1] > 0 else 0.5) if y > 0.5 else 0.6 + 0.2 * z * z
    return 255 * light, 255 * light, 255 * light, 255


def full(normal):
    """For items, which the game lights itself."""
    return 255, 255, 255, 255


def outline(half, corner=None):
    """A square around the middle of the block with its corners cut off, going round. The straight sides stay six long unless a corner is given."""
    c = half - 3 if corner is None else corner
    a = half - c
    quarter = [(half, a), (a, half)]
    points = []
    for _ in range(4):
        points += [(8 + x, 8 + z) for x, z in quarter]
        quarter = [(-z, x) for x, z in quarter]
    return points


def sub(a, b):
    return tuple(x - y for x, y in zip(a, b))


def add(a, b, times=1.0):
    return tuple(x + y * times for x, y in zip(a, b))


def dot(a, b):
    return sum(x * y for x, y in zip(a, b))


def cross(a, b):
    return a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]


def unit(a):
    length = math.sqrt(dot(a, a)) or 1.0
    return tuple(x / length for x in a)


class Mesh:
    def __init__(self, textures, parent="minecraft:block/block"):
        self.textures = textures
        self.parent = parent
        self.groups = {}

    def quad(self, texture, points, uvs, colors, out, layer="cutout", tint=-1):
        """`out` is where the side that you see looks. The order of the corners follows from it."""
        normal = cross(sub(points[2], points[0]), sub(points[3], points[1]))
        corners = list(zip(points, uvs, colors))
        if dot(normal, out) < 0:
            corners.reverse()
        numbers = []
        for (x, y, z), (u, v), color in corners:
            r, g, b, a = (max(0, min(255, round(c))) for c in color)
            numbers += [round(x, 3), round(y, 3), round(z, 3), round(u, 2), round(v, 2), a << 24 | r << 16 | g << 8 | b]
        self.groups.setdefault((layer, texture, tint), []).append(numbers)

    def wall(self, texture, outline, low, high, inward=False, light=None, tint=-1, skip=lambda a, b: False, lower=0):
        """Straight up along an outline. A straight side takes its place in the texture, a cut corner the first columns.
        `lower` takes the picture from further down."""
        for (x0, z0), (x1, z1) in zip(outline, outline[1:] + outline[:1]):
            if skip((x0, z0), (x1, z1)):
                continue
            out = unit((z1 - z0, 0.0, x0 - x1))
            if inward:
                out = tuple(-c for c in out)
            if abs(out[0]) > 0.01 and abs(out[2]) > 0.01:
                u0, u1 = 0.0, math.hypot(x1 - x0, z1 - z0)
            else:
                u0, u1 = (x0, x1) if abs(out[2]) > 0.5 else (z0, z1)
            points = [(x0, high, z0), (x0, low, z0), (x1, low, z1), (x1, high, z1)]
            self.quad(texture, points, [(u0, 16 - high + lower), (u0, 16 - low + lower), (u1, 16 - low + lower), (u1, 16 - high + lower)], [(light or shade)(out)] * 4, out, tint=tint)

    def cover(self, texture, outline, height, up=True, light=None, layer="cutout", tint=-1):
        """What lies inside an outline, in strips from one corner to the next. The texture is seen from above."""
        out = (0.0, 1.0 if up else -1.0, 0.0)
        rows = sorted({z for _, z in outline})
        for z0, z1 in zip(rows, rows[1:]):
            ends = []
            for z in (z0, z1):
                # Just inside the strip, where every side of the outline is met once.
                inside = z0 + (z1 - z0) * (0.001 if z == z0 else 0.999)
                hits = sorted(round(ax + (bx - ax) * (inside - az) / (bz - az), 1) for (ax, az), (bx, bz) in zip(outline, outline[1:] + outline[:1]) if min(az, bz) < inside < max(az, bz))
                ends.append((hits[0], hits[-1]))
            (a, b), (c, d) = ends
            flat = [(a, z0), (c, z1), (d, z1), (b, z0)]
            self.quad(texture, [(x, height, z) for x, z in flat], flat, [(light or shade)(out)] * 4, out, layer, tint)

    def rim(self, texture, outer, inner, height, up=True, light=None):
        """The flat ring between two outlines with the same number of corners."""
        out = (0.0, 1.0 if up else -1.0, 0.0)
        count = len(outer)
        for i in range(count):
            flat = [outer[i], outer[(i + 1) % count], inner[(i + 1) % count], inner[i]]
            self.quad(texture, [(x, height, z) for x, z in flat], flat, [(light or shade)(out)] * 4, out)

    def chunk(self, texture, at, size, color, rng, dark=(0.78, 0.70, 0.63), skew=0.28):
        """Cut with a blade: six sides, none of them square, thrown down anyhow."""
        yaw, pitch, roll = rng.random() * TAU, (rng.random() - 0.5) * 1.1, (rng.random() - 0.5) * 1.1

        def turned(p):
            x, y, z = p
            x, y = x * math.cos(roll) - y * math.sin(roll), x * math.sin(roll) + y * math.cos(roll)
            y, z = y * math.cos(pitch) - z * math.sin(pitch), y * math.sin(pitch) + z * math.cos(pitch)
            return x * math.cos(yaw) - z * math.sin(yaw), y, x * math.sin(yaw) + z * math.cos(yaw)

        corner = {}
        for x in (-1, 1):
            for y in (-1, 1):
                for z in (-1, 1):
                    corner[x, y, z] = add(at, turned(tuple(c * s * (1 - skew * rng.random()) for c, s in zip((x, y, z), size))))
        tone = {key: mix(color, (240, 208, 188), 0.30 * rng.random() ** 2) for key in corner}
        for axis in range(3):
            for side in (-1, 1):
                a, b = [i for i in range(3) if i != axis]
                keys = []
                for p, q in ((-1, -1), (-1, 1), (1, 1), (1, -1)):
                    key = [0, 0, 0]
                    key[axis], key[a], key[b] = side, p, q
                    keys.append(tuple(key))
                points = [corner[key] for key in keys]
                out = sub(tuple(sum(c) / 4 for c in zip(*points)), at)
                u, v = rng.randrange(0, 13), rng.randrange(0, 13)
                w, h = size[a] * 2, size[b] * 2
                normal = unit(cross(sub(points[2], points[0]), sub(points[3], points[1])))
                if dot(normal, out) < 0:
                    normal = tuple(-n for n in normal)
                self.quad(texture, points, [(u, v), (u, min(16, v + h)), (min(16, u + w), min(16, v + h)), (min(16, u + w), v)], [lit(tone[key], normal, dark) for key in keys], out)

    def stick(self, texture, points, thick, color, sides=6, roll=0.0, wide=1.5, ends=True, dark=(0.50, 0.48, 0.48)):
        """Follows its points. `thick` and `color` are asked with how far along it is, from 0 to 1, and where."""
        count = len(points)
        rings = []
        across = None
        length = 0.0
        for i, point in enumerate(points):
            along = unit(sub(points[min(count - 1, i + 1)], points[max(0, i - 1)]))
            if across is None:
                across = unit(cross(along, (1.0, 0.0, 0.0) if abs(along[0]) < 0.8 else (0.0, 0.0, 1.0)))
            across = unit(sub(across, tuple(c * dot(across, along) for c in along)))
            other = cross(along, across)
            if i:
                length += math.sqrt(dot(sub(point, points[i - 1]), sub(point, points[i - 1])))
            part = i / (count - 1)
            ring = []
            for side in range(sides):
                turn = roll + TAU * side / sides
                normal = add(tuple(c * math.cos(turn) for c in across), other, math.sin(turn))
                ring.append((add(point, normal, thick(part)), lit(color(part, point), normal, dark)))
            rings.append((point, length, ring))
        for (a, from_, low), (b, to, high) in zip(rings, rings[1:]):
            v0 = from_ % 8
            v1 = min(16.0, v0 + to - from_)
            for side in range(sides):
                next_ = (side + 1) % sides
                four = [low[side], high[side], high[next_], low[next_]]
                u = side * wide % (16 - wide)
                out = sub(tuple(sum(c) / 4 for c in zip(*(p for p, _ in four))), tuple((x + y) / 2 for x, y in zip(a, b)))
                self.quad(texture, [p for p, _ in four], [(u, v0), (u, v1), (u + wide, v1), (u + wide, v0)], [c for _, c in four], out)
        if ends:
            for (point, _, ring), other in ((rings[0], rings[1][0]), (rings[-1], rings[-2][0])):
                out = unit(sub(point, other))
                cut = lit((214, 184, 138), out)
                for side in range(0, sides, 2):
                    four = [point, ring[side][0], ring[(side + 1) % sides][0], ring[(side + 2) % sides][0]]
                    self.quad("#end", four, [(8, 8), (6, 6), (10, 6), (10, 10)], [cut] * 4, out)

    def save(self, name):
        path = MODELS / f"{name}.json"
        path.parent.mkdir(parents=True, exist_ok=True)
        groups = [{"texture": texture, "layer": layer, "tint": tint, "quads": quads} for (layer, texture, tint), quads in self.groups.items()]
        head = json.dumps({"fabric:type": "from-ashes:mesh", "parent": self.parent, "textures": self.textures}, indent=1)[:-2]
        body = ",\n".join('  {"texture": "%s", "layer": "%s", "tint": %d, "quads": [\n%s\n  ]}' % (g["texture"], g["layer"], g["tint"], ",\n".join("   " + json.dumps(q, separators=(",", ":")) for q in g["quads"])) for g in groups)
        path.write_text(f'{head},\n "groups": [\n{body}\n ]\n}}\n', newline="\n")
        count = sum(len(quads) for quads in self.groups.values())
        print(name, count)
        return count

