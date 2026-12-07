package com.androsaver.visualizer.modes

import com.androsaver.visualizer.AudioData
import com.androsaver.visualizer.GLDraw
import com.androsaver.visualizer.VisualizerRenderTuning
import kotlin.math.*

/**
 * Audio-reactive wireframe projection of a rotating four-dimensional cube.
 *
 * psysuals 3.24: the frame is cleared every frame and the only trail is three faint,
 * spaced echoes. The shape is zoomed so it fills about [TARGET_EXTENT] of half the
 * shorter screen side; the size estimate excludes the beat pulse and adapts over about
 * two seconds, so beats still bump it. Edges are shaded by depth in the fourth
 * dimension: far ones dim and thin, near ones bright and thick.
 */
class TesseractMode : BaseMode() {
    override val name = "Tesseract"

    internal companion object {
        const val VERTICES = 16
        const val EDGES = 32
        // Frames kept, and the spacing of the echoes replayed from them.
        const val TRAIL_FRAMES = 6
        const val TRAIL_STRIDE = 2
        const val TARGET_EXTENT = 0.78f
        private const val MARGIN = 0.02f
        private const val PULSE_SIZE = 0.08f
    }

    private val projected = FloatArray(VERTICES * 2)
    private val wDepth = FloatArray(VERTICES)
    private var angleXY = 0f
    private var angleXW = 0f
    private var angleYZ = 0f
    private var hue = 0f
    private var beatPrevious = 0f
    private var pulse = 0f
    /** Smoothed unzoomed extent as a share of half the frame; NaN until measured. */
    internal var extent = Float.NaN; private set

    // Edge list (vertex pairs differing in one bit), sorted back to front each frame.
    private val edgeA = IntArray(EDGES)
    private val edgeB = IntArray(EDGES)
    private val order = IntArray(EDGES)
    private val near = FloatArray(EDGES)

    private val trailPts = Array(TRAIL_FRAMES + 1) { FloatArray(VERTICES * 2) }
    private var trailHead = 0
    internal var trailCount = 0; private set

    init {
        var e = 0
        for (i in 0 until VERTICES) for (bit in intArrayOf(1, 2, 4, 8)) {
            if (i and bit != 0) continue
            edgeA[e] = i; edgeB[e] = i or bit; e++
        }
    }

    override fun reset() {
        angleXY = 0f
        angleXW = 0f
        angleYZ = 0f
        hue = 0f
        beatPrevious = 0f
        pulse = 0f
        extent = Float.NaN
        trailHead = 0
        trailCount = 0
    }

    /** The on-screen extent of the current frame as a share of half the frame. */
    internal fun screenExtent(width: Int, height: Int): Float {
        var e = 0f
        for (i in 0 until VERTICES) {
            e = maxOf(e, abs(projected[i * 2] - width * .5f) / (width * .5f),
                abs(projected[i * 2 + 1] - height * .5f) / (height * .5f))
        }
        return e
    }

