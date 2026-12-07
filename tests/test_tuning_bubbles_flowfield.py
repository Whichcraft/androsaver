"""Tuning contracts for Bubbles population and the FlowField particle update."""
import unittest

import numpy as np
import pygame

from tests.render_host import RenderHost
from effects.bubbles import Bubbles
from effects.flowfield import FlowField, _HUE_LUT, _HUE_STEPS


class BubblesPopulationTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        pygame.init()
        pygame.display.set_mode((160, 120))

    @classmethod
    def tearDownClass(cls):
        pygame.quit()

    def setUp(self):
        self.host = RenderHost(320, 180)
        self.surface = pygame.Surface((320, 180))
        self.waveform = np.zeros(1024, dtype=np.float32)

    def test_population_stays_near_initial_count_under_loud_audio(self):
        effect = self.host.create(Bubbles)
        self.assertEqual(len(effect.pool), effect.INITIAL)
        self.assertLessEqual(effect.MAX, int(effect.INITIAL * 1.5))
        fft = np.full(512, .9, np.float32)
        peak = 0
        for tick in range(300):
            beat = 2.5 if tick % 8 < 3 else 1.2
            effect.draw(self.surface, self.waveform, fft, beat, tick)
            peak = max(peak, len(effect.pool))
        # Before the fix the pool grew from 200 to 700 within ~100 frames.
        self.assertLessEqual(peak, effect.MAX)

    def test_spawning_continues_after_bubbles_leave(self):
        effect = self.host.create(Bubbles)
        fft = np.full(512, .3, np.float32)
        for tick in range(600):
            effect.draw(self.surface, self.waveform, fft, .4, tick)
        self.assertGreater(len(effect.pool), 20)

    def test_sprite_sizes_are_quantised_for_cache_reuse(self):
        effect = self.host.create(Bubbles)
        fft = np.full(512, .6, np.float32)
        for tick in range(30):
            effect.draw(self.surface, self.waveform, fft, 1.0, tick)
        # Pads round up to 8 px (sprite side 16 px) unless capped at max_r + 14.
        cap = 2 * (min(320, 180) // 2 + 14)
        self.assertTrue(all(size % 16 == 0 or size == cap for size in effect._surf_cache))


class FlowFieldUpdateTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        pygame.init()
        pygame.display.set_mode((160, 120))

    @classmethod
    def tearDownClass(cls):
        pygame.quit()

    def test_hue_table_matches_per_particle_sines(self):
        hx = np.arange(_HUE_STEPS) / _HUE_STEPS
        for shift, offset in ((16, 0.), (8, .33), (0, .66)):
            expected = (np.sin((hx + offset) * np.pi * 2) * 127 + 128).astype(np.uint32)
            np.testing.assert_array_equal((_HUE_LUT >> shift) & 0xFF, expected)

    def test_particles_stay_inside_trail_and_paint_it(self):
        host = RenderHost(320, 180)
        host.mid, host.treble = .5, .8
        effect = host.create(FlowField)
        surface = pygame.Surface((320, 180))
        fft = np.full(512, .5, np.float32)
        for tick in range(60):
            surface.fill((0, 0, 0))
            effect.draw(surface, np.zeros(1024, np.float32), fft, 1.2 if tick % 10 == 0 else .2, tick)
        W, H = effect._trail.get_size()
        self.assertEqual(effect._px.dtype, np.float32)
        self.assertTrue(((effect._px >= 0) & (effect._px <= W)).all())
        self.assertTrue(((effect._py >= 0) & (effect._py <= H)).all())
        self.assertGreater(int((pygame.surfarray.array3d(surface).max(axis=2) > 3).sum()), 1000)


if __name__ == "__main__":
    unittest.main()
