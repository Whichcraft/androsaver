package com.androsaver.visualizer.modes

import com.androsaver.visualizer.AudioData
import com.androsaver.visualizer.GLDraw
import kotlin.math.*

/**
 * FlowField — thousands of particles surfing a continuously-evolving noise field.
 *
 * Three layers of sine/cosine noise generate a smooth organic vector field.
 * Particles ride the field and paint vivid rainbow trails on a slow-fade
 * persistent buffer.  Bass warps field intensity and particle speed; beat
 * fires a phase jump that instantly reshapes all flow lines.
 *
 * Port of psysuals `FlowField` class (v3.13.0).
 * The upstream 8/255 source fade is clamped by GLDraw to the shared 48/255
 * minimum on Android so stale pixels return to black on TV displays.
 */
class FlowFieldMode : BaseMode() {

    override val name = "FlowField"
    private val rng = kotlin.random.Random(0xF10F)

    internal companion object {
        const val N_MAX  = 40000
        const val FS     = 0.0022f   // spatial frequency of the noise field
        const val LAYERS = 2
        const val RESEED = 0.003f   // share of particles re-seeded per frame
        // psysuals 3.24: the particle count follows a fixed internal trail
        // height (1080p / 3) instead of the display area, so 4K keeps the
        // 1080p density and cost; particles grow with the display instead.
        const val INTERNAL_HEIGHT = 360f
        const val DENSITY = 25000f / (640f * 360f)
        const val MIN_DIV = 3
        /** Field grid spacing in pixels; the field is smooth over ~1800 px. */
        const val CELL = 24f
        private const val TRIG_STEPS = 4096
        private const val HUE_STEPS = 1024
        private val SIN = FloatArray(TRIG_STEPS) { sin(it * 2.0 * PI / TRIG_STEPS).toFloat() }
        private val TRIG_INDEX = (TRIG_STEPS / (2.0 * PI)).toFloat()
        /** Particle colours hsl(h, .9, .62) on a hue lookup table, as upstream's _HUE_LUT. */
        private val HUE_RGB = FloatArray(HUE_STEPS * 3).also { rgb ->
            val c = FloatArray(4)
            for (i in 0 until HUE_STEPS) {
                GLDraw.hsl(i.toFloat() / HUE_STEPS, 0.90f, 0.62f, 1f, c)
                rgb[i * 3] = c[0]; rgb[i * 3 + 1] = c[1]; rgb[i * 3 + 2] = c[2]
            }
        }

        /** Internal-pixel divisor for a display, as upstream `_render_div` without the quality governor. */
        fun renderDiv(W: Float, H: Float): Int =
            maxOf(MIN_DIV, kotlin.math.round(minOf(W, H) / INTERNAL_HEIGHT).toInt()).coerceAtMost(8)

        fun particleTarget(W: Float, H: Float): Int {
            val div = renderDiv(W, H)
            return kotlin.math.round(DENSITY * (W / div) * (H / div)).toInt().coerceIn(8000, N_MAX)
        }
    }

    internal var px   = FloatArray(0)
        private set
    internal var py   = FloatArray(0)
        private set
    /** Packed point vertices (GLDraw.VERTEX_FLOATS per particle), reused every frame. */
    private var vertices = FloatArray(0)
    private var field = FloatArray(0)
    private var fieldCols = 0
    private var fieldRows = 0
    private var reseedCarry = 0f
    private var n     = 0
    private var hue   = 0f
    private var t     = 0f
    private var boost = 0f
    private var lastW = 0f
    private var lastH = 0f

    override fun reset() {
        hue = 0f; t = 0f; boost = 0f
        px = FloatArray(0)
        py = FloatArray(0)
        vertices = FloatArray(0)
        reseedCarry = 0f
        n = 0
        lastW = 0f
        lastH = 0f
    }

    private fun allocateParticles(count: Int, W: Float, H: Float, preserve: Boolean) {
        val safeW = W.coerceAtLeast(1f)
        val safeH = H.coerceAtLeast(1f)
        val oldPx = px
        val oldPy = py
        n = count.coerceIn(8000, N_MAX)
        px = FloatArray(n) { rng.nextFloat() * safeW }
        py = FloatArray(n) { rng.nextFloat() * safeH }
        if (preserve) {
            val keep = minOf(oldPx.size, oldPy.size, n)
            for (i in 0 until keep) {
                px[i] = ((oldPx[i] % safeW) + safeW) % safeW
                py[i] = ((oldPy[i] % safeH) + safeH) % safeH
            }
        }
        lastW = safeW
        lastH = safeH
    }

    private fun initParticles(W: Float, H: Float, preserve: Boolean = false) {
        val target = particleTarget(W, H)
        allocateParticles(target, W, H, preserve)
    }

    /** Adjust density in the same fixed 2,000-particle steps as psysuals. */
    fun adjustParticles(delta: Int = 2000, W: Float = lastW, H: Float = lastH) {
        if (W <= 0f || H <= 0f) return
        val target = (n + delta).coerceIn(8000, N_MAX)
        if (target != n) allocateParticles(target, W, H, preserve = true)
    }

    internal fun fieldAngle(x: Float, y: Float, bass: Float): Float {
        var a = 0f
        for (layer in 0 until LAYERS) {
            val f = 1.6f.pow(layer)
            a += sin(x * FS * f + t * (0.29f + layer * 0.08f)) *
                 cos(y * FS * f * 0.75f + t * (0.21f - layer * 0.06f))
        }
        return a * PI.toFloat() * (2.2f + bass * 1.8f)
    }

