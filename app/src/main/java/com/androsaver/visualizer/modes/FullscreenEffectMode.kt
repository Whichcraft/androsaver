package com.androsaver.visualizer.modes

import android.opengl.GLES20
import com.androsaver.visualizer.FieldScaleGovernor
import com.androsaver.visualizer.GLDraw
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * GLES2 adaptation of upstream FullscreenField. Draws into the current scene FBO,
 * never a readback. Modes with a [maxFieldPixels] budget (upstream
 * `AnalyticField.MAX_GL_PIXELS`, psysuals 3.25) fill a smaller offscreen
 * framebuffer on larger screens, which is stretched over the screen with
 * linear filtering, so per-pixel shader cost falls with the square of the scale.
 */
abstract class FullscreenEffectMode : BaseMode() {
    protected abstract val fragmentShader: String
    /** GPU sample budget for the on-screen draw; 0 keeps every screen pixel. */
    protected open val maxFieldPixels: Int = 0
    /**
     * Optional tighter budget for screens larger than [maxFieldPixels] (TVs),
     * upstream `LARGE_SCREEN_GL_PIXELS`; 0 keeps [maxFieldPixels].
     */
    protected open val largeScreenFieldPixels: Int = 0
    /**
     * Opt-in frame-time governor for heavy shaders: frames slower than about
     * 30 FPS lower the field resolution down to [minFieldPixels], and it climbs
     * back with headroom. Android TV boxes report 1080p surfaces on 4K panels,
     * so [largeScreenFieldPixels] alone never applies there.
     */
    protected open val adaptiveFieldScale: Boolean = false
    /** Smallest field the governor may draw; the fields stay smooth when upscaled. */
    protected open val minFieldPixels: Int = 512 * 288
    private val governor = FieldScaleGovernor()
    private var lastFieldNs = 0L
    private var program = 0
    private var vbo = 0
    private var position = 0
    private val locations = mutableMapOf<String, Int>()
    private var resolutionLocation = -1
    private var upscaleProgram = 0
    private var upscalePosition = 0
    private var upscaleTexture = -1
    private var fieldFbo = 0
    private var fieldTex = 0
    private var fieldW = 0
    private var fieldH = 0
    private var offscreenFailed = false
    private val glState = IntArray(4)

    internal companion object {
        /** Upstream `screen_scale` without the quality governor, which Android does not have. */
        fun fieldScale(width: Int, height: Int, maxPixels: Int): Float {
            if (maxPixels <= 0) return 1f
            val area = maxOf(1L, width.toLong() * height.toLong())
            return minOf(1f, kotlin.math.sqrt(maxPixels.toDouble() / area).toFloat())
        }
        /** Upstream `gl_pixel_budget`: the tighter budget applies only above [maxPixels]. */
        fun pixelBudget(width: Int, height: Int, maxPixels: Int, largeScreenPixels: Int): Int {
            val area = width.toLong() * height.toLong()
            return if (maxPixels > 0 && largeScreenPixels > 0 && area > maxPixels) minOf(maxPixels, largeScreenPixels)
            else maxPixels
        }
        const val UPSCALE_SHADER = "uniform sampler2D u_tex; varying vec2 vUV; void main(){ gl_FragColor=texture2D(u_tex,vUV); }"
    }

