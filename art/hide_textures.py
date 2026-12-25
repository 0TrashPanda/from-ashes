"""Hides in the small and the large frame, and what hangs in a doorway: textures, models and blockstates.
Run from the project folder: python art/hide_textures.py

A hide is a skin with a neck, four legs and a tail, pulled outwards by cords. The edge runs inwards between two cords, so
it is never straight. Wet it is slack, while it dries it pulls tight, and dry it has shrunk.

The large one is a single picture of two by two blocks. Every block shows its own quarter and a ragged strip more. Where
two quarters are in the same stage the strips show the same pixels, and where they are not, flesh or hair ends raggedly.
"""
import json
import math
import random

from PIL import Image, ImageDraw

from generate_textures import FUR, HIDE_COLORS, PLANT, TEXTURES, noise, palette, save

ASSETS = TEXTURES.parent
# Windings with a shadow between them.
CORD = palette("5a4d30 a08c5c c2ae7c")
ASH = palette("6d6a62 8b887f a5a298 bcb9ae")
# Where red ochre can be on the skin.
OCHRED = ("fleshed", "loosened", "bare", "drying_fur", "drying_bare")
STAGES = ("raw", "fleshed", "loosened", "bare", "drying_fur", "drying_bare", "pelt", "leather")
# What each stage looks like on the flesh side and on the hair side.
FRONT = {"raw": "raw", "fleshed": "fleshed", "loosened": "fleshed", "bare": "bare", "drying_fur": "greased", "drying_bare": "greased", "pelt": "tanned", "leather": "leather"}
BACK = {"raw": "fur", "fleshed": "fur", "loosened": "ashed", "bare": "bare", "drying_fur": "wet_fur", "drying_bare": "greased", "pelt": "fluffy", "leather": "leather"}
# How far the edge runs in between two cords, and how much smaller the hide is, in sixteenths of a small frame.
SHAPES = {"raw": (0.3, 0.0), "fleshed": (1.0, 0.2), "loosened": (1.0, 0.2), "bare": (1.0, 0.2), "drying_fur": (1.7, 0.0), "drying_bare": (1.7, 0.0), "pelt": (1.4, 0.4), "leather": (1.6, 0.6)}
# Flesh lies on clean skin and hair on bare skin, so they are in front where they meet.
LIFT = {"raw": 0.20, "fleshed": 0.10, "loosened": 0.15, "bare": 0.05, "drying_fur": 0.20, "drying_bare": 0.10, "pelt": 0.0, "leather": 0.0}


def smooth(rng, size, cell):
    """Soft blotches between 0 and 1."""
    count = size // cell + 3
    grid = [[rng.random() for _ in range(count)] for _ in range(count)]

    def at(x, y):
        x, y = x / cell, y / cell
        x0, y0 = int(x), int(y)
        tx, ty = (t * t * (3 - 2 * t) for t in (x - x0, y - y0))
        return (grid[y0][x0] * (1 - tx) + grid[y0][x0 + 1] * tx) * (1 - ty) + (grid[y0 + 1][x0] * (1 - tx) + grid[y0 + 1][x0 + 1] * tx) * ty

    return at


def ties(size):
    """Where cords hold the skin and where they go, clockwise from the top left leg. The poles are at the sides of the picture."""
    if size == 16:
        #        skin           pole
        return [((3.0, 3.6), (1.9, 2.6)), ((8.1, 3.9), (8.1, 2.9)), ((13.0, 3.6), (14.1, 2.6)), ((12.5, 8.3), (14.2, 8.3)),
                ((13.1, 12.6), (14.1, 13.4)), ((8.1, 12.4), (8.1, 13.2)), ((2.9, 12.6), (1.9, 13.4)), ((3.5, 8.3), (1.8, 8.3))]
    return [((4.4, 4.8), (2.9, 3.2)), ((10.2, 6.6), (9.8, 2.9)), ((13.6, 4.7), (13.2, 2.9)), ((18.6, 4.8), (19.0, 2.9)), ((22.2, 6.5), (22.6, 2.9)),
            ((27.8, 4.6), (29.1, 3.2)), ((26.6, 10.4), (29.1, 9.8)), ((25.5, 16.0), (29.1, 16.2)), ((26.4, 21.8), (29.1, 22.4)),
            ((27.9, 27.4), (29.1, 28.8)), ((21.4, 25.6), (22.0, 29.1)), ((16.0, 27.6), (16.0, 29.1)), ((10.4, 25.7), (9.8, 29.1)),
            ((4.2, 27.5), (2.9, 28.8)), ((5.6, 21.8), (2.9, 22.2)), ((6.5, 16.2), (2.9, 15.8)), ((5.5, 10.6), (2.9, 9.8))]