    override fun draw(draw: GLDraw, audio: AudioData, tick: Int) {
        // Cleared every frame: old lines never pile up into a smear.
        draw.fadeBlack(1f)
        val step = if (audio.deltaSeconds.isFinite()) audio.deltaSeconds.coerceIn(0f, .1f) * 60f else 1f
        val bass = if (audio.beat.isFinite()) audio.beat.coerceIn(0f, 1.5f) else 0f
        val mid = if (audio.mid.isFinite()) audio.mid.coerceIn(0f, 4f) else 0f
        val treble = if (audio.treble.isFinite()) audio.treble.coerceIn(0f, 4f) else 0f
        if (bass > 0.7f && beatPrevious <= 0.7f) pulse = 1f
        beatPrevious = bass
        pulse = maxOf(0f, pulse - 0.035f)

        // The two rotation planes respond independently to bass and mids.
        angleXY += 0.008f + bass * 0.035f + treble * 0.004f
        angleXW += 0.005f + mid * 0.018f + bass * 0.012f
        angleYZ += 0.003f + treble * 0.012f
        hue = (hue + 0.0015f + treble * 0.0015f) % 1f

        val w = draw.W.toFloat(); val h = draw.H.toFloat()
        val halfW = w * .5f; val halfH = h * .5f
        val unit = minOf(w, h)
        val perspective = 3.6f + mid * 0.12f
        var raw = 0f
        var wMax = 1e-3f
        for (i in 0 until VERTICES) {
            var x = if (i and 1 == 0) -1f else 1f
            var y = if (i and 2 == 0) -1f else 1f
            var z = if (i and 4 == 0) -1f else 1f
            var v = if (i and 8 == 0) -1f else 1f
            var c = cos(angleXY); var s = sin(angleXY)
            var t = x * c - y * s; y = x * s + y * c; x = t
            c = cos(angleYZ); s = sin(angleYZ)
            t = y * c - z * s; z = y * s + z * c; y = t
            c = cos(angleXW); s = sin(angleXW)
            t = x * c - v * s; v = x * s + v * c; x = t
            wDepth[i] = v
            wMax = maxOf(wMax, abs(v))

            // Project through W first, then use Z for ordinary 3D depth.
            val wScale = perspective / (perspective - v * 0.38f)
            x *= wScale; y *= wScale; z *= wScale
            val depth = 3.4f + z * 0.55f
            projected[i * 2] = x / depth * unit
            projected[i * 2 + 1] = y / depth * unit
            raw = maxOf(raw, abs(projected[i * 2]) / halfW, abs(projected[i * 2 + 1]) / halfH)
        }
        // Zoom so the shape fills the same share of the screen; the estimate
        // excludes the beat pulse, which still bumps the size on top.
        extent = if (extent.isNaN()) raw else extent + (raw - extent) * (1f - (1f - .02f).pow(step))
        var zoom = TARGET_EXTENT / maxOf(extent, 1e-3f) * (1f + pulse * PULSE_SIZE)
        // Keep every vertex inside the frame with a small margin.
        val limit = (1f - MARGIN) / maxOf(raw * zoom, 1e-3f)
        if (limit < 1f) zoom *= limit
        for (i in 0 until VERTICES) {
            projected[i * 2] = halfW + projected[i * 2] * zoom
            projected[i * 2 + 1] = halfH + projected[i * 2 + 1] * zoom
        }

        // Depth in the fourth dimension: 0 at the back, 1 at the front; draw back to front.
        for (e in 0 until EDGES) {
            near[e] = (((wDepth[edgeA[e]] + wDepth[edgeB[e]]) * .5f / wMax + 1f) * .5f).coerceIn(0f, 1f)
            order[e] = e
        }
        for (i in 1 until EDGES) {
            val current = order[i]; var j = i - 1
            while (j >= 0 && near[order[j]] > near[current]) { order[j + 1] = order[j]; j-- }
            order[j + 1] = current
        }

        // Sparse echo trail: a few dim, thin, colour-shifted copies spaced apart
        // in time, drawn first so the live wireframe stays on top.
        System.arraycopy(projected, 0, trailPts[trailHead], 0, VERTICES * 2)
        trailHead = (trailHead + 1) % trailPts.size
        if (trailCount < trailPts.size) trailCount++
        var age = 1
        while (age * TRAIL_STRIDE < trailCount) {
            val frame = trailPts[(trailHead - 1 - age * TRAIL_STRIDE + trailPts.size * 2) % trailPts.size]
            val fade = .30f / age
            for (k in 0 until EDGES) {
                val e = order[k]
                val edgeHue = ((hue + (near[e] - .5f) * .28f + age * .05f) % 1f + 1f) % 1f
                val color = GLDraw.hsl(edgeHue, 1f, (.30f + near[e] * .25f) * fade)
                draw.line(frame[edgeA[e] * 2], frame[edgeA[e] * 2 + 1], frame[edgeB[e] * 2], frame[edgeB[e] * 2 + 1],
                    color[0], color[1], color[2], 1f)
            }
            age++
        }

        val viewport = VisualizerRenderTuning.viewportScale(draw.W, draw.H)
        val accent = treble.coerceAtMost(1.5f) * .06f + bass * .10f
        for (k in 0 until EDGES) {
            val e = order[k]
            val edgeHue = ((hue + (near[e] - .5f) * .28f) % 1f + 1f) % 1f
            val color = GLDraw.hsl(edgeHue, 1f, minOf(.85f, .24f + near[e] * .44f + accent))
            val width = 1f + (near[e] * 2f + .5f).toInt()
            val x1 = projected[edgeA[e] * 2]; val y1 = projected[edgeA[e] * 2 + 1]
            val x2 = projected[edgeB[e] * 2]; val y2 = projected[edgeB[e] * 2 + 1]
            if (width > 1f) draw.antiAliasedLine(x1, y1, x2, y2, color[0], color[1], color[2], 1f, width * viewport)
            else draw.line(x1, y1, x2, y2, color[0], color[1], color[2], 1f)
        }
        // Android keeps small vertex dots, shaded by the same 4D depth.
        val radius = (1.6f + bass * 1.6f + pulse * 1.0f) * viewport
        for (i in 0 until VERTICES) {
            val d = (wDepth[i] / wMax + 1f) * .5f
            val color = GLDraw.hsl(hue, .82f, .35f + d * .35f + pulse * .10f)
            draw.circle(projected[i * 2], projected[i * 2 + 1], radius * (.6f + d * .6f),
                color[0], color[1], color[2], 0.9f, true, 8)
        }
    }
}
