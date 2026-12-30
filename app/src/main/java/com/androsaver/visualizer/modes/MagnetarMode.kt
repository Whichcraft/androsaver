package com.androsaver.visualizer.modes

import com.androsaver.visualizer.AudioData
import com.androsaver.visualizer.GLDraw
import kotlin.math.*

/**
 * Magnetar — a source/sink pair of magnetars on a dark sky (psysuals 3.26).
 *
 * Two compact magnetars orbit slowly around the frame centre. The warm one is
 * a source that emits particles; the particles ride the field lines of the
 * source/sink pair and are swallowed by the cool, ringed sink, after which
 * they are re-emitted from the source. Particles that leave the frame, plus a
 * small random share, are re-emitted too, so the count stays fixed. The
 * background stays black: only the two bodies and the particle streams glow.
 *
 *   Bass   → emission speed and orbit speed (smoothed, moderate)
 *   Beat   → both magnetars pulsate (psysuals 3.28): they swell and flare, the
 *            sink a moment after the source, then settle
 *   Treble → slight particle lightness lift, a fine shimmer on the bodies
 *
 * Android: 4 000 particles drawn as small additive quads at full resolution
 * (upstream plots single pixels into a half-resolution trail). The bodies are
 * drawn per pixel by the field shader into the same retained buffer, scaled by
 * this frame's fade so their brightness holds steady instead of accumulating.
 */
class MagnetarMode : FullscreenEffectMode() {

    override val name = "Magnetar"

    internal companion object {
        const val N = 4_000
        const val SEP = 0.42f       // magnetar distance from the centre, in half-heights
        const val SINK_R = 0.05f    // particles closer than this to the sink are absorbed
        const val EMIT_R = 0.05f    // particles are re-emitted on a ring this far from the source
        const val RESEED = 0.0015f  // share of particles re-emitted per frame regardless
        const val SOFT = 0.004f     // field softening, in half-heights squared
        const val BODY_R = 0.16f    // body radius, in half-heights of the output
        const val PULSE_GROW = 0.55f // extra body size at a full pulse (share of the rest size)
        const val PULSE_MAX = 1.0f   // the pulse is clipped here, so bodies stay bounded
        const val FADE_ALPHA = 40f / 255f
        private const val TAU = (2.0 * PI).toFloat()
    }

    internal val px   = FloatArray(N)
    internal val py   = FloatArray(N)
    /** Pre-move source/sink distances in half-heights, used for colour. */
    private val ds = FloatArray(N)
    private val dk = FloatArray(N)
    private var rng   = kotlin.random.Random(0x3A67)
    internal var rot  = 0f; private set
    internal var bass = 0f; private set
    /** Fast body pulse, follows the beat. */
    internal var pulse = 0f; private set
    /** The pulse a moment earlier; the sink answers with it. */
    internal var pulsePrev = 0f; private set
    /** Treble flicker on the bodies. */
    internal var shimmer = 0f; private set
    private var initialized = false
    private var firstFrame = true
    private var lastW = 0f
    private var lastH = 0f

    private val particleColour = FloatArray(4)
    private val bodySource = FloatArray(2)
    private val bodySink = FloatArray(2)
    private val bodyIntensity = FloatArray(1)
    /** Source and sink size relative to rest, and their additive flare. */
    private val bodyScales = FloatArray(2)
    private val bodyFlares = FloatArray(2)
    private val bodyUniforms = mapOf(
        "u_source" to bodySource,
        "u_sink" to bodySink,
        "u_radius" to floatArrayOf(.5f * BODY_R),
        "u_intensity" to bodyIntensity,
        "u_scale" to bodyScales,
        "u_flare" to bodyFlares
    )

    /**
     * Current size of a body relative to its rest size. The sink answers a
     * moment later and a little weaker, so the pair reads as one pulse
     * travelling from the source to the sink.
     */
    internal fun bodyScale(sink: Boolean = false): Float =
        1f + PULSE_GROW * (if (sink) pulsePrev * .8f else pulse) + .05f * shimmer

    /** A pulse also flares: extra brightness of a body at [scale], 0 below 4 %. */
    internal fun bodyFlare(scale: Float): Float {
        val flare = minOf(1f, (scale - 1f) / PULSE_GROW)
        return if (flare > .04f) flare * (200f / 255f) else 0f
    }

