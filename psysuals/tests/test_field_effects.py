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
from effects.spiralweave import SpiralWeave, _spiral_rgb
from effects.novaweave import NovaWeave, _nova_rgb
from effects.hexloom import HexLoom, _hex_rgb
from effects.moireweave import MoireWeave, _moire_rgb
from effects.lotusbloom import LotusBloom, _lotus_rgb
from effects.branchesweave import BranchesWeave, _branches_rgb

FIELDS = ((MandalaLoom, _loom_rgb), (PrismTide, _tide_rgb), (SpiralWeave, _spiral_rgb),
          (NovaWeave, _nova_rgb), (HexLoom, _hex_rgb), (MoireWeave, _moire_rgb),
          (LotusBloom, _lotus_rgb), (BranchesWeave, _branches_rgb))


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

    def test_all_keep_moving_in_silence_with_colour_and_no_glare(self):
        for cls, _ in FIELDS:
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
        for cls, field in FIELDS:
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
        for cls, _ in FIELDS:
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

    def test_new_fields_respond_to_beats_and_bands(self):
        def run(cls, frames=90, beat=0., **bands):
            effect, frame = self.make(cls, **bands)
            for tick in range(frames):
                effect.set_frame_context(replace(frame, tick=tick))
                u = effect._advance(beat if tick % 28 == 0 else 0.)
            return effect, u

        # Spiral Weave: bass speeds the travel, mids wind the arms tighter,
        # and a beat throws the vortex outward and launches a ring.
        _, quiet = run(SpiralWeave)
        _, mids = run(SpiralWeave, mid=1.)
        self.assertGreater(mids['u_twist'], quiet['u_twist'] + .2)
        effect, frame = self.make(SpiralWeave)
        effect._advance(0.)
        effect.set_frame_context(replace(frame, beat=1.2))
        peak = max(effect._advance(1.2)['u_scale'] for _ in range(8))
        self.assertGreater(peak, 1.02)
        self.assertLess(effect._ring.position, math.log(.3))
        self.assertGreater(effect._ring.amp, .1)
        for _ in range(300):
            u = effect._advance(0.)
        self.assertAlmostEqual(u['u_scale'], 1., delta=.01)

        # Nova Weave: the inner ring is kicked first, the outer rings follow,
        # and every ring settles again; ring heights follow their bands.
        effect, frame = self.make(NovaWeave)
        effect._advance(0.)
        first = effect._advance(1.2)['u_off']
        self.assertGreater(first[0], first[3])
        peaks = [0.]*4
        for _ in range(40):
            peaks = [max(a, b) for a, b in zip(peaks, effect._advance(0.)['u_off'])]
        self.assertTrue(all(peak > .02 for peak in peaks), peaks)
        for _ in range(400):
            u = effect._advance(0.)
        self.assertLess(max(abs(v) for v in u['u_off']), .01)
        _, treble = run(NovaWeave, treble=1.)
        _, quiet = run(NovaWeave)
        self.assertGreater(treble['u_amp'][2], quiet['u_amp'][2] + .3)

        # Hex Loom: bass swells the cells; Moire Weave: bass parts the poles;
        # Lotus Bloom: bass opens the flower.
        for cls, name, sign in ((HexLoom, 'u_zoom', -1), (MoireWeave, 'u_sep', 1),
                                (LotusBloom, 'u_open', 1)):
            with self.subTest(cls.__name__):
                effect, _ = self.make(cls)
                loud, _ = self.make(cls)
                for _ in range(120):
                    q = effect._advance(0.); b = loud._advance(1.2)
                self.assertGreater(sign*(b[name]-q[name]), .05)

    def test_branches_weave_breathes_with_bass_opens_with_mids_and_pulses_on_beats(self):
        quiet, frame = self.make(BranchesWeave)
        bass, _ = self.make(BranchesWeave)
        mids, _ = self.make(BranchesWeave, mid=1.)
        for _ in range(120):
            q = quiet._advance(0.); b = bass._advance(1.2); m = mids._advance(0.)
        self.assertGreater(b['u_trunk'], q['u_trunk'] + .03)
        self.assertLessEqual(b['u_trunk'], BranchesWeave.TRUNK_MAX)
        # Wider forks: the fork rotation turns further.
        self.assertGreater(math.atan2(m['u_rot'][1], m['u_rot'][0]),
                           math.atan2(q['u_rot'][1], q['u_rot'][0]) + .05)
        quiet.set_frame_context(replace(frame, beat=1.2))
        u = quiet._advance(1.2)
        self.assertGreater(u['u_ring_amp'], .1)
        self.assertLess(u['u_ring'], .1)
        for _ in range(300):
            u = quiet._advance(0.)
        self.assertLess(u['u_ring_amp'], .01)
        self.assertGreaterEqual(u['u_ring'], BranchesWeave.RING_END)

    def test_wrapped_phases_leave_no_visible_jump(self):
        x, y = np.meshgrid(np.linspace(-1.5, 1.5, 96), np.linspace(-1, 1, 64))
        cases = ((SpiralWeave, _spiral_rgb, 'u_travel', SpiralWeave.TRAVEL_WRAP),
                 (LotusBloom, _lotus_rgb, 'u_turn', LotusBloom.TURN_WRAP),
                 (LotusBloom, _lotus_rgb, 'u_vein', math.tau*5.),
                 (MoireWeave, _moire_rgb, 'u_travel', math.tau*2.),
                 (NovaWeave, _nova_rgb, 'u_star', math.tau*50.),
                 (HexLoom, _hex_rgb, 'u_weave', math.tau),
                 (BranchesWeave, _branches_rgb, 'u_travel', BranchesWeave.TRAVEL_WRAP))
        for cls, field, name, period in cases:
            with self.subTest(cls.__name__, uniform=name):
                effect, _ = self.make(cls)
                u = effect._advance(.5)
                wrapped = dict(u, **{name: u[name] + period})
                error = np.abs(field(x, y, u).astype(float) - field(x, y, wrapped))
                self.assertLess(error.max(), 4.)
        effect, _ = self.make(HexLoom)
        u = effect._advance(.5)
        for axis, period in enumerate(HexLoom.DRIFT_WRAP):
            drift = list(u['u_drift'])
            drift[axis] += period
            error = np.abs(_hex_rgb(x, y, u).astype(float) - _hex_rgb(x, y, dict(u, u_drift=tuple(drift))))
            self.assertLess(error.max(), 4.)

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
