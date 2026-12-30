package com.androsaver.visualizer

import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Ten intensity levels per effect (psysuals 3.28 `effects/intensity.py`).
 *
 * Intensity is a gain on the beat signal. One gain does not mean the same on
 * every effect, so each effect has its own gain range and the user picks one
 * of ten levels inside it: level 1 is the calmest setting that still follows
 * the music, level 5 the effect's tuned default, level 10 the strongest
 * setting it still handles well. Levels are spaced geometrically.
 *
 * Gains here are in upstream units, where 0.7 is the ordinary default.
 * Android's audio path was tuned with a beat multiplier of 0.5 at that
 * default, so [beatMultiplier] converts between the two.
 */
object Intensity {
    const val LEVELS = 10
    const val DEFAULT_LEVEL = 5
    /** Upstream `Effect.DEFAULT_GAIN`. */
    const val DEFAULT_GAIN = .7f
    /** Android beat multiplier that corresponds to [DEFAULT_GAIN]. */
    const val ANDROID_DEFAULT_MULTIPLIER = .5f

    private val DEFAULT_RANGE = floatArrayOf(.20f, 1.60f)

    /** name -> (gain at level 1, gain at level 10), measured upstream. */
    private val GAIN_RANGES: Map<String, FloatArray> = mapOf(
        "Yantra" to floatArrayOf(.20f, 1.40f),
        "Cube" to floatArrayOf(.15f, 1.40f),
        "TriFlux" to floatArrayOf(.15f, 1.00f),
        "Lissajous" to floatArrayOf(.30f, 2.00f),
        "Tunnel" to floatArrayOf(.15f, 1.40f),
        "Corridor" to floatArrayOf(.20f, 2.00f),
        "Nova" to floatArrayOf(.30f, 1.00f),
        "Bubbles" to floatArrayOf(.15f, 1.40f),
        "Plasma" to floatArrayOf(.30f, 2.00f),
        "Branches" to floatArrayOf(.30f, 2.00f),
        "BranchesWeave" to floatArrayOf(.15f, 1.40f),
        "Butterflies" to floatArrayOf(.15f, 2.00f),
        "FlowField" to floatArrayOf(.15f, 1.00f),
        "Fireworks" to floatArrayOf(.30f, 2.00f),
        "Aurora" to floatArrayOf(.30f, 1.00f),
        "Lattice" to floatArrayOf(.30f, 2.00f),
        "Magnetar" to floatArrayOf(.15f, 1.40f),
        "SlimeMold" to floatArrayOf(.30f, 2.00f),
        "Mobius" to floatArrayOf(.15f, 2.00f),
        "Chromatic" to floatArrayOf(.30f, 1.00f),
        "Persistence" to floatArrayOf(.30f, 2.00f),
        "Synapse" to floatArrayOf(.30f, 1.40f),
        "Heartbeat" to floatArrayOf(.30f, 2.00f),
        "Hyperbolic" to floatArrayOf(.15f, 1.40f),
        "LiquidLight" to floatArrayOf(.30f, 1.00f),
        "Cymatica" to floatArrayOf(.15f, 1.00f),
        "Phason" to floatArrayOf(.15f, 1.40f),
        "Tesseract" to floatArrayOf(.15f, 1.40f),
        "Ferrofluid" to floatArrayOf(.15f, 1.40f),
        "ChromaWeave" to floatArrayOf(.15f, 2.00f),
        "Horizon" to floatArrayOf(.15f, 2.00f),
        "Caustics" to floatArrayOf(.15f, 1.00f),
        "Lanterns" to floatArrayOf(.20f, 2.00f),
        "MandalaLoom" to floatArrayOf(.15f, 2.00f),
        "PrismTide" to floatArrayOf(.15f, 1.40f),
        "SpiralWeave" to floatArrayOf(.30f, 1.40f),
        "NovaWeave" to floatArrayOf(.15f, 2.00f),
        "HexLoom" to floatArrayOf(.15f, 2.00f),
        "MoireWeave" to floatArrayOf(.15f, 2.00f),
        "LotusBloom" to floatArrayOf(.20f, 1.00f),
        "Spectrum" to floatArrayOf(.15f, 2.00f),
        "Waterfall" to floatArrayOf(.30f, 2.00f)
    )

    fun clampLevel(level: Int): Int = level.coerceIn(1, LEVELS)

    /** Upstream gain of [level] (clamped to 1..10) for the named effect. */
    fun levelGain(name: String, level: Int, defaultGain: Float = DEFAULT_GAIN): Float {
        val default = if (defaultGain.isFinite() && defaultGain > 0f) defaultGain else DEFAULT_GAIN
        val range = GAIN_RANGES[name] ?: DEFAULT_RANGE
        val low = minOf(range[0], default)
        val high = maxOf(range[1], default)
        val l = clampLevel(level)
        val gain = if (l <= DEFAULT_LEVEL) {
            low * (default / low).pow((l - 1f) / (DEFAULT_LEVEL - 1f))
        } else {
            default * (high / default).pow((l - DEFAULT_LEVEL).toFloat() / (LEVELS - DEFAULT_LEVEL))
        }
        return (gain * 1000f).roundToInt() / 1000f
    }

    /** Level whose gain is nearest to [gain], compared as ratios. */
    fun gainLevel(name: String, gain: Float, defaultGain: Float = DEFAULT_GAIN): Int {
        if (gain.isNaN()) return DEFAULT_LEVEL
        if (!gain.isFinite() || gain <= 0f) return 1
        var best = 1
        var bestDistance = Float.MAX_VALUE
        for (level in 1..LEVELS) {
            val distance = abs(ln(levelGain(name, level, defaultGain) / gain))
            if (distance < bestDistance) { bestDistance = distance; best = level }
        }
        return best
    }

    /** Factor for the mid and treble levels at [gain]: exactly 1 at the default. */
    fun bandScale(gain: Float, defaultGain: Float = DEFAULT_GAIN): Float {
        val ratio = gain / defaultGain
        if (!ratio.isFinite() || ratio <= 0f) return .5f
        return sqrt(ratio).coerceIn(.5f, 1.5f)
    }

    /** Android beat multiplier for an upstream [gain]. */
    fun beatMultiplier(gain: Float): Float = gain / DEFAULT_GAIN * ANDROID_DEFAULT_MULTIPLIER

    /**
     * Level for a beat multiplier saved by the former five-step setting
     * (Off 0, Low 0.5, Medium 1, High 1.5, Max 2); Low was the default.
     */
    fun levelFromLegacyMultiplier(multiplier: Float): Int =
        gainLevel("", multiplier / ANDROID_DEFAULT_MULTIPLIER * DEFAULT_GAIN)

    /** Parses a stored level; anything unreadable is the default level. */
    fun parseLevel(stored: String?): Int = stored?.toIntOrNull()?.let(::clampLevel) ?: DEFAULT_LEVEL
}
