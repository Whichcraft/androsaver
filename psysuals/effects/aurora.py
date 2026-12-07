"""Aurora — Northern Lights curtains.

Five translucent sinusoidal ribbons undulate horizontally across the screen.
Each ribbon is built from two to three harmonics at different wavelengths and
drift speeds.

  Bass   → amplitude (curtains billow and swell)
  Treble → shimmer speed (phase velocity of all harmonics)
  Mid    → slow drift of ribbon thickness (heavily smoothed)
  Time   → each ribbon breathes within ±30 % of its nominal thickness
  Beat   → bloom flash + hue shift
"""
import math

import numpy as np
import pygame

from .utils import hsl
from .base import Effect

try:
    import pygame as _pg
    HAS_PYGAME = True
except ImportError:
    HAS_PYGAME = False

_STEP = 5   # pixels between polygon vertices (lower → smoother, slower)


class Aurora(Effect):
    TRAIL_ALPHA = 14
    # Nominal ribbon thickness as a fraction of the height. Each ribbon
    # breathes within 1 +/- THICKNESS_SWING of it, driven by a slow per-ribbon
    # LFO plus heavily smoothed mids, so the width never jitters per frame.
    BAND_THICKNESS = 0.10
    THICKNESS_SWING = 0.30
    THICKNESS_PERIOD = 9.0      # seconds per LFO cycle
    THICKNESS_MID_RATE = 0.008  # per 60 Hz frame (~2 s time constant)

    # (y_fraction, hue_offset, [(k_multiplier, speed_rad_per_frame, amp_weight)])
    # k_mult is relative to tau/W (one full wave = k_mult 1.0)
    _DEFS = [
        (0.20, 0.00, [(1.0, +0.50, 1.00), (2.3, -0.85, 0.55), (5.1, +0.30, 0.25)]),
        (0.35, 0.18, [(0.8, -0.42, 1.00), (1.9, +0.72, 0.55), (4.3, -0.28, 0.25)]),
        (0.50, 0.36, [(1.2, +0.58, 1.00), (2.7, -0.60, 0.55), (3.8, +0.38, 0.25)]),
        (0.65, 0.55, [(0.9, -0.48, 1.00), (2.1, +0.65, 0.55), (4.7, -0.33, 0.25)]),
        (0.80, 0.74, [(1.1, +0.45, 1.00), (2.5, -0.78, 0.55), (3.5, +0.35, 0.25)]),
    ]

    def __init__(self, **kwargs):
        super().__init__(**kwargs)
        W = self.frame.width
        self._hue       = 0.42          # start in cyan-green range
        self._bloom     = 0.0
        self._beat_prev = 0.0
        self._tmp       = pygame.Surface((W, self.frame.height))
        self._xs        = self._samples(W)
        self._thick_phase = 0.0
        self._thick_mid   = 0.0
        self._thickness   = [self.frame.height * self.BAND_THICKNESS] * len(self._DEFS)

        k_unit = math.tau / W
        self._phases: list[list[float]] = []
        self._ks:     list[list[float]] = []
        for _, _, harms in self._DEFS:
            self._phases.append([0.0] * len(harms))
            self._ks.append([k_unit * km for km, *_ in harms])

    @staticmethod
    def _samples(W):
        """Ribbon sample positions; at least two, so polygons stay valid."""
        xs = np.arange(0, W, _STEP, dtype=np.float32)
        return xs if len(xs) >= 2 else np.array([0.0, max(1.0, W - 1.0)], dtype=np.float32)

    def _draw(self, surf, waveform, fft, beat, tick):
        W, H = surf.get_size()
        if self._tmp.get_size() != (W, H):
            self._tmp = pygame.Surface((W, H))
            self._xs = self._samples(W)
            self._ks = [[math.tau / W * km for km, *_ in harms] for _, _, harms in self._DEFS]
        bass   = float(np.mean(fft[:6])) if len(fft) else 0.0
        mid    = float(np.mean(fft[6:30])) if len(fft) > 6 else 0.0
        treble = self.frame.treble

        self._hue = (self._hue + 0.003 + mid * 0.002) % 1.0

        # Beat: bloom flash + slight hue nudge
        if beat > 0.8 and self._beat_prev <= 0.8:
            self._bloom = 1.0
            self._hue   = (self._hue + 0.10) % 1.0
        self._beat_prev = beat
        self._bloom     = max(0.0, self._bloom - 0.03)

        spd = 1.0 + treble * 4.0 + beat * 1.5
        amp = H * (0.04 + bass * 0.12 + self._bloom * 0.07)
        # Slow thickness modulation: LFO at 0.6 of the swing, smoothed mids
        # at 0.4, clamped to the +/-30 % band.
        step = self._frame_step()
        self._thick_phase = (self._thick_phase
                             + math.tau * step / (60.0 * self.THICKNESS_PERIOD)) % math.tau
        self._thick_mid = self._smooth(self._thick_mid, min(1.0, max(0.0, mid)),
                                       self.THICKNESS_MID_RATE)
        swing = self.THICKNESS_SWING
        for ri in range(len(self._DEFS)):
            mod = (0.6 * math.sin(self._thick_phase + ri * 1.7)
                   + 0.4 * (2.0 * self._thick_mid - 1.0))
            self._thickness[ri] = H * self.BAND_THICKNESS * (
                1.0 + swing * max(-1.0, min(1.0, mod)))

        xs = self._xs
        self._tmp.fill((0, 0, 0))


        for ri, (y_frac, h_off, harms) in enumerate(self._DEFS):
            phases = self._phases[ri]
            ks     = self._ks[ri]
            hue    = (self._hue + h_off) % 1.0
            rh     = self._thickness[ri]

            # Sum harmonics → displacement curve
            wave  = np.zeros(len(xs), dtype=np.float32)
            tot_w = 0.0
            for j, (_, spd_j, aw) in enumerate(harms):
                phases[j] = (phases[j] + spd_j * spd * 0.016) % math.tau
                wave  += np.sin(xs * ks[j] + phases[j]).astype(np.float32) * aw
                tot_w += aw
            wave = wave / tot_w * amp

            cy  = y_frac * H
            y_t = cy + wave
            y_b = cy + wave + rh

            xs_i = xs.astype(np.int32)
            yt_i = np.clip(y_t, -H * 0.6, H * 1.6).astype(np.int32)
            yb_i = np.clip(y_b, -H * 0.6, H * 1.6).astype(np.int32)

            top = np.column_stack([xs_i, yt_i])                      # (N,2)
            bot = np.column_stack([xs_i[::-1], yb_i[::-1]])          # (N,2) reversed
            poly = np.vstack([top, bot])

            # Wider glow polygon (padded outward on both sides)
            pad = max(2, int(rh * 0.5))
            glow_poly = np.vstack([
                np.column_stack([xs_i,       yt_i - pad]),
                np.column_stack([xs_i[::-1], yb_i[::-1] + pad]),
            ])

            # Pure saturated hue for scaling
            r, g, b = hsl(hue, s=1.0, l=0.5)

            # Outer glow: ~10-18% intensity
            gi = 0.10 + self._bloom * 0.08
            pygame.draw.polygon(self._tmp,
                                (int(r * gi), int(g * gi), int(b * gi)),
                                glow_poly)

            # Core ribbon: 28-55% intensity
            ci = 0.28 + self._bloom * 0.22 + bass * 0.08
            pygame.draw.polygon(self._tmp,
                                (int(r * ci), int(g * ci), int(b * ci)),
                                poly)

        # Blit all ribbons to screen additively (overlapping ribbons bloom together)
        surf.blit(self._tmp, (0, 0), special_flags=pygame.BLEND_ADD)
