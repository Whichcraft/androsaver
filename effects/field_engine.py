"""Shared engine for analytic fullscreen field effects.

An effect built on this engine is one fragment shader plus a NumPy function
that evaluates the same field on the CPU. With a GL renderer the shader draws
the screen, or a pixel-budgeted framebuffer upscaled to it; without one, the field is sampled on a bounded grid in
parallel row tiles and smoothly scaled to the output. ChromaWeave, Mandala
Loom, Prism Tide, Spiral Weave, Nova Weave, Hex Loom, Moire Weave, Lotus
Bloom and Branches Weave use it.

Subclasses set FRAGMENT_SHADER and CPU_FIELD (a staticmethod taking x, y and
the uniforms and returning uint8 RGB rows) and implement _advance(beat),
which updates the effect's state and returns the shader uniforms.
"""
import math
import os
from concurrent.futures import ThreadPoolExecutor

import numpy as np
import pygame

from .base import Effect
from .gl_field import FullscreenField


# NumPy releases the GIL inside its ufuncs, so row tiles of the CPU fallback
# run in parallel. One pool is shared by every field effect.
_WORKERS = max(1, min(8, (os.cpu_count() or 1) - 1))
_POOL = None


def _pool():
    global _POOL
    if _POOL is None:
        _POOL = ThreadPoolExecutor(max_workers=_WORKERS, thread_name_prefix="field")
    return _POOL


def smoothstep(low, high, value):
    """NumPy twin of GLSL smoothstep()."""
    t = np.clip((value-low)/(high-low), 0., 1.)
    return t*t*(3.-2.*t)


def add_hue(colour, hue, light):
    """Add ``light`` in the engine's cosine palette colour ``hue`` (in place)."""
    for channel, offset in enumerate((0., .3333, .6667)):
        colour[..., channel] += (.5+.5*np.cos(math.tau*(hue+offset)))*light


def tonemap(colour, exposure=2.):
    """Soft exposure curve shared by the fields; returns uint8 RGB."""
    return np.clip((1.-np.exp(-colour*exposure))*255., 0., 255.).astype(np.uint8)


class BeatRing:
    """A ring launched on each clear beat rise that travels and fades.

    ``update`` returns the ring position and its brightness. The position
    runs from ``start`` to ``end`` in whatever unit the effect draws it in.
    """

    def __init__(self, start, end, speed, threshold=.08):
        self.start, self.end, self.speed, self.threshold = start, end, speed, threshold
        self.position, self.amp, self._previous = end, 0., 0.

    def update(self, pulse, dt):
        rise = pulse-self._previous
        self._previous = pulse
        if rise > self.threshold:
            self.position = self.start
            self.amp = min(1.2, self.amp*.5+rise*2.)
        if self.position < self.end:
            self.position += dt*self.speed
        self.amp *= .25**dt
        return self.position, self.amp