def outline(size, stage):
    """The pixels of the skin, and those of the cords around it, as seen from the flesh side."""
    slack, shrunk = SHAPES[stage]
    scale = size / 16
    middle = size / 2
    rng = random.Random(f"edge {size} {stage in ('raw',)}")

    def towards_middle(point, by):
        dx, dy = middle - point[0], middle - point[1]
        length = math.hypot(dx, dy)
        return point[0] + dx / length * by, point[1] + dy / length * by

    held = [(towards_middle(skin, -0.7 * (size > 16) + shrunk * (0.7 if size == 16 else 1.3)), pole) for skin, pole in ties(size)]
    edge = []
    for i, (skin, _) in enumerate(held):
        after = held[(i + 1) % len(held)][0]
        edge.append(skin)
        for t, part in ((0.22, 0.75), (0.5, 1.0), (0.78, 0.75)):
            point = skin[0] + (after[0] - skin[0]) * t, skin[1] + (after[1] - skin[1]) * t
            edge.append(towards_middle(point, slack * part * (0.55 if size == 16 else 1.0) + rng.uniform(-0.25, 0.25) * scale))
    big = Image.new("L", (size * 8, size * 8))
    ImageDraw.Draw(big).polygon([(x * 8, y * 8) for x, y in edge], fill=255)
    small = big.resize((size, size), Image.Resampling.BOX)
    skin = {(x, y) for x in range(size) for y in range(size) if small.getpixel((x, y)) > 110}
    cords = {}
    for from_skin, pole in held:
        steps = int(4 * math.dist(from_skin, pole)) + 1
        for step in range(steps + 1):
            t = step / steps
            at = int(from_skin[0] + (pole[0] - from_skin[0]) * t), int(from_skin[1] + (pole[1] - from_skin[1]) * t)
            if at not in skin:
                cords[at] = PLANT[5 if step % 5 else 4]
    return skin, cords


def edge_of(skin):
    return {(x, y) for x, y in skin if any((x + dx, y + dy) not in skin for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)))}


