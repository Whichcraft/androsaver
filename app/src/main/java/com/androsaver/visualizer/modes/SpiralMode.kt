package com.androsaver.visualizer.modes

import com.androsaver.visualizer.AudioData
import com.androsaver.visualizer.GLDraw
import kotlin.math.*

/**
 * SpiralMode — 3D particle spiral arms with depth and symmetry.
 * Port of Python class `Spiral` (psysuals 3.26).
 *
 * Travel per frame is smoothed, follows the frame step and stays under one
 * point spacing, so the dots stream instead of strobing. All arms share one
 * depth/path array; drawing allocates nothing.
 */
class SpiralMode : BaseMode() {

    override val name = "Spiral"

    companion object {
        private const val N_ARMS   = 6
        /** Dense enough that one frame's travel stays under a point spacing. */
        internal const val N_PTS   = 160
        private const val Z_FAR    = 10f
        private const val Z_NEAR   = 0.12f
        private const val RADIUS   = 1f
        private const val SPIN     = 1.6f
        private const val N_SYM    = 3
        private const val RING_STEP = 16
        private const val TAU = (PI * 2).toFloat()
        internal const val SPACING = (Z_FAR - Z_NEAR) / N_PTS
    }

    private var hue    = 0f
    private var time   = 0f
    private var scale  = 1f
    private var svel   = 0f
    /** Smoothed travel per 60 Hz frame. */
    internal var speed = .03f; private set

    // One depth row shared by every arm, as upstream's tiled array.
    private val z  = FloatArray(N_PTS)
    private val pt = FloatArray(N_PTS)
    private val order = IntArray(N_PTS)
    private val sx = FloatArray(N_ARMS * N_PTS)
    private val sy = FloatArray(N_ARMS * N_PTS)
    private val hues = FloatArray(N_ARMS * N_PTS)
    private val bright = FloatArray(N_PTS)
    private val nearT = FloatArray(N_PTS)
    private val sc = FloatArray(N_PTS)
    private val col = FloatArray(4)

    init { reset() }

    override fun reset() {
        hue = 0f; time = 0f; scale = 1f; svel = 0f; speed = .03f
        for (j in 0 until N_PTS) { z[j] = Z_NEAR + j * SPACING; pt[j] = z[j] }
    }

    /**
     * Advances the travel and the beat spring; returns this frame's travel.
     * The target speed is capped just under one point spacing.
     */
    internal fun advance(bass: Float, beat: Float, step: Float): Float {
        val target = minOf(.03f + bass * .03f + minOf(beat, 1.5f) * .03f, SPACING * .95f)
        speed += (target - speed) * (1f - .8f.pow(step))
        val dt = speed * step
        time += dt
        svel += beat * 0.48f
        svel += (1f - scale) * 0.25f
        svel *= 0.81f
        scale = maxOf(0.4f, scale + svel)
        for (j in 0 until N_PTS) {
            z[j] -= dt
            if (z[j] < Z_NEAR) { z[j] += Z_FAR; pt[j] = time + z[j] }
        }
        return dt
    }

    /**
     * Segments per circle, by radius. Twice the points per arm must still fit
     * the 262,144-vertex batch at 4K under loud beats (about 173k vertices).
     */
    internal fun segmentsFor(radius: Float): Int = (4f + radius * .3f).toInt().coerceIn(6, 12)

