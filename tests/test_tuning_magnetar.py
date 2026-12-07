import math
import unittest

import numpy as np
import pygame

from tests.render_host import RenderHost
from effects.magnetar import Magnetar


class MagnetarTuningTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        pygame.init()
        pygame.display.set_mode((320, 240))

    @classmethod
    def tearDownClass(cls):
        pygame.quit()

    def setUp(self):
        self.host = RenderHost(320, 240)
        self.host.mid = self.host.treble = 0.5
        self.surface = pygame.Surface((320, 240))
        self.waveform = np.zeros(self.host.audio.block_size, dtype=np.float32)
        self.fft = np.zeros(self.host.audio.block_size // 2, dtype=np.float32)

    def _internal_poles(self, effect):
        W, H = effect._trail.get_size()
        mx, my = math.cos(effect._rot), math.sin(effect._rot)
        return effect._poles(W, H, mx, my), min(W, H) * 0.5

    def _ring(self, effect, centre, radius):
        angles = np.linspace(0.0, math.tau, effect._n, endpoint=False)
        effect._px[:] = centre[0] + np.cos(angles) * radius
        effect._py[:] = centre[1] + np.sin(angles) * radius

    def test_background_away_from_the_magnetars_stays_dark(self):
        effect = self.host.create(Magnetar)
        for tick in range(150):
            self.surface.fill((0, 0, 0))
            effect.draw(self.surface, self.waveform, self.fft, 1.2 if tick % 26 < 3 else 0.3, tick)
        pixels = pygame.surfarray.array3d(self.surface).astype(np.float32)
        lum = pixels @ np.array([0.2126, 0.7152, 0.0722], np.float32)
        mx, my = math.cos(effect._rot), math.sin(effect._rot)
        (sx, sy), (kx, ky) = effect._poles(320, 240, mx, my)
        xs, ys = np.meshgrid(np.arange(320), np.arange(240), indexing="ij")
        far = (((xs - sx) ** 2 + (ys - sy) ** 2 > 60 ** 2)
               & ((xs - kx) ** 2 + (ys - ky) ** 2 > 60 ** 2))
        # Before the rework the backdrop averaged ~44 luminance everywhere.
        self.assertLess(float(np.median(lum)), 3.0)
        self.assertLess(float(lum[far].mean()), 8.0)
        # Both bodies remain clearly visible.
        self.assertGreater(float(lum[int(sx), int(sy)]), 150.0)
        self.assertGreater(float(lum.max()), 150.0)

    def test_sink_attracts_and_source_repels_nearby_particles(self):
        effect = self.host.create(Magnetar)
        effect._RESEED = 0.0
        effect.draw(self.surface, self.waveform, self.fft, 0.0, 0)
        for role in ("sink", "source"):
            ((sx, sy), (kx, ky)), half = self._internal_poles(effect)
            centre = (kx, ky) if role == "sink" else (sx, sy)
            radius = 0.2 * half
            self._ring(effect, centre, radius)
            effect.draw(self.surface, self.waveform, self.fft, 0.0, 1)
            ((sx, sy), (kx, ky)), _ = self._internal_poles(effect)
            centre = (kx, ky) if role == "sink" else (sx, sy)
            dist = np.hypot(effect._px - centre[0], effect._py - centre[1])
            if role == "sink":
                self.assertLess(float(dist.mean()), radius - 0.1)
            else:
                self.assertGreater(float(dist.mean()), radius + 0.1)

    def test_absorbed_particles_are_reemitted_at_the_source(self):
        effect = self.host.create(Magnetar)
        effect.draw(self.surface, self.waveform, self.fft, 0.0, 0)
        n = effect._n
        ((sx, sy), (kx, ky)), half = self._internal_poles(effect)
        effect._px[:] = kx
        effect._py[:] = ky
        effect.draw(self.surface, self.waveform, self.fft, 0.0, 1)
        ((sx, sy), _), _ = self._internal_poles(effect)
        self.assertEqual(effect._n, n)
        self.assertEqual(len(effect._px), n)
        dist = np.hypot(effect._px - sx, effect._py - sy)
        self.assertLess(float(dist.max()), 0.15 * half)

    def test_particle_count_stays_fixed_under_loud_music(self):
        effect = self.host.create(Magnetar)
        n = effect._n
        for tick in range(60):
            effect.draw(self.surface, self.waveform, self.fft, 6.0, tick)
        self.assertEqual(len(effect._px), n)
        self.assertTrue(np.isfinite(effect._px).all() and np.isfinite(effect._py).all())
        W, H = effect._trail.get_size()
        self.assertTrue(((effect._px >= -1) & (effect._px <= W + 1)).all())


if __name__ == "__main__":
    unittest.main()
