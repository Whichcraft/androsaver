package com.androsaver

/** Key pass-through is independent of DOWN/UP so Android receives complete sequences. */
internal object RemoteInputPolicy {
    /** What a remote key does while the visualizer is running. */
    enum class VisualizerAction {
        NEXT_EFFECT, PREVIOUS_EFFECT, INTENSITY_UP, INTENSITY_DOWN, DISMISS
    }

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
     * Left/Right and, where the TV lets them through, Channel down/up switch
     * effects; Up/Down change the intensity level. Media control belongs to
     * the media keys alone, which [passThrough] leaves to the player.
     */
    fun visualizerAction(key: Int): VisualizerAction = when (key) {
        DPAD_RIGHT, CHANNEL_UP -> VisualizerAction.NEXT_EFFECT
        DPAD_LEFT, CHANNEL_DOWN -> VisualizerAction.PREVIOUS_EFFECT
        DPAD_UP -> VisualizerAction.INTENSITY_UP
        DPAD_DOWN -> VisualizerAction.INTENSITY_DOWN
        else -> VisualizerAction.DISMISS
    }
}
