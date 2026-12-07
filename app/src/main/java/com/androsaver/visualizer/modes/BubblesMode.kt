package com.androsaver.visualizer.modes

import com.androsaver.visualizer.AudioData
import com.androsaver.visualizer.GLDraw
import com.androsaver.visualizer.fftMean
import kotlin.math.*

/** Translucent neon bubbles rising with physics; beat spawns more and makes them swell. */
class BubblesMode : BaseMode() {

    override val name = "Bubbles"

    private companion object {
        // psysuals 3.26: the opening screen holds INITIAL bubbles and the live
        // population is capped a modest margin above that; the old cap of 700
        // filled the screen with one solid layer under loud music.
        const val INITIAL = 200
        const val MAX = 260
        // Spawn rate in bubbles per frame (fractional, accumulated); the old
        // 2 + 12*beat + 6*bass per frame refilled the pool far too fast.
        const val SPAWN_BASE = 0.35f
        const val SPAWN_BEAT = 2.5f
        const val SPAWN_BASS = 0.6f
        const val SPAWN_BACKLOG = 8f
        // Halo layers, outermost first: radius factor, lightness, alpha factor.
        val HALOS = floatArrayOf(1.55f, 0.40f, 0.18f, 1.28f, 0.52f, 0.35f, 1.10f, 0.65f, 0.60f)
        const val MAX_SWELL = 3f
        const val TAU = (Math.PI * 2).toFloat()
    }

    private data class Bubble(
        var x: Float, var y: Float, var r: Float,
        var vx: Float, var vy: Float,
        var hue: Float, var wobble: Float, var phase: Float
    )

    private val pool  = ArrayList<Bubble>(MAX)
    private val alive = ArrayList<Bubble>(MAX)   // reused each frame to avoid allocation
    private var hue   = 0f
    private var pulse = 0f
    private var pvel  = 0f
    private var bassFlash = 0f
    private var spawnAcc = 0f
    internal val population: Int get() = pool.size
    private var lastW = 0
    private var lastH = 0

    private fun makeBubble(W: Int, H: Int, y: Float? = null): Bubble {
        val r = 8f + Math.random().toFloat() * 37f
        return Bubble(
            x       = W * 0.02f + Math.random().toFloat() * W * 0.96f,
            y       = y ?: (H + r),
            r       = r,
            vx      = (Math.random().toFloat() - 0.5f) * 0.8f,
            vy      = -(1.0f + Math.random().toFloat() * 2.2f),
            hue     = Math.random().toFloat(),
            wobble  = 0.025f + Math.random().toFloat() * 0.045f,
            phase   = Math.random().toFloat() * TAU
        )
    }

    override fun reset() {
        pool.clear(); hue = 0f; pulse = 0f; pvel = 0f; bassFlash = 0f; spawnAcc = 0f
        lastW = 0; lastH = 0
    }

    private fun init(W: Int, H: Int) {
        if (pool.isEmpty()) {
            repeat(INITIAL) { pool.add(makeBubble(W, H, Math.random().toFloat() * H)) }
        }
    }

