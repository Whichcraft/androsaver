package com.androsaver.visualizer.modes

import com.androsaver.visualizer.AudioData
import com.androsaver.visualizer.GLDraw
import kotlin.math.PI
import kotlin.math.pow

/**
 * Hex Loom (psysuals 3.28): an endless honeycomb of woven rosettes.
 *
 * The plane is cut into hexagonal cells and every cell is folded twelve times
 * around its own centre, so the weave repeats as a seamless tessellated
 * kaleidoscope instead of one central mandala. Two layers of threads and a petal
 * ring fill each cell; the whole lattice turns and drifts slowly. The GLES2 shader
 * carries the upstream field equations unchanged.
 *
 *   Bass   → the cells breathe: the lattice zooms with the smoothed bass
 *   Beat   → a wave of light runs outward across the cells from the centre
 *   Mids   → weave speed
 *   Treble → sparkle on the threads and bright cell corners
 */
class HexLoomMode : FullscreenEffectMode() {
    override val name = "HexLoom"
    // Upstream AnalyticField.MAX_GL_PIXELS: larger screens draw a 1080p field and upscale it.
    override val maxFieldPixels = 1920 * 1080
    // Upstream LARGE_SCREEN_GL_PIXELS: screens above 1080p (TVs) shade at most 1280x720.
    override val largeScreenFieldPixels = 1280 * 720
    // Android TV boxes report 1080p surfaces, where the cap above never applies;
    // as for ChromaWeave, frame time lowers the field resolution instead.
    override val adaptiveFieldScale = true

    internal companion object {
        // The lattice repeats after these drift distances, so the drift wraps.
        const val DRIFT_WRAP_X = 1f
        const val DRIFT_WRAP_Y = 1.7320508f
        const val REST_ZOOM = 1.25f
        private val TAU = (2.0 * PI).toFloat()
    }

    private var time = 0f
    private var weave = 0f
    private var hue = kotlin.random.Random.nextFloat()
    private var turn = 0f
    internal var zoom = REST_ZOOM; private set
    internal val drift = FloatArray(2)
    internal val ring = BeatRing(0f, 3f, 1.5f)

    internal val uniforms: Map<String, FloatArray> = LinkedHashMap<String, FloatArray>().apply {
        for (key in listOf("u_time", "u_weave", "u_hue", "u_turn", "u_zoom", "u_high", "u_pulse", "u_accent", "u_ring", "u_ring_amp")) put(key, FloatArray(1))
        put("u_drift", drift)
    }

    override fun reset() {
        time = 0f; weave = 0f; turn = 0f; zoom = REST_ZOOM
        hue = kotlin.random.Random.nextFloat()
        drift[0] = 0f; drift[1] = 0f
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
        val elapsed = dt * (1f + mid * .18f)
        time += elapsed
        weave = (weave + elapsed * (.75f + mid * .30f)) % TAU
        turn += dt * .035f * motionScale
        hue = (hue + dt * .018f) % 1f
        // Bass makes the cells swell (a lower zoom shows larger cells).
        zoom += (REST_ZOOM - bass * .22f - zoom) * (1f - .94f.pow(step))
        drift[0] = (drift[0] + dt * .030f * motionScale) % DRIFT_WRAP_X
        drift[1] = (drift[1] + dt * .017f * motionScale) % DRIFT_WRAP_Y
        ring.update(pulse, dt)
        uniforms.getValue("u_time")[0] = time
        uniforms.getValue("u_weave")[0] = weave
        uniforms.getValue("u_hue")[0] = hue
        uniforms.getValue("u_turn")[0] = turn
        uniforms.getValue("u_zoom")[0] = zoom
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
uniform vec2 u_resolution, u_drift;
uniform float u_time, u_weave, u_hue, u_turn, u_zoom, u_high, u_pulse, u_accent,
              u_ring, u_ring_amp;

vec3 weaveColour(float hue) {
    return 0.5 + 0.5*cos(6.2831853*(hue + vec3(0.0,0.3333,0.6667)));
}
void main() {
    vec2 p = vec2(2.0*gl_FragCoord.x-u_resolution.x,
                  2.0*gl_FragCoord.y-u_resolution.y)/u_resolution.y;
    float screen=length(p);
    float ca=cos(u_turn), sa=sin(u_turn);
    vec2 g=mat2(ca,sa,-sa,ca)*p*u_zoom+u_drift;
    // Nearest centre of a hexagonal lattice (two offset rectangular grids).
    vec2 size=vec2(1.0,1.7320508);
    vec2 a=mod(g,size)-size*0.5;
    vec2 b=mod(g-size*0.5,size)-size*0.5;
    vec2 local=(dot(a,a)<dot(b,b))?a:b;
    float radius=length(local);
    float angle=atan(local.y,local.x+0.000001);
    float wedge=1.0471975512;
    float folded=abs(mod(angle+wedge*0.5,wedge)-wedge*0.5);
    vec2 q=radius*vec2(cos(folded),sin(folded));
    // Distance to the cell border: 0 at the centre, 0.5 on the edge.
    float edge=0.5-q.x;
    float centre=smoothstep(0.03,0.12,radius);
    vec3 colour=vec3(0.006,0.004,0.024);
    float sparkleGain=u_high*0.20*u_accent;
    for(int i=0;i<2;++i) {
        float layer=float(i);
        vec2 z=q*(5.0+layer*3.0);
        z.x+=0.35*sin(z.y*1.6+u_time*0.23+layer);
        z.y+=0.25*sin(z.x*1.3-u_time*0.19);
        float weave=sin(z.x*2.0-u_weave+sin(z.y*2.6+u_time*0.31))*cos(z.y*3.2+u_time*0.4);
        float thread=exp(-80.0*weave*weave);
        float halo=exp(-7.0*abs(weave));
        float over=0.5+0.5*sin(z.x*2.3+z.y*1.7-u_time*0.42);
        float hue=u_hue+layer*0.21+radius*0.55+folded*0.30+weave*0.06;
        float light=(0.62+u_pulse*0.25*u_accent)*thread*(0.42+over*0.58)+halo*0.13;
        colour+=weaveColour(hue)*light*centre/(1.0+layer*0.5);
        if(sparkleGain>0.0001 && thread>0.002) {
            float sparkle=pow(max(0.0,sin(z.x*4.0+u_time*0.5)*cos(z.y*4.3-u_time*0.2)),18.0);
            colour+=vec3(0.25,0.8,1.0)*sparkle*thread*sparkleGain*centre;
        }
    }
    // A petal ring in every cell and a thin bright seam along the cell edges.
    float petal=radius-(0.27+0.05*cos(angle*6.0+u_time*0.25));
    colour+=weaveColour(u_hue+0.45+radius*0.4)*exp(-900.0*petal*petal)*0.30*centre;
    colour+=weaveColour(u_hue+0.72)*exp(-edge*edge*2600.0)*(0.20+u_high*0.25*u_accent);
    float ring=screen-u_ring;
    colour*=1.0+u_ring_amp*1.6*exp(-14.0*ring*ring);
    colour/=1.0+screen*screen*0.25;
    gl_FragColor=vec4(1.0-exp(-colour*2.0),1.0);
}
    """.trimIndent()
}
