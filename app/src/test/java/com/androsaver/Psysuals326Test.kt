package com.androsaver

import com.androsaver.visualizer.AudioData
import com.androsaver.visualizer.GLDraw
import com.androsaver.visualizer.modes.AuroraMode
import com.androsaver.visualizer.modes.BubblesMode
import com.androsaver.visualizer.modes.CubeMode
import com.androsaver.visualizer.modes.FullscreenEffectMode
import com.androsaver.visualizer.modes.MagnetarMode
import com.androsaver.visualizer.modes.NovaMode
import com.androsaver.visualizer.modes.SpiralMode
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.abs
import kotlin.math.hypot

/** Contracts for the psysuals 3.26 changes ported to Android. */
class Psysuals326Test {
    @Test fun cubeOnlyKicksOnBeatRisesAndAHeldBeatDoesNotPinTheSpin() {
        val calm = CubeMode().also { it.reset() }
        repeat(600) { calm.advanceMotion(0f, 0f, 0f, 0f, 1f) }
        // psysuals 3.28 made the steady tumble livelier again (about 0.024 per frame).
        assertTrue("steady spin stays well below the caps (${calm.rotationVelocity})", calm.rotationVelocity < .03f)

        val held = CubeMode().also { it.reset() }
        var peak = 0f
        repeat(300) { held.advanceMotion(2f, 1f, 1f, 1f, 1f); peak = maxOf(peak, held.rotationVelocity) }
        assertTrue("the spin is capped ($peak)", peak <= CubeMode.SPIN_CAP_Y + 1e-6f)
        // Upstream used to kick on the beat level every frame and sat at the cap.
        assertTrue("a held beat settles below the cap (${held.rotationVelocity})", held.rotationVelocity < CubeMode.SPIN_CAP_Y - .003f)
    }

    @Test fun spiralTravelStaysUnderOnePointSpacingAndIsSmoothed() {
        val mode = SpiralMode().also { it.reset() }
        val first = mode.advance(40f, 40f, 1f)
        assertTrue("one loud frame eases in ($first)", first < SpiralMode.SPACING * .95f)
        var travel = 0f
        repeat(120) { travel = mode.advance(40f, 40f, 1f) }
        assertEquals(SpiralMode.SPACING * .95f, travel, 1e-4f)
        assertTrue(travel < SpiralMode.SPACING)
        // Travel follows the frame step: a 30 Hz frame moves twice as far.
        assertEquals(2f * travel, mode.advance(40f, 40f, 2f), 1e-4f)
    }

    @Test fun spiralFitsTheVertexBatchAt4kUnderLoudBeats() {
        val draw = CountingDraw(3840, 2160)
        val mode = SpiralMode().also { it.reset() }
        val loud = AudioData(fft = FloatArray(512) { 2f }, beat = 1.5f, deltaSeconds = 1f / 60f)
        repeat(30) { draw.vertices = 0; mode.draw(draw, loud, it) }
        assertTrue("vertices per frame ${draw.vertices}", draw.vertices < 200_000)
    }