    override fun onSurfaceCreated() {
        // Handles from the old EGL context are already gone; just forget them.
        program = 0; vbo = 0; locations.clear(); resolutionLocation = -1
        upscaleProgram = 0; upscaleTexture = -1
        fieldFbo = 0; fieldTex = 0; fieldW = 0; fieldH = 0; offscreenFailed = false
        lastFieldNs = 0L
    }
    private fun shader(type: Int, code: String): Int {
        val id = GLES20.glCreateShader(type)
        check(id != 0) { "Cannot allocate effect shader" }
        GLES20.glShaderSource(id, code); GLES20.glCompileShader(id)
        val status = IntArray(1); GLES20.glGetShaderiv(id, GLES20.GL_COMPILE_STATUS, status, 0)
        if (status[0] == 0) { val message = GLES20.glGetShaderInfoLog(id); GLES20.glDeleteShader(id); error("Effect shader failed: $message") }
        return id
    }
    private fun link(fragmentSource: String): Int {
        val vertex = shader(GLES20.GL_VERTEX_SHADER, VERTEX_SHADER)
        var fragment = 0
        var candidate = 0
        try {
            fragment = shader(GLES20.GL_FRAGMENT_SHADER, "#ifdef GL_FRAGMENT_PRECISION_HIGH\nprecision highp float;\n#else\nprecision mediump float;\n#endif\n"+fragmentSource)
            candidate = GLES20.glCreateProgram(); check(candidate != 0)
            GLES20.glAttachShader(candidate, vertex); GLES20.glAttachShader(candidate, fragment); GLES20.glLinkProgram(candidate)
            val status = IntArray(1); GLES20.glGetProgramiv(candidate, GLES20.GL_LINK_STATUS, status, 0)
            check(status[0] != 0) { "Effect shader link failed" }
            val linked = candidate; candidate = 0
            return linked
        } finally {
            GLES20.glDeleteShader(vertex); if (fragment != 0) GLES20.glDeleteShader(fragment)
            if (candidate != 0) GLES20.glDeleteProgram(candidate)
        }
    }
    private fun initialise() {
        if (program != 0) return
        var candidate = 0
        try {
            candidate = link(fragmentShader)
            val data = floatArrayOf(-1f,-1f,1f,-1f,1f,1f,-1f,-1f,1f,1f,-1f,1f)
            val buffer = ByteBuffer.allocateDirect(data.size*4).order(ByteOrder.nativeOrder()).asFloatBuffer().put(data).also { it.position(0) }
            val ids = IntArray(1); GLES20.glGenBuffers(1, ids, 0); vbo = ids[0]; check(vbo != 0)
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, vbo)
            GLES20.glBufferData(GLES20.GL_ARRAY_BUFFER, data.size*4, buffer, GLES20.GL_STATIC_DRAW)
            position = GLES20.glGetAttribLocation(candidate,"aPos")
            resolutionLocation = GLES20.glGetUniformLocation(candidate,"u_resolution")
            program = candidate; candidate = 0
        } finally {
            if (candidate != 0) GLES20.glDeleteProgram(candidate)
        }
    }
    protected fun renderField(draw: GLDraw, uniforms: Map<String, FloatArray>) {
        initialise()
        val scale = if (offscreenFailed) 1f else fieldScale(draw.W, draw.H,
            pixelBudget(draw.W, draw.H, maxFieldPixels, largeScreenFieldPixels)) * adaptiveScale(draw)
        val width = maxOf(1, kotlin.math.round(draw.W * scale).toInt())
        val height = maxOf(1, kotlin.math.round(draw.H * scale).toInt())
        if ((width == draw.W && height == draw.H) || !ensureOffscreen(width, height)) {
            drawField(uniforms, draw.W, draw.H)
            return
        }
        // Remember the scene target and viewport, fill the reduced framebuffer,
        // then stretch it over the screen with linear filtering.
        GLES20.glGetIntegerv(GLES20.GL_FRAMEBUFFER_BINDING, glState, 0)
        val target = glState[0]
        GLES20.glGetIntegerv(GLES20.GL_VIEWPORT, glState, 0)
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, fieldFbo)
        GLES20.glViewport(0, 0, width, height)
        drawField(uniforms, width, height)
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, target)
        GLES20.glViewport(glState[0], glState[1], glState[2], glState[3])
        if (upscaleProgram == 0) {
            upscaleProgram = link(UPSCALE_SHADER)
            upscalePosition = GLES20.glGetAttribLocation(upscaleProgram, "aPos")
            upscaleTexture = GLES20.glGetUniformLocation(upscaleProgram, "u_tex")
        }
        GLES20.glUseProgram(upscaleProgram)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, fieldTex)
        GLES20.glUniform1i(upscaleTexture, 0)
        drawQuad(upscalePosition)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, 0)
    }

    /** Governor scale relative to the static budget; 1 unless [adaptiveFieldScale]. */
    private fun adaptiveScale(draw: GLDraw): Float {
        if (!adaptiveFieldScale) return 1f
        val now = System.nanoTime()
        val budget = pixelBudget(draw.W, draw.H, maxFieldPixels, largeScreenFieldPixels)
        val base = fieldScale(draw.W, draw.H, budget)
        governor.minScale = minOf(1f, fieldScale(draw.W, draw.H, minFieldPixels) / base)
        if (lastFieldNs != 0L) governor.observe((now - lastFieldNs) / 1_000_000f)
        lastFieldNs = now
        return governor.scale
    }

    private fun drawField(uniforms: Map<String, FloatArray>, width: Int, height: Int) {
        GLES20.glUseProgram(program)
        // gl_FragCoord is measured in the target framebuffer's pixels.
        GLES20.glUniform2f(resolutionLocation, width.toFloat(), height.toFloat())
        for ((key,value) in uniforms) {
            if (key == "u_resolution") continue
            val loc = locations.getOrPut(key) { GLES20.glGetUniformLocation(program,key) }
            when(value.size) { 1 -> GLES20.glUniform1f(loc,value[0]); 2 -> GLES20.glUniform2f(loc,value[0],value[1]); 3 -> GLES20.glUniform3f(loc,value[0],value[1],value[2]); 4 -> GLES20.glUniform4f(loc,value[0],value[1],value[2],value[3]) }
        }
        drawQuad(position)
    }

    private fun drawQuad(attribute: Int) {
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER,vbo)
        GLES20.glEnableVertexAttribArray(attribute); GLES20.glVertexAttribPointer(attribute,2,GLES20.GL_FLOAT,false,8,0)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES,0,6)
        GLES20.glDisableVertexAttribArray(attribute); GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER,0)
    }

    /** (Re)creates the reduced field framebuffer; false falls back to the full-size draw. */
    private fun ensureOffscreen(width: Int, height: Int): Boolean {
        if (fieldFbo != 0 && fieldW == width && fieldH == height) return true
        releaseOffscreen()
        val ids = IntArray(1)
        GLES20.glGenTextures(1, ids, 0); fieldTex = ids[0]
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, fieldTex)
        GLES20.glTexImage2D(GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA, width, height, 0, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, null)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, 0)
        GLES20.glGetIntegerv(GLES20.GL_FRAMEBUFFER_BINDING, glState, 0)
        GLES20.glGenFramebuffers(1, ids, 0); fieldFbo = ids[0]
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, fieldFbo)
        GLES20.glFramebufferTexture2D(GLES20.GL_FRAMEBUFFER, GLES20.GL_COLOR_ATTACHMENT0, GLES20.GL_TEXTURE_2D, fieldTex, 0)
        val complete = GLES20.glCheckFramebufferStatus(GLES20.GL_FRAMEBUFFER) == GLES20.GL_FRAMEBUFFER_COMPLETE
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, glState[0])
        if (fieldTex == 0 || fieldFbo == 0 || !complete) {
            releaseOffscreen(); offscreenFailed = true
            return false
        }
        fieldW = width; fieldH = height
        return true
    }

    private fun releaseOffscreen() {
        if (fieldFbo != 0) GLES20.glDeleteFramebuffers(1, intArrayOf(fieldFbo), 0)
        if (fieldTex != 0) GLES20.glDeleteTextures(1, intArrayOf(fieldTex), 0)
        fieldFbo = 0; fieldTex = 0; fieldW = 0; fieldH = 0
    }
}

private const val VERTEX_SHADER = "attribute vec2 aPos; varying vec2 vUV; void main(){ vUV=aPos*.5+.5; gl_Position=vec4(aPos,0.,1.); }"
