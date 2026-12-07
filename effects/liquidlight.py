"""Liquid Light — bounded semi-Lagrangian fluorescent dye simulation."""
import math

import numpy as np
import pygame
import pygame.surfarray as surfarray

from .base import Effect


class LiquidLight(Effect):
    TRAIL_ALPHA = 0
    CONTINUOUS_QUALITY = True
    RES_DIV = 4
    MAX_SUBSTEPS = 3
    MAX_VELOCITY = 5.0
    MAX_DENSITY = 1.0
    MAX_VORTICES = 2
    # Peak brightness and dye fade per step. Brightness used to be dye x 1.8,
    # clipped, so large regions sat at full white-hot colour; 0.7 was still
    # too bright. The curve is gentle so only fresh, dense dye gets near it.
    MAX_GLOW = 0.5
    GLOW_CURVE = 2.0
    DYE_DECAY = 0.986
    INJECT_GAIN = 0.18
    INJECT_MAX = 0.5

    def __init__(self, **kwargs):
        super().__init__(**kwargs)
        self._rng = self.rng
        self._W = self._H = 1
        self._x = self._y = None
        self._back_x = self._back_y = None
        self._vx = self._vy = None
        self._published_vx = self._published_vy = None
        self._vx_next = self._vy_next = None
        self._dye = self._dye_next = None
        self._surface = pygame.Surface((1, 1))
        self._scaled = pygame.Surface((1, 1))
        self._hue = 0.0
        self._beat_prev = 0.0
        self._reset_state()

    def _reset_state(self):
        W, H, _ = self._render_size()
        self._W, self._H = W, H
        self._x, self._y = np.meshgrid(
            np.arange(W, dtype=np.float32), np.arange(H, dtype=np.float32))
        self._back_x = np.empty((H, W), dtype=np.int32)
        self._back_y = np.empty((H, W), dtype=np.int32)
        self._back_index = np.empty((H, W), dtype=np.intp)
        self._advect_work = np.empty((H, W), dtype=np.float32)
        self._render_total = np.empty((H, W), dtype=np.float32)
        self._vx = np.zeros((H, W), dtype=np.float32)
        self._vy = np.zeros((H, W), dtype=np.float32)
        self._published_vx = np.zeros_like(self._vx)
        self._published_vy = np.zeros_like(self._vy)
        self._vx_next = np.empty_like(self._vx)
        self._vy_next = np.empty_like(self._vy)
        self._dye = np.zeros((H, W, 3), dtype=np.float32)
        self._dye_next = np.empty_like(self._dye)
        self._surface = pygame.Surface((W, H))
        self._scaled = pygame.Surface((max(1, self.frame.width), max(1, self.frame.height)))
        self._dye[..., 2] = 0.04
        self._hue = 0.0
        self._beat_prev = 0.0

    def _inject_vortex(self, cx, cy, sign, strength, channel):
        radius = max(2.0, min(self._W, self._H) * 0.18)
        dx = self._x - cx
        dy = self._y - cy
        dist2 = dx * dx + dy * dy
        weight = np.exp(-dist2 / max(1.0, radius * radius)).astype(np.float32)
        self._vx += np.clip(-dy * weight * sign * strength / radius, -0.8, 0.8)
        self._vy += np.clip(dx * weight * sign * strength / radius, -0.8, 0.8)
        self._dye[..., channel] = np.clip(
            self._dye[..., channel] + weight * min(self.INJECT_MAX, strength * self.INJECT_GAIN),
            0.0, self.MAX_DENSITY)

    def _advect(self):
        # Gather into existing destinations; advanced indexing made three
        # temporary fields per step, including the three-channel dye field.
        np.multiply(self._vx, .85, out=self._advect_work)
        np.subtract(self._x, self._advect_work, out=self._advect_work)
        np.copyto(self._back_x, self._advect_work, casting='unsafe')
        np.clip(self._back_x, 0, self._W - 1, out=self._back_x)
        np.multiply(self._vy, .85, out=self._advect_work)
        np.subtract(self._y, self._advect_work, out=self._advect_work)
        np.copyto(self._back_y, self._advect_work, casting='unsafe')
        np.clip(self._back_y, 0, self._H - 1, out=self._back_y)
        np.multiply(self._back_y, self._W, out=self._back_index)
        self._back_index += self._back_x
        np.take(self._vx, self._back_index, out=self._vx_next, mode='clip')
        np.take(self._vy, self._back_index, out=self._vy_next, mode='clip')
        np.take(self._dye.reshape(-1, 3), self._back_index, axis=0,
                out=self._dye_next, mode='clip')
        self._vx_next *= .985
        self._vy_next *= .985
        self._dye_next *= self.DYE_DECAY
        self._vx, self._vx_next = self._vx_next, self._vx
        self._vy, self._vy_next = self._vy_next, self._vy
        self._dye, self._dye_next = self._dye_next, self._dye
        np.clip(self._vx, -self.MAX_VELOCITY, self.MAX_VELOCITY, out=self._vx)
        np.clip(self._vy, -self.MAX_VELOCITY, self.MAX_VELOCITY, out=self._vy)
        self._published_vx[:] = self._vx
        self._published_vy[:] = self._vy
        np.clip(self._dye, 0.0, self.MAX_DENSITY, out=self._dye)

    def _render(self, surf):
        dye = np.clip(self._dye, 0.0, self.MAX_DENSITY)
        total = self._render_total
        np.add(dye[..., 0], dye[..., 1], out=total)
        total += dye[..., 2]
        np.clip(total, 0., 1., out=total)
        hue = (self._hue + dye[..., 1] * 0.45 - dye[..., 2] * 0.22) % 1.0
        # Soft tone curve: dense dye approaches MAX_GLOW instead of clipping.
        glow = self.MAX_GLOW * (1.0 - np.exp(-total * self.GLOW_CURVE))
        red = np.clip((np.sin(hue * math.tau) * 127 + 128) * glow, 0, 255)
        green = np.clip((np.sin((hue + 0.333) * math.tau) * 127 + 128) * glow, 0, 255)
        blue = np.clip((np.sin((hue + 0.667) * math.tau) * 127 + 128) * glow, 0, 255)
        colors = np.stack((red, green, blue), axis=-1).astype(np.uint8)
        pixels = surfarray.pixels3d(self._surface)
        try:
            pixels[:] = colors.transpose(1, 0, 2)
        finally:
            del pixels
        if self._surface.get_size() != surf.get_size():
            if self._scaled.get_size() != surf.get_size():
                self._scaled = pygame.Surface(surf.get_size())
            pygame.transform.smoothscale(self._surface, surf.get_size(), self._scaled)
            surf.blit(self._scaled, (0, 0), special_flags=pygame.BLEND_RGB_ADD)
        else:
            surf.blit(self._surface, (0, 0), special_flags=pygame.BLEND_RGB_ADD)

    def _draw(self, surf, waveform, fft, beat, tick):
        W, H, _ = self._render_size()
        if (W, H) != (self._W, self._H):
            old_w, old_h = self._W, self._H
            saved = {name: getattr(self, name) for name in ('_dye', '_vx', '_vy')}
            hue, previous_beat = self._hue, self._beat_prev
            self._reset_state()
            for name, field in saved.items():
                getattr(self, name)[:] = self._resize_field(field, W, H)
            self._hue, self._beat_prev = hue, previous_beat
            self._vx *= W / old_w
            self._vy *= H / old_h
            np.clip(self._vx, -self.MAX_VELOCITY, self.MAX_VELOCITY, out=self._vx)
            np.clip(self._vy, -self.MAX_VELOCITY, self.MAX_VELOCITY, out=self._vy)

        bass = min(max(float(beat), 0.0), 1.5)
        mid = min(max(float(self.frame.mid), 0.0), 4.0)
        high = min(max(float(self.frame.treble), 0.0), 4.0)
        self._hue = (self._hue + 0.001 + mid * 0.001 + high * 0.0007) % 1.0
        cx = self._W * (0.5 + 0.18 * math.sin(tick * 0.008 + mid))
        cy = self._H * (0.5 + 0.18 * math.cos(tick * 0.006 + high))
        self._inject_vortex(cx, cy, 1.0, 0.035 + mid * 0.012, 1)
        if bass > 0.7 and self._beat_prev <= 0.7:
            self._inject_vortex(self._W - cx, self._H - cy, -1.0, 0.8 + bass * 0.35, 0)
        self._beat_prev = bass
        if high > 0.8:
            self._inject_vortex(self._W * 0.5, self._H * 0.5, 1.0, high * 0.04, 2)
        for _ in range(min(self.MAX_SUBSTEPS, 1 + int(high * 0.5))):
            self._advect()
        self._render(surf)

    def get_motion_field(self):
        return self._published_vx, self._published_vy

    def release(self):
        self._surface = None
        self._scaled = None
        self._x = self._y = None
        self._back_x = self._back_y = self._back_index = self._advect_work = None
        self._render_total = None
        self._vx = self._vy = self._vx_next = self._vy_next = None
        self._published_vx = self._published_vy = None
        self._dye = self._dye_next = None