    /**
     * Samples the flow angle on a CELL-spaced grid once per frame. The field is
     * smooth over far more than a cell, so bilinear sampling per particle matches
     * the per-particle trig within a few hundredths of a radian at a fraction of
     * the cost.
     */
    internal fun sampleField(W: Float, H: Float, bass: Float) {
        fieldCols = (W / CELL).toInt() + 2
        fieldRows = (H / CELL).toInt() + 2
        if (field.size < fieldCols * fieldRows) field = FloatArray(fieldCols * fieldRows)
        for (row in 0 until fieldRows) for (col in 0 until fieldCols)
            field[row * fieldCols + col] = fieldAngle(col * CELL, row * CELL, bass)
    }

    internal fun fieldAt(x: Float, y: Float): Float {
        val fx = (x / CELL).coerceIn(0f, fieldCols - 1.001f)
        val fy = (y / CELL).coerceIn(0f, fieldRows - 1.001f)
        val c = fx.toInt(); val r = fy.toInt()
        val tx = fx - c; val ty = fy - r
        val i = r * fieldCols + c
        val top = field[i] + (field[i + 1] - field[i]) * tx
        val bottom = field[i + fieldCols] + (field[i + fieldCols + 1] - field[i + fieldCols]) * tx
        return top + (bottom - top) * ty
    }

    /**
     * Particles follow a deterministic field and used to merge onto a few pixels.
     * Re-seeding a small share every frame keeps them spread. As upstream, the
     * count is drawn once and then the indices, instead of one random number
     * per particle per frame (same expected rate, far less work).
     */
    internal fun reseedParticles(W: Float, H: Float) {
        if (n == 0) return
        reseedCarry += n * RESEED
        val count = reseedCarry.toInt()
        reseedCarry -= count
        repeat(count) {
            val i = rng.nextInt(n)
            px[i] = rng.nextFloat() * W
            py[i] = rng.nextFloat() * H
        }
    }

    override fun draw(draw: GLDraw, audio: AudioData, tick: Int) {
        val W = draw.W.toFloat(); val H = draw.H.toFloat()
        val beat = audio.beat
        val bass = beat
        val mid  = audio.mid
        val high = audio.treble

        if(px.isEmpty()) initParticles(W,H) else if(W!=lastW || H!=lastH) {
            val sx=W/lastW.coerceAtLeast(1f);val sy=H/lastH.coerceAtLeast(1f)
            for(i in px.indices){px[i]*=sx;py[i]*=sy}
            lastW=W;lastH=H
        }

        hue  = (hue + 0.0013f + bass * 0.002f + high * 0.001f) % 1f
        t   += 0.007f + mid * 0.010f + high * 0.005f

        if (beat > 0.55f) {
            t     += 0.5f + beat * 0.4f
            boost  = 2.0f + beat * 2.0f
        }
        boost = maxOf(0f, boost - 0.12f)

        // The source fade is retained for parity; GLDraw applies the shared
        // minimum decay so stale pixels do not accumulate on Android TVs.
        draw.fadeBlack(8f / 255f)

        reseedParticles(W, H)

        val spd    = 1.8f + bass * 1.6f + mid * 1.2f + boost
        val scatter = high * 3.2f

        // Treble burst: push particles outward from center when high > 0.45
        val doBurst = high > 0.45f

        // Move particles and draw them as tiny squares (additive), one GL point each.
        draw.setAdditiveBlend()
        sampleField(W, H, bass)
        val cx = W * 0.5f; val cy = H * 0.5f
        val minDim = minOf(W, H)
        val pull = bass * 0.0018f
        val stride = GLDraw.VERTEX_FLOATS
        if (vertices.size < n * stride) vertices = FloatArray(n * stride)
        val v = vertices
        val invW = 1f / W; val invH = 1f / H
        val quarter = TRIG_STEPS / 4
        for (i in 0 until n) {
            val x = px[i]; val y = py[i]
            val k = (fieldAt(x, y) * TRIG_INDEX).toInt() and (TRIG_STEPS - 1)
            val sinA = SIN[k]; val cosA = SIN[(k + quarter) and (TRIG_STEPS - 1)]

            // Bass gravity pulls toward the centre; treble scatter kicks randomly.
            var nx = x + cosA * spd + (cx - x) * pull
            var ny = y + sinA * spd + (cy - y) * pull
            if (scatter > 0f) {
                nx += (rng.nextFloat() * 2f - 1f) * scatter
                ny += (rng.nextFloat() * 2f - 1f) * scatter
            }

            // Treble burst: radial push from center
            if (doBurst) {
                val dx = x - cx; val dy = y - cy
                val dist = sqrt(dx * dx + dy * dy) + 1e-5f
                val push = high * 22f * (1f - (dist / (minDim * 0.5f)).coerceAtMost(1f))
                nx += (dx / dist) * push
                ny += (dy / dist) * push
            }

            if (nx < 0f || nx >= W) nx = ((nx % W) + W) % W
            if (ny < 0f || ny >= H) ny = ((ny % H) + H) % H
            px[i] = nx; py[i] = ny

            val h = ((hue + nx * invW * 0.30f + ny * invH * 0.18f) * HUE_STEPS).toInt() and (HUE_STEPS - 1)
            val o = i * stride
            v[o] = nx; v[o + 1] = ny
            v[o + 2] = HUE_RGB[h * 3]; v[o + 3] = HUE_RGB[h * 3 + 1]; v[o + 4] = HUE_RGB[h * 3 + 2]
            v[o + 5] = 0.85f
        }
        // One internal pixel on screen: 3 px at 1080p, twice that at 4K.
        draw.points(v, n, 3f * renderDiv(W, H) / MIN_DIV)
        draw.setNormalBlend()
    }
}
