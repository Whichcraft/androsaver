package com.androsaver

/** Key pass-through is independent of DOWN/UP so Android receives complete sequences. */
internal object RemoteInputPolicy {
    /** What a remote key does while the visualizer is running. */
    enum class VisualizerAction {
        NEXT_EFFECT, PREVIOUS_EFFECT, INTENSITY_UP, INTENSITY_DOWN, NEXT_TRACK, PREVIOUS_TRACK, DISMISS
    }

    const val LEFT_RIGHT_EFFECT = "effect"
    const val LEFT_RIGHT_TRACK = "track"

    private const val DPAD_UP = 19
    private const val DPAD_DOWN = 20
    private const val DPAD_LEFT = 21
    private const val DPAD_RIGHT = 22
    private const val CHANNEL_UP = 166
    private const val CHANNEL_DOWN = 167

    private val volume = setOf(24, 25, 164)
    /** Play/pause, stop, next, previous, rewind, fast forward, play, pause. */
    private val media = setOf(85, 86, 87, 88, 89, 90, 126, 127)
    private val blankMedia = setOf(DPAD_UP, DPAD_DOWN, DPAD_LEFT, DPAD_RIGHT) + media

    /**
     * Keys left to Android. Volume always; in blank mode the D-pad and media
     * keys; in the visualizer the media keys, so the player that provides the
     * music can still be paused or skipped without closing the screensaver.
     */
    fun passThrough(blank: Boolean, key: Int, visualizer: Boolean = false) =
        key in volume || (blank && key in blankMedia) || (visualizer && key in media)

    /**
     * Channel up/down always switch effects. Left/Right switch effects too
     * unless [leftRight] is [LEFT_RIGHT_TRACK]; then they skip tracks in the
     * active media player.
     */
    fun visualizerAction(key: Int, leftRight: String?): VisualizerAction {
        val tracks = leftRight == LEFT_RIGHT_TRACK
        return when (key) {
            CHANNEL_UP -> VisualizerAction.NEXT_EFFECT
            CHANNEL_DOWN -> VisualizerAction.PREVIOUS_EFFECT
            DPAD_RIGHT -> if (tracks) VisualizerAction.NEXT_TRACK else VisualizerAction.NEXT_EFFECT
            DPAD_LEFT -> if (tracks) VisualizerAction.PREVIOUS_TRACK else VisualizerAction.PREVIOUS_EFFECT
            DPAD_UP -> VisualizerAction.INTENSITY_UP
            DPAD_DOWN -> VisualizerAction.INTENSITY_DOWN
            else -> VisualizerAction.DISMISS
        }
    }
}
