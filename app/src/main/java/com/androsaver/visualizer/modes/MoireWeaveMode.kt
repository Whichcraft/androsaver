package com.androsaver.visualizer.modes

import com.androsaver.visualizer.AudioData
import com.androsaver.visualizer.GLDraw
import kotlin.math.PI
import kotlin.math.pow
import kotlin.math.sin

/**
 * Moire Weave (psysuals 3.28): two ring systems that interlace into moire fringes.
 *
 * Two poles orbit the centre and each sends out fine rings. Where the two ring
 * families cross they form a woven lattice of circles, and their beat pattern
 * appears as wide glowing fringes: ellipses that travel outward and hyperbolas that
 * swing as the poles move. The GLES2 shader carries the upstream field equations
 * unchanged.
 *
 *   Bass   → the poles move apart, which sweeps the fringes across the frame
 *   Beat   → the lattice flashes
 *   Mids   → ring travel speed
 *   Treble → bright knots where the threads of both systems cross
 */
class MoireWeaveMode : FullscreenEffectMode() {
    override val name = "MoireWeave"
    // Upstream AnalyticField.MAX_GL_PIXELS. At the full 1080p budget a TV stick
    // reached under 12 FPS, so the frame-time governor lowers the field size
    // until the effect holds its frame rate, like the other weave fields.
    override val maxFieldPixels = 1920 * 1080
    override val largeScreenFieldPixels = 1280 * 720
    override val adaptiveFieldScale = true

    internal companion object {
        const val REST_SEPARATION = .30f
        private val TAU = (2.0 * PI).toFloat()
        // Both ring families and the wide swell repeat every two turns.
        val TRAVEL_WRAP = TAU * 2f
    }

    private var time = 0f
    internal var travel = 0f; private set
    private var hue = kotlin.random.Random.nextFloat()
    private var orbit = kotlin.random.Random.nextFloat() * TAU
    internal var separation = REST_SEPARATION; private set

    internal val uniforms: Map<String, FloatArray> = LinkedHashMap<String, FloatArray>().apply {
        for (key in listOf("u_time", "u_travel", "u_hue", "u_orbit", "u_sep", "u_high", "u_pulse", "u_accent")) put(key, FloatArray(1))
    }

    override fun reset() {
        time = 0f; travel = 0f; separation = REST_SEPARATION
        hue = kotlin.random.Random.nextFloat()
        orbit = kotlin.random.Random.nextFloat() * TAU
        resetDynamics()
    }

    internal fun advance(draw: GLDraw, audio: AudioData) {
        val response = prepare(draw, audio)
        val step = response.step
        val dt = step / 60f
        val motionScale = response.motionScale
        val bass = minOf(response.motion[0], 1.5f)
        val mid = minOf(response.motion[1], 1.5f)
        time += dt
        travel = (travel + dt * (1.3f + mid * 1.6f) * motionScale) % TRAVEL_WRAP
        orbit = (orbit + dt * .11f * motionScale) % TAU
        hue = (hue + dt * .02f) % 1f
        // The poles breathe slowly on their own and bass pushes them apart.
        val rest = REST_SEPARATION + .06f * sin(time * .17f) + bass * .16f
        separation += (rest - separation) * (1f - .95f.pow(step))
        uniforms.getValue("u_time")[0] = time
        uniforms.getValue("u_travel")[0] = travel
        uniforms.getValue("u_hue")[0] = hue
        uniforms.getValue("u_orbit")[0] = orbit
        uniforms.getValue("u_sep")[0] = separation
        uniforms.getValue("u_high")[0] = response.light[2]
        uniforms.getValue("u_pulse")[0] = response.light[0]
        uniforms.getValue("u_accent")[0] = response.accent
    }

    override fun draw(draw: GLDraw, audio: AudioData, tick: Int) {
        advance(draw, audio)
        renderField(draw, uniforms)
    }

    override val fragmentShader = """
uniform vec2 u_resolution;
uniform float u_time, u_travel, u_hue, u_orbit, u_sep, u_high, u_pulse, u_accent;

vec3 weaveColour(float hue) {
    return 0.5 + 0.5*cos(6.2831853*(hue + vec3(0.0,0.3333,0.6667)));
}
void main() {
    vec2 p = vec2(2.0*gl_FragCoord.x-u_resolution.x,
                  2.0*gl_FragCoord.y-u_resolution.y)/u_resolution.y;
    float screen=length(p);
    vec2 pole=u_sep*vec2(cos(u_orbit),sin(u_orbit));
    float r0=length(p-pole);
    float r1=length(p+pole);
    float density=24.0;
    // Each family's rings wobble a little, so the threads look hand-woven.
    float a0=atan(p.y-pole.y,p.x-pole.x+0.000001);
    float a1=atan(p.y+pole.y,p.x+pole.x+0.000001);
    float w0=sin(r0*density-u_travel+0.35*sin(a0*5.0+u_time*0.3));
    float w1=sin(r1*density-u_travel+0.35*sin(a1*7.0-u_time*0.25));
    float thread0=exp(-26.0*w0*w0);
    float thread1=exp(-26.0*w1*w1);
    float sum=r0+r1, difference=r0-r1;
    // Over/under: along the fringes one family passes above the other.
    float over=0.5+0.5*cos(difference*density*0.5);
    float fringe=0.5+0.5*cos(difference*density);
    float swell=0.5+0.5*cos(sum*density*0.5-u_travel);
    vec3 colour=vec3(0.006,0.004,0.024);
    float flash=0.58+u_pulse*0.30*u_accent;
    colour+=weaveColour(u_hue+difference*0.22+r0*0.10)*thread0*flash*(0.35+0.65*over);
    colour+=weaveColour(u_hue+0.42-difference*0.22+r1*0.10)*thread1*flash*(1.0-0.65*over);
    colour+=weaveColour(u_hue+0.70+sum*0.08)*fringe*swell*0.16;
    colour+=vec3(1.0,0.92,0.80)*thread0*thread1*(0.25+u_high*0.9*u_accent);
    colour*=smoothstep(0.0,0.10,r0)*smoothstep(0.0,0.10,r1);
    colour/=1.0+screen*screen*0.22;
    gl_FragColor=vec4(1.0-exp(-colour*1.9),1.0);
}
    """.trimIndent()
}
