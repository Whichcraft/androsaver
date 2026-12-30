package com.androsaver

import com.androsaver.visualizer.AudioData
import com.androsaver.visualizer.GLDraw
import com.androsaver.visualizer.Intensity
import com.androsaver.visualizer.modes.CubeMode
import com.androsaver.visualizer.modes.HexLoomMode
import com.androsaver.visualizer.modes.LotusBloomMode
import com.androsaver.visualizer.modes.MagnetarMode
import com.androsaver.visualizer.modes.MoireWeaveMode
import com.androsaver.visualizer.modes.NovaWeaveMode
import com.androsaver.visualizer.modes.SpiralWeaveMode
import com.androsaver.visualizer.modes.SynapseMode
import com.androsaver.visualizer.modes.TesseractMode
import org.junit.Assert.*
import org.junit.Test

/** Contracts for the psysuals 3.28 changes ported to Android. */
class Psysuals328Test {
    private class NoOpDraw(width: Int, height: Int) : GLDraw(width, height) {
        override fun fadeBlack(alpha: Float) = Unit
        override fun setAdditiveBlend() = Unit
        override fun setNormalBlend() = Unit
        override fun rect(x: Float, y: Float, w: Float, h: Float, r: Float, g: Float, b: Float, a: Float) = Unit
        override fun circle(cx: Float, cy: Float, radius: Float, r: Float, g: Float, b: Float, a: Float, filled: Boolean, segments: Int) = Unit
        override fun particle(x: Float, y: Float, radius: Float, r: Float, g: Float, b: Float, a: Float) = Unit
        override fun line(x1: Float, y1: Float, x2: Float, y2: Float, r: Float, g: Float, b: Float, a: Float) {
            assertTrue(x1.isFinite() && y1.isFinite() && x2.isFinite() && y2.isFinite())
        }
        override fun antiAliasedLine(x1: Float, y1: Float, x2: Float, y2: Float, r: Float, g: Float, b: Float, a: Float, width: Float) = Unit
    }

    // ── Intensity levels ──────────────────────────────────────────────────────

    @Test fun levelFiveIsTheTunedDefaultAndTheEndsComeFromTheMeasuredRange() {
        assertEquals(.15f, Intensity.levelGain("Cube", 1), 2e-3f)
        assertEquals(.324f, Intensity.levelGain("Cube", 3), 2e-3f)
        assertEquals(.7f, Intensity.levelGain("Cube", 5), 1e-6f)
        assertEquals(1.061f, Intensity.levelGain("Cube", 8), 2e-3f)
        assertEquals(1.4f, Intensity.levelGain("Cube", 10), 2e-3f)
        // Nova declares a lower default gain; level 5 is that default.
        assertEquals(.3f, Intensity.levelGain("Nova", 1, .6f), 2e-3f)
        assertEquals(.6f, Intensity.levelGain("Nova", 5, .6f), 1e-6f)
        assertEquals(1.0f, Intensity.levelGain("Nova", 10, .6f), 2e-3f)
        // Effects without a measured entry use the default range.
        assertEquals(.2f, Intensity.levelGain("Unknown", 1), 2e-3f)
        assertEquals(1.6f, Intensity.levelGain("Unknown", 10), 2e-3f)
        // Levels outside 1..10 are clamped.
        assertEquals(Intensity.levelGain("Cube", 1), Intensity.levelGain("Cube", -3), 0f)
        assertEquals(Intensity.levelGain("Cube", 10), Intensity.levelGain("Cube", 99), 0f)
    }

    @Test fun levelsRiseStrictlyAndRoundTripForEveryEffect() {
        val names = listOf("Yantra", "Cube", "TriFlux", "Lissajous", "Nova", "FlowField",
            "Synapse", "ChromaWeave", "BranchesWeave", "SpiralWeave", "NovaWeave", "HexLoom", "MoireWeave", "LotusBloom",
            "Spectrum", "Waterfall", "Unknown")
        for (name in names) {
            val default = if (name == "Nova") .6f else Intensity.DEFAULT_GAIN
            var previous = 0f
            for (level in 1..Intensity.LEVELS) {
                val gain = Intensity.levelGain(name, level, default)
                assertTrue("$name level $level", gain > previous)
                assertEquals("$name level $level", level, Intensity.gainLevel(name, gain, default))
                previous = gain
            }
            assertTrue("$name stays within the gain limits", previous <= 2f)
        }
        assertEquals(1, Intensity.gainLevel("Cube", 0f))
        assertEquals(10, Intensity.gainLevel("Cube", 5f))
        assertEquals(Intensity.DEFAULT_LEVEL, Intensity.gainLevel("Cube", Float.NaN))
    }

