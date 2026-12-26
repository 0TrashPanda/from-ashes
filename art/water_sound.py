"""Much falling water is noise: deep and strong, with a softer hiss on top. In one channel, because the game can only place those. Needs numpy and ffmpeg."""
import subprocess
from pathlib import Path

import numpy as np

RATE = 44100
SECONDS = 12
TARGET = Path(__file__).resolve().parent.parent / "src/main/resources/assets/from-ashes/sounds/falling_water.ogg"


def main():
    rng = np.random.default_rng(7)
    count = RATE * SECONDS
    # Made from its waves, all of which fit into the length, so the end runs into the beginning without a click.
    waves = np.fft.rfftfreq(count, 1 / RATE)
    f = np.maximum(waves, 1.0)

    def noise(shape):
        out = np.fft.irfft(shape * np.exp(2j * np.pi * rng.random(len(waves))), count)
        return out / out.std()

    def slow(most):
        return noise((waves > 0) * (waves < most))

    deep = noise(1 / f ** 0.5 / (1 + (50 / f) ** 4) / (1 + (f / 500) ** 2))
    body = noise(1 / f ** 0.5 / (1 + (250 / f) ** 2) / (1 + (f / 2200) ** 2))
    hiss = noise(1 / (1 + (1800 / f) ** 2) / (1 + (f / 6000) ** 3))
    sound = deep * (1 + 0.16 * slow(1.5)) + 0.75 * body * (1 + 0.14 * slow(4)) + 0.16 * hiss * (1 + 0.25 * slow(7))
    sound = np.tanh(sound / sound.std() * 0.11)
    data = (sound * 32767).astype("<i2").tobytes()
    TARGET.parent.mkdir(parents=True, exist_ok=True)
    subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-f", "s16le", "-ar", str(RATE), "-ac", "1", "-i", "-", "-map_metadata", "-1", "-c:a", "libvorbis", "-q:a", "4", str(TARGET)], input=data, check=True)


if __name__ == "__main__":
    main()
