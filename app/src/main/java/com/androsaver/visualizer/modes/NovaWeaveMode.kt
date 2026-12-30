package com.androsaver.visualizer.modes

import com.androsaver.visualizer.AudioData
import com.androsaver.visualizer.GLDraw
import kotlin.math.PI
import kotlin.math.pow

/**
 * Nova Weave (psysuals 3.28): a sevenfold kaleidoscope of woven, music-shaped rings.
 *
 * Nova rebuilt on the ChromaWeave field engine. Four concentric rings spin in
 * alternating directions, each mirrored seven times around the centre. Every ring is
 * bent into a waveform whose height follows one band of the music and is wrapped in
 * fine woven filaments; two seven-pointed star outlines turn against each other
 * between the rings. The GLES2 shader carries the upstream field equations; only
 * the per-ring vector lookups are spelled out for GLSL ES 1.00.
 *
 *   Bass   → inner ring height; each beat rise throws all rings outward on
 *            springs that snap back, the outer ones a moment later
 *   Mids   → second ring height and the spin speed
 *   Treble → third ring height, star brightness and sparkle on the rings
 */
class NovaWeaveMode : FullscreenEffectMode() {
    override val name = "NovaWeave"
    // Upstream AnalyticField.MAX_GL_PIXELS: larger screens draw a 1080p field and upscale it.
    override val maxFieldPixels = 1920 * 1080
    // Upstream LARGE_SCREEN_GL_PIXELS: screens above 1080p (TVs) shade at most 1280x720.
    override val largeScreenFieldPixels = 1280 * 720
    // Android TV boxes report 1080p surfaces, where the cap above never applies;
    // as for ChromaWeave, frame time lowers the field resolution instead.
    override val adaptiveFieldScale = true

    internal companion object {
        const val RINGS = 4
        // Spin per second of each ring; neighbours turn in opposite directions.
        val SPIN = floatArrayOf(.20f, -.26f, .32f, -.38f)
        const val OFF_MIN = -.4f
        const val OFF_MAX = .9f
        private val TAU = (2.0 * PI).toFloat()
    }

    private var time = 0f
    private var hue = kotlin.random.Random.nextFloat()
    private var star = 0f
    private var beatPrev = 0f
    private val offVelocity = FloatArray(RINGS)
    private val kick = FloatArray(RINGS)      // beat rise still travelling outward
    internal val rot = FloatArray(RINGS)
    internal val off = FloatArray(RINGS)
    internal val amp = FloatArray(RINGS)

    internal val uniforms: Map<String, FloatArray> = LinkedHashMap<String, FloatArray>().apply {
        for (key in listOf("u_time", "u_hue", "u_star", "u_bass", "u_high", "u_pulse", "u_accent")) put(key, FloatArray(1))
        put("u_rot", rot); put("u_off", off); put("u_amp", amp)
    }

    override fun reset() {
        time = 0f; star = 0f; beatPrev = 0f
        hue = kotlin.random.Random.nextFloat()
        for (i in 0 until RINGS) {
            rot[i] = i / 4f * PI.toFloat(); off[i] = 0f; offVelocity[i] = 0f; kick[i] = 0f; amp[i] = 0f
        }
        resetDynamics()
    }

    init { reset() }

    internal fun advance(draw: GLDraw, audio: AudioData) {
        val response = prepare(draw, audio)
        val step = response.step
        val dt = step / 60f
        val motionScale = response.motionScale
        val bass = minOf(response.motion[0], 1.5f)
        val mid = minOf(response.motion[1], 1.5f)
        val light = response.light
        val pulse = light[0]
        time += dt * (1f + mid * .25f)
        hue = (hue + dt * .022f) % 1f
        val rise = maxOf(0f, pulse - beatPrev)
        beatPrev = pulse
        for (i in 0 until RINGS) {
            // Each ring's waveform height follows its own band.
            val band = if (i < 3) light[i] else (light[0] + light[1] + light[2]) / 3f
            amp[i] = response.smooth(amp[i], band.coerceIn(0f, 1.5f), .12f)
            // The kick reaches the outer rings a moment later.
            if (i > 0) kick[i] += (rise - kick[i]) * (1f - (1f - .5f / (1f + i)).pow(step))
            val push = if (i == 0) rise else kick[i]
            offVelocity[i] += push * .20f - off[i] * .16f * step
            offVelocity[i] *= .78f.pow(step)
            off[i] = (off[i] + offVelocity[i] * step).coerceIn(OFF_MIN, OFF_MAX)
            rot[i] = ((rot[i] + SPIN[i] * dt * motionScale * (1f + mid * .9f + bass * .5f)) % TAU + TAU) % TAU
        }
        star = (star + dt * .16f * motionScale * (1f + mid * .6f)) % (TAU * 50f)
        uniforms.getValue("u_time")[0] = time
        uniforms.getValue("u_hue")[0] = hue
        uniforms.getValue("u_star")[0] = star
        uniforms.getValue("u_bass")[0] = light[0]
        uniforms.getValue("u_high")[0] = light[2]
        uniforms.getValue("u_pulse")[0] = pulse
        uniforms.getValue("u_accent")[0] = response.accent
    }

