#!/usr/bin/env python3
"""Measure how strongly every effect responds to the intensity gain.

Run from the repository root:

    SDL_VIDEODRIVER=dummy python tests/diagnostics/intensity_survey.py

Each effect is rendered (CPU path, 320x180, fixed seed) with the same
synthetic 128 BPM track at several gains, exactly as the app feeds it: the
beat is multiplied by the gain, mid and treble by ``band_scale``. Two numbers
are taken per gain, after a warm-up:

  activity  mean absolute change between consecutive frames (motion, flashes)
  glare     share of pixels whose darkest channel is above 235 (washed out)

From these the script proposes the gain range for ``effects/intensity.py``:

  level 10  the lowest gain that already gives 95% of the activity reached at
            gain 2.0 (more gain adds nothing), lowered further while the
            frame washes out (glare above 4% and twice the default's);
            never below 1.4 times the default gain
  level 1   the highest gain whose activity is at most 60% of the default's,
            or the floor of 0.15 when the effect never gets that calm (or
            only below the floor); never above half the default gain

It prints the table and the proposed ``GAIN_RANGES`` entries. The numbers are
a starting point: check the extremes by eye before changing the table.
"""
import math
import os
import sys
from dataclasses import replace
from multiprocessing import Pool

os.environ.setdefault("SDL_VIDEODRIVER", "dummy")
sys.path.insert(0, os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__)))))

import numpy as np  # noqa: E402
import pygame  # noqa: E402

GAINS = (0.1, 0.15, 0.2, 0.3, 0.45, 0.7, 1.0, 1.4, 2.0)
SIZE = (320, 180)
WARMUP, FRAMES = 90, 150
LOW_FLOOR = 0.15


def music(tick, gain, bands):
    """One frame of a synthetic 128 BPM track at 60 FPS."""
    beat = 1.6 * 0.9 ** (tick % 28) * gain
    t = tick / 60.0
    mid = (0.45 + 0.35 * math.sin(t * 0.9)) * bands
    treble = (0.35 + 0.30 * math.sin(t * 1.7 + 1.0)) * bands
    x = np.linspace(0, 1, 1024, dtype=np.float32)
    wave = (0.5 * np.sin(x * 40 + t * 9) * (0.3 + min(beat, 1.5) * 0.4)
            + 0.2 * np.sin(x * 190 + t * 31) * treble).astype(np.float32)
    fft = np.exp(-np.arange(512) / 60.0) * (0.25 + 0.5 * min(1.6 * 0.9 ** (tick % 28), 1.5))
    fft[40:200] += 0.15 * mid
    fft[200:] += 0.08 * treble
    return wave, fft.astype(np.float32), beat, mid, treble


def measure(name):
    from core.context import EffectOptions, FrameContext
    from effects import MODES
    from effects.intensity import band_scale
    pygame.init()
    pygame.display.set_mode((64, 64))
    cls = dict(MODES)[name]
    width, height = SIZE
    rows = []
    for gain in GAINS:
        frame = FrameContext(width, height, profile="laptop", is_silent=False)
        effect = cls(options=EffectOptions(width, height, seed=3), frame=frame)
        surface = pygame.Surface(SIZE)
        fade = pygame.Surface(SIZE, pygame.SRCALPHA)
        bands = band_scale(name, gain)
        previous, activity, glare = None, [], []
        for tick in range(WARMUP + FRAMES):
            wave, fft, beat, mid, treble = music(tick, gain, bands)
            alpha = getattr(effect, "TRAIL_ALPHA", 48)
            if alpha:
                fade.fill((0, 0, 0, alpha))
                surface.blit(fade, (0, 0))
            else:
                surface.fill((0, 0, 0))
            effect.render(surface, replace(frame, tick=tick, waveform=wave, fft=fft, beat=beat,
                                           mid=mid, treble=treble, gain=gain))
            pixels = pygame.surfarray.array3d(surface).astype(np.int16)
            if tick >= WARMUP:
                activity.append(float(np.abs(pixels - previous).mean()))
                glare.append(float((pixels.min(axis=2) > 235).mean()))
            previous = pixels
        effect.release()
        rows.append((gain, float(np.mean(activity)), float(np.mean(glare))))
    return name, rows


def propose(name, rows, default):
    gains = [g for g, _, _ in rows]
    activity = dict((g, a) for g, a, _ in rows)
    glare = dict((g, w) for g, _, w in rows)

    def at(table, gain):
        return float(np.interp(gain, gains, [table[g] for g in gains]))

    base, base_glare = at(activity, default), at(glare, default)
    top = activity[gains[-1]]
    high = next(g for g in gains if g >= default * 1.4 and (activity[g] >= 0.95 * top or g == gains[-1]))
    while high > default * 1.4 and glare[high] > max(0.04, 2 * base_glare):
        lower = [g for g in gains if g < high]
        if not lower or lower[-1] < default * 1.4:
            break
        high = lower[-1]
    calm = [g for g in gains if g <= default * 0.5 and activity[g] <= 0.6 * base]
    low = max(LOW_FLOOR, calm[-1] if calm else gains[0])
    return low, high


def main():
    from effects import MODES
    from effects.intensity import _default_gain
    names = sys.argv[1:] or [name for name, _ in MODES]
    with Pool(min(6, os.cpu_count() or 1)) as pool:
        results = pool.map(measure, names, chunksize=1)
    print("activity per gain   " + "  ".join(f"{g:5.2f}" for g in GAINS))
    proposals = []
    for name, rows in results:
        low, high = propose(name, rows, _default_gain(name))
        proposals.append((name, low, high))
        print(f"{name:12} act   " + "  ".join(f"{a:5.2f}" for _, a, _ in rows))
        print(f"{'':12} glare " + "  ".join(f"{w:5.3f}" for _, _, w in rows))
    print("\nGAIN_RANGES = {")
    for name, low, high in proposals:
        print(f'    "{name}": ({low:.2f}, {high:.2f}),')
    print("}")


if __name__ == "__main__":
    main()
