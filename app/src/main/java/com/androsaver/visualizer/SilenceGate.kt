package com.androsaver.visualizer

/**
 * Render-side silence hysteresis after psysuals `core/silence.py`.
 *
 * Android has no shared `is_silent` flag, so effects that slow down in silence
 * own one of these. It reads the waveform RMS and the FFT mean of each frame:
 * the input turns silent after [ENTER_SECONDS] of quiet frames and loud again
 * after [EXIT_FRAMES] loud frames in a row. Non-finite input resets the
 * counters without changing the state. Starts silent, as upstream does.
 */
class SilenceGate {
    var isSilent = true; private set
    private var quietSeconds = 0f
    private var loudFrames = 0

    fun reset() { isSilent = true; quietSeconds = 0f; loudFrames = 0 }

    fun update(audio: AudioData): Boolean {
        val seconds = if (audio.deltaSeconds.isFinite()) audio.deltaSeconds.coerceIn(0f, 1f) else 0f
        var sumSquares = 0f
        for (sample in audio.waveform) sumSquares += sample * sample
        val rms = if (audio.waveform.isEmpty()) 0f else kotlin.math.sqrt(sumSquares / audio.waveform.size)
        val fftMean = audio.fftMean(0, audio.fft.size)
        if (!rms.isFinite() || !fftMean.isFinite()) {
            quietSeconds = 0f; loudFrames = 0
            return isSilent
        }
        if (isSilent) {
            if (rms >= RMS_EXIT || fftMean >= FFT_EXIT) {
                quietSeconds = 0f
                if (++loudFrames >= EXIT_FRAMES) { isSilent = false; loudFrames = 0 }
            } else loudFrames = 0
        } else if (rms < RMS_ENTER && fftMean < FFT_ENTER) {
            quietSeconds += seconds
            if (quietSeconds >= ENTER_SECONDS) { isSilent = true; loudFrames = 0 }
        } else quietSeconds = 0f
        return isSilent
    }

    companion object {
        const val RMS_ENTER = .0035f
        const val RMS_EXIT = .006f
        const val FFT_ENTER = .0015f
        const val FFT_EXIT = .003f
        const val ENTER_SECONDS = .14f
        const val EXIT_FRAMES = 2
    }
}
