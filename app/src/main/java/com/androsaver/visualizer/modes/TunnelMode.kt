package com.androsaver.visualizer.modes

import com.androsaver.visualizer.AudioData
import com.androsaver.visualizer.GLDraw
import kotlin.math.*
import kotlin.random.Random

/**
 * First-person ride through a curving neon tube (psysuals 3.25 Tunnel).
 *
 * Rings, twisting side lines, colour bands and shards are fixed along the
 * tube's world path; only the camera moves, and only forward, so the tube can
 * never read as running backwards. Audio changes the smoothed ride speed
 * (never below the base speed) and the light, never the tube's size. Beats add
 * a short surge and a light pulse that rushes towards the viewer.
 */
class TunnelMode : BaseMode() {

    override val name = "Tunnel"

    internal companion object {
        const val SPACING = 0.5          // world units between rings
        const val Z_NEAR = 0.35
        const val Z_FAR = 14.0
        const val TUBE_R = 1.0
        const val N_SIDES = 16
        const val TWIST = 0.07           // side-line twist per ring, fixed in the world
        const val GATE_EVERY = 6         // every sixth ring is a brighter gate with a star
        const val HUE_PER_RING = 0.026
        const val BASE_SPEED = 1.5       // world units per second
        const val MAX_SPEED = 3.6
        const val PULSE_SPEED = 9.0      // extra closing speed of a beat pulse
        const val MAX_PULSES = 3
        const val MAX_SHARDS = 24
        const val SHARD_EVERY = 1.4      // world units between shard spawn chances
        const val RING_SEGMENTS = 48
        const val TAU = PI * 2
        val MAX_RINGS = (Z_FAR / SPACING).toInt() + 2
    }

    private class Shard(val s: Double, val angle: Float, val radius: Float,
                        val size: Float, val spin: Float, val hue: Float)

    /** Distance travelled along the path; Double keeps long sessions precise. */
    internal var time = 0.0
        private set
    private var hue = 0.0
    private var speed = BASE_SPEED
    private var surge = 0.0
    private var beatPrev = 0f
    internal val pulses = DoubleArray(MAX_PULSES)
    internal var pulseCount = 0
        private set
    private val shards = ArrayList<Shard>(MAX_SHARDS)
    internal val shardCount get() = shards.size
    private var nextShard = Z_FAR * 0.5
    private val rng = Random.Default

    // Per-frame camera terms and reusable buffers.
    private var camX = 0.0; private var camY = 0.0
    private var camDx = 0.0; private var camDy = 0.0
    private val viewOut = DoubleArray(4)
    private val ringX = FloatArray(MAX_RINGS); private val ringY = FloatArray(MAX_RINGS)
    private val ringR = FloatArray(MAX_RINGS); private val ringZ = FloatArray(MAX_RINGS)
    private val ringFog = FloatArray(MAX_RINGS); private val ringLight = FloatArray(MAX_RINGS)
    private val ringHue = FloatArray(MAX_RINGS); private val ringK = LongArray(MAX_RINGS)
    private val sideX = FloatArray(MAX_RINGS * N_SIDES); private val sideY = FloatArray(MAX_RINGS * N_SIDES)
    private val polyPts = FloatArray(12)
    private val colorScratch = FloatArray(4)

    override fun reset() {
        time = 0.0; hue = 0.0; speed = BASE_SPEED; surge = 0.0; beatPrev = 0f
        pulseCount = 0; shards.clear(); nextShard = Z_FAR * 0.5
        resetDynamics()
    }

    // ── World ───────────────────────────────────────────────────────────────

    private fun pathX(s: Double) = 1.3 * sin(s * 0.17) + 0.6 * sin(s * 0.071 + 1.0)
    private fun pathY(s: Double) = 0.9 * cos(s * 0.13) + 0.4 * sin(s * 0.053)

    private fun setCamera() {
        val s = time
        camX = pathX(s); camY = pathY(s)
        camDx = 1.3 * 0.17 * cos(s * 0.17) + 0.6 * 0.071 * cos(s * 0.071 + 1.0)
        camDy = -0.9 * 0.13 * sin(s * 0.13) + 0.4 * 0.053 * cos(s * 0.053)
    }

    /**
     * Project path position [s] to screen centre, pixels-per-unit and depth.
     * The camera looks along the tube's tangent, so straight sections recede to
     * the centre and bends swing away in the distance.
     */
    internal fun view(s: Double, w: Int, h: Int, out: DoubleArray = viewOut): DoubleArray {
        val z = s - time
        val rx = pathX(s) - camX - z * camDx
        val ry = pathY(s) - camY - z * camDy
        val scale = minOf(w, h) * 0.75 / maxOf(z, 0.01)
        out[0] = w * 0.5 + rx * scale; out[1] = h * 0.5 + ry * scale; out[2] = scale; out[3] = z
        return out
    }

