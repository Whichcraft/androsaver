package com.androsaver

import com.androsaver.visualizer.AudioData
import com.androsaver.visualizer.GLDraw
import com.androsaver.visualizer.SilenceGate
import com.androsaver.visualizer.VisualizerSelection
import com.androsaver.visualizer.modes.CubeMode
import com.androsaver.visualizer.modes.FerrofluidMode
import com.androsaver.visualizer.modes.FlowFieldMode
import com.androsaver.visualizer.modes.MandalaLoomMode
import com.androsaver.visualizer.modes.PrismTideMode
import com.androsaver.visualizer.modes.TesseractMode
import com.androsaver.visualizer.modes.YantraMode
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.sin

/** Contracts for the psysuals 3.24 changes ported to Android. */
class Psysuals324Test {
    private fun loud(): AudioData = AudioData().also { audio ->
        for (i in audio.waveform.indices) audio.waveform[i] = 0.2f * sin(i * 0.3f)
        audio.fft.fill(0.05f)
    }

    @Test fun silenceGateUsesHysteresis() {
        val gate = SilenceGate()
        assertTrue("starts silent", gate.isSilent)
        val music = loud()
        assertTrue("one loud frame is not enough", gate.update(music))
        assertFalse(gate.update(music))
        val quiet = AudioData(deltaSeconds = 0.05f)
        repeat(2) { gate.update(quiet) }
        assertFalse("0.1 s of quiet keeps the music state", gate.isSilent)
        gate.update(quiet)
        assertTrue("0.15 s of quiet turns silent", gate.isSilent)
        val broken = AudioData().also { it.fft[0] = Float.NaN }
        gate.update(music); gate.update(broken); gate.update(music)
        assertTrue("non-finite input resets the loud count", gate.isSilent)
    }

    @Test fun yantraSlowsToThirtyPercentInSilenceAndRecoversInAboutASecond() {
        val mode = YantraMode().also { it.reset() }
        val silent = AudioData()
        repeat(120) { mode.updateSpeed(silent) }
        assertEquals(YantraModeSilentSpeed, mode.speed, 0.01f)
        val music = loud()
        repeat(60) { mode.updateSpeed(music) }
        assertTrue("speed ${mode.speed} recovers within about a second", mode.speed > 0.9f)
    }

    @Test fun ferrofluidSpikesMoveInSilenceAndKicksFollowTheRise() {
        val mode = FerrofluidMode().also { it.reset() }
        repeat(60) { mode.advanceSpikes(0f, 0f, 0f, 1f) }
        // psysuals 3.26 slowed the clock to about a third: 0.7 units per second in silence.
        assertTrue("spikes keep moving in silence", mode.spikeTime > .6f)
        assertEquals(.15f, mode.sway, 1e-6f)

        val small = FerrofluidMode().also { it.reset() }
        val large = FerrofluidMode().also { it.reset() }
        small.advanceSpikes(.1f, 0f, 0f, 1f)
        large.advanceSpikes(.8f, 0f, 0f, 1f)
        assertTrue("a small beat still kicks", small.bounceLevel > 0f)
        assertEquals("kicks scale with the rise", 8f, large.bounceLevel / small.bounceLevel, 1e-3f)

        val held = FerrofluidMode().also { it.reset() }
        repeat(400) { held.advanceSpikes(.8f, 0f, 0f, 1f) }
        assertEquals("a held beat rings down", 0f, held.bounceLevel, 1e-3f)
        val busy = FerrofluidMode().also { it.reset() }
        repeat(60) { busy.advanceSpikes(1f, 1f, 1f, 1f) }
        assertTrue("louder music speeds the spike clock", busy.spikeTime > mode.spikeTime * 2f)
        // psysuals 3.26: sway is capped at .35 and eases there gradually.
        assertTrue("sway eases towards its cap (${busy.sway})", busy.sway in .3f..(.35f + 1e-6f))
    }

    @Test fun cubeKicksOnBeatRisesWithinTheCapsAndSpinsCalmlyInSilence() {
        val mode = CubeMode().also { it.reset() }
        repeat(600) { mode.advanceMotion(0f, 0f, 0f, 0f, 1f) }
        assertTrue("calm steady spin (${mode.rotationVelocity})", mode.rotationVelocity < .045f)
        assertEquals(1f, mode.currentScale, 1e-3f)

        var peak = 0f
        repeat(300) { mode.advanceMotion(2f, 1f, 1f, 1f, 1f); peak = maxOf(peak, mode.currentScale) }
        assertTrue("the beat rise bumps the scale ($peak)", peak > 1.1f)
        // Android runs the cube calmer than psysuals 3.28 (size cap 1.25).
        assertTrue(peak <= CubeMode.SCALE_CAP)
        assertTrue(mode.rotationVelocity <= CubeMode.SPIN_CAP_Y)
        assertEquals("a held beat settles at the bass rest size", 1.08f, mode.currentScale, 1e-3f)
    }

