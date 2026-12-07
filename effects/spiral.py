import math

import numpy as np
import pygame

from .utils import _hsl_batch, padded


from .base import Effect

class Spiral(Effect):
    """Neon helix vortex — 6 arms fly toward the viewer with audio-reactive radius
    breathing, two-pass neon glow on arm lines, and cross-ring connections between
    arms at regular depth intervals.  Beat spring explodes the whole structure
    outward and snaps the hue palette."""

    # Shorter trails than the default 48: the arms stay crisp instead of
    # smearing into each other.
    TRAIL_ALPHA = 72

    N_ARMS    = 6
    # Dense enough that one frame's travel stays under a point spacing, so the
    # arms stream smoothly instead of strobing.
    N_PTS     = 160
    Z_FAR     = 10.0
    Z_NEAR    = 0.12
    RADIUS    = 1.0
    SPIN      = 1.6
    N_SYM     = 3
    RING_STEP = 16  # draw a cross-ring every N depth points

    def __init__(self, **kwargs):
        super().__init__(**kwargs)
        self.hue   = 0.0
        self.time  = 0.0
        self.scale = 1.0
        self.svel  = 0.0
        self._speed = 0.03
        spacing    = (self.Z_FAR - self.Z_NEAR) / self.N_PTS
        depth      = self.Z_NEAR + np.arange(self.N_PTS) * spacing
        # Point depth and path position, one row per arm.
        self._z    = np.tile(depth, (self.N_ARMS, 1))
        self._pt   = self._z.copy()

    @staticmethod
    def _path(t):
        return (np.sin(t * 0.18) * 0.25, np.cos(t * 0.13) * 0.20)

    def _draw(self, surf, waveform, fft, beat, tick):
        fft = padded(fft, 6)
        self.hue  += 0.007 + beat * 0.04
        bass       = float(np.mean(fft[:6]))
        step       = self._frame_step()
        # Smoothed, frame-rate independent travel: per-frame steps used to jump
        # several point spacings on a beat, which read as a low frame rate.
        spacing    = (self.Z_FAR - self.Z_NEAR) / self.N_PTS
        target     = min(0.03 + bass * 0.03 + min(beat, 1.5) * 0.03, spacing * 0.95)
        self._speed += (target - self._speed) * (1 - 0.8 ** step)
        dt         = self._speed * step
        self.time += dt

        self.svel += beat * 0.48
        self.svel += (1.0 - self.scale) * 0.25
        self.svel *= 0.81
        self.scale = max(0.4, self.scale + self.svel)

        self._z -= dt
        recycle = self._z < self.Z_NEAR
        self._z[recycle] += self.Z_FAR
        self._pt[recycle] = self.time + self._z[recycle]
        # Far to near within each arm.
        order = np.argsort(-self._z, axis=1)
        z  = np.take_along_axis(self._z, order, axis=1)
        pt = np.take_along_axis(self._pt, order, axis=1)

        W, H = self.frame.width, self.frame.height
        cx0, cy0 = W // 2, H // 2
        fov = min(W, H) * 0.72
        arm = np.arange(self.N_ARMS)[:, None]
        near_t = np.maximum(0.0, 1.0 - z / self.Z_FAR)
        band   = np.minimum((near_t * len(fft) * 0.55).astype(int), len(fft) - 1)
        r_mod  = np.asarray(fft, dtype=float)[band] * 1.5
        angle  = pt * self.SPIN + arm / self.N_ARMS * math.tau
        pcx, pcy = self._path(pt)
        r      = (self.RADIUS + r_mod) * self.scale
        sc     = fov / np.maximum(z, 0.01)
        dx     = (pcx + r * np.cos(angle)) * sc
        dy     = (pcy + r * np.sin(angle)) * sc
        hue    = (self.hue + arm / self.N_ARMS * 0.5 + near_t * 1.3) % 1.0
        bright = near_t ** 1.15

        halo = _hsl_batch(hue, l=bright * 0.20).tolist()
        core = _hsl_batch(hue, l=np.minimum(bright * 0.90 + 0.08, 0.95)).tolist()
        ring = np.s_[:, ::self.RING_STEP]
        ring_halo = _hsl_batch(hue[ring], l=bright[ring] * 0.35).tolist()
        ring_core = _hsl_batch(hue[ring], l=np.minimum(bright[ring] * 0.85 + 0.10, 0.92)).tolist()
        r_dot  = np.clip((sc * 0.008).astype(int), 1, 3).tolist()
        ring_dot = np.clip((sc[ring] * 0.006).astype(int), 1, 4).tolist()
        flash  = (near_t > 0.80) & (beat > 0.35)
        flash_colour = _hsl_batch(hue, l=0.96).tolist()

        circle = pygame.draw.circle
        for sym in range(self.N_SYM):
            ang    = sym / self.N_SYM * math.tau
            ca, sa = math.cos(ang), math.sin(ang)
            xs = (cx0 + dx * ca - dy * sa).astype(int).tolist()
            ys = (cy0 + dx * sa + dy * ca).astype(int).tolist()
            for a in range(self.N_ARMS):
                xa, ya, ha, ca_, ra, fa, fc = xs[a], ys[a], halo[a], core[a], r_dot[a], flash[a], flash_colour[a]
                for j in range(len(xa)):
                    pos = (xa[j], ya[j])
                    circle(surf, ha[j], pos, ra[j] * 2)
                    circle(surf, ca_[j], pos, ra[j])
                    if fa[j]:
                        circle(surf, fc[j], pos, max(2, int(ra[j] * (1.6 + beat * 0.5))))
            # The cross-ring points read as distinct bubbles.
            for a in range(self.N_ARMS):
                for i, j in enumerate(range(0, self.N_PTS, self.RING_STEP)):
                    pos = (xs[a][j], ys[a][j])
                    circle(surf, ring_halo[a][i], pos, ring_dot[a][i] * 3)
                    circle(surf, ring_core[a][i], pos, ring_dot[a][i] + 2)
