"""Mandala Loom and Prism Tide: the ChromaWeave-engine field effects."""
from dataclasses import replace
import math
import unittest

import numpy as np
import pygame

from core.context import EffectOptions, FrameContext
from effects.chromaweave import ChromaWeave
from effects.gl_field import screen_scale
from effects.mandalaloom import MandalaLoom, _loom_rgb
from effects.prismtide import PrismTide, _tide_rgb


class FieldEffectTests(unittest.TestCase):
    def make(self, cls, width=160, height=120, **fields):
        frame = FrameContext(width, height, profile='laptop', is_silent=False, **fields)
        effect = cls(options=EffectOptions(width, height, seed=7), frame=frame)
        self.addCleanup(effect.release)
        return effect, frame

    def render_cpu(self, effect, frame):
        target = pygame.Surface((frame.width, frame.height), pygame.SRCALPHA)
        effect.render(target, frame)
        self.assertTrue((pygame.surfarray.array_alpha(target) == 255).all())
        return pygame.surfarray.array3d(target).transpose(1, 0, 2).astype(float)

    def test_both_keep_moving_in_silence_with_colour_and_no_glare(self):
        for cls in (MandalaLoom, PrismTide):
            with self.subTest(cls.__name__):
                effect, frame = self.make(cls)
                first = self.render_cpu(effect, frame)
                for tick in range(1, 91):
                    effect.set_frame_context(replace(frame, tick=tick))
                    effect._advance(0.)
                later = self.render_cpu(effect, replace(frame, tick=91))
                self.assertGreater(np.abs(first-later).mean(), 2.)
                self.assertGreater(first.max(), 100)
                self.assertLess((first.min(axis=2) > 230).mean(), .02)

    def test_loom_beat_launches_a_ring_and_mids_speed_travel(self):
        quiet, frame = self.make(MandalaLoom)
        loud, _ = self.make(MandalaLoom, mid=1.)
        for _ in range(60):
            q = quiet._advance(0.); m = loud._advance(0.)
        self.assertGreater(m['u_travel'], q['u_travel'])
        self.assertGreater(m['u_twist'], q['u_twist'])
        loud.set_frame_context(replace(frame, beat=1.2))
        u = loud._advance(1.2)
        self.assertGreater(u['u_ring_amp'], .1)
        self.assertLess(u['u_ring'], math.log(.2))
        for _ in range(240):
            u = loud._advance(0.)
        self.assertLess(u['u_ring_amp'], .01)

    def test_tide_bass_deepens_swell_and_mids_open_dispersion(self):
        quiet, frame = self.make(PrismTide)
        bass, _ = self.make(PrismTide)
        mid, _ = self.make(PrismTide, mid=1.)
        for _ in range(120):
            q = quiet._advance(0.); b = bass._advance(1.2); m = mid._advance(0.)
        self.assertGreater(b['u_swell'], q['u_swell'] + .1)
        self.assertLess(b['u_time'], q['u_time'])
        self.assertGreater(m['u_split'], q['u_split'] + .1)
        x, y = np.meshgrid(np.linspace(-1.3, 1.3, 96), np.linspace(-1, 1, 72))
        self.assertGreater(np.abs(_tide_rgb(x, y, q).astype(float) - _tide_rgb(x, y, m)).mean(), 2.)

    def test_tide_drift_wraps_without_a_visible_jump(self):
        effect, _ = self.make(PrismTide)
        u = effect._advance(0.)
        x, y = np.meshgrid(np.linspace(-1.3, 1.3, 64), np.linspace(-1, 1, 48))
        wrapped = dict(u, u_drift=u['u_drift'] + math.tau*20.)
        error = np.abs(_tide_rgb(x, y, u).astype(float) - _tide_rgb(x, y, wrapped))
        self.assertLess(error.max(), 3.)

    def test_cpu_fields_are_finite_and_bounded_for_loud_input(self):
        for cls, field in ((MandalaLoom, _loom_rgb), (PrismTide, _tide_rgb)):
            effect, frame = self.make(cls, beat=6., mid=6., treble=6.)
            for tick in range(120):
                effect.set_frame_context(replace(frame, tick=tick))
                u = effect._advance(6.)
            x, y = np.meshgrid(np.linspace(-2., 2., 64), np.linspace(-1, 1, 32))
            rgb = field(x, y, u)
            self.assertEqual(rgb.dtype, np.uint8)
            self.assertEqual(rgb.shape, (32, 64, 3))

    def test_real_egl_matches_cpu_field(self):
        try:
            import moderngl
            context = moderngl.create_standalone_context(backend='egl', require=330)
        except Exception as exc:
            self.skipTest(f'EGL OpenGL 3.3 context unavailable: {exc}')
        from gl_renderer import GLRenderer
        self.addCleanup(context.release)
        renderer = GLRenderer(97, 65, ctx=context)
        self.addCleanup(renderer.release)
        for cls in (MandalaLoom, PrismTide):
            cpu, frame = self.make(cls, 97, 65, beat=.8, mid=.4, treble=.6)
            gpu, _ = self.make(cls, 97, 65, beat=.8, mid=.4, treble=.6)
            for tick, (width, height) in enumerate(((97, 65), (65, 97))):
                with self.subTest(cls.__name__, size=(width, height)):
                    current = replace(frame, width=width, height=height, tick=tick)
                    expected = self.render_cpu(cpu, current)
                    gpu.set_frame_context(current)
                    actual = gpu.draw_frame(width, height, current.waveform, current.fft,
                                            current.beat, tick, renderer=renderer)
                    self.assertEqual(actual.shape, (height, width, 4))
                    error = np.abs(expected-actual[..., :3])
                    self.assertLess(error.mean(), .8)
                    self.assertLess(np.quantile(error, .999), 6.)

    def test_screen_scale_follows_quality_and_pixel_budget(self):
        self.assertEqual(screen_scale((1920, 1080)), 1.)
        self.assertEqual(screen_scale((1920, 1080), .6), .6)
        self.assertEqual(screen_scale((1920, 1080), .1), .5)
        self.assertEqual(screen_scale((1920, 1080), 1., 1920*1080), 1.)
        self.assertAlmostEqual(screen_scale((3840, 2160), 1., 1920*1080), .5)
        self.assertAlmostEqual(screen_scale((3840, 2160), .8, 1920*1080), .5)

    def test_real_egl_reduced_screen_draw_matches_full_resolution(self):
        try:
            import moderngl
            context = moderngl.create_standalone_context(backend='egl', require=330)
        except Exception as exc:
            self.skipTest(f'EGL OpenGL 3.3 context unavailable: {exc}')
        from gl_renderer import GLRenderer
        self.addCleanup(context.release)
        width, height = 384, 216
        screen_tex = context.texture((width, height), 4)
        screen = context.framebuffer(color_attachments=[screen_tex])
        self.addCleanup(screen_tex.release)
        self.addCleanup(screen.release)

        class ScreenContext:
            """Real context whose default framebuffer is a test FBO."""
            def __getattr__(self, name):
                return screen if name == 'screen' else getattr(context, name)

            def __setattr__(self, name, value):
                setattr(context, name, value)

        renderer = GLRenderer(width, height, ctx=ScreenContext())
        self.addCleanup(renderer.release)
        images = []
        for quality in (1., .5):
            effect, frame = self.make(ChromaWeave, width, height, beat=.8, mid=.4, treble=.6,
                                      quality_scale=quality)
            effect.renderer = renderer
            screen.clear(0., 0., 0., 1.)
            effect.render(pygame.Surface((width, height), pygame.SRCALPHA), frame)
            images.append(renderer.read_pixels(screen)[..., :3].astype(float))
        self.assertIn((192, 108), renderer._offscreen_cache)
        full, reduced = images
        self.assertGreater(full.max(), 100)
        # Compare 4x4 block means: thin threads alias per pixel at this tiny
        # test size, but the upscaled field must match where it is resolved.
        def blocks(image):
            return image.reshape(height//4, 4, width//4, 4, 3).mean((1, 3))
        error = np.abs(blocks(full)-blocks(reduced)).mean()
        self.assertLess(error, 3.5)
        # An upside-down upscale would match far worse than the real one.
        self.assertLess(error*2, np.abs(blocks(full)-blocks(reduced[::-1])).mean())


if __name__ == '__main__':
    unittest.main()