    @Test fun magnetarSinkAttractsSourceRepelsAndCountStaysFixed() {
        val w = 320f; val h = 240f; val half = 120f
        val poles = FloatArray(4)
        for (role in listOf("sink", "source")) {
            val mode = MagnetarMode().also { it.reset() }
            mode.advance(w, h, 0f, 1f, reseed = 0f)
            mode.poles(w, h, poles)
            val cx = if (role == "sink") poles[2] else poles[0]
            val cy = if (role == "sink") poles[3] else poles[1]
            val radius = .2f * half
            for (i in mode.px.indices) {
                val a = i * 2.0 * Math.PI / mode.px.size
                mode.px[i] = cx + (Math.cos(a) * radius).toFloat(); mode.py[i] = cy + (Math.sin(a) * radius).toFloat()
            }
            mode.advance(w, h, 0f, 1f, reseed = 0f)
            mode.poles(w, h, poles)
            val nx = if (role == "sink") poles[2] else poles[0]
            val ny = if (role == "sink") poles[3] else poles[1]
            val mean = mode.px.indices.map { hypot(mode.px[it] - nx, mode.py[it] - ny) }.average()
            if (role == "sink") assertTrue("$role $mean", mean < radius - .1f)
            else assertTrue("$role $mean", mean > radius + .1f)
        }

        val mode = MagnetarMode().also { it.reset() }
        mode.advance(w, h, 0f, 1f)
        mode.poles(w, h, poles)
        mode.px.fill(poles[2]); mode.py.fill(poles[3])
        mode.advance(w, h, 0f, 1f)
        mode.poles(w, h, poles)
        for (i in mode.px.indices) {
            assertTrue("absorbed particles restart at the source",
                hypot(mode.px[i] - poles[0], mode.py[i] - poles[1]) < .15f * half)
        }

        repeat(60) { mode.advance(w, h, 6f, 1f) }
        assertEquals(MagnetarMode.N, mode.px.size)
        for (i in mode.px.indices) {
            assertTrue(mode.px[i].isFinite() && mode.py[i].isFinite())
            assertTrue(mode.px[i] in -1f..w + 1f && mode.py[i] in -1f..h + 1f)
        }
        assertTrue("smoothed bass stays in range (${mode.bass})", mode.bass in 0f..1f)
    }

    @Test fun bubblesPopulationStaysCappedUnderLoudMusic() {
        val draw = CountingDraw(640, 360)
        val mode = BubblesMode().also { it.reset() }
        mode.draw(draw, AudioData(), 0)
        assertEquals(200, mode.population)
        val loud = AudioData(fft = FloatArray(512) { 1f }, beat = 1.5f, mid = 1f, treble = 1f)
        repeat(600) {
            mode.draw(draw, loud, it + 1)
            assertTrue("population ${mode.population}", mode.population <= 260)
        }
    }

    @Test fun auroraThicknessBreathesSlowlyWithinThirtyPercent() {
        val mode = AuroraMode().also { it.reset() }
        val h = 1000f
        val nominal = h * .10f
        val previous = FloatArray(mode.thickness.size)
        mode.advanceThickness(h, 0f, 1f)
        repeat(1200) { frame ->
            mode.thickness.copyInto(previous)
            // Mids flip every frame: the width must not jitter with them.
            mode.advanceThickness(h, if (frame % 2 == 0) 1f else 0f, 1f)
            for (ri in mode.thickness.indices) {
                assertTrue(mode.thickness[ri] in nominal * .7f - 1e-3f..nominal * 1.3f + 1e-3f)
                assertTrue("ribbon $ri jumped", abs(mode.thickness[ri] - previous[ri]) < nominal * .01f)
            }
        }
    }

    @Test fun largeScreenFieldsShadeAtMost720p() {
        val max = 1920 * 1080; val large = 1280 * 720
        assertEquals(max, FullscreenEffectMode.pixelBudget(1920, 1080, max, large))
        assertEquals(max, FullscreenEffectMode.pixelBudget(1280, 720, max, large))
        assertEquals(large, FullscreenEffectMode.pixelBudget(3840, 2160, max, large))
        assertEquals(max, FullscreenEffectMode.pixelBudget(3840, 2160, max, 0))
        assertEquals(1f / 3f, FullscreenEffectMode.fieldScale(3840, 2160, large), 1e-6f)
    }

    @Test fun novaRunsOneIntensityStepLower() {
        assertEquals(6f / 7f, NovaMode().beatGainScale, 1e-6f)
        assertEquals(1f, CubeMode().beatGainScale, 0f)
    }

    private class CountingDraw(width: Int, height: Int) : GLDraw(width, height) {
        var vertices = 0
        override fun setAdditiveBlend() = Unit
        override fun setNormalBlend() = Unit
        override fun rect(x: Float, y: Float, w: Float, h: Float, r: Float, g: Float, b: Float, a: Float) = Unit
        override fun line(x1: Float, y1: Float, x2: Float, y2: Float, r: Float, g: Float, b: Float, a: Float) = Unit
        override fun circle(cx: Float, cy: Float, radius: Float, r: Float, g: Float, b: Float, a: Float, filled: Boolean, segments: Int) {
            vertices += segments * if (filled) 3 else 2
        }
    }
}