class AnalyticField(Effect):
    IS_GL = True
    TIME_BASED = True
    CONTINUOUS_QUALITY = True
    RES_DIV = 1
    # CPU fallback sample budget. Fields are smooth and are upscaled with
    # smoothscale, so 512x288 keeps their look at a modest cost.
    MAX_CPU_PIXELS = 512 * 288
    # GPU sample budget for the on-screen draw. Above it (e.g. 4K) the shader
    # fills a 1080p-sized framebuffer that is upscaled with linear filtering;
    # the frame governor's quality scale lowers it further under load.
    MAX_GL_PIXELS = 1920 * 1080
    # Optional tighter budget for screens larger than MAX_GL_PIXELS (TVs).
    # Large screens are often driven by integrated GPUs, and a heavy field
    # shader at 1080p still misses 60 FPS there. None keeps MAX_GL_PIXELS.
    LARGE_SCREEN_GL_PIXELS = None
    # Every frame repaints the whole canvas, so the composer only needs a
    # plain clear instead of blending a trail fade over the full screen.
    TRAIL_ALPHA = 0
    FRAGMENT_SHADER = None
    CPU_FIELD = None

    def __init__(self, **kwargs):
        super().__init__(**kwargs)
        self._gl_field = FullscreenField(self.FRAGMENT_SHADER)
        self._surface = self._scaled = None
        self._x = self._y = None

    def _advance(self, beat):
        raise NotImplementedError

    @classmethod
    def gl_pixel_budget(cls, screen_size):
        """Return the GPU sample budget for a screen of *screen_size* pixels."""
        area = int(screen_size[0])*int(screen_size[1])
        if cls.LARGE_SCREEN_GL_PIXELS and area > cls.MAX_GL_PIXELS:
            return min(cls.MAX_GL_PIXELS, cls.LARGE_SCREEN_GL_PIXELS)
        return cls.MAX_GL_PIXELS

    def _draw(self, surf, waveform, fft, beat, tick):
        uniforms = self._advance(beat)
        uniforms['u_resolution'] = tuple(map(float, surf.get_size()))
        if self._gl_field.available(self.renderer):
            # screen_scale takes the smaller of quality and budget scale, so
            # on a capped (large) screen the governor would have no effect.
            # Folding quality into the budget makes it act below the cap too.
            quality = max(.5, min(1., float(self.frame.quality_scale)))
            budget = self.gl_pixel_budget(self.renderer.ctx.screen.size)*quality*quality
            self._gl_field.render_screen(self.renderer, uniforms, quality, budget)
            return
        width, height, _ = self._render_size()
        # CPU safety budget. Apply quality below this cap too, so the
        # governor can recover FPS.
        budget_scale = min(1., math.sqrt(self.MAX_CPU_PIXELS /
                                        (self.frame.width*self.frame.height)))
        width, height = max(1, int(width*budget_scale)), max(1, int(height*budget_scale))
        if self._surface is None or self._surface.get_size() != (width, height):
            # Match an opaque target's pixel format so it can be scaled into.
            opaque = not surf.get_flags() & pygame.SRCALPHA and surf.get_bitsize() in (24, 32)
            self._surface = pygame.Surface((width, height), 0, surf) if opaque else pygame.Surface((width, height))
            self._x = (2.*(np.arange(width, dtype=np.float32)+.5)-width)/height
            self._y = (height-2.*(np.arange(height, dtype=np.float32)+.5))/height
        # Tiles are computed in parallel, then written in order on this thread.
        tile = max(8, -(-height // min(_WORKERS, 4)))
        starts = range(0, height, tile)
        x = self._x[None, :]
        field = self.CPU_FIELD
        jobs = [_pool().submit(field, x, self._y[first:first+tile, None], uniforms)
                for first in starts]
        pixels = pygame.surfarray.pixels3d(self._surface)
        try:
            for first, job in zip(starts, jobs):
                colours = job.result()
                pixels[:, first:first+colours.shape[0]] = colours.transpose(1, 0, 2)
        finally:
            del pixels
        if (width, height) == surf.get_size():
            surf.blit(self._surface, (0, 0))
        elif (not surf.get_flags() & pygame.SRCALPHA
              and self._surface.get_bitsize() == surf.get_bitsize()
              and self._surface.get_masks() == surf.get_masks()):
            # Scale straight into the target; a 4K intermediate plus blit
            # costs as much as the scale itself.
            pygame.transform.smoothscale(self._surface, surf.get_size(), surf)
        else:
            if self._scaled is None or self._scaled.get_size() != surf.get_size():
                self._scaled = pygame.Surface(surf.get_size())
            pygame.transform.smoothscale(self._surface, surf.get_size(), self._scaled)
            surf.blit(self._scaled, (0, 0))

    def _draw_frame(self, width, height, waveform, fft, beat, tick, renderer=None):
        renderer = renderer or self.renderer
        if not self._gl_field.available(renderer):
            return super()._draw_frame(width, height, waveform, fft, beat, tick, renderer)
        uniforms = self._advance(beat)
        uniforms['u_resolution'] = (float(width), float(height))
        return self._gl_field.draw_frame(renderer, width, height, uniforms)

    def release(self):
        super().release()
        self._surface = self._scaled = self._x = self._y = None
