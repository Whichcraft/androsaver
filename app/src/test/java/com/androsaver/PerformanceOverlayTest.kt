package com.androsaver

import com.androsaver.visualizer.PerformanceOverlay
import com.androsaver.visualizer.VisualizerPerformance
import org.junit.Assert.*
import org.junit.Test

class PerformanceOverlayTest {
    @Test fun updatesAreLimitedToOnePerSecondAndClockResetDoesNotSuppressThem() {
        val overlay = PerformanceOverlay()
        assertTrue(overlay.shouldPublish(0))
        assertFalse(overlay.shouldPublish(500_000_000))
        assertTrue(overlay.shouldPublish(1_000_000_000))
        assertTrue(overlay.shouldPublish(0))
    }

    @Test fun displayIncludesViewportTimingGeometryBloomAndAllocatedStaging() {
        val sample = VisualizerPerformance("Nova", 1920, 1080, 20f, 1234, true, 12 * 1024 * 1024)
        val text = PerformanceOverlay().text(sample)
        listOf("Nova", "1920 x 1080", "20.0 ms", "50.0 FPS", "1234 vertices", "bloom on", "12.0 MiB").forEach {
            assertTrue(text.contains(it))
        }
        assertFalse(PerformanceOverlay().text(sample.copy(frameTimeMs = Float.NaN)).contains("NaN"))
    }

    @Test fun displayIncludesTheIntensityLevelAndTheEffectGain() {
        val sample = VisualizerPerformance("Nova", 1920, 1080, 20f, 1234, true, 0, intensityLevel = 7, intensityGain = 0.93f)
        assertTrue(PerformanceOverlay().text(sample).contains("intensity 7/10 | gain 0.93"))
        assertFalse(PerformanceOverlay().text(sample.copy(intensityGain = Float.NaN)).contains("NaN"))
    }

    @Test fun slowFramesAreNamedOncePerEffectAfterTheyHeld() {
        val watch = com.androsaver.visualizer.SlowFrameWatch()
        val slow = VisualizerPerformance("MoireWeave", 1920, 1080, 86f, 6, false, 0, intensityLevel = 5)
        val second = 1_000_000_000L
        assertNull(watch.check(slow, 0))
        assertNull(watch.check(slow, 4 * second))
        assertEquals("slow frames in MoireWeave: 11.6 FPS at 1920 x 1080, intensity 5/10", watch.check(slow, 5 * second))
        assertNull(watch.check(slow, 60 * second))
        // A fast spell restarts the wait; another effect is reported on its own.
        assertNull(watch.check(slow.copy(mode = "Cube", frameTimeMs = 16f), 61 * second))
        assertNull(watch.check(slow.copy(mode = "Cube"), 62 * second))
        assertNull(watch.check(slow.copy(mode = "Cube", frameTimeMs = 16f), 63 * second))
        assertNull(watch.check(slow.copy(mode = "Cube"), 64 * second))
        assertNotNull(watch.check(slow.copy(mode = "Cube"), 69 * second))
    }
}
