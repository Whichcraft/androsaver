package com.androsaver

import com.androsaver.visualizer.AudioData
import com.androsaver.visualizer.GLDraw
import com.androsaver.visualizer.Intensity
import com.androsaver.visualizer.VisualizerSelection
import com.androsaver.visualizer.modes.BranchesWeaveMode
import com.androsaver.visualizer.modes.TriFluxMode
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.atan2

/** psysuals 3.29: Branches Weave, Spiral replaced by Spiral Weave, TriFlux spin. */
class Psysuals329Test {
    private fun run(frames: Int, audio: (Int) -> AudioData): BranchesWeaveMode {
        val mode = BranchesWeaveMode().also { it.reset() }
        val draw = GLDraw(640, 360)
        repeat(frames) { mode.advance(draw, audio(it).also { a -> a.deltaSeconds = 1f / 60f }) }
        return mode
    }

    @Test fun branchesWeaveBreathesWithBassOpensWithMidsAndStaysBounded() {
        val quiet = run(180) { AudioData() }
        val loud = run(180) { AudioData(fft = FloatArray(512) { 2f }, beat = 1.5f, mid = 1.5f, treble = 1.5f) }
        assertEquals(BranchesWeaveMode.TRUNK_REST, quiet.trunk, .01f)
        assertTrue("bass lengthens the trunks (${loud.trunk})", loud.trunk > quiet.trunk + .02f)
        assertTrue(loud.trunk <= BranchesWeaveMode.TRUNK_MAX + 1e-6f)
        assertTrue("mids open the forks (${loud.spread})", loud.spread > quiet.spread + .03f)
        for (mode in listOf(quiet, loud)) {
            assertTrue(mode.travel >= 0f && mode.travel < BranchesWeaveMode.TRAVEL_WRAP)
            val rot = mode.uniforms.getValue("u_rot")
            // Both fork rotations are unit vectors with a forward opening angle.
            assertEquals(1f, rot[0] * rot[0] + rot[1] * rot[1], 1e-4f)
            assertEquals(1f, rot[2] * rot[2] + rot[3] * rot[3], 1e-4f)
            assertTrue(atan2(rot[1], rot[0]) in .2f..(1.2f))
            mode.uniforms.values.forEach { values -> values.forEach { assertTrue(it.isFinite()) } }
        }
    }

    @Test fun branchesWeaveBeatSendsAPulseAlongTheTree() {
        val mode = run(40) { AudioData(fft = FloatArray(512) { 1f }, beat = if (it == 30) 1.5f else 0f) }
        assertTrue("pulse is travelling (${mode.ring.position})", mode.ring.position < BranchesWeaveMode.RING_END)
        assertTrue(mode.ring.amp > 0f)
    }

    @Test fun savedSpiralSelectionsMoveToSpiralWeave() {
        val all = setOf("Yantra", "SpiralWeave", "BranchesWeave")
        val known = setOf("Yantra", "Spiral", "SpiralWeave")
        assertEquals("SpiralWeave", VisualizerSelection.REPLACED["Spiral"])
        // The new effect is added; the removed one resolves to its replacement.
        assertEquals(setOf("SpiralWeave", "BranchesWeave"), VisualizerSelection.enabled(setOf("Spiral"), known, all))
        assertEquals(.7f, Intensity.levelGain("BranchesWeave", 5), 1e-6f)
        assertEquals(1.4f, Intensity.levelGain("BranchesWeave", 10), 2e-3f)
    }

    @Test fun triFluxLargeTrianglesTurnFasterWithTheMusic() {
        assertEquals(TriFluxMode.SPIN_QUIET, TriFluxMode.spinTarget(0f, 0f, 0f), 1e-6f)
        assertTrue(TriFluxMode.spinTarget(1f, 1f, 1f) > .03f)
        assertTrue(TriFluxMode.spinTarget(1f, 0f, 0f) > TriFluxMode.spinTarget(.2f, 0f, 0f))
        assertTrue(TriFluxMode.spinTarget(9f, 9f, 9f) <= TriFluxMode.SPIN_MAX)
    }
}