    private fun fog(z: Double): Float {
        val far = ((Z_FAR - z) / (Z_FAR * 0.4)).coerceIn(0.0, 1.0)
        val near = ((z - Z_NEAR) / 0.5).coerceIn(0.0, 1.0)
        return (far * far * near).toFloat()
    }

    // ── Frame ───────────────────────────────────────────────────────────────

    /** Advances the ride; returns treble motion. Flash/sparkle go to [lightOut]. */
    private fun advance(draw: GLDraw, audio: AudioData, lightOut: FloatArray): Float {
        val response = prepare(draw, audio)
        val step = response.step.toDouble()
        val bass = response.motion[0]; val mid = response.motion[1]; val high = response.motion[2]
        val beat = audio.beat
        if (beat > 0.6f && beatPrev <= 0.6f) {
            surge = 1.0
            if (pulseCount < MAX_PULSES) pulses[pulseCount++] = Z_FAR
        }
        beatPrev = beat
        surge *= 0.94.pow(step)
        val target = BASE_SPEED * (1.0 + (bass * 0.7 + mid * 0.35 + surge * 0.35) * response.motionScale)
        speed += (minOf(MAX_SPEED, target) - speed) * (1.0 - 0.96.pow(step))
        val ds = maxOf(0.0, speed) * step / 60.0
        time += ds
        hue = (hue + (0.0008 + mid * 0.0012) * step) % 1.0
        val closing = ds + PULSE_SPEED * step / 60.0
        var kept = 0
        for (i in 0 until pulseCount) {
            val z = pulses[i] - closing
            if (z > Z_NEAR) pulses[kept++] = z
        }
        pulseCount = kept
        lightOut[0] = response.light[0] * response.accent
        lightOut[1] = response.light[2] * response.accent
        return high
    }

    private fun spawnShards(high: Float) {
        while (nextShard < time + Z_FAR) {
            val s = nextShard
            nextShard += SHARD_EVERY
            if (shards.size >= MAX_SHARDS || rng.nextFloat() > 0.55f + high * 0.3f) continue
            shards.add(Shard(s, rng.nextFloat() * TAU.toFloat(),
                (0.25f + rng.nextFloat() * 0.45f) * TUBE_R.toFloat(),
                0.08f + rng.nextFloat() * 0.08f,
                0.6f + rng.nextFloat() * 0.8f,
                rng.nextFloat() * 0.5f))
        }
        // Shards are spawned in increasing path order, so passed ones sit at the front.
        while (shards.isNotEmpty() && shards[0].s - time <= Z_NEAR) shards.removeAt(0)
    }

    private val lightScratch = FloatArray(2)

    override fun draw(draw: GLDraw, audio: AudioData, tick: Int) {
        val w = draw.W; val h = draw.H
        val high = advance(draw, audio, lightScratch)
        val flash = lightScratch[0]; val sparkle = lightScratch[1]
        spawnShards(high)
        setCamera()
        // Fully repainted: trails would smear the motion cue.
        draw.rect(0f, 0f, w.toFloat(), h.toFloat(), 0f, 0f, 0f, 1f)

        val first = floor((time + Z_NEAR) / SPACING).toLong() + 1
        val last = floor((time + Z_FAR) / SPACING).toLong()
        if (last <= first) return
        val n = minOf((last - first + 1).toInt(), MAX_RINGS)
        for (i in 0 until n) {
            val k = first + i
            val v = view(k * SPACING, w, h)
            val z = v[3]
            val f = fog(z)
            val gate = k % GATE_EVERY == 0L
            var pulse = 0.0
            for (p in 0 until pulseCount) { val d = (z - pulses[p]) / 0.9; pulse += exp(-d * d) }
            var light = f * (0.16 + 0.34 * (1.0 - z / Z_FAR) + 0.12 * (if (gate) 1 else 0) + 0.18 * flash)
            light = minOf(0.72, light + f * minOf(pulse, 1.0) * 0.35)
            ringK[i] = k; ringX[i] = v[0].toFloat(); ringY[i] = v[1].toFloat()
            ringR[i] = (TUBE_R * v[2]).toFloat(); ringZ[i] = z.toFloat(); ringFog[i] = f
            ringLight[i] = light.toFloat()
            ringHue[i] = ((hue + k * HUE_PER_RING) % 1.0).toFloat()
            val twist = k * TWIST
            for (j in 0 until N_SIDES) {
                val theta = j * (TAU / N_SIDES) + twist
                sideX[i * N_SIDES + j] = ringX[i] + (cos(theta) * ringR[i]).toFloat()
                sideY[i * N_SIDES + j] = ringY[i] + (sin(theta) * ringR[i]).toFloat()
            }
        }
        val reach = hypot(w.toFloat(), h.toFloat())
        val minSide = minOf(w, h)

        // Far to near, so nearer rings paint over the distance.
        for (i in n - 1 downTo 0) {
            if (ringFog[i] <= 0f || ringR[i] > reach * 3f) continue
            val gate = ringK[i] % GATE_EVERY == 0L
            val r = ringR[i].toInt()
            val width = 1 + (if (gate) 1 else 0) + (if (2f * ringR[i] > minSide) 1 else 0)
            val light = ringLight[i]
            if (i + 1 < n) {
                val c = hsl3(ringHue[i] + 0.08f, l = light * 0.55f)
                for (j in 0 until N_SIDES) {
                    draw.line(sideX[i * N_SIDES + j], sideY[i * N_SIDES + j],
                        sideX[(i + 1) * N_SIDES + j], sideY[(i + 1) * N_SIDES + j], c[0], c[1], c[2], 1f)
                }
            }
            if (r >= 1) {
                if (gate) {
                    val g = hsl3(ringHue[i], l = light * 0.35f)
                    strokeCircle(draw, ringX[i], ringY[i], r + 3, width + 3, g[0], g[1], g[2])
                }
                val c = hsl3(ringHue[i], l = light)
                strokeCircle(draw, ringX[i], ringY[i], r, width, c[0], c[1], c[2])
            }
            // Stars ride with their gate all the way to the front and only
            // fade in the last stretch before the camera passes through them.
            val starFade = ((ringZ[i] - .5f) / .9f).coerceIn(0f, 1f)
            if (gate && r >= 4 && starFade > 0f) {
                drawStar(draw, ringK[i], ringX[i], ringY[i], r, ringHue[i], light * starFade, sparkle * starFade)
            }
        }
        drawShards(draw, w, h, sparkle)
    }