def draw_skin(image, skin, kind, size):
    """Blotches, light from the upper left, and a thick dark rim below."""
    colors = palette(HIDE_COLORS[kind])
    rng = random.Random(f"skin {size}")
    large, middle, fine = smooth(rng, size, size // 3), smooth(rng, size, size // 8 + 1), smooth(rng, size, 2)
    rim = edge_of(skin)
    for x, y in skin:
        value = 0.35 * large(x, y) + 0.40 * middle(x, y) + 0.25 * fine(x, y) + 0.12 * (0.5 - y / size)
        shade = 1 if value < 0.38 else 2 if value < 0.56 else 3
        if (x, y) in rim:
            shade = 0 if (x, y + 1) not in skin or (x + 1, y) not in skin else max(1, shade - 1)
        image.putpixel((x, y), colors[shade])
    inside = sorted(skin - rim)
    if kind == "raw":
        # Fat in soft lumps, and a few red strings of flesh.
        fat = palette("c98f6c dcb08a ecd0ab")
        lumps = smooth(random.Random(f"fat {size}"), size, 4 if size > 16 else 3)
        for x, y in inside:
            value = lumps(x, y)
            if value > 0.66:
                image.putpixel((x, y), fat[2 if value > 0.80 else 1 if value > 0.72 else 0])
        streaks(image, skin - rim, rng, size * size // 45, [colors[0], palette("8f2f28")[0]], along=False)
    elif kind == "greased":
        # It shines where the fat has not gone in yet.
        streaks(image, skin - rim, rng, size * size // 36, [colors[4], colors[4], colors[1]], along=False)
    elif kind in ("leather", "tanned"):
        streaks(image, skin - rim, rng, size * size // 50, [colors[4], colors[1]], along=False)
    elif kind == "bare":
        for _ in range(size // 3):
            image.putpixel(rng.choice(inside), colors[4])


def streaks(image, inside, rng, count, colors, along=True):
    pixels = sorted(inside)
    for _ in range(count):
        x, y = rng.choice(pixels)
        color = rng.choice(colors)
        for step in range(rng.randrange(2, 4)):
            at = (x, y + step) if along else (x + step, y + (step == 2))
            if at in inside:
                image.putpixel(at, color)


def draw_fur(image, skin, kind, size):
    """Hair hangs down: dark along the back in the middle, light towards the belly at both sides."""
    rng = random.Random(f"fur {size}")
    blotches = smooth(rng, size, 5)
    colors = FUR if kind != "wet_fur" else palette("1c130c 2f1f15 3f2c1e 4c3626 5c4430 6f5540")
    if kind == "fluffy":
        colors = palette("3a2212 5c3920 7a4f2e 95663d b48352 d0a670")
    middle = size / 2 - 0.5
    for x, y in skin:
        side = abs(x - middle) / (size / 2)
        value = 0.55 * side + 0.60 * blotches(x, y) - ((0.22 if size > 16 else 0.10) if abs(x - middle) < size / 12 else 0.0)
        image.putpixel((x, y), colors[1 if value < 0.26 else 2 if value < 0.52 else 3 if value < 0.80 else 4])
    for x, y in sorted(skin):
        if rng.random() < 0.20:
            base = colors.index(image.getpixel((x, y)))
            shade = colors[max(0, min(5, base + rng.choice((-1, -1, 1, 1))))]
            for step in range(rng.randrange(2, 4)):
                if (x, y + step) in skin:
                    image.putpixel((x, y + step), shade)
    for x, y in sorted(edge_of(skin)):
        if (x, y + 1) not in skin:
            image.putpixel((x, y), colors[0 if rng.random() < 0.5 else 1])
        if (x, y + 1) not in skin and rng.random() < 0.45 and image.getpixel((x, min(size - 1, y + 1)))[3] == 0:
            image.putpixel((x, y + 1), colors[1])
    if kind == "ashed":
        # Grey paste, and the skin where hair has already fallen out.
        paste, skin_colors = smooth(random.Random(f"ash {size}"), size, 4), palette(HIDE_COLORS["fleshed"])
        for x, y in skin - edge_of(skin):
            value = paste(x, y) + rng.uniform(-0.10, 0.10)
            if value > 0.50:
                image.putpixel((x, y), ASH[0 if value < 0.58 else 1 if value < 0.68 else 2 if value < 0.82 else 3])
            elif value < 0.24:
                image.putpixel((x, y), skin_colors[2])


def side(size, stage, back):
    skin, cords = outline(size, stage)
    if back:
        skin = {(size - 1 - x, y) for x, y in skin}
        cords = {(size - 1 - x, y): color for (x, y), color in cords.items()}
    image = Image.new("RGBA", (size, size))
    for at, color in cords.items():
        image.putpixel(at, color)
    kind = (BACK if back else FRONT)[stage]
    (draw_fur if kind in ("fur", "wet_fur", "fluffy", "ashed") else draw_skin)(image, skin, kind, size)
    return image


def ochred(image, size, stage):
    """The skin side, rubbed with red ochre: thick in the middle, thin at the edge. The cords stay as they were."""
    rng = random.Random("ochred")
    thick = noise(rng, 4, 4)
    red = palette("6b352b 854538 9c5848")
    skin, cords = outline(size, stage)
    result = image.copy()
    for x, y in sorted(skin - set(cords)):
        edge = any((x + a, y + b) not in skin for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1)))
        much = (0.1 if edge else 0.35) + 0.4 * thick(x, y)
        over, color = red[rng.randrange(3)], image.getpixel((x, y))
        result.putpixel((x, y), tuple(round(a * (1 - much) + b * much) for a, b in zip(color[:3], over[:3])) + (color[3],))
    return result


def tufts(size, fluffy):
    """Loose hair a little in front of the rest."""
    skin, _ = outline(size, "pelt")
    fur = Image.new("RGBA", (size, size))
    draw_fur(fur, skin, "fluffy" if fluffy else "fur", size)
    image, rng = Image.new("RGBA", (size, size)), random.Random(f"tufts {size}")
    for x, y in sorted(skin):
        if rng.random() < 0.16:
            for step in range(2):
                if (x, y + step) in skin:
                    r, g, b, a = fur.getpixel((x, y + step))
                    image.putpixel((x, y + step), (min(255, r * 9 // 8), min(255, g * 9 // 8), min(255, b * 9 // 8), a))
    return image


def quarters(picture, back):
    """The same picture four times, each with only one quarter and a ragged strip next to it."""
    size = 32
    atlas = Image.new("RGBA", (64, 64))
    for upper in (False, True):
        for right in (False, True):
            at_right = right != back
            rng = random.Random(f"seam {upper} {at_right}")
            # Not wider than the model shows, and never far from the line before.
            seams = []
            for _ in range(2):
                line, reach = [], 1.5
                for _ in range(size):
                    reach = max(0.0, min(3.0, reach + rng.uniform(-2.2, 2.2)))
                    line.append(round(reach))
                seams.append(line)
            for x in range(size):
                for y in range(size):
                    over_x = 16 - x if at_right else x - 15
                    over_y = y - 15 if upper else 16 - y
                    if over_x <= seams[0][y] and over_y <= seams[1][x]:
                        atlas.putpixel((x + 32 * right, y + 32 * (not upper)), picture.getpixel((x, y)))
    return atlas


def lashing():
    """Cord wound around two crossed poles."""
    image = Image.new("RGBA", (16, 16))
    for x in range(16):
        for y in range(16):
            image.putpixel((x, y), CORD[(x + y) % 3])
    return image


def hanging(kind, upper):
    """Half a hide, two blocks high. The upper edge has holes with cord, the lower one is as the animal had it."""
    skin = set()
    rng = random.Random(f"hanging {kind}")
    lower = [29, 30, 30, 31, 31, 30, 30, 29, 30, 31, 31, 31, 30, 30, 29, 30]
    top = [2, 2, 3, 3, 3, 2, 2, 2, 3, 3, 2, 2, 2, 3, 3, 2]
    for x in range(16):
        skin |= {(x, y) for y in range(top[x], lower[x] + 1)}
    image = Image.new("RGBA", (32, 32))
    if kind == "fur":
        draw_fur(image, skin, "fluffy", 32)
        # The back of the animal is not in the middle of half a hide, so soften that.
        blotches = smooth(rng, 32, 6)
        for x, y in skin:
            if abs(x - 15) < 3 and rng.random() < 0.7:
                image.putpixel((x, y), palette("5c3920 7a4f2e 95663d")[min(2, int(blotches(x, y) * 3))])
    else:
        draw_skin(image, skin, kind, 32)
        colors = palette(HIDE_COLORS[kind])
        for x, y in skin:
            if x in (0, 15) and image.getpixel((x, y)) == colors[0]:
                image.putpixel((x, y), colors[1])
        streaks(image, skin, rng, 14, [colors[1], colors[3]])
    for x in (1, 6, 11, 14):
        for y in range(0, top[x] + 1):
            image.putpixel((x, y), PLANT[5 if y % 2 else 4])
        image.putpixel((x, top[x] + 1), PLANT[1])
    return image.crop((0, 0, 16, 16) if upper else (0, 16, 16, 32))


LARGE_HIDE = """
    .00..........00.
    0330...00...0320
    0343000330003320
    .034433443343320
    ..0444455443320.
    ..0345555443320.
    ..0345554443320.
    ...045544443320.
    ...045444433320.
    ..0344444333210.
    ..0344443333210.
    .034444333332210
    0344333333322210
    0333003223002210
    0220..0220..0210
    .00....00....00."""
HANGING = """
    .wwwwwwwwwwwwww.
    wvvvvvvvvvvvvvvu
    .c..c....c...c..
    .0c00c00.0c00c0.
    .04333333333320.
    .04433332333220.
    .04433332333220.
    .03433332333220.
    .04433332333220.
    .04433322333220.
    .04433322333220.
    .04433322332220.
    .03433322332220.
    .04333322332210.
    .003330022.0010.
    ...00..00......."""


def icon(text, colors):
    image = Image.new("RGBA", (16, 16))
    for y, row in enumerate(text.split()):
        for x, char in enumerate(row):
            if char != ".":
                image.putpixel((x, y), colors[char])
    return image


def furry(image, name):
    rng, copy = random.Random(name), image.copy()
    for _ in range(26):
        x, y = rng.randrange(2, 14), rng.randrange(4, 12)
        if copy.getpixel((x, y))[3] and copy.getpixel((x, y + 1))[3]:
            shade = FUR[rng.choice((1, 2, 4))]
            copy.putpixel((x, y), shade)
            copy.putpixel((x, y + 1), shade)
    return copy


# Models. The flesh side looks north, so what is left for who looks at it is in the east.

def box(from_, to, texture, uv=None, faces="north east south west up down", **more):
    size = [round(b - a, 3) for a, b in zip(from_, to)]
    result = {}
    for face in faces.split():
        width, height = {"north": (size[0], size[1]), "south": (size[0], size[1]), "east": (size[2], size[1]), "west": (size[2], size[1])}.get(face, (size[0], size[2]))
        result[face] = {"uv": uv(face, width, height) if uv else [0, 0, round(width, 3), round(height, 3)], "texture": texture}
    return {"from": from_, "to": to, "faces": result} | more


def pole(from_, to, standing):
    """The grain runs along it."""
    def uv(face, width, height):
        if standing:
            return [4, 0, 6, 16] if face not in ("up", "down") else [0, 0, 2, 2]
        return [0, 4, width, 6] if face not in ("east", "west") else [0, 0, 2, 2]

    return box(from_, to, "#stick" if standing else "#bar", uv)


STICKS = {"stick": "from-ashes:block/trap_stick", "bar": "from-ashes:block/trap_bar", "particle": "from-ashes:block/trap_stick"}


def write(path, content):
    target = ASSETS / path
    target.parent.mkdir(parents=True, exist_ok=True)
    target.write_text(json.dumps(content, indent=2) + "\n", newline="\n")


def model(name, textures, elements, **more):
    write(f"models/block/{name}.json", {"parent": "minecraft:block/block", **more, "textures": textures, "elements": elements})


def small_models():
    frame = [pole([0, 0, 7], [2, 16, 9], True), pole([14, 0, 7], [16, 16, 9], True), pole([0, 13, 6.5], [16, 15, 8.5], False), pole([0, 1, 6.5], [16, 3, 8.5], False)]
    for x in (0, 14):
        for y in (1, 13):
            frame.append(box([x - 0.0 if x else 0, y - 0.2, 6.2], [x + 2.2 if not x else 16, y + 2.2, 9.2] if not x else [16, y + 2.2, 9.2], "#cord"))
            if x:
                frame[-1]["from"][0] = 13.8
    textures = STICKS | {"cord": "from-ashes:block/lashing"}
    model("hide_frame_empty", textures, frame)
    for stage in STAGES:
        sheet = {"front": f"from-ashes:block/hide_{stage}_front", "back": f"from-ashes:block/hide_{stage}_back"}
        elements = [box([0, 0, 7.75], [16, 16, 8.25], "#front", faces="north", shade=False), box([0, 0, 7.75], [16, 16, 8.25], "#back", faces="south", shade=False)]
        if stage in ("raw", "fleshed", "drying_fur", "pelt"):
            sheet["tufts"] = f"from-ashes:block/hide_tufts{'_fluffy' if stage == 'pelt' else ''}"
            elements.append(box([0, 0, 8], [16, 16, 8.8], "#tufts", faces="south", shade=False))
        model(f"hide_frame_{stage}", textures | sheet, frame + elements)
        if stage in OCHRED:
            model(f"hide_frame_{stage}_ochred", textures | sheet | {"front": f"from-ashes:block/hide_{stage}_ochred"}, frame + elements)


def large_models():
    for upper in (False, True):
        for right in (False, True):
            part = f"{'upper' if upper else 'lower'}_{'right' if right else 'left'}"
            x, y = 1 if right else 13, 13 if upper else 1
            model(f"large_hide_frame_{part}", STICKS, [pole([x, 0, 7.2], [x + 2, 16, 9.2], True), pole([0, y, 5.2], [16, y + 2, 7.2], False)])
            model(f"large_hide_frame_{part}_lashed", {"cord": "from-ashes:block/lashing", "particle": "from-ashes:block/lashing"},
                  [box([x - 0.35, y - 0.35, 4.9], [x + 2.35, y + 2.35, 9.5], "#cord")])
            # In the picture of the flesh side, from its upper left corner.
            left, top = (13, 0 if upper else 13) if right else (0, 0 if upper else 13)
            edge_x, edge_y = 32 if right else 16, 16 if upper else 32
            from_, to = [edge_x - left - 19, edge_y - top - 19], [edge_x - left, edge_y - top]
            corner_x, corner_y = 8 * right, 8 * (not upper)

            def uv(face, width, height):
                x0 = left if face == "north" else 32 - left - 19
                return [corner_x + x0 / 4, corner_y + top / 4, corner_x + (x0 + 19) / 4, corner_y + (top + 19) / 4]

            for stage in STAGES:
                off = 0.25 + LIFT[stage]
                sheet = {"front": f"from-ashes:block/large_hide_{stage}_front", "back": f"from-ashes:block/large_hide_{stage}_back", "particle": f"from-ashes:block/hide_{stage}_front"}
                elements = [box([*from_, 8 - off], [*to, 8 + off], "#front", uv, "north", shade=False), box([*from_, 8 - off], [*to, 8 + off], "#back", uv, "south", shade=False)]
                if stage in ("raw", "fleshed", "drying_fur", "pelt"):
                    sheet["tufts"] = f"from-ashes:block/large_hide_tufts{'_fluffy' if stage == 'pelt' else ''}"
                    elements.append(box([*from_, 8], [*to, 8.7 + LIFT[stage]], "#tufts", uv, "south", shade=False))
                model(f"large_hide_{stage}_{part}", sheet, elements, ambientocclusion=False)


def turned(name, facing):
    y = {"north": 0, "east": 90, "south": 180, "west": 270}[facing]
    return {"model": f"from-ashes:block/{name}"} | ({"y": y} if y else {})


FACINGS = ("north", "east", "south", "west")


def blockstates():
    write("blockstates/hide_frame.json", {"variants": {
        f"facing={facing},ochred={str(red).lower()},stage={stage}": turned(f"hide_frame_{stage}{'_ochred' if red and stage in OCHRED else ''}", facing)
        for stage in ("empty", *STAGES) for facing in FACINGS for red in (False, True)}})
    cases = []
    for upper in (False, True):
        for right in (False, True):
            part = f"{'upper' if upper else 'lower'}_{'right' if right else 'left'}"
            for facing in FACINGS:
                where = {"half": "upper" if upper else "lower", "right": str(right).lower(), "facing": facing}
                cases.append({"when": where, "apply": turned(f"large_hide_frame_{part}", facing)})
                cases.append({"when": where | {"lashed": "true"}, "apply": turned(f"large_hide_frame_{part}_lashed", facing)})
                cases += [{"when": where | {"stage": stage}, "apply": turned(f"large_hide_{stage}_{part}", facing)} for stage in STAGES]
    write("blockstates/large_hide_frame.json", {"multipart": cases})
    for kind in ("leather", "fur"):
        write(f"blockstates/{kind}_hanging.json", {"variants": {
            f"facing={facing},half={half},open={state}": turned(f"{kind}_hanging_{half}{'_open' if state == 'true' else ''}", facing)
            for half in ("upper", "lower") for state in ("false", "true") for facing in FACINGS}})


def hanging_models():
    # Soft folds: strips that lie a little before or behind each other.
    folds = [(0, 3, 7.5), (3, 5, 7.1), (5, 8, 7.6), (8, 11, 7.2), (11, 13, 7.7), (13, 16, 7.4)]
    for kind in ("leather", "fur"):
        for half in ("upper", "lower"):
            textures = {"front": f"from-ashes:block/{kind}_hanging_{half}", "back": f"from-ashes:block/{'tanned' if kind == 'fur' else kind}_hanging_{half}",
                        "cord": "from-ashes:block/lashing", "particle": f"from-ashes:block/{kind}_hanging_{half}"}

            def strip(x0, x1, z, u0, thick=1.0):
                element = box([x0, 0, z], [x1, 16, z + thick], "#front", lambda face, width, height: {
                    "north": [u0, 0, u0 + x1 - x0, 16], "south": [16 - u0 - x1 + x0, 0, 16 - u0, 16]}.get(face, [u0, 0, u0 + 1, 16]), "north south east west")
                element["faces"]["south"]["texture"] = "#back"
                return element

            model(f"{kind}_hanging_{half}", textures, [strip(x0, x1, z, 16 - x1) for x0, x1, z in folds])
            aside = [strip(12.0, 13.2, 7.0, 1, 2.0), strip(13.2, 14.6, 6.4, 5, 3.0), strip(14.6, 16.0, 7.2, 10, 1.8)]
            if half == "lower":
                aside.append(box([11.8, 11, 6.2], [16, 12.4, 9.6], "#cord"))
            model(f"{kind}_hanging_{half}_open", textures, aside)


def main():
    for old in list((ASSETS / "models/block").glob("hide_frame_*.json")) + list((TEXTURES / "block").glob("hide_*.png")):
        old.unlink()
    for stage in STAGES:
        for back in (False, True):
            name = "back" if back else "front"
            save(side(16, stage, back), f"block/hide_{stage}_{name}")
            save(quarters(side(32, stage, back), back), f"block/large_hide_{stage}_{name}")
    for stage in OCHRED:
        save(ochred(side(16, stage, False), 16, stage), f"block/hide_{stage}_ochred")
    for fluffy in (False, True):
        save(tufts(16, fluffy), f"block/hide_tufts{'_fluffy' if fluffy else ''}")
        save(quarters(tufts(32, fluffy), True), f"block/large_hide_tufts{'_fluffy' if fluffy else ''}")
    save(lashing(), "block/lashing")
    for half in ("upper", "lower"):
        for kind in ("leather", "fur", "tanned"):
            save(hanging(kind, half == "upper"), f"block/{kind}_hanging_{half}")
    raw, leather = palette("3f1512 6b2a24 8f4236 aa5a47 c27a60 dfae90"), palette("35170b 5a2a16 74391f 8c4b2a a4603a bd7a50")
    save(icon(LARGE_HIDE, dict(zip("012345", raw))), "item/large_raw_hide")
    save(icon(LARGE_HIDE, dict(zip("012345", leather))), "item/large_leather")
    save(furry(icon(LARGE_HIDE, dict(zip("012345", [FUR[0], *FUR[1:]]))), "large_pelt"), "item/large_pelt")
    beam = dict(zip("uvw", palette("49361a 684e25 9c7d48"))) | {"c": PLANT[5]}
    save(icon(HANGING, beam | dict(zip("012345", leather))), "item/leather_hanging")
    save(furry(icon(HANGING, beam | dict(zip("012345", FUR))), "fur_hanging"), "item/fur_hanging")
    for name in ("large_raw_hide", "large_pelt", "large_leather", "leather_hanging", "fur_hanging"):
        write(f"models/item/{name}.json", {"parent": "minecraft:item/generated", "textures": {"layer0": f"from-ashes:item/{name}"}})
        write(f"items/{name}.json", {"model": {"type": "minecraft:model", "model": f"from-ashes:item/{name}"}})
    small_models()
    large_models()
    hanging_models()
    blockstates()


if __name__ == "__main__":
    main()
