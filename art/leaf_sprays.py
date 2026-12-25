"""Draws the shapes that make foliage ragged, and the twigs of bare trees. Run from the project root: python art/leaf_sprays.py

A shape is only a silhouette with shade: the game fills it with the leaves of each tree while it loads, so it fits every
texture pack and every kind of leaf (LeafSprays). It is twice as wide as a block, and its middle is the middle of the leaf block.
"""
import math
import random

from PIL import Image

from generate_textures import BARE, palette, save

SIZE = 32


def spray(seed, clumps, reach, tuft, squash=1.0):
    """Small tufts, thick in the middle and thin at the edge. The outer ones are lighter, as they lie on top."""
    rng = random.Random(f"spray {seed}")
    image = Image.new("RGBA", (SIZE, SIZE))
    spots = []
    for i in range(clumps):
        # Evenly over the disc, with a turn that never repeats.
        away = math.sqrt((i + 0.5) / clumps) * reach
        angle = i * 2.39996 + rng.uniform(-0.35, 0.35)
        spots.append((16 + math.cos(angle) * away, 16 + math.sin(angle) * away * squash, angle, away))

    for x, y, angle, away in spots:
        light = int(185 + 70 * min(1.0, away / reach) + rng.uniform(-12, 12))
        for along, across in tuft:
            px = round(x + math.cos(angle) * along - math.sin(angle) * across - 0.5)
            py = round(y + math.sin(angle) * along + math.cos(angle) * across - 0.5)
            if 0 <= px < SIZE and 0 <= py < SIZE and rng.random() < 0.93:
                shade = max(0, min(255, light + (12 if along > 0 else 0)))
                image.putpixel((px, py), (shade, shade, shade, 255))
    return image


BROAD = [(along, across) for along in (-1, 0, 1, 2) for across in (-1, 0, 1) if not (along == 2 and across != 0)]
NEEDLE = [(-2, 0), (-1, 0), (0, 0), (1, 0), (2, 0), (3, 0), (0, 1), (-1, -1)]


def frond():
    """The leaf of a palm from its root, at the bottom, to its tip: a rib with leaflets that point outwards. Each half hangs down on its side."""
    rng = random.Random("frond")
    rib = palette("6b7a2c 8d9a45 a9b25a")
    leaf = palette("4f6420 64792a 7c8f36 97a748 b3bd62")
    width, length = 32, 64
    image = Image.new("RGBA", (width, length))
    for root in range(6, 63, 2):
        # Short at the root, longest in the first half, and gone at the tip.
        along = root / length
        reach = 15.5 * min(1.0, along * 5.0) * min(1.0, (1.04 - along) * 1.9)
        for side in (-1, 1):
            size = max(2, reach * rng.uniform(0.8, 1.0))
            shade = rng.choice((1, 2, 2, 3))
            for step in range(int(size)):
                x = 15.5 + side * (step + 1)
                y = length - 1 - root - step * 0.62 - rng.random() * 0.4
                if 0 <= x < width and 0 <= y < length:
                    tone = shade + (step > size * 0.6) - (step < 2)
                    image.putpixel((int(x), int(y)), leaf[max(0, min(4, tone))])
                    if step < size * 0.55 and y + 1 < length:
                        image.putpixel((int(x), int(y) + 1), leaf[max(0, tone - 1)])
    for y in range(3, length):
        image.putpixel((15, y), rib[1])
        image.putpixel((16, y), rib[0 if y > 20 else 2])
    return image


def twigs(name):
    """A bough that comes in from the block it grows on, at the bottom, passes through the middle and splits into fine twigs."""
    colors = BARE[name]
    rng = random.Random(f"twigs {name}")
    image = Image.new("RGBA", (SIZE, SIZE))

    def dot(x, y, shade):
        if 0 <= round(x) < SIZE and 0 <= round(y) < SIZE:
            image.putpixel((round(x), round(y)), colors[min(3, shade)])

    def twig(x, y, angle, length, shade):
        side = rng.choice((-1, 1))
        for step in range(int(length)):
            dot(x, y, shade)
            x += math.sin(angle)
            y -= math.cos(angle)
            angle += rng.uniform(-0.1, 0.1) - angle * 0.02
            if shade < 2 and step > 1 and step % 4 == 0:
                twig(x, y, angle + side * rng.uniform(0.5, 0.8), length * rng.uniform(0.35, 0.5), shade + 1)
                side = -side

    for y in range(16, SIZE):
        dot(16, y, 0)
    twig(16, 15, 0.05, 12, 0)
    for y, angle, length in ((23, -0.75, 13), (19, 0.7, 14)):
        twig(16, y, angle, length, 1)
    return image


if __name__ == "__main__":
    save(spray("leaves", 46, 12.8, BROAD), "leaf_spray/leaves")
    save(spray("airy", 25, 13.2, BROAD), "leaf_spray/airy")
    save(frond(), "block/palm_frond")
    save(spray("needles", 60, 12.0, NEEDLE), "leaf_spray/needles")
    save(spray("snow", 40, 10.5, BROAD), "leaf_spray/snow")
    for name in BARE:
        save(twigs(name), f"block/twigs_{name}")