    /** pygame-style stroke: [width] pixels drawn inward from radius [r]. */
    private fun strokeCircle(draw: GLDraw, cx: Float, cy: Float, r: Int, width: Int, cr: Float, cg: Float, cb: Float) {
        for (j in 0 until minOf(width, r)) {
            draw.circle(cx, cy, (r - j).toFloat(), cr, cg, cb, 1f, filled = false, segments = RING_SEGMENTS)
        }
    }

    /** Regular polygon outline with [width] pixels drawn inward. */
    private fun strokePolygon(draw: GLDraw, cx: Float, cy: Float, radius: Float, rot: Float, sides: Int,
                              width: Int, cr: Float, cg: Float, cb: Float) {
        for (layer in 0 until width) {
            val rr = radius - layer
            if (rr <= 0f) break
            for (v in 0 until sides) {
                val a = rot + v * TAU.toFloat() / sides
                polyPts[v * 2] = cx + cos(a) * rr
                polyPts[v * 2 + 1] = cy + sin(a) * rr
            }
            draw.polygon(polyPts, sides, cr, cg, cb, 1f, filled = false)
        }
    }

    private fun drawStar(draw: GLDraw, index: Long, cx: Float, cy: Float, r: Int, hue: Float, light: Float, sparkle: Float) {
        val sides = 3 + ((index / GATE_EVERY) % 4).toInt()
        val spin = (index * 0.6 + time * 0.25).toFloat()   // one direction for every gate
        val c = hsl3(hue + 0.5f, l = minOf(0.85f, light * 1.2f + sparkle * 0.15f))
        strokePolygon(draw, cx, cy, r * 0.22f, spin, sides, 1 + (if (r > 120) 1 else 0), c[0], c[1], c[2])
    }

    private fun drawShards(draw: GLDraw, w: Int, h: Int, sparkle: Float) {
        // Far to near: the list is ordered by increasing path position.
        for (idx in shards.size - 1 downTo 0) {
            val sh = shards[idx]
            val v = view(sh.s, w, h)
            val depth = v[3]
            val f = fog(depth)
            if (f <= 0f) continue
            val sc = v[2].toFloat()
            val x = v[0].toFloat() + cos(sh.angle) * sh.radius * sc
            val y = v[1].toFloat() + sin(sh.angle) * sh.radius * sc
            val r = maxOf(2f, sh.size * sc)
            val rot = (sh.angle + time * sh.spin).toFloat()
            val near = (1.0 - depth / Z_FAR).toFloat()
            val hh = ((hue + sh.hue + sh.s * HUE_PER_RING + 0.5) % 1.0).toFloat()
            val light = f * (0.3f + 0.4f * near + 0.2f * sparkle)
            val width = maxOf(1, (r / 8f).toInt())
            val dim = hsl3(hh, l = light * 0.3f)
            strokePolygon(draw, x, y, r, rot, 3, width + 3, dim[0], dim[1], dim[2])
            val c = hsl3(hh, l = minOf(0.8f, light))
            strokePolygon(draw, x, y, r, rot, 3, width, c[0], c[1], c[2])
        }
    }

    private fun hsl3(h: Float, s: Float = 1f, l: Float = 0.5f): FloatArray {
        GLDraw.hsl(h, s, l, 1f, colorScratch)
        return colorScratch
    }
}
