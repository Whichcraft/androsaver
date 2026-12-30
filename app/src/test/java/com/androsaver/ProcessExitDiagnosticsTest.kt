package com.androsaver

import org.junit.Assert.*
import org.junit.Test

class ProcessExitDiagnosticsTest {
    @Test fun androidExitReasonsDistinguishNativeCrashesAnrsAndMemoryPressure() {
        assertEquals("NATIVE_CRASH", ProcessExitDiagnostics.reason(5))
        assertEquals("ANR", ProcessExitDiagnostics.reason(6))
        assertEquals("LOW_MEMORY", ProcessExitDiagnostics.reason(3))
    }
    @Test fun traceExtractionKeepsFramesWithoutArbitraryMessages() {
        val trace = "thread private-user-data\njava.lang.Error: nonfunctional-secret-placeholder\n  at com.androsaver.Example.render(Example.kt:1)\n"
        assertEquals("at com.androsaver.Example.render(Example.kt:1)", ProcessExitDiagnostics.stackFrames(trace))
    }
    @Test fun everyAndroidExitReasonIsNamedAndUserOrUpdateStopsAreHarmless() {
        assertEquals("SIGNALED", ProcessExitDiagnostics.reason(2))
        assertEquals("PACKAGE_UPDATED", ProcessExitDiagnostics.reason(16))
        assertEquals("SYSTEM_REASON_99", ProcessExitDiagnostics.reason(99))
        for (reason in 0..16) assertTrue(ProcessExitDiagnostics.explain(reason).isNotBlank())
        for (reason in listOf(8, 10, 11, 15, 16)) assertTrue(ProcessExitDiagnostics.Exit(reason, "").harmless)
        for (reason in listOf(0, 2, 3, 4, 5, 6, 9, 13)) assertFalse(ProcessExitDiagnostics.Exit(reason, "").harmless)
        assertTrue(ProcessExitDiagnostics.Exit(3, "").summary.startsWith("LOW_MEMORY: "))
        assertEquals("foreground (100)", ProcessExitDiagnostics.importance(100))
        assertEquals("cached in the background (400)", ProcessExitDiagnostics.importance(400))
    }
}
