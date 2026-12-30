package com.androsaver.visualizer.modes

import com.androsaver.visualizer.AudioData
import com.androsaver.visualizer.GLDraw
import kotlin.math.PI
import kotlin.math.ln
import kotlin.math.pow

/**
 * Spiral Weave (psysuals 3.28): a woven vortex of spiral arms flying towards the viewer.
 *
 * Spiral rebuilt on the ChromaWeave field engine. The frame is read in log-polar
 * coordinates, so the arms are true logarithmic spirals that keep their shape while
 * they stream outward. Three layers of arms wind in opposite directions and cross
 * over each other. The GLES2 shader carries the upstream field equations unchanged.
 *
 *   Bass   → travel speed; each beat rise makes the vortex jump outward on a
 *            spring and launches a bright ring from the centre
 *   Mids   → how tightly the arms wind
 *   Treble → white-cyan sparkle on the threads
 */
class SpiralWeaveMode : FullscreenEffectMode() {
    override val name = "SpiralWeave"
    // Upstream AnalyticField.MAX_GL_PIXELS: larger screens draw a 1080p field and upscale it.
    override val maxFieldPixels = 1920 * 1080
    // Upstream LARGE_SCREEN_GL_PIXELS: screens above 1080p (TVs) shade at most 1280x720.
    override val largeScreenFieldPixels = 1280 * 720
    // Android TV boxes report 1080p surfaces, where the cap above never applies;
    // as for ChromaWeave, frame time lowers the field resolution instead.
    override val adaptiveFieldScale = true

    internal companion object {
        val RING_START = ln(0.10f)
        val RING_END = ln(2.8f)
        // Every layer's travel factor times this is a whole number of turns, so
        // the travel phase wraps without a visible jump.
        val TRAVEL_WRAP = (4.0 * PI).toFloat()
        const val SCALE_MIN = .85f
        const val SCALE_MAX = 1.30f
    }

    private var time = 0f
    internal var travel = 0f; private set
    internal var twist = 1.1f; private set
    private var hue = kotlin.random.Random.nextFloat()
    private var turn = 0f
    internal var scale = 1f; private set
    private var scaleVelocity = 0f
    private var beatPrev = 0f
    internal val ring = BeatRing(RING_START, RING_END, 1.7f)

    internal val uniforms: Map<String, FloatArray> = LinkedHashMap<String, FloatArray>().apply {
        for (key in listOf("u_time", "u_travel", "u_twist", "u_hue", "u_turn", "u_scale", "u_high", "u_pulse", "u_accent", "u_ring", "u_ring_amp")) put(key, FloatArray(1))
    }

    override fun reset() {
        time = 0f; travel = 0f; twist = 1.1f; turn = 0f
        hue = kotlin.random.Random.nextFloat()
        scale = 1f; scaleVelocity = 0f; beatPrev = 0f
        ring.reset()
        resetDynamics()
    }

    internal fun advance(draw: GLDraw, audio: AudioData) {
        val response = prepare(draw, audio)
        val step = response.step
        val dt = step / 60f
        val motionScale = response.motionScale
        val bass = response.motion[0]
        val mid = response.motion[1]
        val pulse = response.light[0]
        time += dt * (1f + mid * .2f)
        // The arms stream outward all the time; bass speeds them up.
        travel = (travel + dt * (.55f + minOf(bass, 1.5f) * .60f) * motionScale) % TRAVEL_WRAP
        twist += (1.1f + minOf(mid, 1.5f) * .7f - twist) * (1f - .97f.pow(step))
        turn += dt * .10f * motionScale
        hue = (hue + dt * .02f) % 1f
        // Beat spring: a rise throws the vortex outward, then it settles.
        val rise = maxOf(0f, pulse - beatPrev)
        beatPrev = pulse
        scaleVelocity += rise * .10f + (1f - scale) * .10f * step
        scaleVelocity *= .80f.pow(step)
        scale = (scale + scaleVelocity * step).coerceIn(SCALE_MIN, SCALE_MAX)
        ring.update(pulse, dt)
        uniforms.getValue("u_time")[0] = time
        uniforms.getValue("u_travel")[0] = travel
        uniforms.getValue("u_twist")[0] = twist
        uniforms.getValue("u_hue")[0] = hue
        uniforms.getValue("u_turn")[0] = turn
        uniforms.getValue("u_scale")[0] = scale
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
uniform float u_time, u_travel, u_twist, u_hue, u_turn, u_scale, u_high, u_pulse,
              u_accent, u_ring, u_ring_amp;

vec3 weaveColour(float hue) {
    return 0.5 + 0.5*cos(6.2831853*(hue + vec3(0.0,0.3333,0.6667)));
}
void main() {
    vec2 p = vec2(2.0*gl_FragCoord.x-u_resolution.x,
                  2.0*gl_FragCoord.y-u_resolution.y)/u_resolution.y;
    float ca=cos(u_turn), sa=sin(u_turn);
    p=mat2(ca,sa,-sa,ca)*p/u_scale;
    float radius=max(length(p),0.0001);
    float angle=atan(p.y,p.x+0.000001);
    float depth=log(radius);
    float centre=smoothstep(0.03,0.16,radius);
    float nearness=0.35+0.65*smoothstep(0.05,1.10,radius);
    vec3 colour=vec3(0.006,0.004,0.022);
    float sparkleGain=u_high*0.18*u_accent;
    for(int i=0;i<3;++i) {
        float layer=float(i);
        float arms=(i==2)?3.0:6.0;
        float wind=(i==1)?-0.7:((i==2)?1.6:1.0);
        float s=(angle+wind*u_twist*depth)*arms/6.2831853;
        float arm=floor(s);
        float f=fract(s)-0.5;
        // Whole-turn phase step per arm: the cross rings stagger from arm to
        // arm, and the pattern still closes where the angle wraps.
        float v=depth*(2.2+layer*0.6)-u_travel*(1.0+layer*0.5)+arm*6.2831853/arms;
        // The first layer keeps nearly straight threads so the arms read
        // clearly; the others wiggle more and weave through them.
        float wiggle=(i==0)?0.30:((i==1)?0.9:0.6);
        float weave=sin(f*6.2831853+sin(v*3.0+u_time*0.3)*wiggle)*cos(v*2.0-u_time*0.25+layer);
        float thread=exp(-70.0*weave*weave);
        float halo=exp(-7.0*abs(weave));
        float seam=1.0-smoothstep(0.40,0.5,abs(f));
        float hue=u_hue+arm/arms+depth*0.14+layer*0.17;
        float band=1.0-smoothstep(0.10,0.48,abs(f));
        float light=((0.62+u_pulse*0.25*u_accent)*thread+halo*0.12+band*0.07)*seam;
        colour+=weaveColour(hue)*light*centre*nearness/(1.0+layer*0.6);
        if(sparkleGain>0.0001 && thread>0.002) {
            float sparkle=pow(max(0.0,sin(v*6.0+u_time*0.4)*cos(f*12.0)),16.0);
            colour+=vec3(0.25,0.85,1.0)*sparkle*thread*seam*sparkleGain*centre;
        }
    }
    float ring=depth-u_ring;
    colour+=(vec3(0.55)+0.45*weaveColour(u_hue+0.5))*u_ring_amp*exp(-30.0*ring*ring)*centre*smoothstep(0.12,0.4,radius)*0.6;
    colour/=1.0+radius*radius*0.2;
    gl_FragColor=vec4(1.0-exp(-colour*2.0),1.0);
}
    """.trimIndent()
}
