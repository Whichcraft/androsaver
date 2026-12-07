"""Tunnel — a first-person ride through a curving neon tube.

Everything lives at a fixed position along the tube's world path: rings sit
every SPACING units, the longitudinal lines twist with the ring index, colour
bands are painted onto ring indices and shards hang at fixed path positions.
Only the camera moves, and it only ever moves forward, so the whole tube
streams towards the viewer and cannot read as running backwards. Audio
changes the ride speed (smoothed, never below the base speed) and the light,
never the tube's size.

  Bass  → ride speed and glow
  Mid   → ride speed and colour drift
  Treble→ shard and gate sparkle
  Beat  → a short speed surge and a pulse of light that rushes towards the
          viewer
"""
import math

import numpy as np
import pygame

from .base import Effect
from .utils import _hsl_batch, hsl


class Tunnel(Effect):
    TIME_BASED = True
    TRAIL_ALPHA = 255     # fully repainted; trails would smear the motion cue

    SPACING = 0.5         # world units between rings
    Z_NEAR = 0.35
    Z_FAR = 14.0
    TUBE_R = 1.0
    N_SIDES = 16
    TWIST = 0.07          # side-line twist per ring, fixed in the world
    GATE_EVERY = 6        # every sixth ring is a brighter gate with a star
    HUE_PER_RING = 0.026
    BASE_SPEED = 1.5      # world units per second
    MAX_SPEED = 3.6
    PULSE_SPEED = 9.0     # extra closing speed of a beat pulse
    MAX_PULSES = 3
    MAX_SHARDS = 24
    SHARD_EVERY = 1.4     # world units between shard spawn chances

    def __init__(self, **kwargs):
        super().__init__(**kwargs)
        self.time = 0.0            # distance travelled along the path
        self.hue = 0.0
        self._speed = self.BASE_SPEED
        self._surge = 0.0
        self._beat_prev = 0.0
        self._pulses = []          # depth of each light pulse ahead of the camera
        self._shards = []          # [s, angle, radius, size, spin, hue]
        self._next_shard = self.Z_FAR * 0.5

    # ── World ───────────────────────────────────────────────────────────────

    @staticmethod
    def _path(s):
        """Tube centreline offset at path distance *s* (pure function of s)."""
        s = np.asarray(s, dtype=float)
        return (1.3*np.sin(s*0.17) + 0.6*np.sin(s*0.071 + 1.0),
                0.9*np.cos(s*0.13) + 0.4*np.sin(s*0.053))

    @staticmethod
    def _slope(s):
        return (1.3*0.17*math.cos(s*0.17) + 0.6*0.071*math.cos(s*0.071 + 1.0),
                -0.9*0.13*math.sin(s*0.13) + 0.4*0.053*math.cos(s*0.053))

    def _view(self, s, W, H):
        """Project path positions *s* to screen centres and pixels-per-unit."""
        z = np.asarray(s, dtype=float) - self.time
        px, py = self._path(s)
        cx, cy = self._path(self.time)
        dx, dy = self._slope(self.time)
        # The camera looks along the tube's tangent, so straight sections
        # recede to the centre and bends swing away in the distance.
        rx = px - cx - z*dx
        ry = py - cy - z*dy
        fov = min(W, H) * 0.75
        scale = fov / np.maximum(z, 0.01)
        return W*0.5 + rx*scale, H*0.5 + ry*scale, scale, z

    def _fog(self, z):
        far = np.clip((self.Z_FAR - z) / (self.Z_FAR*0.4), 0.0, 1.0)
        near = np.clip((z - self.Z_NEAR) / 0.5, 0.0, 1.0)
        return far*far*near

    # ── Frame ───────────────────────────────────────────────────────────────

    def _advance(self, beat, step):
        motion, light = self._audio_response(beat)
        bass, mid, high = motion
        motion_scale, accent = self._profile_response()
        if beat > 0.6 and self._beat_prev <= 0.6:
            self._surge = 1.0
            if len(self._pulses) < self.MAX_PULSES:
                self._pulses.append(self.Z_FAR)
        self._beat_prev = beat
        self._surge *= 0.94 ** step
        target = self.BASE_SPEED * (1.0 + (bass*0.7 + mid*0.35 + self._surge*0.35) * motion_scale)
        self._speed = self._smooth(self._speed, min(self.MAX_SPEED, target), 0.04)
        ds = max(0.0, self._speed) * step / 60.0
        self.time += ds
        self.hue = (self.hue + (0.0008 + mid*0.0012) * step) % 1.0
        closing = ds + self.PULSE_SPEED * step / 60.0
        self._pulses = [z - closing for z in self._pulses if z - closing > self.Z_NEAR]
        return high, float(light[0]) * accent, float(light[2]) * accent

    def _spawn_shards(self, high):
        while self._next_shard < self.time + self.Z_FAR:
            s = self._next_shard
            self._next_shard += self.SHARD_EVERY
            if len(self._shards) >= self.MAX_SHARDS or self.rng.random() > 0.55 + high*0.3:
                continue
            self._shards.append([
                s, float(self.rng.uniform(0, math.tau)),
                float(self.rng.uniform(0.25, 0.7)) * self.TUBE_R,
                float(self.rng.uniform(0.08, 0.16)),
                float(self.rng.uniform(0.6, 1.4)),
                float(self.rng.uniform(0, 0.5)),
            ])
        self._shards = [sh for sh in self._shards if sh[0] - self.time > self.Z_NEAR]

    def _draw(self, surf, waveform, fft, beat, tick):
        W, H = surf.get_size()
        step = self._frame_step()
        high, flash, sparkle = self._advance(beat, step)
        self._spawn_shards(high)
        surf.fill((0, 0, 0))

        first = math.floor((self.time + self.Z_NEAR) / self.SPACING) + 1
        last = math.floor((self.time + self.Z_FAR) / self.SPACING)
        if last <= first:
            return
        k = np.arange(first, last + 1)
        sx, sy, scale, z = self._view(k * self.SPACING, W, H)
        radius = self.TUBE_R * scale
        fog = self._fog(z)
        gate = (k % self.GATE_EVERY) == 0
        pulse = np.zeros_like(z)
        for zp in self._pulses:
            pulse += np.exp(-((z - zp) / 0.9) ** 2)
        light = fog * (0.16 + 0.34*(1.0 - z/self.Z_FAR) + 0.12*gate + 0.18*flash)
        light = np.minimum(0.72, light + fog*np.minimum(pulse, 1.0)*0.35)
        hue = self.hue + k*self.HUE_PER_RING
        ring_rgb = _hsl_batch(hue, l=light)
        line_rgb = _hsl_batch(hue + 0.08, l=light*0.55)

        angles = np.arange(self.N_SIDES) * (math.tau / self.N_SIDES)
        theta = angles[None, :] + (k * self.TWIST)[:, None]
        px = sx[:, None] + np.cos(theta) * radius[:, None]
        py = sy[:, None] + np.sin(theta) * radius[:, None]
        reach = math.hypot(W, H)

        # Far to near, so nearer rings paint over the distance.
        for i in range(len(k) - 1, -1, -1):
            if fog[i] <= 0.0 or radius[i] > reach * 3:
                continue
            centre = (int(sx[i]), int(sy[i]))
            r = int(radius[i])
            width = 1 + int(gate[i]) + int(2*radius[i] > min(W, H))
            if i + 1 < len(k):
                colour = tuple(int(c) for c in line_rgb[i])
                for j in range(self.N_SIDES):
                    pygame.draw.line(surf, colour, (px[i, j], py[i, j]),
                                     (px[i+1, j], py[i+1, j]), 1)
            if r >= 1:
                if gate[i]:
                    glow = tuple(int(c) for c in _hsl_batch(hue[i], l=light[i]*0.35))
                    pygame.draw.circle(surf, glow, centre, r + 3, width + 3)
                pygame.draw.circle(surf, tuple(int(c) for c in ring_rgb[i]), centre, r, width)
            # Stars ride with their gate all the way to the front and only
            # fade in the last stretch before the camera passes through them.
            star_fade = min(1.0, max(0.0, (z[i] - 0.5) / 0.9))
            if gate[i] and r >= 4 and star_fade > 0.0:
                self._draw_star(surf, k[i], centre, r, hue[i], light[i]*star_fade, sparkle*star_fade)

        self._draw_shards(surf, W, H, sparkle)

    def _draw_star(self, surf, index, centre, r, hue, light, sparkle):
        n = 3 + int(index // self.GATE_EVERY) % 4
        spin = index * 0.6 + self.time * 0.25     # one direction for every gate
        star_r = r * 0.22
        points = [(centre[0] + math.cos(spin + v*math.tau/n) * star_r,
                   centre[1] + math.sin(spin + v*math.tau/n) * star_r) for v in range(n)]
        pygame.draw.polygon(surf, hsl(hue + 0.5, l=min(0.85, light*1.2 + sparkle*0.15)),
                            points, 1 + int(r > 120))

    def _draw_shards(self, surf, W, H, sparkle):
        if not self._shards:
            return
        shards = sorted(self._shards, key=lambda sh: -sh[0])
        s = np.array([sh[0] for sh in shards])
        sx, sy, scale, z = self._view(s, W, H)
        fog = self._fog(z)
        for (_, angle, radial, size, spin, hue), x, y, sc, depth, f in zip(shards, sx, sy, scale, z, fog):
            if f <= 0.0:
                continue
            ox, oy = math.cos(angle) * radial * sc, math.sin(angle) * radial * sc
            r = max(2.0, size * sc)
            rot = angle + self.time * spin
            points = [(x + ox + math.cos(rot + v*math.tau/3) * r,
                       y + oy + math.sin(rot + v*math.tau/3) * r) for v in range(3)]
            near = 1.0 - depth / self.Z_FAR
            h = self.hue + hue + (self.time + depth) * self.HUE_PER_RING + 0.5
            light = f * (0.3 + 0.4*near + 0.2*sparkle)
            pygame.draw.polygon(surf, hsl(h, l=light*0.3), points, max(1, int(r // 8)) + 3)
            pygame.draw.polygon(surf, hsl(h, l=min(0.8, light)), points, max(1, int(r // 8)))
