package com.androsaver.visualizer.modes

import com.androsaver.visualizer.AudioData
import com.androsaver.visualizer.GLDraw
import com.androsaver.visualizer.SilenceGate
import kotlin.math.*

/**
 * Psychedelic sacred-geometry mandala.
 * Seven concentric polygon rings, alternating rotation, web lines, neon spokes, central pulse.
 * Port of psysuals Yantra (v2.0.3); since psysuals 3.24 it eases to [SILENT_SPEED]
 * of its pace while the input is silent and back within about a second once music plays.
 */
class YantraMode : BaseMode() {

    override val name = "Yantra"

    private companion object {
        const val N_RINGS  = 7
        const val N_SPOKES = 24
        const val TAU      = (Math.PI * 2).toFloat()
        // Motion speed while the input is silent, relative to music playback.
        const val SILENT_SPEED = 0.3f
    }

    private val signs  = intArrayOf(1, -1, 1, -1, 1, -1, 1)
    private val rot    = FloatArray(N_RINGS)
    private val rvel   = FloatArray(N_RINGS)
    private val poff   = FloatArray(N_RINGS)
    private val pvel   = FloatArray(N_RINGS)
    private var hue    = 0f
    private var time   = 0f
    private val silence = SilenceGate()
    internal var speed = 1f; private set

    override fun reset() {
        hue = 0f; time = 0f; speed = 1f
        silence.reset()
        for (i in 0 until N_RINGS) {
            // Stagger initial rotations so rings aren't all aligned at tick 0.
            // All-zero start causes web lines to converge radially, making the
            // mandala look like one thick band for the first few seconds.
            rot[i] = i.toFloat() / N_RINGS * TAU
            rvel[i] = signs[i] * (0.010f + i * 0.003f)
            poff[i] = 0f; pvel[i] = 0f
        }
    }

    private fun ringVerts(ring: Int, r: Float, cx: Float, cy: Float): FloatArray {
        val n = 3 + ring
        val angle = rot[ring]
        val pts = FloatArray(n * 2)
        for (v in 0 until n) {
            pts[v * 2]     = cx + cos(v.toFloat() / n * TAU + angle) * r
            pts[v * 2 + 1] = cy + sin(v.toFloat() / n * TAU + angle) * r
        }
        return pts
    }

    /** Ease towards the silent pace or back to full speed, about a second either way. */
    internal fun updateSpeed(audio: AudioData) {
        val target = if (silence.update(audio)) SILENT_SPEED else 1f
        val step = if (audio.deltaSeconds.isFinite()) audio.deltaSeconds.coerceIn(0f, .1f) * 60f else 1f
        speed += (target - speed) * (1f - 0.95f.pow(step))
    }

