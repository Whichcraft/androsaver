"""Ten intensity levels per effect.

The app's intensity is a gain on the beat signal (``FrameContext.beat`` and
``gain``). One gain value does not mean the same on every effect: some are
already wild at 1.0, others barely move at 2.0. Each effect therefore has its
own gain range, and the user picks one of ten levels inside it:

  level 1   the calmest setting that still follows the music
  level 5   the effect's tuned default (``Effect.DEFAULT_GAIN``)
  level 10  the strongest setting the effect still handles well

Levels are spaced geometrically, so each step changes the response by a
similar factor. The ranges in ``GAIN_RANGES`` were measured with
``tests/diagnostics/intensity_survey.py``; see that file for the method.

The mid and treble levels handed to the effect are scaled by a gentler
factor (``band_scale``), so effects that hardly use the beat still respond
to the level. At level 5 the factor is exactly 1.
"""
from functools import lru_cache
import math

LEVELS = 10
DEFAULT_LEVEL = 5
# Gain at level 1 and at level 10 for effects without a measured entry.
DEFAULT_RANGE = (0.20, 1.60)
GAIN_LIMITS = (0.0, 2.0)

# name -> (gain at level 1, gain at level 10)
GAIN_RANGES = {
    "Yantra": (0.20, 1.40),
    "Cube": (0.15, 1.40),
    "TriFlux": (0.15, 1.00),
    "Lissajous": (0.30, 2.00),
    "Tunnel": (0.15, 1.40),
    "Corridor": (0.20, 2.00),
    "Nova": (0.30, 1.00),
    "Bubbles": (0.15, 1.40),
    "Plasma": (0.30, 2.00),
    "Branches": (0.30, 2.00),
    "BranchesWeave": (0.15, 1.40),
    "Butterflies": (0.15, 2.00),
    "FlowField": (0.15, 1.00),
    "Fireworks": (0.30, 2.00),
    "Aurora": (0.30, 1.00),
    "Lattice": (0.30, 2.00),
    "Magnetar": (0.15, 1.40),
    "SlimeMold": (0.30, 2.00),
    "Mobius": (0.15, 2.00),
    "Chromatic": (0.30, 1.00),
    "Persistence": (0.30, 2.00),
    "Synapse": (0.30, 1.40),
    "Heartbeat": (0.30, 2.00),
    "Hyperbolic": (0.15, 1.40),
    "LiquidLight": (0.30, 1.00),
    "Cymatica": (0.15, 1.00),
    "Phason": (0.15, 1.40),
    "Tesseract": (0.15, 1.40),
    "Ferrofluid": (0.15, 1.40),
    "ChromaWeave": (0.15, 2.00),
    "Horizon": (0.15, 2.00),
    "Caustics": (0.15, 1.00),
    "Lanterns": (0.20, 2.00),
    "MandalaLoom": (0.15, 2.00),
    "PrismTide": (0.15, 1.40),
    "SpiralWeave": (0.30, 1.40),
    "NovaWeave": (0.15, 2.00),
    "HexLoom": (0.15, 2.00),
    "MoireWeave": (0.15, 2.00),
    "LotusBloom": (0.20, 1.00),
    "Spectrum": (0.15, 2.00),
    "Waterfall": (0.30, 2.00),
}


@lru_cache(maxsize=None)
def _default_gain(name):
    from . import MODES
    for mode_name, cls in MODES:
        if mode_name == name:
            value = getattr(cls, "DEFAULT_GAIN", 0.7)
            if isinstance(value, (int, float)) and not isinstance(value, bool) and value > 0:
                return float(value)
    return 0.7


def gain_range(name):
    """Return ``(lowest, default, highest)`` gain of the named effect."""
    default = _default_gain(name)
    low, high = GAIN_RANGES.get(name, DEFAULT_RANGE)
    return min(low, default), default, max(high, default)


def level_gain(name, level):
    """Gain of *level* (1..10, clamped) for the named effect."""
    level = max(1, min(LEVELS, int(level)))
    low, default, high = gain_range(name)
    if level <= DEFAULT_LEVEL:
        gain = low * (default / low) ** ((level - 1) / (DEFAULT_LEVEL - 1))
    else:
        gain = default * (high / default) ** ((level - DEFAULT_LEVEL) / (LEVELS - DEFAULT_LEVEL))
    return round(gain, 3)


def gain_level(name, gain):
    """Level whose gain is nearest to *gain* (compared as ratios)."""
    try:
        gain = float(gain)
    except (TypeError, ValueError):
        return DEFAULT_LEVEL
    if not math.isfinite(gain) or gain <= 0:
        return 1
    return min(range(1, LEVELS + 1),
               key=lambda level: abs(math.log(level_gain(name, level) / gain)))


def step_gain(name, gain, delta):
    """Gain one or more levels above or below the level nearest to *gain*."""
    return level_gain(name, gain_level(name, gain) + int(delta))


def band_scale(name, gain):
    """Factor for the mid and treble levels at *gain*: 1 at the default."""
    try:
        ratio = float(gain) / _default_gain(name)
    except (TypeError, ValueError):
        return 1.0
    if not math.isfinite(ratio) or ratio <= 0:
        return 0.5
    return max(0.5, min(1.5, math.sqrt(ratio)))