    override fun onSurfaceCreated() {
        super.onSurfaceCreated()
        reset()
    }

    override fun reset() {
        rot = 0f; bass = 0f; initialized = false; firstFrame = true
        pulse = 0f; pulsePrev = 0f; shimmer = 0f
        lastW = 0f; lastH = 0f
        rng = kotlin.random.Random(0x3A67)
    }

    /** Source and sink centres for a [w]x[h] frame: `[sx, sy, kx, ky]` into [out]. */
    internal fun poles(w: Float, h: Float, out: FloatArray) {
        val half = minOf(w, h) * .5f
        val ox = cos(rot) * SEP * half; val oy = sin(rot) * SEP * half
        out[0] = w / 2f - ox; out[1] = h / 2f - oy
        out[2] = w / 2f + ox; out[3] = h / 2f + oy
    }
    private val pole = FloatArray(4)

    /** Places the particles anywhere in a [w]x[h] frame (first frame and resizes). */
    internal fun scatter(w: Float, h: Float) {
        for (i in 0 until N) { px[i] = rng.nextFloat() * w; py[i] = rng.nextFloat() * h }
        lastW = w; lastH = h; initialized = true
    }

    /**
     * One simulation step: smoothed bass drives the orbit and the emission
     * speed, particles follow the source/sink field, and absorbed, escaped and
     * randomly chosen particles are re-emitted next to the source.
     */
    internal fun advance(w: Float, h: Float, beat: Float, step: Float, reseed: Float = RESEED) {
        if (!initialized || w != lastW || h != lastH) scatter(w, h)
        val level = if (beat.isFinite()) beat.coerceIn(0f, 1f) else 0f
        bass += (level - bass) * (1f - .94f.pow(step))
        // Body pulse: jumps up with the beat and falls back within a few
        // frames, so the two bodies visibly throb with the music.
        pulsePrev += (pulse - pulsePrev) * (1f - .70f.pow(step))
        val target = minOf(PULSE_MAX, level)
        val rate = if (target > pulse) .55f else .14f
        pulse += (target - pulse) * (1f - (1f - rate).pow(step))
        rot = (rot + (.0035f + bass * .004f) * step) % TAU

        val half = minOf(w, h) * .5f
        val inv = 1f / half
        poles(w, h, pole)
        val sx = pole[0]; val sy = pole[1]; val kx = pole[2]; val ky = pole[3]
        val sinkR = SINK_R * half
        val base = half * .0045f * (1f + .6f * bass) * step

        for (i in 0 until N) {
            // Field of a source/sink pair: lines start at the source, end at the sink.
            val dxs = (px[i] - sx) * inv; val dys = (py[i] - sy) * inv
            val dxk = (px[i] - kx) * inv; val dyk = (py[i] - ky) * inv
            val ds2 = dxs * dxs + dys * dys + SOFT
            val dk2 = dxk * dxk + dyk * dyk + SOFT
            val ex = dxs / ds2 - dxk / dk2
            val ey = dys / ds2 - dyk / dk2
            val emag = sqrt(ex * ex + ey * ey) + 1e-6f
            val dsi = sqrt(ds2); val dki = sqrt(dk2)
            // Particles leave the source fast, cruise, and speed up into the sink.
            val spd = base * (1f + .06f / (dki + .05f)) * (1f + .03f / (dsi + .03f))
            px[i] += ex / emag * spd
            py[i] += ey / emag * spd
            ds[i] = dsi; dk[i] = dki

            val ax = px[i] - kx; val ay = py[i] - ky
            val recycle = ax * ax + ay * ay < sinkR * sinkR ||
                px[i] < 0f || px[i] >= w || py[i] < 0f || py[i] >= h ||
                rng.nextFloat() < reseed
            if (recycle) {
                // Emit mostly towards the sink so the flow reads as one stream.
                val spread = rng.nextFloat() + rng.nextFloat() - 1f
                val ang = rot + spread * (PI.toFloat() * .75f)
                val rad = EMIT_R * half * (1f + .5f * rng.nextFloat())
                px[i] = sx + cos(ang) * rad
                py[i] = sy + sin(ang) * rad
                ds[i] = EMIT_R; dk[i] = 2f * SEP
            }
        }
    }

