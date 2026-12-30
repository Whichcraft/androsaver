"""Magnetar — a source/sink pair of magnetars on a dark sky.

Two compact magnetars orbit slowly around the frame centre.  The warm one is
a source: it spews particles outward.  The particles ride the field lines of
the source/sink pair and are swallowed by the cool, ringed one (the sink),
after which they are re-emitted from the source.  Particles that leave the
frame are re-emitted as well, so the particle count stays fixed.  The
background stays black: only the two bodies and the particle streams glow.

  Bass   → emission speed and orbit speed (smoothed, moderate)
  Beat   → both magnetars pulsate: they swell and flare, then settle
  Treble → slight particle lightness lift, a fine shimmer on the bodies
"""
import math

import numpy as np
import pygame
import pygame.surfarray as surfarray

from .base import Effect
from .utils import _hsl_batch

# The background used to carry drifting field-line bands.  It is black now;
# the constant stays for callers that check the backdrop does not pulse.
_BAND_DRIFT = 0.0


class Magnetar(Effect):
    TRAIL_ALPHA = 0
    RES_DIV     = 2
    _FADE_ALPHA = 40
    _SEP     = 0.42    # magnetar distance from the centre, in half-heights
    _SINK_R  = 0.05    # particles closer than this to the sink are absorbed
    _EMIT_R  = 0.05    # particles are re-emitted on a ring this far from the source
    _RESEED  = 0.0015  # share of particles re-emitted per frame regardless
    _SOFT    = 0.004   # field softening, in half-heights squared
    _BODY_R  = 0.16    # body sprite radius, in half-heights of the output
    _PULSE_GROW = 0.55  # extra body size at a full pulse (share of the rest size)
    _PULSE_MAX  = 1.0   # the pulse is clipped here, so bodies stay bounded

    def __init__(self, **kwargs):
        super().__init__(**kwargs)
        self._rng = self.rng
        self._rot  = 0.0
        self._bass = 0.0
        self._pulse = 0.0        # fast body pulse, follows the beat
        self._pulse_prev = 0.0   # beat level of the previous frame
        self._shimmer = 0.0      # treble flicker on the bodies
        self._trail = pygame.Surface((1, 1))
        self._scaled = pygame.Surface((1, 1))
        self._fade = pygame.Surface((1, 1), pygame.SRCALPHA)
        self._sprite_size = None
        self._src_sprite = self._sink_sprite = None
        self._contour = np.zeros((1, 1), dtype=np.float32)
        self._reset_particles()

    def _reset_particles(self):
        W, H, RD = self._render_size()
        area = W * H
        self._n = max(6000, min(40000, int(10000 * area / (960 * 540))))
        self._px = self._rng.uniform(0, W, self._n).astype(np.float32)
        self._py = self._rng.uniform(0, H, self._n).astype(np.float32)
        self._trail = pygame.Surface((W, H))
        self._trail.fill((0, 0, 0))
        self._fade = pygame.Surface((W, H), pygame.SRCALPHA)
        self._fade.fill((0, 0, 0, self._FADE_ALPHA))
        self._scaled = pygame.Surface((self.frame.width, self.frame.height))

    # ── Bodies ───────────────────────────────────────────────────────────────

    def _build_sprites(self, size):
        """Pre-render the two bodies; their glow reaches zero at the sprite edge."""
        radius = max(4, int(min(size) * 0.5 * self._BODY_R))
        span = np.arange(-radius, radius + 1, dtype=np.float32) / radius
        gx, gy = np.meshgrid(span, span, indexing="ij")
        d = np.sqrt(gx * gx + gy * gy)
        taper = np.clip(1.0 - d, 0.0, 1.0) ** 1.5

        # Source: white-hot core with a tight orange corona.
        core = np.exp(-(d / 0.16) ** 2)
        halo = 0.40 * np.exp(-(d / 0.40) ** 2)
        src = (core[..., None] * np.array([255, 240, 220], np.float32)
               + halo[..., None] * np.array([255, 130, 40], np.float32))
        src *= taper[..., None]

        # Sink: bright blue accretion ring around a dark centre.
        ring = np.exp(-((d - 0.24) / 0.07) ** 2)
        hole = np.clip((d - 0.08) / 0.14, 0.0, 1.0)
        glow = 0.30 * np.exp(-(d / 0.45) ** 2) * hole
        sink = (ring[..., None] * np.array([150, 190, 255], np.float32)
                + glow[..., None] * np.array([70, 80, 255], np.float32))
        sink *= taper[..., None]

        self._contour = np.clip(np.maximum(core + halo, ring + glow) * taper,
                                0.0, 1.0).astype(np.float32)
        self._src_sprite = surfarray.make_surface(np.clip(src, 0, 255).astype(np.uint8))
        self._sink_sprite = surfarray.make_surface(np.clip(sink, 0, 255).astype(np.uint8))
        self._sprite_size = size

    def _poles(self, width, height, mx, my):
        """Return source and sink centres for a frame of the given size."""
        half = min(width, height) * 0.5
        ox, oy = mx * self._SEP * half, my * self._SEP * half
        cx, cy = width / 2.0, height / 2.0
        return (cx - ox, cy - oy), (cx + ox, cy + oy)

    def _body_scale(self, sink=False):
        """Current size of a body relative to its rest size.

        The sink answers half a beat-pulse later and a little weaker, so the
        pair reads as one pulse travelling from the source to the sink.
        """
        pulse = self._pulse_prev if sink else self._pulse
        return 1.0 + self._PULSE_GROW * pulse * (0.8 if sink else 1.0) + 0.05 * self._shimmer

    def _draw_contours(self, surf, mx, my, bass, high):
        """Draw the two magnetar bodies onto an otherwise untouched surface."""
        size = surf.get_size()
        if self._sprite_size != size:
            self._build_sprites(size)
        poles = self._poles(size[0], size[1], mx, my)
        for sprite, (x, y), sink in ((self._src_sprite, poles[0], False),
                                     (self._sink_sprite, poles[1], True)):
            scale = self._body_scale(sink)
            side = max(3, int(round(sprite.get_width() * scale)))
            body = pygame.transform.smoothscale(sprite, (side, side)) if side != sprite.get_width() else sprite
            pos = (int(x) - side // 2, int(y) - side // 2)
            surf.blit(body, pos, special_flags=pygame.BLEND_RGB_ADD)
            # A pulse also flares: a second, additive pass brightens the body.
            flare = min(1.0, (scale - 1.0) / self._PULSE_GROW)
            if flare > 0.04:
                body = body.copy()
                level = int(200 * flare)
                body.fill((level, level, level), special_flags=pygame.BLEND_RGB_MULT)
                surf.blit(body, pos, special_flags=pygame.BLEND_RGB_ADD)

    # ── Frame ────────────────────────────────────────────────────────────────

    def _draw(self, surf, waveform, fft, beat, tick):
        W, H, RD = self._render_size()
        high = self.frame.treble

        if self._trail.get_width() != W or self._trail.get_height() != H:
            self._reset_particles()
            W = self._trail.get_width()
            H = self._trail.get_height()
        if self._scaled.get_width() != surf.get_width() or self._scaled.get_height() != surf.get_height():
            self._scaled = pygame.Surface(surf.get_size())

        # Smoothed bass so emission speeds up with the music without jitter.
        level = min(1.0, max(0.0, float(beat))) if math.isfinite(beat) else 0.0
        self._bass += (level - self._bass) * 0.06
        bass = self._bass
        # Body pulse: jumps up with the beat and falls back within a few
        # frames, so the two dots visibly throb with the music.
        step = self._frame_step()
        self._pulse_prev += (self._pulse - self._pulse_prev) * (1.0 - 0.70 ** step)
        target = min(self._PULSE_MAX, level)
        rate = 0.55 if target > self._pulse else 0.14
        self._pulse += (target - self._pulse) * (1.0 - (1.0 - rate) ** step)
        treble = min(1.0, max(0.0, float(high))) if math.isfinite(high) else 0.0
        self._shimmer += (treble * (0.5 + 0.5 * math.sin(tick * 0.9)) - self._shimmer) * 0.3
        self._rot = (self._rot + 0.0035 + bass * 0.004) % math.tau
        mx, my = math.cos(self._rot), math.sin(self._rot)

        half = min(W, H) * 0.5
        inv = 1.0 / half
        (sx, sy), (kx, ky) = self._poles(W, H, mx, my)

        # Field of a source/sink pair: lines start at the source, end at the sink.
        dxs = (self._px - sx) * inv
        dys = (self._py - sy) * inv
        dxk = (self._px - kx) * inv
        dyk = (self._py - ky) * inv
        ds2 = dxs * dxs + dys * dys + self._SOFT
        dk2 = dxk * dxk + dyk * dyk + self._SOFT
        ex = dxs / ds2 - dxk / dk2
        ey = dys / ds2 - dyk / dk2
        emag = np.sqrt(ex * ex + ey * ey) + 1e-6
        ds = np.sqrt(ds2)
        dk = np.sqrt(dk2)

        # Particles leave the source fast, cruise, and speed up into the sink.
        spd = (half * 0.0045 * (1.0 + 0.6 * bass)
               * (1.0 + 0.06 / (dk + 0.05)) * (1.0 + 0.03 / (ds + 0.03)))
        self._px += (ex / emag * spd).astype(np.float32)
        self._py += (ey / emag * spd).astype(np.float32)

        # Absorbed, escaped and a small random share are re-emitted.
        ax = self._px - kx
        ay = self._py - ky
        sink_r = self._SINK_R * half
        recycle = (ax * ax + ay * ay) < sink_r * sink_r
        recycle |= (self._px < 0) | (self._px >= W) | (self._py < 0) | (self._py >= H)
        recycle |= self._rng.random(self._n) < self._RESEED
        count = int(recycle.sum())
        if count:
            # Emit mostly towards the sink so the flow reads as one stream.
            spread = self._rng.random(count) + self._rng.random(count) - 1.0
            ang = self._rot + spread * (math.pi * 0.75)
            rad = self._EMIT_R * half * (1.0 + 0.5 * self._rng.random(count))
            self._px[recycle] = sx + np.cos(ang) * rad
            self._py[recycle] = sy + np.sin(ang) * rad
            ds[recycle] = self._EMIT_R
            dk[recycle] = 2.0 * self._SEP

        self._trail.blit(self._fade, (0, 0))

        # Warm near the source, cool near the sink; dimmer far from both.
        prog = ds / (ds + dk)
        h_arr = (0.07 - prog * 0.47) % 1.0
        light = (0.08 + 0.42 * np.exp(-np.minimum(ds, dk) * 2.5)
                 + 0.05 * bass + 0.03 * high
                 # The stream leaving the source flares with the body pulse.
                 + 0.16 * self._pulse * np.exp(-ds * 5.0))
        rgb = _hsl_batch(h_arr, l=light)
        colors = (rgb[:, 0].astype(np.uint32) << 16
                  | rgb[:, 1].astype(np.uint32) << 8
                  | rgb[:, 2].astype(np.uint32))

        ix = np.clip(self._px.astype(np.int32), 0, W - 1)
        iy = np.clip(self._py.astype(np.int32), 0, H - 1)
        pix = surfarray.pixels2d(self._trail)
        try:
            pix[ix, iy] = colors
        finally:
            del pix

        if surf.get_size() != self._trail.get_size():
            pygame.transform.scale(self._trail, surf.get_size(), self._scaled)
            surf.blit(self._scaled, (0, 0), special_flags=pygame.BLEND_RGB_MAX)
        else:
            surf.blit(self._trail, (0, 0), special_flags=pygame.BLEND_RGB_MAX)

        self._draw_contours(surf, mx, my, bass, high)
