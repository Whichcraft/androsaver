package com.androsaver.visualizer

import android.opengl.GLSurfaceView
import com.androsaver.BuildConfig
import com.androsaver.visualizer.modes.*
import java.util.concurrent.atomic.AtomicInteger
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

data class VisualizerPerformance(
    val mode: String,
    val width: Int,
    val height: Int,
    val frameTimeMs: Float,
    val submittedVertices: Int,
    val bloomEnabled: Boolean,
    val vertexStagingBytes: Int = 0,
    /** Intensity level 1–10 and the gain the active effect derives from it. */
    val intensityLevel: Int = Intensity.DEFAULT_LEVEL,
    val intensityGain: Float = Intensity.DEFAULT_GAIN
)

/**
 * OpenGL ES 2.0 renderer for the music visualizer.
 * Manages the mode list, audio data, and the per-frame draw loop.
 */
class VisualizerRenderer(private val audio: AudioEngine) : GLSurfaceView.Renderer {

    private val frameAudio = AudioData()
    private val draw = GLDraw(1280, 720)
    private var tick = 0
    private var lastFrameNs = 0L
    private var clearFrameCount = 0
    private var renderError: Throwable? = null
    private var renderErrorMode = "unknown"
    private var renderErrorReported = false
    private var surfaceReady = false

    /** Set by the host so render failures are visible outside Logcat. */
    @Volatile var onRenderError: ((Throwable) -> Unit)? = null

    /** Debug-only performance samples delivered from the GL thread. */
    @Volatile var onPerformanceUpdate: ((VisualizerPerformance) -> Unit)? = null

    /** Exponential moving average of frame render time in milliseconds (EMA α=0.1). */
    var frameTimeMs = 0f
        private set

    private var activeModeIndex = 0
    @Volatile private var requestedModeIndex = 0
    private val pendingModeIndex = AtomicInteger(-1)
    private val modeRequestLock = Any()

    /** Index requested by the UI thread; applied atomically by the GL thread. */
    var modeIndex: Int
        get() = requestedModeIndex
        set(v) {
            // Avoid Math.floorMod(), which is unavailable on Android API 21–23.
            val normalized = ((v % modes.size) + modes.size) % modes.size
            synchronized(modeRequestLock) {
                requestedModeIndex = normalized
                pendingModeIndex.set(normalized)
            }
        }

    val modes = listOf(
        YantraMode(),
        CubeMode(),
        TriFluxMode(),
        LissajousMode(),
        TunnelMode(),
        CorridorMode(),
        NovaMode(),
        NovaWeaveMode(),
        SpiralWeaveMode(),
        BubblesMode(),
        PlasmaMode(),
        BranchesMode(),
        BranchesWeaveMode(),
        ButterfliesMode(),
        FlowFieldMode(),
        FireworksMode(),
        AuroraMode(),
        LatticeMode(),
        MagnetarMode(),
        SlimeMoldMode(),
        MobiusMode(),
        ChromaticMode(),
        PersistenceMode(),
        SynapseMode(),
        HeartbeatMode(),
        HyperbolicMode(),
        LiquidLightMode(),
        CymaticaMode(),
        PhasonMode(),
        TesseractMode(),
        FerrofluidMode(),
        ChromaWeaveMode(),
        HorizonMode(),
        CausticsMode(),
        LanternsMode(),
        MandalaLoomMode(),
        PrismTideMode(),
        HexLoomMode(),
        MoireWeaveMode(),
        LotusBloomMode(),
        BarsMode(),
        WaterfallMode()
    )

    val modeNames: List<String> get() = modes.map { it.name }

    /** Saved display profile, independent of framebuffer resolution. */
    @Volatile var visualProfile = "auto"
    /**
     * Intensity level 1..10 (psysuals 3.28). Each effect turns the level into
     * its own beat gain; level 5 is the effect's tuned default.
     */
    @Volatile var intensityLevel: Int = Intensity.DEFAULT_LEVEL

