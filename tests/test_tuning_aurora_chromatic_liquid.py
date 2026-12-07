import unittest

import numpy as np
import pygame

from tests.render_host import RenderHost
from effects.aurora import Aurora
from effects.chromatic import Chromatic
from effects.liquidlight import LiquidLight


class AuroraChromaticLiquidTuningTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        pygame.init()
        pygame.display.set_mode((320, 240))

    @classmethod
    def tearDownClass(cls):
        pygame.quit()

    def setUp(self):
        self.host = RenderHost()
        self.host.width, self.host.height = 320, 240
        self.host.initialized = True
        self.host.dt = 1 / 60
        self.host.profile = 'laptop'
        self.host.mid, self.host.treble = .4, .6
        self.surface = pygame.Surface((320, 240))
        self.waveform = np.zeros(1024)

    def test_aurora_thickness_stays_within_30_percent_and_changes_slowly(self):
        effect = self.host.create(Aurora)
        rng = np.random.default_rng(3)
        nominal = 240 * Aurora.BAND_THICKNESS
        history = []
        for tick in range(900):
            fft = np.zeros(512)
            fft[6:30] = rng.random() * 2.0     # deliberately jittery mids
            self.surface.fill((0, 0, 0))
            effect.draw(self.surface, self.waveform, fft,
                        1.0 if tick % 30 == 0 else .2, tick)
            history.append(np.array(effect._thickness) / nominal)
        history = np.array(history)
        self.assertGreaterEqual(history.min(), 0.7 - 1e-6)
        self.assertLessEqual(history.max(), 1.3 + 1e-6)
        # Visible breathing, but never more than 1 % of nominal per frame.
        self.assertGreater(np.ptp(history), 0.2)
        self.assertLess(np.abs(np.diff(history, axis=0)).max(), 0.01)

    def test_chromatic_rings_coexist_under_regular_beat(self):
        effect = self.host.create(Chromatic)
        fft = np.zeros(512)
        visible = []
        for tick in range(480):
            self.surface.fill((0, 0, 0))
            effect.draw(self.surface, self.waveform, fft,
                        1.0 if tick % 30 == 0 else .2, tick)
            if tick >= 120:
                visible.append(sum(
                    1 for ring in effect._rings
                    if ring[5] * max(0.0, 1.0 - (ring[2] / ring[3]) ** 3) >= 0.04))
        self.assertGreaterEqual(np.mean(visible), 2.0)
        self.assertGreaterEqual(min(visible), 1)

    def test_liquidlight_stays_dim(self):
        effect = self.host.create(LiquidLight)
        fft = np.zeros(512)
        means = []
        for tick in range(300):
            self.surface.fill((0, 0, 0))
            effect.draw(self.surface, self.waveform, fft,
                        1.0 if tick % 30 == 0 else .2, tick)
            if tick >= 60:
                pixels = pygame.surfarray.array3d(self.surface).astype(np.float32)
                means.append((pixels @ np.array([.2126, .7152, .0722])).mean())
        self.assertLess(np.mean(means), 9.0)
        self.assertGreater(np.mean(means), 1.0)


if __name__ == '__main__':
    unittest.main()