    @Test fun levelFiveKeepsTheFormerDefaultResponseAndBandsScaleGently() {
        // Android's default beat multiplier was 0.5 (Low); level 5 keeps it.
        assertEquals(.5f, Intensity.beatMultiplier(Intensity.levelGain("Cube", 5)), 1e-6f)
        assertEquals(.5f * 6f / 7f, Intensity.beatMultiplier(Intensity.levelGain("Nova", 5, .6f)), 1e-6f)
        assertEquals(1f, Intensity.bandScale(.7f), 1e-6f)
        assertEquals(1f, Intensity.bandScale(.6f, .6f), 1e-6f)
        assertEquals(.5f, Intensity.bandScale(Intensity.levelGain("Cube", 1)), 1e-6f)
        assertEquals(1.4142f, Intensity.bandScale(Intensity.levelGain("Cube", 10)), 2e-3f)
        assertEquals(1.5f, Intensity.bandScale(Intensity.levelGain("Lissajous", 10)), 1e-6f)
        assertEquals(.5f, Intensity.bandScale(0f), 0f)
    }

    @Test fun formerFiveStepSettingMapsToItsNearestLevel() {
        // Off, Low (the former default), Medium, High, Max.
        assertEquals(listOf(1, 5, 9, 10, 10),
            listOf(0f, .5f, 1f, 1.5f, 2f).map { Intensity.levelFromLegacyMultiplier(it) })
        assertEquals(5, Intensity.parseLevel(null))
        assertEquals(5, Intensity.parseLevel("loud"))
        assertEquals(10, Intensity.parseLevel("12"))
        assertEquals(1, Intensity.parseLevel("0"))
        assertEquals(7, Intensity.parseLevel("7"))
    }

    // ── New field effects ─────────────────────────────────────────────────────

    @Test fun spiralWeaveJumpsOutwardOnABeatRiseAndLaunchesARing() {
        val mode = SpiralWeaveMode().also { it.reset() }
        val draw = GLDraw(320, 180)
        val audio = AudioData()
        repeat(30) { mode.advance(draw, audio) }
        assertEquals(1f, mode.scale, 1e-4f)
        assertEquals(0f, mode.ring.amp, 0f)
        audio.beat = 1.2f; audio.mid = 1.5f
        mode.advance(draw, audio)
        assertTrue("the spring throws the vortex outward", mode.scale > 1f)
        assertTrue("beat rise launches a ring", mode.ring.amp > 0f)
        repeat(600) {
            audio.beat = if (it % 20 == 0) 1.5f else 0f
            mode.advance(draw, audio)
            assertTrue(mode.scale in SpiralWeaveMode.SCALE_MIN..SpiralWeaveMode.SCALE_MAX)
            assertTrue(mode.travel >= 0f && mode.travel < SpiralWeaveMode.TRAVEL_WRAP)
        }
        assertTrue("mids wind the arms tighter (${mode.twist})", mode.twist > 1.8f)
        val quiet = AudioData()
        repeat(900) { mode.advance(draw, quiet) }
        assertEquals(1f, mode.scale, 1e-2f)
        assertEquals(1.1f, mode.twist, .05f)
        assertTrue(mode.ring.position >= SpiralWeaveMode.RING_END)
        assertEquals(11, mode.uniforms.size)
    }

    @Test fun novaWeaveThrowsItsRingsOutwardInnerFirstAndStaysBounded() {
        val mode = NovaWeaveMode().also { it.reset() }
        val draw = GLDraw(320, 180)
        val audio = AudioData()
        repeat(10) { mode.advance(draw, audio) }
        for (i in 0 until NovaWeaveMode.RINGS) assertEquals(0f, mode.off[i], 0f)
        audio.beat = 1.5f; audio.mid = 1f; audio.treble = 1f
        mode.advance(draw, audio)
        assertTrue("the inner ring is kicked first", mode.off[0] > mode.off[3])
        assertTrue(mode.off[3] >= 0f)
        repeat(600) {
            audio.beat = if (it % 15 == 0) 1.5f else 0f
            mode.advance(draw, audio)
            for (i in 0 until NovaWeaveMode.RINGS) {
                assertTrue(mode.off[i] in NovaWeaveMode.OFF_MIN..NovaWeaveMode.OFF_MAX)
                assertTrue(mode.rot[i] >= 0f && mode.rot[i] <= (2.0 * Math.PI).toFloat())
                assertTrue(mode.amp[i] in 0f..1.5f)
            }
        }
        assertTrue("ring heights follow their bands", mode.amp[1] > .5f && mode.amp[2] > .5f)
        // Vector uniforms share the mode's arrays, so the shader sees every update.
        assertSame(mode.rot, mode.uniforms.getValue("u_rot"))
        assertEquals(4, mode.uniforms.getValue("u_off").size)
        val quiet = AudioData()
        repeat(900) { mode.advance(draw, quiet) }
        for (i in 0 until NovaWeaveMode.RINGS) assertEquals(0f, mode.off[i], 1e-2f)
    }