    override fun draw(draw: GLDraw, audio: AudioData, tick: Int) {
        val beat = audio.beat
        val bass = beat
        val mid  = audio.mid
        val high = audio.treble
        updateSpeed(audio)
        hue += 0.005f * speed; time += (0.02f + mid * 0.05f + high * 0.03f) * speed
        val cx = draw.W / 2f; val cy = draw.H / 2f
        val maxR  = minOf(draw.W, draw.H) * 0.46f
        val safeR = minOf(cx, cy) - 6f   // hard ceiling — nothing draws outside the screen

        // Trail length driven by energy — loud/fast = long trails, quiet = short
        val energy = (bass + mid + high).coerceIn(0f, 1.5f) / 1.5f
        draw.fadeBlack((0.17f - energy * 0.13f).coerceAtLeast(0.04f))

        val bands = floatArrayOf(
            bass, (bass + mid) * 0.5f, mid,
            (mid + high) * 0.5f, high, (bass + high) * 0.5f,
            (mid + high) * 0.5f
        )

        // Physics update — near-static without audio, driven hard by energy and beat
        for (i in 0 until N_RINGS) {
            val e = minOf(bands[i], 1f)
            pvel[i] += bass * (0.24f + e * 0.12f) * speed
            pvel[i] += -poff[i] * 0.22f
            pvel[i] *= 0.65f
            poff[i] += pvel[i]
            rot[i]  += rvel[i] * (1f + e * 2.8f + bass * 1.2f + mid * 1.5f) * speed
        }

        // Collect ring vertices (high-frequency jitter added to ring radius)
        val allVerts = Array(N_RINGS) { i ->
            val baseR = maxR * (0.28f + i.toFloat() / (N_RINGS - 1) * 0.62f)
            val jitter = high * 6f * (i.toFloat() / N_RINGS)
            val r = (baseR * (1f + poff[i] * 0.38f) + jitter).coerceAtMost(safeR)
            ringVerts(i, r, cx, cy)
        }

        // Web lines between adjacent rings
        for (i in 0 until N_RINGS - 1) {
            val vOut = allVerts[i + 1]; val nOut = vOut.size / 2
            val vIn  = allVerts[i];    val nIn  = vIn.size / 2
            val e = minOf(bands[i], 1f)
            val h = (hue + i.toFloat() / N_RINGS * 0.5f) % 1f
            val c = GLDraw.hsl(h, l = 0.30f + e * 0.20f + mid * 0.10f)
            for (k in 0 until nOut) {
                val nearest = kotlin.math.round(k.toFloat() / nOut * nIn).toInt() % nIn
                draw.line(vOut[k * 2], vOut[k * 2 + 1],
                          vIn[nearest * 2], vIn[nearest * 2 + 1],
                          c[0], c[1], c[2], 0.6f)
            }
        }

        // Polygon rings outer → inner
        for (i in N_RINGS - 1 downTo 0) {
            val e = minOf(bands[i], 1f)
            val h = (hue + i.toFloat() / N_RINGS * 0.55f) % 1f
            val bright = 0.52f + e * 0.20f + mid * 0.15f
            val c = GLDraw.hsl(h, l = bright)
            draw.polygon(allVerts[i], c[0], c[1], c[2], 1f, filled = false)
            // Star connections (every 2nd vertex)
            val n = allVerts[i].size / 2
            if (n >= 5) {
                val sc = GLDraw.hsl(h, l = bright * 0.6f)
                for (k in 0 until n) {
                    val j = (k + 2) % n
                    draw.line(allVerts[i][k * 2], allVerts[i][k * 2 + 1],
                              allVerts[i][j * 2], allVerts[i][j * 2 + 1],
                              sc[0], sc[1], sc[2], 0.7f)
                }
            }
        }

        // Radial spokes
        val outerR = (maxR * (1.02f + bass * 0.20f + mid * 0.10f)).coerceAtMost(safeR)
        for (s in 0 until N_SPOKES) {
            val a = s.toFloat() / N_SPOKES * TAU + time * 0.22f +
                    sin(time * 2.4f + s * 0.85f) * (0.05f + mid * 0.15f)
            val spokeR = outerR + sin(time * 10f + s) * (high * 20f)
            val x2 = cx + cos(a) * spokeR
            val y2 = cy + sin(a) * spokeR
            val h = (hue + s.toFloat() / N_SPOKES * 0.35f + high * 0.2f) % 1f
            val lSpoke = 0.30f + bass * 0.30f + mid * 0.15f + high * 0.20f
            val c = GLDraw.hsl(h, l = lSpoke)
            draw.line(cx, cy, x2, y2, c[0], c[1], c[2], minOf(1f, beat * 1.755f))
        }

        // Central pulse — tiny accent dot, not dominant
        val cr = maxOf(2f, 4f + bass * 15f + mid * 5f)
        val cc = GLDraw.hsl(hue, l = 0.55f + bass * 0.25f + mid * 0.15f)
        draw.circle(cx, cy, cr, cc[0], cc[1], cc[2], 0.7f, segments = 16)
        val innerCr = maxOf(1f, cr / 3f * (1f + high * 0.5f))
        val ic = GLDraw.hsl((hue + 0.5f) % 1f, l = 0.75f)
        draw.circle(cx, cy, innerCr, ic[0], ic[1], ic[2], 0.6f, segments = 10)
    }
}