    // ── GLSurfaceView.Renderer ─────────────────────────────────────────────────

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        surfaceReady = false
        renderError = null
        renderErrorMode = "unknown"
        renderErrorReported = false
        try {
            try {
                draw.onSurfaceCreated()
            } catch (t: Throwable) {
                failRender("GL setup", t)
                return
            }
            for (mode in modes) {
                try {
                    mode.resetDynamics()
                    mode.onSurfaceCreated()
                } catch (t: Throwable) {
                    failRender("mode reset: ${mode.name}", t)
                    return
                }
            }
            surfaceReady = true
        } catch (t: Throwable) {
            failRender("surface creation", t)
        }
        synchronized(modeRequestLock) {
            activeModeIndex = requestedModeIndex
            pendingModeIndex.set(-1)
        }
        tick = 0
        lastFrameNs = 0L
        clearFrameCount = 2
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        try {
            draw.onSurfaceChanged(width, height)
            draw.clearAllBuffers()
            clearFrameCount=2
        } catch (t: Throwable) {
            failRender("surface resize", t)
        }
    }

    override fun onDrawFrame(gl: GL10?) {
        if (!surfaceReady) return
        val frameStart = System.nanoTime()
        if (lastFrameNs > 0L) {
            val elapsed = (frameStart - lastFrameNs) / 1_000_000f
            frameTimeMs = frameTimeMs * 0.9f + elapsed * 0.1f
        }
        val deltaSeconds = if (lastFrameNs > 0L) ((frameStart-lastFrameNs)/1_000_000_000f).coerceIn(0f,.1f) else 1f/60f
        lastFrameNs = frameStart

        val requested = pendingModeIndex.getAndSet(-1)
        if (requested >= 0) {
            draw.clearAllBuffers()
            try {
                modes[requested].resetDynamics()
                modes[requested].reset()
                renderError = null
                renderErrorReported = false
            } catch (t: Throwable) {
                failRender(modes[requested].name, t)
            }
            activeModeIndex = requested
            clearFrameCount = 2
            tick = 0
        }
        audio.copyDataTo(frameAudio)
        frameAudio.deltaSeconds = deltaSeconds
        frameAudio.visualProfile = visualProfile
        run {
            val snapshot = frameAudio
            val mode  = modes[activeModeIndex]
            val originalBeat = snapshot.beat
            val originalGain = snapshot.gain
            val originalMid = snapshot.mid
            val originalTreble = snapshot.treble
            val defaultGain = Intensity.DEFAULT_GAIN * mode.beatGainScale
            val levelGain = Intensity.levelGain(mode.name, intensityLevel, defaultGain)
            val effectiveGain = Intensity.beatMultiplier(levelGain)
            if (effectiveGain != 1.0f) {
                snapshot.beat = (originalBeat * effectiveGain).coerceIn(0f, 2f)
                snapshot.gain = effectiveGain
            }
            // Intensity also scales the mid and treble levels, more gently
            // than the beat (factor 1 at the effect's default level).
            val bands = Intensity.bandScale(levelGain, defaultGain)
            snapshot.mid = originalMid * bands
            snapshot.treble = originalTreble * bands
            try {
                val clear = clearFrameCount > 0
                draw.beginFrame(clear)
                if (clear) {
                    clearFrameCount--
                    draw.endFrame()
                } else if (renderError != null) {
                    draw.rect(0f, 0f, draw.W.toFloat(), draw.H.toFloat(), 0.18f, 0f, 0f, 1f)
                    draw.endFrame()
                } else {
                    mode.draw(draw, snapshot, tick)
                    draw.endFrame()
                }
            } catch (t: Throwable) {
                failRender(mode.name, t)
                try {
                    draw.beginFrame(true)
                    draw.rect(0f, 0f, draw.W.toFloat(), draw.H.toFloat(), 0.18f, 0f, 0f, 1f)
                    draw.endFrame()
                } catch (fallbackFailure: Throwable) {
                    failRender("GL fallback after ${mode.name}", fallbackFailure)
                }
            } finally {
                if (BuildConfig.DEBUG_LOGGING && tick % 30 == 0) {
                    onPerformanceUpdate?.invoke(
                        VisualizerPerformance(
                            mode = mode.name,
                            width = draw.W,
                            height = draw.H,
                            frameTimeMs = frameTimeMs,
                            submittedVertices = draw.lastSubmittedVertices,
                            bloomEnabled = draw.bloomEnabled,
                            vertexStagingBytes = draw.vertexStagingBytes,
                            intensityLevel = Intensity.clampLevel(intensityLevel),
                            intensityGain = levelGain
                        )
                    )
                }
                snapshot.beat = originalBeat
                snapshot.gain = originalGain
                snapshot.mid = originalMid
                snapshot.treble = originalTreble
            }
        }
        tick++
    }

    private fun failRender(modeName: String, throwable: Throwable) {
        renderError = throwable
        renderErrorMode = modeName
        if (renderErrorReported) return
        renderErrorReported = true
        val cause = throwable.message?.takeIf { it.isNotBlank() }
            ?: throwable::class.java.simpleName
        val wrapped = IllegalStateException(
            "Visualizer stage '$renderErrorMode' failed: ${cause.take(240)}",
            throwable
        )
        android.util.Log.e("VisualizerRenderer", wrapped.message, wrapped)
        onRenderError?.invoke(wrapped)
    }
}