    override fun draw(draw: GLDraw, audio: AudioData, tick: Int) {
        // Match psysuals' default TRAIL_ALPHA=48 on the persistent Android FBO.
        draw.fadeBlack()
        val W = draw.W; val H = draw.H
        if (W != lastW || H != lastH) {
            lastW = W
            lastH = H
            if (pool.isNotEmpty()) {
                for (b in pool) {
                    b.x = b.x.coerceIn(W * 0.02f, W * 0.98f)
                    b.y = b.y.coerceIn(-b.r, H + b.r)
                }
            }
        }
        init(W, H)

        // Non-finite levels read as silence; NaN would stick in the beat spring.
        val beat = audio.beat.takeIf { it.isFinite() } ?: 0f
        val bass = audio.fftMean(0, 6).takeIf { it.isFinite() } ?: 0f
        val mid  = audio.fftMean(6, 30).takeIf { it.isFinite() } ?: 0f
        hue += 0.005f

        // beatSel: capped at 1 for count/size selectors so intensity doesn't blow up counts
        val beatSel = beat.coerceAtMost(1f)

        // Global beat spring
        pvel  += bass * 0.75f
        pvel  += -pulse * 0.35f
        pvel  *= 0.52f
        pulse += pvel

        // Accumulate a fractional spawn rate; cap the backlog so a long quiet or
        // saturated stretch cannot release a burst all at once.
        spawnAcc = minOf(SPAWN_BACKLOG, spawnAcc + SPAWN_BASE + beatSel * SPAWN_BEAT + bass * SPAWN_BASS)
        val spawnCount = minOf(spawnAcc.toInt(), maxOf(0, MAX - pool.size))
        spawnAcc -= spawnAcc.toInt()
        repeat(spawnCount) {
            if (pool.size < MAX) {
                val b = makeBubble(W, H)
                b.vy  *= (1f + beatSel * 0.8f)
                b.r   *= (1f + bass * 1.2f)
                b.hue  = (hue + Math.random().toFloat() * (0.35f + beatSel * 0.30f)) % 1f
                pool.add(b)
            }
        }

        // Mega-bubbles on strong bass hits
        if (beat > 0.7f && pool.size < MAX) {
            val count = (1 + (beat - 0.7f) * 4).toInt()
            repeat(count) {
                if (pool.size < MAX) {
                    val b = makeBubble(W, H)
                    b.r  *= (2.2f + bass * 2.0f)
                    b.vy *= 1.4f
                    b.hue = (hue + Math.random().toFloat() * 0.5f) % 1f
                    pool.add(b)
                }
            }
        }

        if (bass > 0.65f) {
            bassFlash = maxOf(bassFlash, bass * 2.8f)
        }
        bassFlash = maxOf(0f, bassFlash - 0.18f)

        val maxR = maxOf(2f, minOf(W, H) / 2f)
        alive.clear()
        for (b in pool) {
            // Treble adds horizontal high-frequency wobble/jitter to bubble paths
            b.x  += b.vx + sin(tick * b.wobble + b.phase) * 0.9f
            b.y  += b.vy
            b.hue = (b.hue + 0.004f) % 1f
            if (b.y + b.r < 0) continue

            val life  = (b.y / H).coerceIn(0f, 1f)
            // Cap the swell and radius: loud beats at high gain otherwise made
            // every bubble huge and exploded the vertex count.
            val swell = minOf(MAX_SWELL, 1f + pulse * 0.90f + mid * 0.15f + bassFlash * 0.45f)
            val r     = maxOf(2f, minOf(b.r * swell, maxR))
            val alpha = life * 0.63f  // matches pygame's 160/255

            // Multi-layer halos (outermost first)
            for (layer in 0 until HALOS.size / 3) {
                val gExp = HALOS[layer * 3]; val gL = HALOS[layer * 3 + 1]; val gAlphaMul = HALOS[layer * 3 + 2]
                val gr = maxOf(1f, r * gExp)
                val gc = GLDraw.hsl(b.hue, l = gL)
                draw.circle(b.x, b.y, gr, gc[0], gc[1], gc[2], alpha * gAlphaMul,
                            filled = false, segments = 24)
            }

            // Neon rim
            val rc = GLDraw.hsl(b.hue, l = 0.78f)
            draw.circle(b.x, b.y, r, rc[0], rc[1], rc[2], alpha, filled = false, segments = 24)

            // Translucent core
            val cc = GLDraw.hsl((b.hue + 0.5f) % 1f, l = 0.55f)
            draw.circle(b.x, b.y, maxOf(1f, r - 2f), cc[0], cc[1], cc[2], alpha * 0.22f,
                        filled = true, segments = 24)

            // Specular highlight
            val hr = maxOf(1f, r / 3f)
            draw.circle(b.x - r / 3f, b.y - r / 3f, hr, 1f, 1f, 1f, alpha * 0.55f,
                        filled = true, segments = 12)

            // Extra neon rings at higher intensity (beat > 1 only when beatGain > 1)
            if (beat > 1.0f) {
                val excess = minOf(beat - 1.0f, 1f)  // 0..1 extra range from intensity
                val er1 = maxOf(1f, r * (1.7f + excess * 0.4f))
                val ec1 = GLDraw.hsl((b.hue + 0.33f) % 1f, l = 0.90f)
                draw.circle(b.x, b.y, er1, ec1[0], ec1[1], ec1[2], alpha * excess * 0.55f,
                            filled = false, segments = 20)
                if (excess > 0.5f) {
                    val er2 = maxOf(1f, r * (2.0f + excess * 0.3f))
                    val ec2 = GLDraw.hsl((b.hue + 0.66f) % 1f, l = 0.85f)
                    draw.circle(b.x, b.y, er2, ec2[0], ec2[1], ec2[2], alpha * (excess - 0.5f) * 0.45f,
                                filled = false, segments = 20)
                }
            }

            alive.add(b)
        }
        pool.clear()
        pool.addAll(if (alive.size > MAX) alive.takeLast(MAX) else alive)
    }
}