    override fun draw(draw: GLDraw, audio: AudioData, tick: Int) {
        val step = prepare(draw, audio).step
        // Shorter trails than the shared 48/255 floor gives: the arms stay
        // crisp instead of smearing into each other.
        draw.fadeBlackTimed(0.28f, step)

        val beat = audio.beat
        val W    = draw.W
        val H    = draw.H

        val fft = audio.fft
        var bass = 0f
        val bassBins = minOf(6, fft.size)
        for (i in 0 until bassBins) if (fft[i].isFinite()) bass += fft[i]
        if (bassBins > 0) bass /= bassBins

        hue = (hue + 0.007f + beat * 0.04f) % 1f
        advance(bass, beat, step)

        // Far to near: insertion sort on a nearly sorted, cyclically shifted row.
        for (j in 0 until N_PTS) {
            var k = j
            while (k > 0 && z[order[k - 1]] < z[j]) { order[k] = order[k - 1]; k-- }
            order[k] = j
        }

        val fov = minOf(W, H) * 0.72f
        for (k in 0 until N_PTS) {
            val j = order[k]
            val nt = maxOf(0f, 1f - z[j] / Z_FAR)
            nearT[k] = nt
            bright[k] = nt.pow(1.15f)
            sc[k] = fov / maxOf(z[j], 0.01f)
            val band = minOf((nt * fft.size * 0.55f).toInt(), fft.size - 1)
            val rMod = if (fft.isNotEmpty() && fft[band].isFinite()) fft[band] * 1.5f else 0f
            val r = (RADIUS + rMod) * scale
            val p = pt[j]
            val pcx = sin(p * 0.18f) * 0.25f
            val pcy = cos(p * 0.13f) * 0.20f
            for (arm in 0 until N_ARMS) {
                val angle = p * SPIN + arm.toFloat() / N_ARMS * TAU
                val i = arm * N_PTS + k
                sx[i] = (pcx + r * cos(angle)) * sc[k]
                sy[i] = (pcy + r * sin(angle)) * sc[k]
                hues[i] = (hue + arm.toFloat() / N_ARMS * 0.5f + nt * 1.3f) % 1f
            }
        }

        val cx0 = W / 2f
        val cy0 = H / 2f
        draw.setAdditiveBlend()

        for (sym in 0 until N_SYM) {
            val ang = sym.toFloat() / N_SYM * TAU
            val ca  = cos(ang); val sa = sin(ang)

            // Arm particles: halo + core, beat flash for near particles.
            for (arm in 0 until N_ARMS) {
                for (k in 0 until N_PTS) {
                    val i = arm * N_PTS + k
                    val rx = cx0 + sx[i] * ca - sy[i] * sa
                    val ry = cy0 + sx[i] * sa + sy[i] * ca
                    val rDot = maxOf(1f, minOf(sc[k] * 0.028f, 9f))
                    val h = hues[i]; val b = bright[k]

                    val halo = rDot * 3f + 1f
                    GLDraw.hsl(h, 1f, b * 0.20f, 1f, col)
                    draw.circle(rx, ry, halo, col[0], col[1], col[2], col[3], true, segmentsFor(halo))

                    GLDraw.hsl(h, 1f, minOf(b * 0.90f + 0.08f, 0.95f), 1f, col)
                    draw.circle(rx, ry, rDot, col[0], col[1], col[2], col[3], true, segmentsFor(rDot))

                    if (nearT[k] > 0.80f && beat > 0.35f) {
                        val fr = maxOf(3f, rDot * (2.2f + beat * 0.9f))
                        GLDraw.hsl(h, 1f, 0.96f, 1f, col)
                        draw.circle(rx, ry, fr, col[0], col[1], col[2], col[3], true, segmentsFor(fr))
                    }
                }
            }

            // Cross-ring bubbles at regular depth intervals.
            var k = 0
            while (k < N_PTS) {
                val rDot = maxOf(1f, minOf(sc[k] * 0.022f, 12f))
                for (arm in 0 until N_ARMS) {
                    val i = arm * N_PTS + k
                    val rx = cx0 + sx[i] * ca - sy[i] * sa
                    val ry = cy0 + sx[i] * sa + sy[i] * ca
                    val h = hues[i]; val b = bright[k]

                    GLDraw.hsl(h, 1f, b * 0.35f, 1f, col)
                    draw.circle(rx, ry, rDot * 4f, col[0], col[1], col[2], col[3], true, segmentsFor(rDot * 4f))

                    GLDraw.hsl(h, 1f, minOf(b * 0.85f + 0.10f, 0.92f), 1f, col)
                    draw.circle(rx, ry, rDot + 2f, col[0], col[1], col[2], col[3], true, segmentsFor(rDot + 2f))
                }
                k += RING_STEP
            }
        }

        draw.setNormalBlend()
    }

    private fun Float.pow(exp: Float): Float = this.toDouble().pow(exp.toDouble()).toFloat()
}
