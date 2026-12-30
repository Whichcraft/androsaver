package com.androsaver.visualizer.modes

import kotlin.math.pow

/**
 * A ring launched on each clear beat rise that travels and fades (psysuals 3.28
 * `field_engine.BeatRing`). [position] runs from [start] to [end] in whatever
 * unit the effect draws it in; [amp] is its brightness.
 */
internal class BeatRing(
    val start: Float,
    val end: Float,
    private val speed: Float,
    private val threshold: Float = .08f
) {
    var position = end; private set
    var amp = 0f; private set
    private var previous = 0f

    fun reset() { position = end; amp = 0f; previous = 0f }

    fun update(pulse: Float, dt: Float) {
        val rise = pulse - previous
        previous = pulse
        if (rise > threshold) {
            position = start
            amp = minOf(1.2f, amp * .5f + rise * 2f)
        }
        if (position < end) position += dt * speed
        amp *= .25f.pow(dt)
    }
}
