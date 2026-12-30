"""Ten intensity levels per effect."""
from types import SimpleNamespace
import unittest

import pygame

from core.input_controller import handle_events
from effects import MODES
from effects.intensity import (DEFAULT_LEVEL, GAIN_LIMITS, GAIN_RANGES, LEVELS, band_scale,
                               gain_level, gain_range, level_gain, step_gain)


class IntensityLevelTests(unittest.TestCase):
    def test_every_effect_has_ten_rising_levels_through_its_default(self):
        self.assertEqual(LEVELS, 10)
        for name, cls in MODES:
            with self.subTest(name):
                gains = [level_gain(name, level) for level in range(1, LEVELS + 1)]
                self.assertEqual(len(set(gains)), 10)
                self.assertEqual(gains, sorted(gains))
                self.assertAlmostEqual(gains[DEFAULT_LEVEL - 1], cls.DEFAULT_GAIN, places=3)
                self.assertGreaterEqual(gains[0], 0.05)
                self.assertLessEqual(gains[-1], GAIN_LIMITS[1])
                # Every step is a clear change, and no step is a jump.
                ratios = [b / a for a, b in zip(gains, gains[1:])]
                self.assertGreater(min(ratios), 1.05)
                self.assertLess(max(ratios), 1.9)
                # Level and gain convert back and forth.
                for level, gain in enumerate(gains, start=1):
                    self.assertEqual(gain_level(name, gain), level)

    def test_every_registered_effect_has_a_measured_range(self):
        self.assertEqual(set(GAIN_RANGES), {name for name, _ in MODES})
        for name in GAIN_RANGES:
            low, default, high = gain_range(name)
            self.assertLess(low, default)
            self.assertLess(default, high)

    def test_stepping_clamps_and_snaps_legacy_gains_to_a_level(self):
        name = MODES[0][0]
        self.assertEqual(step_gain(name, level_gain(name, 10), 1), level_gain(name, 10))
        self.assertEqual(step_gain(name, level_gain(name, 1), -1), level_gain(name, 1))
        self.assertEqual(step_gain(name, level_gain(name, 5), 1), level_gain(name, 6))
        # A gain saved by an older version lies between levels: one key press
        # moves to a neighbouring level, never past it.
        legacy = (level_gain(name, 6) * level_gain(name, 7)) ** .5 * 1.01
        self.assertEqual(gain_level(name, legacy), 7)
        self.assertEqual(step_gain(name, legacy, -1), level_gain(name, 6))
        for broken in (0., -1., float('nan'), None, 'x'):
            self.assertIn(gain_level(name, broken), range(1, 11))
        self.assertEqual(level_gain('no such effect', 5), .7)

    def test_band_scale_is_neutral_at_the_default_and_bounded(self):
        for name, cls in MODES:
            self.assertAlmostEqual(band_scale(name, cls.DEFAULT_GAIN), 1.)
            self.assertLess(band_scale(name, level_gain(name, 1)), 1.)
            self.assertGreater(band_scale(name, level_gain(name, 10)), 1.)
        for gain in (0., 1e-9, 50., float('inf'), float('nan'), None):
            self.assertGreaterEqual(band_scale('Cube', gain), .5)
            self.assertLessEqual(band_scale('Cube', gain), 1.5)

    def test_up_and_down_keys_move_one_level(self):
        app = SimpleNamespace(
            ui=SimpleNamespace(picking=False, pane_open=False, pane_sel=0),
            name='Cube', vis=SimpleNamespace(), effect_gain=level_gain('Cube', 5), mode_idx=1)

        def press(key):
            handle_events(app, [pygame.event.Event(pygame.KEYDOWN, key=key, mod=0)], '/app/x.py')

        press(pygame.K_UP)
        self.assertEqual(gain_level('Cube', app.effect_gain), 6)
        for _ in range(20):
            press(pygame.K_UP)
        self.assertEqual(app.effect_gain, level_gain('Cube', 10))
        for _ in range(20):
            press(pygame.K_DOWN)
        self.assertEqual(app.effect_gain, level_gain('Cube', 1))


if __name__ == '__main__':
    unittest.main()
