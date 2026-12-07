package com.androsaver

import com.androsaver.visualizer.FieldScaleGovernor
import com.androsaver.visualizer.modes.FlowFieldMode
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.abs
import kotlin.math.sqrt

/** TV frame-rate contracts for ChromaWeave, Mandala Loom and FlowField; cost models, not wall clock. */
class TvFieldFrameRateTest {
    /** Frame time of a shader-bound field: fixed work plus shading cost at full 1080p times scale². */
    private fun frameMs(scale: Float, fullFieldMs: Float, fixedMs: Float = 6f) = fixedMs + fullFieldMs * scale * scale

    private fun governor(): FieldScaleGovernor = FieldScaleGovernor().also {
        it.minScale = sqrt(512f * 288f / (1920f * 1080f))
    }

    @Test fun aShaderAtSevenFpsSettlesAboveTwentyFourFpsWithinAFewSeconds() {
        val governor = governor()
        var ms = 0f
        var settledAt = -1
        for (frame in 0 until 600) {
            ms = frameMs(governor.scale, fullFieldMs = 137f)
            governor.observe(ms)
            if (settledAt < 0 && ms <= 1000f / 24f) settledAt = frame
        }
        assertTrue("final frame ${ms} ms", ms <= 1000f / 24f)
        assertTrue("settles within 3 s of 7 FPS frames (frame $settledAt)", settledAt in 0..21)
        assertTrue(governor.scale >= governor.minScale)
    }

    @Test fun anExtremelySlowShaderStopsAtTheResolutionFloor() {
        val governor = governor()
        repeat(600) { governor.observe(frameMs(governor.scale, fullFieldMs = 2000f).coerceAtMost(390f)) }
        assertEquals(governor.minScale, governor.scale, 1e-6f)
    }

    @Test fun vsyncBoundFramesKeepFullResolution() {
        for (ms in listOf(1000f / 60f, 1000f / 30f)) {
            val governor = governor()
            repeat(600) { governor.observe(ms) }
            assertEquals("$ms ms frames", 1f, governor.scale, 0f)
        }
    }

    @Test fun headroomClimbsBackToFullResolution() {
        val governor = governor()
        repeat(60) { governor.observe(frameMs(governor.scale, fullFieldMs = 137f)) }
        assertTrue(governor.scale < .6f)
        repeat(3000) { governor.observe(frameMs(governor.scale, fullFieldMs = 8f)) }
        assertEquals(1f, governor.scale, 0f)
    }

    @Test fun pausesAndModeSwitchesAreNoEvidence() {
        val governor = governor()
        repeat(100) { governor.observe(5000f); governor.observe(Float.NaN); governor.observe(0f) }
        assertEquals(1f, governor.scale, 0f)
    }

    @Test fun flowFieldGridMatchesTheExactFieldAngle() {
        val mode = FlowFieldMode()
        for (bass in listOf(0f, 2f)) {
            mode.sampleField(1920f, 1080f, bass)
            val rng = kotlin.random.Random(3)
            var worst = 0f
            repeat(5000) {
                val x = rng.nextFloat() * 1920f; val y = rng.nextFloat() * 1080f
                worst = maxOf(worst, abs(mode.fieldAt(x, y) - mode.fieldAngle(x, y, bass)))
            }
            assertTrue("bass $bass: worst angle error $worst rad", worst < .08f)
        }
    }

    @Test fun flowFieldReseedsTheExpectedShareWithoutAPerParticleDraw() {
        val mode = FlowFieldMode()
        mode.adjustParticles(0, 640f, 360f)
        val n = mode.px.size
        mode.px.fill(-1f)
        repeat(100) { mode.reseedParticles(640f, 360f) }
        val moved = mode.px.count { it >= 0f }
        val draws = n * .003f * 100
        // Distinct particles hit by `draws` uniform picks.
        val expected = n * (1 - Math.exp(-draws / n.toDouble())).toFloat()
        assertEquals(expected, moved.toFloat(), expected * .1f)
    }
}
