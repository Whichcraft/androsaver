package com.androsaver.visualizer

import kotlin.math.sqrt

/**
 * Frame-time driven resolution scale for heavy fullscreen field shaders.
 *
 * Android has no equivalent of the psysuals quality governor, and Android TV
 * boxes usually report a 1080p surface even on 4K panels, so the upstream
 * large-screen cap never applies there. A field shader whose frames take
 * longer than [targetMs] lowers its linear render [scale]; shader cost
 * follows the pixel count, so one step jumps close to the scale that meets
 * the target. With clear headroom the scale climbs back in small steps.
 */
internal class FieldScaleGovernor(private val targetMs: Float = 1000f / 30f) {
    /** Linear scale applied on top of the static pixel budget, in [minScale, 1]. */
    var scale = 1f
        private set
    /** Lowest linear scale allowed; set by the caller from its pixel floor. */
    var minScale = 0.25f
        set(value) { field = value.coerceIn(0.05f, 1f); scale = scale.coerceAtLeast(field) }
    private var averageMs = 0f
    private var samples = 0
    private var cooldown = 0

    fun observe(frameMs: Float): Float {
        // Pauses, mode switches and the first frame after a resume are no evidence.
        if (!frameMs.isFinite() || frameMs <= 0f || frameMs > MAX_SAMPLE_MS) return scale
        // Frames right after a change include the framebuffer reallocation.
        if (cooldown > 0) { cooldown--; return scale }
        averageMs = if (samples == 0) frameMs else averageMs * 0.8f + frameMs * 0.2f
        samples++
        if (samples < WINDOW) return scale
        if (averageMs > targetMs * 1.1f && scale > minScale) {
            val wanted = scale * sqrt(targetMs * 0.85f / averageMs)
            scale = minOf(wanted, scale * 0.9f).coerceAtLeast(minScale)
            restart(DOWN_COOLDOWN)
        } else if (averageMs < targetMs * 0.6f && scale < 1f) {
            scale = minOf(1f, scale * 1.1f)
            restart(UP_COOLDOWN)
        }
        return scale
    }

    private fun restart(frames: Int) {
        cooldown = frames
        samples = 0
    }

    private companion object {
        const val MAX_SAMPLE_MS = 400f
        const val WINDOW = 8
        const val DOWN_COOLDOWN = 4
        const val UP_COOLDOWN = 90
    }
}
