package com.androsaver.visualizer

import java.util.Locale

/** GL-thread throttle; the host dispatches accepted immutable samples to Main. */
internal class PerformanceOverlay {
    private var lastSampleNs: Long? = null

    fun shouldPublish(nowNs: Long): Boolean {
        val last = lastSampleNs
        if (last != null && nowNs >= last && nowNs - last < 1_000_000_000L) return false
        lastSampleNs = nowNs
        return true
    }

    fun text(sample: VisualizerPerformance): String {
        val ms = sample.frameTimeMs.takeIf { it.isFinite() && it > 0f } ?: 0f
        val fps = if (ms > 0f) 1000f / ms else 0f
        return String.format(Locale.US, "%s | %d x %d\nintensity %d/%d | gain %.2f\n%.1f ms | %.1f FPS\n%d vertices | bloom %s\n%.1f MiB vertex staging",
            sample.mode, sample.width, sample.height,
            sample.intensityLevel, Intensity.LEVELS, sample.intensityGain.takeIf { it.isFinite() } ?: 0f,
            ms, fps, sample.submittedVertices,
            if (sample.bloomEnabled) "on" else "off", sample.vertexStagingBytes / (1024f * 1024f))
    }
}

/**
 * Dev builds: names an effect once when its frames stay slower than [limitMs]
 * for [holdNs], for the session's warning log. GL thread only.
 */
internal class SlowFrameWatch(private val limitMs: Float = 66.7f, private val holdNs: Long = 5_000_000_000L) {
    private var mode: String? = null
    private var since: Long? = null
    private var reported = false

    /** Returns the warning text the first time [sample]'s effect has been slow for long enough. */
    fun check(sample: VisualizerPerformance, nowNs: Long): String? {
        if (sample.mode != mode) { mode = sample.mode; since = null; reported = false }
        val ms = sample.frameTimeMs
        if (!ms.isFinite() || ms <= limitMs) { since = null; return null }
        val start = since ?: nowNs.also { since = it }
        if (reported || nowNs - start < holdNs) return null
        reported = true
        return String.format(Locale.US, "slow frames in %s: %.1f FPS at %d x %d, intensity %d/%d",
            sample.mode, 1000f / ms, sample.width, sample.height, sample.intensityLevel, Intensity.LEVELS)
    }
}
