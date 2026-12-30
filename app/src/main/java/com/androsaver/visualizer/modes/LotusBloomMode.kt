package com.androsaver.visualizer.modes

import com.androsaver.visualizer.AudioData
import com.androsaver.visualizer.GLDraw
import kotlin.math.PI
import kotlin.math.pow
import kotlin.math.sin

/**
 * Lotus Bloom (psysuals 3.28): a mandala of layered glass petals that opens with the music.
 *
 * Four rings of pointed petals lie around a jewel at the centre, each ring offset by
 * half a petal from the next and turning slowly against its neighbours. Every petal
 * has a bright outline, a soft glow towards its tip and woven veins inside; the rings
 * overlap like coloured glass. The GLES2 shader carries the upstream field equations
 * unchanged.
 *
 *   Bass   → the flower opens: all petals grow longer with the smoothed bass
 *   Beat   → a bloom of light travels from the heart out through the rings
 *   Mids   → vein movement and turning speed
 *   Treble → sparkle along the petal outlines and a brighter jewel
 */
class LotusBloomMode : FullscreenEffectMode() {
    override val name = "LotusBloom"
    // Upstream AnalyticField.MAX_GL_PIXELS: larger screens draw a 1080p field and upscale it.
    override val maxFieldPixels = 1920 * 1080
    // Upstream LARGE_SCREEN_GL_PIXELS: screens above 1080p (TVs) shade at most 1280x720.
    override val largeScreenFieldPixels = 1280 * 720
    // Android TV boxes report 1080p surfaces, where the cap above never applies;
    // as for ChromaWeave, frame time lowers the field resolution instead.
    override val adaptiveFieldScale = true

    internal companion object {
        private val TAU = (2.0 * PI).toFloat()
        // The turn is used with factors 1, -0.6 and 4 on 8/16 petals; after five
        // full turns every one of them is back at a whole petal.
        val TURN_WRAP = TAU * 5f
        const val HEART_HUE = .86f      // magenta heart
        const val OPEN_MAX = 1.5f
    }

    private var time = 0f
    private var vein = 0f
    private var hue = HEART_HUE
    internal var turn = 0f; private set
    internal var bloom = 0f; private set
    internal val ring = BeatRing(0f, 2.6f, 1.3f)

    internal val uniforms: Map<String, FloatArray> = LinkedHashMap<String, FloatArray>().apply {
        for (key in listOf("u_time", "u_vein", "u_hue", "u_turn", "u_open", "u_high", "u_pulse", "u_accent", "u_ring", "u_ring_amp")) put(key, FloatArray(1))
    }

    override fun reset() {
        time = 0f; vein = 0f; hue = HEART_HUE; turn = 0f; bloom = 0f
        ring.reset()
        resetDynamics()
    }

    internal fun advance(draw: GLDraw, audio: AudioData) {
        val response = prepare(draw, audio)
        val step = response.step
        val dt = step / 60f
        val motionScale = response.motionScale
        val bass = minOf(response.motion[0], 1.5f)
        val mid = minOf(response.motion[1], 1.5f)
        val pulse = response.light[0]
        time += dt
        vein = (vein + dt * (.55f + mid * .7f)) % (TAU * 5f)
        turn = (turn + dt * .045f * motionScale * (1f + mid * .6f)) % TURN_WRAP
        hue = (hue + dt * .008f) % 1f
        // The flower breathes slowly by itself and opens with the bass.
        val rest = .35f + .20f * sin(time * .23f) + bass * .55f
        bloom += (minOf(OPEN_MAX, rest) - bloom) * (1f - .95f.pow(step))
        ring.update(pulse, dt)
        uniforms.getValue("u_time")[0] = time
        uniforms.getValue("u_vein")[0] = vein
        uniforms.getValue("u_hue")[0] = hue
        uniforms.getValue("u_turn")[0] = turn
        uniforms.getValue("u_open")[0] = bloom
        uniforms.getValue("u_high")[0] = response.light[2]
        uniforms.getValue("u_pulse")[0] = pulse
        uniforms.getValue("u_accent")[0] = response.accent
        uniforms.getValue("u_ring")[0] = ring.position
        uniforms.getValue("u_ring_amp")[0] = ring.amp
    }

    override fun draw(draw: GLDraw, audio: AudioData, tick: Int) {
        advance(draw, audio)
        renderField(draw, uniforms)
    }

    override val fragmentShader = """
uniform vec2 u_resolution;
uniform float u_time, u_vein, u_hue, u_turn, u_open, u_high, u_pulse, u_accent,
              u_ring, u_ring_amp;

vec3 weaveColour(float hue) {
    return 0.5 + 0.5*cos(6.2831853*(hue + vec3(0.0,0.3333,0.6667)));
}
void main() {
    vec2 p = vec2(2.0*gl_FragCoord.x-u_resolution.x,
                  2.0*gl_FragCoord.y-u_resolution.y)/u_resolution.y;
    float radius=max(length(p),0.0001);
    float angle=atan(p.y,p.x+0.000001);
    vec3 colour=vec3(0.010,0.004,0.022);
    float sparkleGain=u_high*0.35*u_accent;
    for(int i=0;i<4;++i) {
        float layer=float(i);
        float petals=(i<2)?8.0:16.0;
        float spin=(i==0||i==2)?1.0:-0.6;
        // Half a petal of offset between neighbouring rings.
        float s=(angle+u_turn*spin)*petals/6.2831853+layer*0.5;
        float t=abs(fract(s)-0.5)*2.0;          // 0 on the petal axis, 1 between petals
        float inner=0.07+layer*0.19;
        float length_=(0.30+layer*0.035)*(0.80+u_open*0.32);
        // Pointed petal: full length on the axis, closing to the base between petals.
        float outline=inner+length_*pow(max(0.0,1.0-t*t),0.75);
        float along=clamp((radius-inner)/max(outline-inner,0.0001),0.0,1.5);
        float inside=smoothstep(inner-0.012,inner+0.012,radius)
                    *(1.0-smoothstep(outline-0.010,outline+0.010,radius));
        float d=radius-outline;
        float rim=exp(-d*d*5200.0)*smoothstep(inner-0.02,inner+0.03,radius);
        float weave=sin(t*7.8539816+sin(along*6.0-u_vein+layer)*0.9)*cos(along*5.0+u_vein*0.6+layer*1.3);
        float vein=exp(-55.0*weave*weave);
        float hue=u_hue+layer*0.14+along*0.10+t*0.05;
        float glow=along*along*0.20+0.05;
        float light=rim*(0.85+u_pulse*0.30*u_accent)+inside*(vein*0.34+glow);
        colour+=weaveColour(hue)*light/(1.0+layer*0.15);
        if(sparkleGain>0.0001 && rim>0.002) {
            float sparkle=pow(max(0.0,sin(t*31.4159265+u_time*1.1+layer*2.0)),10.0);
            colour+=vec3(0.75,0.95,1.0)*sparkle*rim*sparkleGain;
        }
    }
    // The jewel: a small twelve-rayed heart.
    float rays=0.5+0.5*cos(angle*12.0-u_turn*4.0);
    colour+=(weaveColour(u_hue+0.92)*0.6+vec3(0.4))*exp(-radius*radius*(190.0-rays*90.0))
            *(0.55+u_high*0.35*u_accent+u_pulse*0.25*u_accent);
    float ring=radius-u_ring;
    colour*=1.0+u_ring_amp*1.5*exp(-22.0*ring*ring);
    colour/=1.0+radius*radius*0.22;
    gl_FragColor=vec4(1.0-exp(-colour*1.9),1.0);
}
    """.trimIndent()
}