    @Test fun hexLoomCellsSwellWithBassAndTheDriftWraps() {
        val mode = HexLoomMode().also { it.reset() }
        val draw = GLDraw(320, 180)
        val loud = AudioData(beat = 1.5f, mid = 1f)
        mode.advance(draw, loud)
        assertTrue("beat rise launches a wave", mode.ring.amp > 0f)
        repeat(3600) {
            mode.advance(draw, loud)
            assertTrue(mode.drift[0] >= 0f && mode.drift[0] < HexLoomMode.DRIFT_WRAP_X)
            assertTrue(mode.drift[1] >= 0f && mode.drift[1] < HexLoomMode.DRIFT_WRAP_Y)
        }
        assertTrue("a lower zoom shows larger cells (${mode.zoom})", mode.zoom < 1f)
        val quiet = AudioData()
        repeat(900) { mode.advance(draw, quiet) }
        assertEquals(HexLoomMode.REST_ZOOM, mode.zoom, .02f)
        assertEquals(2, mode.uniforms.getValue("u_drift").size)
    }

    @Test fun moireWeavePolesMoveApartWithBassAndTravelWraps() {
        val mode = MoireWeaveMode().also { it.reset() }
        val draw = GLDraw(320, 180)
        val quiet = AudioData()
        repeat(600) { mode.advance(draw, quiet) }
        val rest = mode.separation
        assertTrue("poles breathe around the rest separation ($rest)", rest in .23f..(.37f))
        val loud = AudioData(beat = 1.5f, mid = 1.5f)
        repeat(900) {
            mode.advance(draw, loud)
            assertTrue(mode.travel >= 0f && mode.travel < MoireWeaveMode.TRAVEL_WRAP)
        }
        assertTrue("bass pushes the poles apart (${mode.separation})", mode.separation > .44f)
        assertTrue(mode.separation < .62f)
    }

    @Test fun lotusBloomOpensWithBassAndSendsABloomOfLight() {
        val mode = LotusBloomMode().also { it.reset() }
        val draw = GLDraw(320, 180)
        val quiet = AudioData()
        repeat(600) { mode.advance(draw, quiet) }
        assertTrue("the flower breathes by itself (${mode.bloom})", mode.bloom in .1f..(.6f))
        assertEquals(0f, mode.ring.amp, 1e-3f)
        val loud = AudioData(beat = 1.5f, mid = 1f)
        mode.advance(draw, loud)
        assertTrue("beat rise launches the bloom", mode.ring.amp > 0f)
        repeat(900) {
            mode.advance(draw, loud)
            assertTrue(mode.turn >= 0f && mode.turn < LotusBloomMode.TURN_WRAP)
        }
        assertTrue("bass opens the petals (${mode.bloom})", mode.bloom > .9f)
        assertTrue(mode.bloom <= LotusBloomMode.OPEN_MAX + 1e-4f)
    }

    // ── Changed effects ───────────────────────────────────────────────────────

    @Test fun cubeTumblesLivelyWithinItsCapsAndKeepsABoundedSatelliteTrail() {
        val calm = CubeMode().also { it.reset() }
        repeat(600) { calm.advanceMotion(0f, 0f, 0f, 0f, 1f) }
        assertTrue("steady tumble (${calm.rotationVelocity})", calm.rotationVelocity in .015f..(.022f))

        val kicked = CubeMode().also { it.reset() }
        var spin = 0f; var size = 0f
        repeat(300) {
            kicked.advanceMotion(if (it % 30 == 0) 2f else 0f, 1f, 1f, 1f, 1f)
            spin = maxOf(spin, kicked.rotationVelocity); size = maxOf(size, kicked.currentScale)
        }
        assertEquals("beat rises swing the spin up to its cap", CubeMode.SPIN_CAP_Y, spin, 1e-6f)
        assertTrue("size is capped ($size)", size > 1.12f && size <= CubeMode.SCALE_CAP)

        val mode = CubeMode().also { it.reset() }
        val draw = NoOpDraw(640, 360)
        repeat(100) {
            mode.draw(draw, AudioData(beat = if (it % 20 == 0) 1.5f else 0f), it)
            assertTrue(mode.satTrailCount <= CubeMode.SAT_TRAIL)
        }
        assertEquals(CubeMode.SAT_TRAIL, mode.satTrailCount)
        // Old positions belong to another canvas size.
        draw.W = 320; draw.H = 180
        mode.draw(draw, AudioData(), 100)
        assertEquals(1, mode.satTrailCount)
    }

