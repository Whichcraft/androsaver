package com.androsaver.visualizer.modes

import com.androsaver.visualizer.AudioData
import com.androsaver.visualizer.GLDraw
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

/**
 * Branches Weave (psysuals 3.29): a woven fractal tree that grows from the centre.
 *
 * Branches rebuilt on the ChromaWeave field engine. Seven trunks leave the centre
 * and each one forks six times. The shader folds the plane at every fork, so one
 * pass through six levels shades the whole tree. Every branch is a pair of threads
 * twisted around each other, and where neighbouring forks meet they close into
 * arches. The GLES2 shader carries the upstream field equations unchanged.
 *
 *   Bass   → trunk length: the whole tree breathes outward
 *   Beat   → the threads flash and a bright pulse runs from the centre to the tips
 *   Mids   → the forks open wider and the twist travels faster
 *   Treble → the fork nodes sparkle
 */
class BranchesWeaveMode : FullscreenEffectMode() {
    override val name = "BranchesWeave"
    // Upstream AnalyticField.MAX_GL_PIXELS: larger screens draw a 1080p field and upscale it.
    override val maxFieldPixels = 1920 * 1080
    // Upstream LARGE_SCREEN_GL_PIXELS: screens above 1080p (TVs) shade at most 1280x720.
    override val largeScreenFieldPixels = 1280 * 720
    // Android TV boxes report 1080p surfaces, where the cap above never applies;
    // as for ChromaWeave, frame time lowers the field resolution instead.
    override val adaptiveFieldScale = true

    internal companion object {
        const val TRUNK_REST = .38f
        const val TRUNK_MAX = .45f
        const val SPREAD_REST = .46f
        const val RING_END = 1.3f
        private val TAU = (2.0 * PI).toFloat()
        // The twist phase enters only through sin and cos of (… - travel).
        val TRAVEL_WRAP = TAU
    }

    private var time = 0f
    internal var travel = 0f; private set
    private var hue = kotlin.random.Random.nextFloat()
    private var turn = kotlin.random.Random.nextFloat() * TAU
    internal var trunk = TRUNK_REST; private set
    internal var spread = SPREAD_REST; private set
    // The pulse position is a path length from the centre along the tree.
    internal val ring = BeatRing(0f, RING_END, 1f)
    private val rot = FloatArray(4)

    internal val uniforms: Map<String, FloatArray> = LinkedHashMap<String, FloatArray>().apply {
        for (key in listOf("u_travel", "u_hue", "u_turn", "u_trunk", "u_high", "u_pulse", "u_accent", "u_ring", "u_ring_amp")) put(key, FloatArray(1))
        put("u_rot", rot)
    }

    override fun reset() {
        time = 0f; travel = 0f; trunk = TRUNK_REST; spread = SPREAD_REST
        hue = kotlin.random.Random.nextFloat()
        turn = kotlin.random.Random.nextFloat() * TAU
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
        travel = (travel + dt * (1.1f + mid * 1.2f) * motionScale) % TRAVEL_WRAP
        turn = (turn + dt * .07f * motionScale) % TAU
        hue = (hue + dt * .02f) % 1f
        val rest = minOf(TRUNK_MAX, TRUNK_REST + bass * .045f)
        trunk += (rest - trunk) * (1f - .94f.pow(step))
        spread += (SPREAD_REST + mid * .13f - spread) * (1f - .96f.pow(step))
        // Even and odd fork levels sway against each other.
        val even = spread * (1f + .14f * sin(time * .4f))
        val odd = spread * (1f + .14f * sin(time * .4f + 2.1f))
        rot[0] = cos(even); rot[1] = sin(even); rot[2] = cos(odd); rot[3] = sin(odd)
        ring.update(pulse, dt)
        uniforms.getValue("u_travel")[0] = travel
        uniforms.getValue("u_hue")[0] = hue
        uniforms.getValue("u_turn")[0] = turn
        uniforms.getValue("u_trunk")[0] = trunk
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
uniform float u_travel, u_hue, u_turn, u_trunk, u_high, u_pulse, u_accent,
              u_ring, u_ring_amp;
uniform vec4 u_rot;

vec3 weaveColour(float hue) {
    return 0.5 + 0.5*cos(6.2831853*(hue + vec3(0.0,0.3333,0.6667)));
}
void main() {
    vec2 p = vec2(2.0*gl_FragCoord.x-u_resolution.x,
                  2.0*gl_FragCoord.y-u_resolution.y)/u_resolution.y;
    float ca=cos(u_turn), sa=sin(u_turn);
    p=mat2(ca,sa,-sa,ca)*p;
    float radius=max(length(p),0.0001);
    float sector=6.2831853/7.0;
    float angle=atan(p.y,p.x+0.000001);
    float arm=floor((angle+0.5*sector)/sector);
    angle-=arm*sector;
    // Local frame of the current branch: it runs from (0,0) to (1,0).
    vec2 q=radius*vec2(cos(angle),sin(angle))/u_trunk;
    float size=u_trunk;
    float path=0.0;
    vec3 colour=vec3(0.006,0.004,0.022);
    colour+=weaveColour(u_hue+radius*0.20)*0.035*(0.5+0.5*cos(radius*9.0-u_travel));
    float flash=0.62+u_pulse*0.30*u_accent;
    for(int i=0;i<6;++i) {
        float level=float(i);
        float x=clamp(q.x,0.0,1.0);
        float along=smoothstep(-0.03,0.02,q.x)*(1.0-smoothstep(0.98,1.03,q.x));
        float phase=x*9.0-u_travel+level*1.3;
        // Two threads twist around the branch and meet at both ends.
        float wobble=0.085*sin(3.14159265*x)*sin(phase);
        float width=0.010+0.016*size;
        float d0=(q.y-wobble)*size/width;
        float d1=(q.y+wobble)*size/width;
        float over=0.5+0.5*cos(phase);
        float hue=u_hue+arm/7.0*0.75+level*0.11;
        float ring=path+x*size-u_ring;
        float lit=(flash+u_ring_amp*exp(-40.0*ring*ring)*0.9)*along;
        colour+=weaveColour(hue)*exp(-d0*d0)*(0.40+0.60*over)*lit;
        colour+=weaveColour(hue+0.10)*exp(-d1*d1)*(1.0-0.60*over)*lit;
        colour+=weaveColour(hue+0.05)*exp(-0.35*min(abs(d0),abs(d1)))*0.07*along;
        vec2 tip=(q-vec2(1.0,0.0))*size;
        colour+=vec3(1.0,0.93,0.82)*exp(-dot(tip,tip)/(width*width*5.0))*(0.10+u_high*0.55*u_accent);
        path+=size;
        // Fold onto the nearer child branch and step into its frame.
        vec2 fork=(i==0||i==2||i==4)?u_rot.xy:u_rot.zw;
        q=vec2(q.x-1.0,abs(q.y));
        q=vec2(q.x*fork.x+q.y*fork.y,-q.x*fork.y+q.y*fork.x)/0.66;
        size*=0.66;
    }
    colour/=1.0+radius*radius*0.18;
    gl_FragColor=vec4(1.0-exp(-colour*2.0),1.0);
}
    """.trimIndent()
}
