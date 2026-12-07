package com.androsaver

import com.androsaver.visualizer.AudioData
import com.androsaver.visualizer.GLDraw
import com.androsaver.visualizer.modes.FullscreenEffectMode
import com.androsaver.visualizer.modes.TunnelMode
import org.junit.Assert.*
import org.junit.Test

/** Mirrors the psysuals 3.25 Tunnel contracts in tests/test_visual_response.py. */
class TunnelModeTest {
    private class SilentDraw(width: Int, height: Int) : GLDraw(width, height) {
        var nonFinite = 0
        private fun check(vararg v: Float) { if (v.any { !it.isFinite() }) nonFinite++ }
        override fun setAdditiveBlend() {}
        override fun setNormalBlend() {}
        override fun rect(x: Float, y: Float, w: Float, h: Float, r: Float, g: Float, b: Float, a: Float) { check(x, y, w, h) }
        override fun line(x1: Float, y1: Float, x2: Float, y2: Float, r: Float, g: Float, b: Float, a: Float) { check(x1, y1, x2, y2) }
        override fun circle(cx: Float, cy: Float, radius: Float, r: Float, g: Float, b: Float, a: Float, filled: Boolean, segments: Int) { check(cx, cy, radius) }
        override fun polygon(pts: FloatArray, pointCount: Int, r: Float, g: Float, b: Float, a: Float, filled: Boolean) {
            for (i in 0 until minOf(pointCount * 2, pts.size)) check(pts[i])
        }
    }

    @Test fun limitedSpeedAlwaysForward() {
        val mode = TunnelMode(); mode.reset()
        val draw = SilentDraw(320, 240)
        val audio = AudioData(beat = 6f, mid = 1.5f, treble = 1.5f)
        repeat(100) { tick ->
            val before = mode.time
            mode.draw(draw, audio, tick)
            assertTrue(mode.time > before)
            assertTrue(mode.time - before <= TunnelMode.MAX_SPEED / 60 + 1e-9)
        }
        assertEquals(0, draw.nonFinite)
    }

    @Test fun ringsFixedInTheWorldOnlyGrow() {
        val mode = TunnelMode(); mode.reset()
        val draw = SilentDraw(320, 240)
        val index = ((mode.time + TunnelMode.Z_FAR * 0.5) / TunnelMode.SPACING).toInt()
        var previousRadius = -1.0; var previousTime = -1.0
        var reached = false
        for (tick in 0 until 240) {
            val beat = if (tick % 23 == 0) 1.2f else if (tick % 60 > 30) 0f else .9f
            mode.draw(draw, AudioData(beat = beat), tick)
            val v = mode.view(index * TunnelMode.SPACING, 320, 240, DoubleArray(4))
            if (v[3] <= TunnelMode.Z_NEAR) { reached = true; break }
            val radius = v[2] * TunnelMode.TUBE_R
            if (previousRadius >= 0) {
                assertTrue(mode.time > previousTime)
                assertTrue(radius > previousRadius)
            }
            previousRadius = radius; previousTime = mode.time
        }
        assertTrue("ring never reached the camera", reached)
    }

    @Test fun beatSendsLightPulseTowardsTheViewer() {
        val mode = TunnelMode(); mode.reset()
        val draw = SilentDraw(320, 240)
        mode.draw(draw, AudioData(beat = 0f), 0)
        mode.draw(draw, AudioData(beat = 1.2f), 1)
        assertEquals(1, mode.pulseCount)
        var previous = mode.pulses[0]
        for (tick in 2 until 20) {
            mode.draw(draw, AudioData(beat = 0f), tick)
            assertTrue(mode.pulses[0] < previous)
            previous = mode.pulses[0]
        }
        assertTrue(mode.shardCount <= TunnelMode.MAX_SHARDS)
    }

    @Test fun analyticFieldsCapTheGpuFieldAt1080p() {
        val budget = 1920 * 1080
        assertEquals(1f, FullscreenEffectMode.fieldScale(1920, 1080, budget), 0f)
        assertEquals(1f, FullscreenEffectMode.fieldScale(1280, 720, budget), 0f)
        assertEquals(.5f, FullscreenEffectMode.fieldScale(3840, 2160, budget), 1e-6f)
        assertEquals(1f, FullscreenEffectMode.fieldScale(3840, 2160, 0), 0f)
    }
}