    @Test fun tesseractKeepsTwentyFourFramesForEightEchoesAndVertexRibbons() {
        assertEquals(8, TesseractMode.TRAIL_FRAMES / TesseractMode.TRAIL_STRIDE)
        val mode = TesseractMode().also { it.reset() }
        val draw = NoOpDraw(640, 360)
        repeat(10) { mode.draw(draw, AudioData(), it) }
        assertEquals(10, mode.trailCount)
        repeat(90) { mode.draw(draw, AudioData(beat = 1f, mid = 1f, treble = 1f), it) }
        assertEquals(TesseractMode.TRAIL_FRAMES + 1, mode.trailCount)
    }

    @Test fun magnetarBodiesPulseWithTheBeatTheSinkAMomentLater() {
        val mode = MagnetarMode().also { it.reset() }
        val w = 320f; val h = 240f
        repeat(30) { mode.advance(w, h, 0f, 1f) }
        assertEquals(1f, mode.bodyScale(), 1e-4f)
        assertEquals(0f, mode.bodyFlare(mode.bodyScale()), 0f)
        repeat(3) { mode.advance(w, h, 1f, 1f) }
        assertTrue("the source swells (${mode.bodyScale()})", mode.bodyScale() > 1.4f)
        assertTrue("the sink follows later and weaker", mode.bodyScale(sink = true) < mode.bodyScale())
        assertTrue(mode.bodyScale(sink = true) > 1f)
        assertTrue("a pulse also flares", mode.bodyFlare(mode.bodyScale()) > .5f)
        repeat(60) {
            mode.advance(w, h, 6f, 1f)
            assertTrue(mode.bodyScale() <= 1f + MagnetarMode.PULSE_GROW + .06f)
            assertTrue(mode.bodyScale(sink = true) <= mode.bodyScale() + 1e-4f)
        }
        repeat(120) { mode.advance(w, h, 0f, 1f) }
        assertEquals("the bodies settle", 1f, mode.bodyScale(), 1e-3f)
        assertEquals(1f, mode.bodyScale(sink = true), 1e-3f)
    }

    @Test fun synapseShrinksToASparseNetworkInSilence() {
        val mode = SynapseMode().also { it.reset() }
        val draw = NoOpDraw(640, 360)
        val quiet = AudioData(deltaSeconds = 1f / 60f)
        repeat(60 * 30) { mode.draw(draw, quiet, it) }
        // Idle signal traffic may lift the target by a node or two at most.
        assertTrue("target ${mode.targetNodes}", mode.targetNodes < SynapseMode.QUIET_NODES + 3f)
        assertTrue("sparse in silence (${mode.nNodes})",
            mode.nNodes in SynapseMode.QUIET_NODES..SynapseMode.QUIET_NODES + SynapseMode.SHRINK_MARGIN + 3)
        assertTrue(mode.signalEdgesValid())
        assertEquals(mode.nNodes * 3, mode.edgeCount)
    }

    @Test fun synapseAimsForItsFullSizeInBusyPassages() {
        val mode = SynapseMode().also { it.reset() }
        val draw = NoOpDraw(640, 360)
        val loud = AudioData(mid = 1.2f, treble = .5f, deltaSeconds = 1f / 60f)
        for (tick in 0 until 60 * 60) {
            loud.beat = if (tick % 30 == 0) 1.5f else .8f
            mode.draw(draw, loud, tick)
            assertTrue(mode.nNodes <= SynapseMode.MAX_NODES)
        }
        assertEquals(SynapseMode.MAX_NODES.toFloat(), mode.targetNodes, 0f)
        assertTrue("grown to ${mode.nNodes}", mode.nNodes > SynapseMode.MAX_NODES - 10)
    }
}