    @Test fun tesseractFillsTheSameShareOnEveryDisplayAndClearsEachFrame() {
        listOf(1920 to 1080, 3840 to 2160, 1080 to 1920, 320 to 240).forEach { (w, h) ->
            val draw = RecordingDraw(w, h)
            val mode = TesseractMode().also { it.reset() }
            repeat(400) { mode.draw(draw, AudioData(), it) }
            val extent = mode.screenExtent(w, h)
            // Upstream: about 80-90 % of half the shorter side; the estimate lags the rotation.
            assertTrue("${w}x$h extent $extent", extent in .62f..TesseractMode.TARGET_EXTENT * 1.25f)
            assertEquals("cleared every frame", 1f, draw.firstFade, 0f)
            assertEquals(TesseractMode.TRAIL_FRAMES + 1, mode.trailCount)
        }
    }

    @Test fun flowFieldParticleCountFollowsTheInternalTrailNotTheDisplay() {
        val at1080 = FlowFieldMode.particleTarget(1920f, 1080f)
        assertEquals(25000, at1080)
        assertEquals(at1080, FlowFieldMode.particleTarget(2560f, 1440f))
        assertEquals(at1080, FlowFieldMode.particleTarget(3840f, 2160f))
        assertTrue(FlowFieldMode.particleTarget(1280f, 720f) in 8000..at1080)
        assertEquals(6, FlowFieldMode.renderDiv(3840f, 2160f))
    }

    @Test fun mandalaLoomLaunchesAGoldRingOnBeatRisesThatTravelsAndFades() {
        val mode = MandalaLoomMode().also { it.reset() }
        val draw = GLDraw(320, 180)
        val audio = AudioData()
        repeat(30) { mode.advance(draw, audio) }
        assertEquals(0f, mode.ringAmp, 0f)
        audio.beat = 1.2f
        mode.advance(draw, audio)
        assertTrue("beat rise launches a ring", mode.ringAmp > 0f)
        repeat(60) { mode.advance(draw, audio) }
        assertTrue("a held beat does not relaunch", mode.ring > MandalaLoomMode.RING_START + .5f)
        audio.beat = 0f
        repeat(600) { mode.advance(draw, audio) }
        assertTrue(mode.ring >= MandalaLoomMode.RING_END)
        assertTrue(mode.ringAmp < .01f)
    }

    @Test fun prismTideBassDeepensTheSwellMidsOpenTheSplitAndDriftWraps() {
        val mode = PrismTideMode().also { it.reset() }
        val draw = GLDraw(320, 180)
        val audio = AudioData(beat = 1.5f, mid = 1.5f)
        repeat(1200) { mode.advance(draw, audio) }
        assertTrue("swell ${mode.swell}", mode.swell > .9f)
        assertTrue("split ${mode.split}", mode.split > .45f && mode.split <= .53f + 1e-4f)
        val quiet = AudioData()
        repeat(1200) { mode.advance(draw, quiet) }
        assertTrue(mode.swell < .05f)
        assertEquals(.08f, mode.split, .01f)
        assertTrue(mode.drift in 0f..PrismTideMode.DRIFT_PERIOD)
    }

    @Test fun savedMyceliumSelectionMovesToYantra() {
        val all = setOf("Yantra", "Cube", "MandalaLoom")
        val known = setOf("Yantra", "Cube", "Mycelium", "MandalaLoom")
        assertEquals(setOf("Yantra"), VisualizerSelection.enabled(setOf("Mycelium"), known, all))
        assertEquals(setOf("Cube", "Yantra"), VisualizerSelection.enabled(setOf("Cube", "Mycelium"), known, all))
        assertEquals(setOf("Cube"), VisualizerSelection.enabled(setOf("Cube"), known, all))
    }

    private class RecordingDraw(width: Int, height: Int) : GLDraw(width, height) {
        var firstFade = -1f
        override fun fadeBlack(alpha: Float) { if (firstFade < 0f) firstFade = alpha }
        override fun setAdditiveBlend() = Unit
        override fun setNormalBlend() = Unit
        override fun rect(x: Float, y: Float, w: Float, h: Float, r: Float, g: Float, b: Float, a: Float) = Unit
        override fun circle(cx: Float, cy: Float, radius: Float, r: Float, g: Float, b: Float, a: Float, filled: Boolean, segments: Int) = Unit
        override fun line(x1: Float, y1: Float, x2: Float, y2: Float, r: Float, g: Float, b: Float, a: Float) = Unit
        override fun antiAliasedLine(x1: Float, y1: Float, x2: Float, y2: Float, r: Float, g: Float, b: Float, a: Float, width: Float) = Unit
    }

    private companion object { const val YantraModeSilentSpeed = 0.3f }
}
