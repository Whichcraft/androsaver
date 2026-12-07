package com.androsaver.visualizer.modes

import com.androsaver.visualizer.AudioData
import com.androsaver.visualizer.GLDraw
import kotlin.math.PI
import kotlin.math.pow

/**
 * Prism Tide (psysuals 3.24): caustic light on a slow sea, split into its colours.
 *
 * Three domain-warped wave fields drift horizontally, one per colour channel and each
 * slightly offset, so the thin caustic seams separate into red, green and blue lines
 * where they cross; wide, dim halos form the swell underneath. The GLES2 shader carries
 * the upstream field equations; only the per-channel array became a running product.
 *
 *   Bass   → deeper, slower swell with wider, brighter seams
 *   Mids   → the offset between the channels: the dispersion opens and closes
 *   Treble → white glints where the brightest seams of all channels meet
 */
class PrismTideMode : FullscreenEffectMode() {
    override val name = "PrismTide"
    // Upstream AnalyticField.MAX_GL_PIXELS: larger screens draw a 1080p field and upscale it.
    override val maxFieldPixels = 1920 * 1080

    internal companion object {
        // Every drift frequency in the shader is a multiple of 1/20, so wrapping here is seamless.
        val DRIFT_PERIOD = (2.0 * PI * 20.0).toFloat()
    }

    private var time = 0f
    internal var drift = 0f; private set
    private var hue = kotlin.random.Random.nextFloat()
    internal var split = .08f; private set
    internal var swell = 0f; private set

    internal val uniforms: Map<String, FloatArray> = LinkedHashMap<String, FloatArray>().apply {
        for (key in listOf("u_time", "u_drift", "u_hue", "u_split", "u_swell", "u_high",
                "u_pulse", "u_accent")) put(key, FloatArray(1))
    }

    override fun reset() {
        time = 0f; drift = 0f; split = .08f; swell = 0f
        hue = kotlin.random.Random.nextFloat()
        resetDynamics()
    }

    internal fun advance(draw: GLDraw, audio: AudioData) {
        val response = prepare(draw, audio)
        val dt = response.step / 60f
        val bass = response.motion[0]
        val mid = response.motion[1]
        val follow = 1f - .96f.pow(dt * 60f)
        // Bass deepens the swell and slows it; mids open the dispersion.
        swell += (minOf(bass, 1.5f) / 1.5f - swell) * follow
        split += (.08f + minOf(mid, 1.5f) * .30f - split) * follow
        time += dt * (1f - swell * .3f)
        drift = (drift + dt * .06f * response.motionScale) % DRIFT_PERIOD
        hue = (hue + dt * .012f) % 1f
        uniforms.getValue("u_time")[0] = time
        uniforms.getValue("u_drift")[0] = drift
        uniforms.getValue("u_hue")[0] = hue
        uniforms.getValue("u_split")[0] = split
        uniforms.getValue("u_swell")[0] = swell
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
uniform float u_time, u_drift, u_hue, u_split, u_swell, u_high, u_pulse, u_accent;

vec3 weaveColour(float hue) {
    return 0.5 + 0.5*cos(6.2831853*(hue + vec3(0.0,0.3333,0.6667)));
}
void main() {
    vec2 p = vec2(2.0*gl_FragCoord.x-u_resolution.x,
                  2.0*gl_FragCoord.y-u_resolution.y)/u_resolution.y;
    float depth=0.5-0.5*p.y;
    vec3 colour=vec3(0.004,0.012,0.030)+vec3(0.0,0.025,0.045)*depth;
    float sharp=110.0-u_swell*35.0;
    float warp=0.24+u_swell*0.14;
    float glint=1.0;
    for(int i=0;i<3;++i) {
        float offset=(float(i)-1.0)*u_split;
        vec2 z=vec2(p.x*2.4+u_drift, p.y*4.2);
        z+=warp*vec2(sin(z.y*2.1+u_time*0.31+offset), sin(z.x*1.7-u_time*0.23));
        float w=(sin(z.x*3.0+sin(z.y*2.3+u_time*0.40)*1.2+offset)
                +sin(z.x*1.3-z.y*2.7+u_time*0.27+offset*1.3)
                +sin(-z.x*2.2+z.y*1.9-u_time*0.35+offset*0.7))/3.0;
        float thread=exp(-sharp*w*w);
        float halo=exp(-6.0*abs(w));
        glint*=thread;
        vec3 unit=vec3(i==0?1.0:0.0, i==1?1.0:0.0, i==2?1.0:0.0);
        vec3 tint=mix(unit,weaveColour(u_hue+float(i)*0.3333),0.35);
        colour+=tint*(thread*(0.70+u_pulse*0.25*u_accent)+halo*(0.05+u_swell*0.05));
    }
    colour+=vec3(0.9,0.95,1.0)*glint*glint*u_high*0.9*u_accent;
    colour*=1.0-0.25*p.x*p.x/(1.0+p.x*p.x);
    gl_FragColor=vec4(1.0-exp(-colour*1.8),1.0);
}
    """.trimIndent()
}
