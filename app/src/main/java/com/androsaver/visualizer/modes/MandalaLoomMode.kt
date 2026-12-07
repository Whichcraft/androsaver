package com.androsaver.visualizer.modes

import com.androsaver.visualizer.AudioData
import com.androsaver.visualizer.GLDraw
import kotlin.math.ln
import kotlin.math.pow

/**
 * Mandala Loom (psysuals 3.24): a slow tunnel of woven rings travelling towards the viewer.
 *
 * ChromaWeave's flat radius becomes a log-polar depth coordinate, so the weave turns
 * into concentric bands that travel outward; a sixfold fold gives the mandala symmetry.
 * Every band has its own thread phase, so neighbouring rings interlace, and a thin dark
 * seam separates them. The GLES2 shader carries the upstream field equations unchanged.
 *
 *   Bass   → a bright gold ring launched from the centre on each beat rise
 *   Mids   → travel speed and twist of the bands
 *   Treble → cyan sparkle on the thread crossings
 */
class MandalaLoomMode : FullscreenEffectMode() {
    override val name = "MandalaLoom"
    // Upstream AnalyticField.MAX_GL_PIXELS: larger screens draw a 1080p field and upscale it.
    override val maxFieldPixels = 1920 * 1080
    // psysuals 3.26: on screens above 1080p (TVs) shade at most 1280x720.
    override val largeScreenFieldPixels = 1280 * 720
    // Android TV boxes report 1080p surfaces, where the cap above never applies
    // and this shader ran at 6-8 FPS; let frame time lower the field instead.
    override val adaptiveFieldScale = true

    internal companion object {
        val RING_START = ln(0.12f)     // depth where a beat ring is launched
        val RING_END = ln(2.5f)        // depth beyond the frame corners
        const val RISE_THRESHOLD = .08f
    }

    private var time = 0f
    private var travel = 0f
    private var twist = .15f
    private var hue = kotlin.random.Random.nextFloat()
    private var turn = 0f
    internal var ring = RING_END; private set
    internal var ringAmp = 0f; private set
    private var pulsePrev = 0f

    internal val uniforms: Map<String, FloatArray> = LinkedHashMap<String, FloatArray>().apply {
        for (key in listOf("u_time", "u_travel", "u_twist", "u_hue", "u_turn", "u_high",
                "u_pulse", "u_accent", "u_ring", "u_ring_amp")) put(key, FloatArray(1))
    }

    override fun reset() {
        time = 0f; travel = 0f; twist = .15f; turn = 0f
        hue = kotlin.random.Random.nextFloat()
        ring = RING_END; ringAmp = 0f; pulsePrev = 0f
        resetDynamics()
    }

    internal fun advance(draw: GLDraw, audio: AudioData) {
        val response = prepare(draw, audio)
        val dt = response.step / 60f
        val motionScale = response.motionScale
        val mid = response.motion[1]
        val pulse = response.light[0]
        time += dt * (1f + mid * .2f)
        // Bands travel outward all the time; mids speed them up and twist them.
        travel += dt * (.35f + mid * .40f) * motionScale
        twist += (.15f + minOf(mid, 1.5f) * .35f - twist) * (1f - .97f.pow(dt * 60f))
        turn += dt * .05f * motionScale
        hue = (hue + dt * .015f) % 1f
        // Every clear beat rise launches a gold ring from the centre.
        val rise = pulse - pulsePrev
        pulsePrev = pulse
        if (rise > RISE_THRESHOLD) {
            ring = RING_START
            ringAmp = minOf(1.2f, ringAmp * .5f + rise * 2f)
        }
        if (ring < RING_END) ring += dt * 1.6f
        ringAmp *= .25f.pow(dt)
        uniforms.getValue("u_time")[0] = time
        uniforms.getValue("u_travel")[0] = travel
        uniforms.getValue("u_twist")[0] = twist
        uniforms.getValue("u_hue")[0] = hue
        uniforms.getValue("u_turn")[0] = turn
        uniforms.getValue("u_high")[0] = response.light[2]
        uniforms.getValue("u_pulse")[0] = pulse
        uniforms.getValue("u_accent")[0] = response.accent
        uniforms.getValue("u_ring")[0] = ring
        uniforms.getValue("u_ring_amp")[0] = ringAmp
    }

    override fun draw(draw: GLDraw, audio: AudioData, tick: Int) {
        advance(draw, audio)
        renderField(draw, uniforms)
    }

    override val fragmentShader = """
uniform vec2 u_resolution;
uniform float u_time, u_travel, u_twist, u_hue, u_turn, u_high, u_pulse, u_accent,
              u_ring, u_ring_amp;

vec3 weaveColour(float hue) {
    return 0.5 + 0.5*cos(6.2831853*(hue + vec3(0.0,0.3333,0.6667)));
}
void main() {
    vec2 p = vec2(2.0*gl_FragCoord.x-u_resolution.x,
                  2.0*gl_FragCoord.y-u_resolution.y)/u_resolution.y;
    float ca=cos(u_turn), sa=sin(u_turn);
    p=mat2(ca,sa,-sa,ca)*p;
    float radius=max(length(p),0.0001);
    float angle=atan(p.y,p.x+0.000001);
    float wedge=1.0471975512;
    float folded=abs(mod(angle+wedge*0.5,wedge)-wedge*0.5);
    float depth=log(radius);
    float centre=smoothstep(0.04,0.20,radius);
    vec3 rim=mix(vec3(0.30,0.22,1.0),vec3(1.0,0.72,0.28),smoothstep(0.25,1.35,radius));
    vec3 colour=vec3(0.010,0.006,0.030);
    float sparkleGain=u_high*0.18*u_accent;
    for(int i=0;i<3;++i) {
        float layer=float(i);
        float u=depth*(2.6+layer*0.7)-u_travel*(1.0+layer*0.15);
        float band=floor(u);
        float f=fract(u)-0.5;
        // Golden-ratio phase step: every band differs from its neighbours.
        float phase=fract(band*0.6180340+layer*0.29)*6.2831853;
        float v=folded*(4.0+layer)+u_twist*u+phase;
        float weave=sin(f*6.2831853+sin(v*3.0+u_time*0.3)*0.9)*cos(v*2.0-u_time*0.25+layer);
        float thread=exp(-70.0*weave*weave);
        float halo=exp(-7.0*abs(weave));
        float seam=1.0-smoothstep(0.40,0.5,abs(f));
        float hue=u_hue+depth*0.12+layer*0.17+folded*0.30;
        vec3 tint=weaveColour(hue)*0.55+rim*0.45;
        float light=((0.62+u_pulse*0.25*u_accent)*thread+halo*0.14)*seam;
        colour+=tint*light*centre/(1.0+layer*0.6);
        // Sparkle only shows on a thread; skipping it elsewhere saves four
        // transcendental calls per layer on most pixels.
        if(sparkleGain>0.0001 && thread>0.002) {
            float sparkle=pow(max(0.0,sin(v*6.0+u_time*0.4)*cos(f*12.0)),16.0);
            colour+=vec3(0.25,0.85,1.0)*sparkle*thread*seam*sparkleGain*centre;
        }
    }
    float ring=depth-u_ring;
    colour+=vec3(1.0,0.78,0.38)*u_ring_amp*exp(-30.0*ring*ring)*centre*0.6;
    colour/=1.0+radius*radius*0.25;
    gl_FragColor=vec4(1.0-exp(-colour*2.0),1.0);
}
    """.trimIndent()
}
