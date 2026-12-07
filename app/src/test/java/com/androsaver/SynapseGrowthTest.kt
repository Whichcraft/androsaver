package com.androsaver

import com.androsaver.visualizer.AudioData
import com.androsaver.visualizer.GLDraw
import com.androsaver.visualizer.modes.SynapseMode
import org.junit.Assert.*
import org.junit.Test

/** Synapse grows with the music, prunes in quiet and keeps its overlays bounded. */
class SynapseGrowthTest {
    private class NoOpDraw(width: Int, height: Int) : GLDraw(width, height) {
        var rings = 0
        override fun setAdditiveBlend() = Unit
        override fun setNormalBlend() = Unit
        override fun rect(x: Float, y: Float, w: Float, h: Float, r: Float, g: Float, b: Float, a: Float) = Unit
        override fun line(x1: Float, y1: Float, x2: Float, y2: Float, r: Float, g: Float, b: Float, a: Float) = Unit
        override fun antiAliasedLine(x1: Float, y1: Float, x2: Float, y2: Float, r: Float, g: Float, b: Float, a: Float, width: Float) = Unit
        override fun particle(x: Float, y: Float, radius: Float, r: Float, g: Float, b: Float, a: Float) {
            assertTrue(x.isFinite() && y.isFinite())
        }
        override fun circle(cx: Float, cy: Float, radius: Float, r: Float, g: Float, b: Float, a: Float, filled: Boolean, segments: Int) {
            if (!filled) rings++
        }
    }

    @Test fun musicGrowsPastTheQuietSizeAndQuietPrunesItBack() {
        val mode = SynapseMode().also { it.reset() }
        val draw = NoOpDraw(640, 360)
        val loud = AudioData(mid = .8f, treble = .5f, deltaSeconds = 1f / 60f)
        for (tick in 0 until 60 * 60) {
            loud.beat = if (tick % 30 == 0) 1.2f else .4f
            mode.draw(draw, loud, tick)
            assertTrue(mode.ringCount <= SynapseMode.MAX_RINGS)
            assertTrue(mode.sparkCount <= SynapseMode.MAX_SPARKS)
        }
        val grown = mode.nNodes
        assertTrue("grown to $grown", grown > SynapseMode.QUIET_NODES + 10)
        assertTrue(grown <= SynapseMode.MAX_NODES)
        assertTrue(mode.sparkCount > 0 && draw.rings > 0)
        assertTrue(mode.signalEdgesValid())

        val quiet = AudioData(deltaSeconds = 1f / 60f)
        repeat(60 * 40) { mode.draw(draw, quiet, it) }
        assertTrue("pruned to ${mode.nNodes}", mode.nNodes < grown - 10)
        assertTrue(mode.nNodes >= SynapseMode.QUIET_NODES)
        assertTrue(mode.split < .01f)
        assertTrue(mode.signalEdgesValid())
        assertEquals(mode.nNodes * 3, mode.edgeCount)
    }

    @Test fun aStrongBeatLaunchesRingsAndAnRgbSplit() {
        val mode = SynapseMode().also { it.reset() }
        val draw = NoOpDraw(640, 360)
        mode.draw(draw, AudioData(deltaSeconds = 1f / 60f), 0)
        mode.draw(draw, AudioData(beat = 1.5f, deltaSeconds = 1f / 60f), 1)
        assertTrue(mode.split > .5f)
        assertTrue(mode.ringCount > 0)
    }
}
