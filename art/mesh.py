"""Round things as models: lathed pots, soft lumps and crooked sticks, written as loose quads for the game's own mesh model type.

Lengths are in sixteenths of a block. The light is in the colours of the corners, because a block has only six directions to be lit from.
"""
import json
import math
import random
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

    def lathe(self, texture, profile, color, sides=16, inward=False, uneven=None, start=0.0, end=TAU, middle=(8.0, 8.0), layer="cutout", wide=2.0, top=16.0, tint=-1, flat=False, facets=False):
        """Turns a profile of (height, radius) around. `color(point, normal, ring, turn)` gives rgba, `uneven(turn, ring)` the change of (height, radius).
        `flat` takes the texture from above and not from around. With `facets` each side has one light, like the logs of a campfire."""
        uneven = uneven or (lambda turn, ring: (0.0, 0.0))
        rows = []
        along = [0.0]
        for (y0, r0), (y1, r1) in zip(profile, profile[1:]):
            along.append(along[-1] + math.hypot(y1 - y0, r1 - r0))
        for side in range(sides + 1):
            turn = start + (end - start) * side / sides
            row = []
            for ring, (y, radius) in enumerate(profile):
                up, out = uneven(turn % TAU, ring)
                radius = max(0.0, radius + (out if radius > 0 else 0))
                before, after = profile[max(0, ring - 1)], profile[min(len(profile) - 1, ring + 1)]
                dy, dr = after[0] - before[0], after[1] - before[1]
                normal = unit((dy * math.cos(turn), -dr, dy * math.sin(turn)))
                if inward:
                    normal = tuple(-n for n in normal)
                point = (middle[0] + math.cos(turn) * radius, y + up, middle[1] + math.sin(turn) * radius)
                row.append((point, normal, color(point, normal, ring, turn % TAU)))
            rows.append(row)
        for side in range(sides):
            u = side * wide % 16.0
            for ring in range(len(profile) - 1):
                four = [rows[side][ring], rows[side][ring + 1], rows[side + 1][ring + 1], rows[side + 1][ring]]
                if flat:
                    uvs = [(max(0, min(16, p[0])), max(0, min(16, p[2]))) for p, _, _ in four]
                else:
                    v0, v1 = (max(0.0, top - a) for a in along[ring:ring + 2])
                    uvs = [(u, v0), (u, v1), (u + wide, v1), (u + wide, v0)]
                out = unit(tuple(sum(c) for c in zip(*(n for _, n, _ in four))))
                if facets:
                    middle_turn = start + (end - start) * (side + 0.5) / sides
                    four = [(p, out, color(p, out, ring + (i in (1, 2)), middle_turn % TAU)) for i, (p, _, _) in enumerate(four)]
                self.quad(texture, [p for p, _, _ in four], uvs, [c for _, _, c in four], out, layer, tint)

    def lump(self, texture, at, size, color, rng, uneven=0.15, sides=7, whole=False, layer="cutout", dark=(0.70, 0.62, 0.52), alpha=255, shine=0.0, small=False):
        """A soft lump: the upper half of a flattened ball, or all of it. A small one needs fewer sides."""
        turned = rng.random() * TAU
        rings = [(-0.95, 0.35), (-0.4, 0.9)] if whole else [(-0.35, 0.95)]
        rings = [(-0.2, 1.0), (0.62, 0.72)] if small else rings + [(0.15, 1.0), (0.65, 0.76), (0.94, 0.34)]
        bumps = [[1 + uneven * (rng.random() * 2 - 1) for _ in range(sides)] for _ in rings]
        points = []
        for (up, out), bump in zip(rings, bumps):
            points.append([])
            for side in range(sides):
                turn = turned + TAU * side / sides
                normal = unit((math.cos(turn) * out / size[0], up / size[1], math.sin(turn) * out / size[2]))
                points[-1].append(((at[0] + math.cos(turn) * out * size[0] * bump[side], at[1] + up * size[1] * (0.6 + 0.4 * bump[side]), at[2] + math.sin(turn) * out * size[2] * bump[side]), normal))

        def paint(normal):
            light = lit(color, normal, dark, alpha)
            return mix(light[:3], (255, 255, 250), shine * max(0.0, dot(normal, unit((-0.4, 1.0, -0.5)))) ** 6) + (alpha,)

        def uv(point):
            return (point[0] + point[1] * 0.5) % 8 + 4, (point[2] + point[1] * 0.5) % 8 + 4

        def put(four):
            uvs = [uv(p) for p, _ in four]
            if max(u for u, _ in uvs) - min(u for u, _ in uvs) > 4 or max(v for _, v in uvs) - min(v for _, v in uvs) > 4:
                uvs = [(4 + (u - 4) % 1, 4 + (v - 4) % 1) for u, v in uvs]
            self.quad(texture, [p for p, _ in four], uvs, [paint(n) for _, n in four], sub(tuple(sum(c) / 4 for c in zip(*(p for p, _ in four))), at), layer)

        for low, high in zip(points, points[1:]):
            for side in range(sides):
                put([low[side], high[side], high[(side + 1) % sides], low[(side + 1) % sides]])
        cap = ((at[0], at[1] + size[1], at[2]), (0.0, 1.0, 0.0))
        for side in range(0, sides, 2):
            put([points[-1][side], points[-1][(side + 1) % sides], points[-1][(side + 2) % sides] if side + 1 < sides else cap, cap])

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

    def disc(self, texture, at, radius, inner, outer, rng, uneven=0.12, sides=8, layer="translucent"):
        """Something flat that floats, with a rim that can be seen."""
        turned = rng.random() * TAU
        rim = [radius * (1 + uneven * (rng.random() * 2 - 1)) for _ in range(sides)]

        def at_turn(side, part):
            turn = turned + TAU * (side % sides) / sides
            return at[0] + math.cos(turn) * rim[side % sides] * part, at[1], at[2] + math.sin(turn) * rim[side % sides] * part

        for side in range(sides):
            points = [at_turn(side, 0.7), at_turn(side, 1), at_turn(side + 1, 1), at_turn(side + 1, 0.7)]
            self.quad(texture, points, [(p[0], p[2]) for p in points], [inner, outer, outer, inner], (0, 1, 0), layer)
        for side in range(0, sides, 2):
            points = [at, at_turn(side, 0.7), at_turn(side + 1, 0.7), at_turn(side + 2, 0.7)]
            self.quad(texture, points, [(p[0], p[2]) for p in points], [inner] * 4, (0, 1, 0), layer)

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


def wobble(seed, size, waves=(2, 3, 5)):
    """Uneven all the way around, without a seam."""
    rng = random.Random(seed)
    parts = [(wave, rng.random() * TAU, size / (i + 1)) for i, wave in enumerate(waves)]
    return lambda turn: sum(math.sin(turn * wave + shift) * much for wave, shift, much in parts)
