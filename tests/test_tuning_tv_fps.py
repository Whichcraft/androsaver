"""TV frame-rate budget for the heavy field shaders (ChromaWeave, Mandala Loom)."""
from types import SimpleNamespace
import unittest

import numpy as np
import pygame

from core.context import EffectOptions, FrameContext
from effects.chromaweave import ChromaWeave
from effects.gl_field import screen_scale
from effects.mandalaloom import MandalaLoom
from effects.prismtide import PrismTide
from effects.spiralweave import SpiralWeave
from effects.novaweave import NovaWeave
from effects.hexloom import HexLoom
from effects.moireweave import MoireWeave
from effects.lotusbloom import LotusBloom
from effects.branchesweave import BranchesWeave

HEAVY = (ChromaWeave, MandalaLoom, SpiralWeave, NovaWeave, HexLoom, LotusBloom, MoireWeave,
         BranchesWeave)

TV = (3840, 2160)
TV_BUDGET = 1280 * 720


class _RecordingField:
    """Stands in for FullscreenField and records the requested draw size."""
    def __init__(self):
        self.sizes = []

    @staticmethod
    def available(renderer):
        return renderer is not None

    def render_screen(self, renderer, uniforms, quality=1., max_pixels=None):
        size = renderer.ctx.screen.size
        scale = screen_scale(size, quality, max_pixels)
        self.sizes.append((round(size[0]*scale), round(size[1]*scale)))

    def release(self):
        pass


class TvFpsBudgetTests(unittest.TestCase):
    def make(self, cls, size, quality=1.):
        frame = FrameContext(size[0], size[1], profile='tv', is_silent=False,
                             quality_scale=quality)
        effect = cls(options=EffectOptions(size[0], size[1], seed=7), frame=frame)
        self.addCleanup(effect.release)
        return effect, frame

    def gl_draw_size(self, cls, size, quality=1.):
        effect, frame = self.make(cls, size, quality)
        field = _RecordingField()
        effect._gl_field = field
        effect.renderer = SimpleNamespace(ctx=SimpleNamespace(screen=SimpleNamespace(size=size)))
        effect.render(pygame.Surface((8, 8), pygame.SRCALPHA), frame)
        effect.renderer = None
        return field.sizes[-1]

    def test_heavy_fields_shade_at_most_720p_on_a_4k_tv(self):
        for cls in HEAVY:
            with self.subTest(cls.__name__):
                self.assertLessEqual(cls.gl_pixel_budget(TV), TV_BUDGET)
                width, height = self.gl_draw_size(cls, TV)
                self.assertLessEqual(width*height, TV_BUDGET)
                self.assertEqual((width, height), (1280, 720))

    def test_quality_governor_still_lowers_the_capped_tv_draw(self):
        for cls in HEAVY + (PrismTide,):
            with self.subTest(cls.__name__):
                full = self.gl_draw_size(cls, TV, 1.)
                reduced = self.gl_draw_size(cls, TV, .6)
                self.assertLess(reduced[0]*reduced[1], .5*full[0]*full[1])

    def test_screens_up_to_1080p_and_prism_tide_keep_their_budget(self):
        for cls in (ChromaWeave, MandalaLoom):
            with self.subTest(cls.__name__):
                self.assertEqual(self.gl_draw_size(cls, (1920, 1080)), (1920, 1080))
                self.assertEqual(self.gl_draw_size(cls, (1920, 1080), .6), (1152, 648))
        self.assertEqual(PrismTide.gl_pixel_budget(TV), 1920*1080)
        self.assertEqual(self.gl_draw_size(PrismTide, TV), (1920, 1080))

    def test_cpu_fallback_scales_straight_into_an_opaque_target(self):
        for cls in (ChromaWeave, MandalaLoom):
            with self.subTest(cls.__name__):
                self.assertEqual(cls.TRAIL_ALPHA, 0)
                effect, frame = self.make(cls, (1280, 720))
                target = pygame.Surface((1280, 720))
                target.fill((255, 0, 255))
                effect.render(target, frame)
                small = effect._surface
                self.assertLess(small.get_width(), 1280)
                expected = pygame.transform.smoothscale(small, (1280, 720))
                actual = pygame.surfarray.array3d(target).astype(int)
                np.testing.assert_array_equal(actual, pygame.surfarray.array3d(expected))


if __name__ == '__main__':
    unittest.main()
