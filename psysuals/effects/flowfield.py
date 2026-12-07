"""FlowField — 25 000 particles surfing a continuously-evolving noise field.

Particles ride a multi-layered noise field and paint vivid rainbow trails.
Optimized for high particle count and high frame rates using NumPy surfarray vectorisation.
"""
import math
import numpy as np
import pygame
import pygame.surfarray as surfarray
from .base import Effect

_FS = 0.0022
_LAYERS = 2
# Hue lookup resolution. 1024 steps is below one 8-bit colour level per step,
# so the table looks identical to evaluating three sines per particle.
_HUE_STEPS = 1024


def _hue_table():
    hx = np.arange(_HUE_STEPS, dtype=np.float64) / _HUE_STEPS
    r = (np.sin(hx * math.tau) * 127 + 128).astype(np.uint32)
    g = (np.sin((hx + 0.33) * math.tau) * 127 + 128).astype(np.uint32)
    b = (np.sin((hx + 0.66) * math.tau) * 127 + 128).astype(np.uint32)
    return (r << 16) | (g << 8) | b


_HUE_LUT = _hue_table()

class FlowField(Effect):
    TRAIL_ALPHA = 0 # we manage the surface
    _RESEED = 0.003 # share of particles re-seeded per frame
    RES_DIV = 3 # 2 levels faster than default 1
    # Internal trail height on every display (1080p / 3). Particles are one
    # internal pixel, so this keeps their on-screen size and density the
    # same on laptops, 1440p and 4K TVs, and the cost at the 1080p level.
    _INTERNAL_HEIGHT = 360
    # Particles per internal pixel, as at 1080p (25 000 on 640x360).
    _DENSITY = 25000 / (640 * 360)
    _MAX_PARTICLES = 40000

    def __init__(self, **kwargs):
        super().__init__(**kwargs)
        self._rng = self.rng
        W, H, RD = self._render_size()
        self._scaled = pygame.Surface((self.frame.width, self.frame.height))
        # Particle count follows the internal trail area, not the display.
        self._n = int(max(8000, min(self._MAX_PARTICLES, self._DENSITY * W * H)))
        if self.options.low_spec:
            self._n = max(4000, self._n // 2)
        self._allocate_particles(self._n, W, H)
        self._hue = float(self._rng.random())
        self._t = 0.0
        self._boost = 0.0
        # Internal trail is always 24-bit for BLEND_RGB_MULT speed
        self._trail = pygame.Surface((W, H))
        self._trail.fill((0, 0, 0))

    def _allocate_particles(self, count, W, H):
        """Allocate particle state, preserving existing particles when possible."""
        old_px = getattr(self, "_px", None)
        old_py = getattr(self, "_py", None)
        old_n = len(old_px) if old_px is not None else 0
        self._n = int(count)
        self._px = self._rng.uniform(0, W, self._n).astype(np.float32)
        self._py = self._rng.uniform(0, H, self._n).astype(np.float32)
        if old_n:
            keep = min(old_n, self._n)
            self._px[:keep] = old_px[:keep] % W
            self._py[:keep] = old_py[:keep] % H
        # Per-frame work buffers: the update runs in place on these instead
        # of allocating a dozen temporaries per frame.
        self._angles = np.empty(self._n, dtype=np.float32)
        self._tmp = np.empty(self._n, dtype=np.float32)
        self._ix = np.empty(self._n, dtype=np.int32)
        self._iy = np.empty(self._n, dtype=np.int32)

    def adjust_particles(self, delta=2000):
        """Add or remove particles in fixed steps for interactive tuning."""
        minimum = 4000 if self.options.low_spec else 8000
        target = max(minimum, min(self._MAX_PARTICLES, self._n + int(delta)))
        if target != self._n:
            W, H, _ = self._render_size()
            self._allocate_particles(target, W, H)

    def _render_div(self) -> int:
        """Divisor that keeps the internal trail near _INTERNAL_HEIGHT.

        The shared default renders at full resolution on large displays,
        which made FlowField's per-pixel trail work grow with the screen.
        The quality governor can still lower the resolution further.
        """
        short = min(self.frame.width, self.frame.height)
        div = max(self.RES_DIV, round(short / self._INTERNAL_HEIGHT))
        quality_scale = max(0.5, min(1.0, float(self.frame.quality_scale)))
        return max(1, min(8, max(div, int(math.ceil(div / quality_scale)))))

    def _field_angles(self, bass):
        x, y, t = self._px, self._py, self._t
        a, tmp = self._angles, self._tmp
        a[:] = 0.0
        for i in range(_LAYERS):
            f = 1.6 ** i
            np.multiply(x, np.float32(_FS * f), out=tmp)
            tmp += np.float32(t * (0.29 + i * 0.08))
            np.sin(tmp, out=tmp)
            layer = np.multiply(y, np.float32(_FS * f * 0.75))
            layer += np.float32(t * (0.21 - i * 0.06))
            np.cos(layer, out=layer)
            tmp *= layer
            a += tmp
        a *= np.float32(math.pi * (2.2 + bass * 1.8))
        return a

    def _draw(self, surf, waveform, fft, beat, tick):
        W, H, RD = self._render_size()
        if self._trail.get_width() != W or self._trail.get_height() != H:
            old_w,old_h = self._trail.get_size()
            self._trail = pygame.transform.smoothscale(self._trail,(W,H))
            self._px *= W/old_w
            self._py *= H/old_h
        sw, sh = surf.get_size()
        if self._scaled.get_width() != sw or self._scaled.get_height() != sh:
            self._scaled = pygame.Surface((sw, sh))

        bass = beat
        mid  = self.frame.mid
        high = self.frame.treble
        
        self._hue = (self._hue + 0.0013 + bass * 0.002 + high * 0.001) % 1.0
        self._t += 0.007 + mid * 0.010 + high * 0.005

        if beat > 0.55:
            self._t += 0.5 + beat * 0.4
            self._boost = 2.0 + beat * 2.0

        self._boost = max(0.0, self._boost - 0.12)

        angles = self._field_angles(bass)
        spd = 1.8 + bass * 1.6 + mid * 1.2 + self._boost
        
        spd = np.float32(spd)
        tmp = self._tmp
        np.cos(angles, out=tmp); tmp *= spd; self._px += tmp
        np.sin(angles, out=tmp); tmp *= spd; self._py += tmp
        np.mod(self._px, np.float32(W), out=self._px)
        np.mod(self._py, np.float32(H), out=self._py)

        # Treble transient spikes push particles outward from screen center
        if high > 0.45:
            cx, cy = W / 2.0, H / 2.0
            dx = self._px - cx
            dy = self._py - cy
            dist = np.hypot(dx, dy) + 1e-5
            # Push is stronger closer to center and scales with treble intensity
            push = (high * 22.0) * (1.0 - np.minimum(dist / (min(W, H) * 0.5), 1.0))
            self._px = (self._px + (dx / dist) * push) % W
            self._py = (self._py + (dy / dist) * push) % H

        # Particles follow a deterministic field and used to merge onto a few
        # pixels within a minute. Re-seeding a small share every frame keeps
        # them spread; each particle lives about six seconds on average.
        # Draw the count, then the indices, instead of one random number per
        # particle per frame (same expected rate, far less work).
        count = int(self._rng.binomial(self._n, self._RESEED)) if self._RESEED > 0 else 0
        if count:
            reseed = self._rng.integers(0, self._n, count)
            self._px[reseed] = self._rng.uniform(0, W, count)
            self._py[reseed] = self._rng.uniform(0, H, count)

        # Decay trail (RGB mult is fast on 24-bit). Integer multiplication
        # stops a few levels above black; clear that residue.
        self._trail.fill((214, 214, 214), special_flags=pygame.BLEND_RGB_MULT)
        self._trail.fill((2, 2, 2), special_flags=pygame.BLEND_RGB_SUB)

        # Fast color calc
        # Colour from a hue lookup table: hue = base + 0.3 * x / W.
        tmp = self._tmp
        np.multiply(self._px, np.float32(0.30 * _HUE_STEPS / W), out=tmp)
        tmp += np.float32(self._hue * _HUE_STEPS)
        ix, iy = self._ix, self._iy
        ix[:] = tmp
        np.bitwise_and(ix, _HUE_STEPS - 1, out=ix)
        colors = _HUE_LUT[ix]

        ix[:] = self._px
        iy[:] = self._py
        np.clip(ix, 0, W - 1, out=ix)
        np.clip(iy, 0, H - 1, out=iy)
        
        # NumPy vectorized pixel assignment is extremely fast
        pixels = surfarray.pixels2d(self._trail)
        try:
            pixels[ix, iy] = colors
        finally:
            del pixels

        if surf.get_size() != self._trail.get_size():
            if self._scaled.get_size() != surf.get_size():
                self._scaled = pygame.Surface(surf.get_size())
            pygame.transform.scale(self._trail, surf.get_size(), self._scaled)
            surf.blit(self._scaled, (0, 0), special_flags=pygame.BLEND_RGB_MAX)
        else:
            surf.blit(self._trail, (0, 0), special_flags=pygame.BLEND_RGB_MAX)