    override fun draw(draw: GLDraw, audio: AudioData, tick: Int) {
        val W = draw.W.toFloat(); val H = draw.H.toFloat()
        val step = prepare(draw, audio).step
        val high = if (audio.treble.isFinite()) audio.treble else 0f
        advance(W, H, audio.beat, step)
        val treble = high.coerceIn(0f, 1f)
        shimmer += (treble * (.5f + .5f * sin(tick * .9f)) - shimmer) * (1f - .7f.pow(step))

        draw.fadeBlackTimed(FADE_ALPHA, step)
        draw.setAdditiveBlend()
        for (i in 0 until N) {
            // Warm near the source, cool near the sink; dimmer far from both.
            val prog = ds[i] / (ds[i] + dk[i])
            val h = ((.07f - prog * .47f) % 1f + 1f) % 1f
            // The stream leaving the source flares with the body pulse.
            val light = .08f + .42f * exp(-minOf(ds[i], dk[i]) * 2.5f) + .05f * bass + .03f * high +
                .16f * pulse * exp(-ds[i] * 5f)
            GLDraw.hsl(h, 1f, light.coerceIn(0f, 1f), 1f, particleColour)
            val c = particleColour
            draw.particle(px[i], py[i], 1.5f, c[0], c[1], c[2], 0.7f)
        }

        // Bodies: added at this frame's fade fraction, so against the fade they
        // settle at full brightness; the first frame after a clear draws them fully.
        poles(W, H, pole)
        bodySource[0] = pole[0] / W; bodySource[1] = 1f - pole[1] / H
        bodySink[0] = pole[2] / W; bodySink[1] = 1f - pole[3] / H
        bodyIntensity[0] = if (firstFrame) 1f else
            1f - exp(ln(1f - FADE_ALPHA) * step.coerceIn(0f, 6f))
        firstFrame = false
        bodyScales[0] = bodyScale(); bodyScales[1] = bodyScale(sink = true)
        bodyFlares[0] = bodyFlare(bodyScales[0]); bodyFlares[1] = bodyFlare(bodyScales[1])
        renderField(draw, bodyUniforms)
        draw.setNormalBlend()
    }

    override val fragmentShader = """
        uniform vec2 u_resolution, u_source, u_sink, u_scale, u_flare;
        uniform float u_radius, u_intensity;

        vec3 source(float d) {
            // White-hot core with a tight orange corona.
            float a = d / 0.16, b = d / 0.40;
            float core = exp(-a * a);
            float halo = 0.40 * exp(-b * b);
            return core * vec3(1.0, 0.941, 0.863) + halo * vec3(1.0, 0.510, 0.157);
        }

        vec3 sink(float d) {
            // Bright blue accretion ring around a dark centre.
            // pow() of a negative base is undefined in GLSL ES: square explicitly.
            float r = (d - 0.24) / 0.07, g = d / 0.45;
            float ring = exp(-r * r);
            float hole = clamp((d - 0.08) / 0.14, 0.0, 1.0);
            float glow = 0.30 * exp(-g * g) * hole;
            return ring * vec3(0.588, 0.745, 1.0) + glow * vec3(0.275, 0.314, 1.0);
        }

        void main() {
            float radius = max(4.0, min(u_resolution.x, u_resolution.y) * u_radius);
            vec2 p = gl_FragCoord.xy;
            // Each body swells with its pulse and flares on top.
            float ds = length(p - u_source * u_resolution) / (radius * u_scale.x);
            float dk = length(p - u_sink * u_resolution) / (radius * u_scale.y);
            vec3 colour = vec3(0.0);
            if (ds < 1.0) colour += source(ds) * pow(1.0 - ds, 1.5) * (1.0 + u_flare.x);
            if (dk < 1.0) colour += sink(dk) * pow(1.0 - dk, 1.5) * (1.0 + u_flare.y);
            gl_FragColor = vec4(clamp(colour, 0.0, 1.0), u_intensity);
        }
    """.trimIndent()
}
