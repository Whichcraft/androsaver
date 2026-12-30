package com.androsaver

import org.junit.Assert.*
import org.junit.Test

class RemoteInputPolicyTest {
    @Test fun pairedMediaEventsArePassedThroughInBlankModeRegardlessOfAction() {
        for (key in listOf(85, 87, 88, 126, 127)) {
            val downAndUp = listOf(0, 1).map { RemoteInputPolicy.passThrough(true, key) }
            assertEquals(listOf(true, true), downAndUp)
            assertFalse(RemoteInputPolicy.passThrough(false, key))
        }
        assertTrue(RemoteInputPolicy.passThrough(false, 24))
        assertFalse(RemoteInputPolicy.passThrough(true, 4))
    }

    @Test fun mediaKeysReachThePlayerWhileTheVisualizerRuns() {
        for (key in listOf(85, 86, 87, 88, 89, 90, 126, 127)) {
            assertTrue(RemoteInputPolicy.passThrough(false, key, visualizer = true))
            assertFalse(RemoteInputPolicy.passThrough(false, key, visualizer = false))
        }
        // The D-pad and channel keys stay with the visualizer.
        for (key in listOf(19, 20, 21, 22, 166, 167)) {
            assertFalse(RemoteInputPolicy.passThrough(false, key, visualizer = true))
        }
        assertTrue(RemoteInputPolicy.passThrough(false, 24, visualizer = true))
    }

    @Test fun leftRightAndChannelKeysSwitchEffectsAndMediaIsLeftToMediaKeys() {
        val action = RemoteInputPolicy::visualizerAction
        for (key in listOf(22, 166)) assertEquals(RemoteInputPolicy.VisualizerAction.NEXT_EFFECT, action(key))
        for (key in listOf(21, 167)) assertEquals(RemoteInputPolicy.VisualizerAction.PREVIOUS_EFFECT, action(key))
        assertEquals(RemoteInputPolicy.VisualizerAction.INTENSITY_UP, action(19))
        assertEquals(RemoteInputPolicy.VisualizerAction.INTENSITY_DOWN, action(20))
        for (key in listOf(4, 23)) assertEquals(RemoteInputPolicy.VisualizerAction.DISMISS, action(key))
    }
}