    override fun draw(draw: GLDraw, audio: AudioData, tick: Int) {
        advance(draw, audio)
        renderField(draw, uniforms)
    }

    override val fragmentShader = """
uniform vec2 u_resolution;
uniform float u_time, u_hue, u_star, u_bass, u_high, u_pulse, u_accent;
uniform vec4 u_rot, u_off, u_amp;

vec3 weaveColour(float hue) {
    return 0.5 + 0.5*cos(6.2831853*(hue + vec3(0.0,0.3333,0.6667)));
}
// Component by loop index, spelled out for GLSL ES 1.00 drivers.
float pick(vec4 v, int i) {
    return (i==0)?v.x:((i==1)?v.y:((i==2)?v.z:v.w));
}
void main() {
    vec2 p = vec2(2.0*gl_FragCoord.x-u_resolution.x,
                  2.0*gl_FragCoord.y-u_resolution.y)/u_resolution.y;
    float radius=max(length(p),0.0001);
    float angle=atan(p.y,p.x+0.000001);
    float wedge=0.8975979;
    float centre=smoothstep(0.02,0.10,radius);
    vec3 colour=vec3(0.008,0.004,0.020);
    float sparkleGain=u_high*0.30*u_accent;
    for(int i=0;i<4;++i) {
        float layer=float(i);
        float t=abs(mod(angle+pick(u_rot,i)+wedge*0.5,wedge)-wedge*0.5)/(wedge*0.5);
        float wave=0.55*sin(t*9.4247780+u_time*1.3+layer*1.7)
                  +0.30*sin(t*21.9911486-u_time*2.1+layer)
                  +0.15*sin(t*40.8407045+u_time*3.3);
        float base=(0.19+layer*0.211)*(1.0+pick(u_off,i)*0.42);
        float d=radius-base-base*(0.05+pick(u_amp,i)*0.20)*wave;
        float line=exp(-d*d*2600.0/(1.0+layer*0.5));
        float halo=exp(-22.0*abs(d));
        float weave=sin(d*46.0+sin(t*12.5663706+u_time*0.4+layer)*1.2);
        float filament=exp(-60.0*weave*weave)*exp(-5.5*abs(d));
        float over=0.5+0.5*sin(t*25.1327412+d*30.0-u_time*0.4);
        float hue=u_hue+layer*0.19+t*0.14+d*0.9;
        float light=line*(0.90+u_pulse*0.30*u_accent)+filament*(0.34+0.30*over)+halo*0.10;
        colour+=weaveColour(hue)*light*centre;
        if(sparkleGain>0.0001 && line>0.002) {
            float sparkle=pow(max(0.0,sin(t*37.6991118+u_time*0.9+layer)),12.0);
            colour+=vec3(0.6,0.9,1.0)*sparkle*line*sparkleGain;
        }
    }
    for(int j=0;j<2;++j) {
        float side=float(j);
        float turn=(j==0)?u_star:-u_star*0.66;
        float t=abs(mod(angle+turn+wedge*0.5,wedge)-wedge*0.5)/(wedge*0.5);
        float size=((j==0)?0.51:0.72)*(1.0+u_off.x*0.25);
        float d=radius-size*(1.18-0.36*t);
        float star=exp(-d*d*1800.0)+0.10*exp(-18.0*abs(d));
        colour+=weaveColour(u_hue+0.25+side*0.30)*star*(0.34+u_bass*0.20+u_high*0.16)*centre;
    }
    // A dim woven web in the same sevenfold mirror fills the frame around
    // and between the rings.
    float tw=abs(mod(angle-u_star*0.5+wedge*0.5,wedge)-wedge*0.5)/(wedge*0.5);
    float web=sin(radius*13.0-u_time*0.5+sin(tw*9.4247780+u_time*0.2)*1.4)
             *cos(tw*9.4247780+radius*3.0);
    colour+=weaveColour(u_hue+0.55+radius*0.2)*exp(-80.0*web*web)
            *(0.16+u_pulse*0.10*u_accent)*smoothstep(0.10,0.50,radius);
    colour/=1.0+radius*radius*0.3;
    gl_FragColor=vec4(1.0-exp(-colour*2.0),1.0);
}
    """.trimIndent()
}
