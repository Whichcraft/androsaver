package com.androsaver

import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.content.Context
import android.os.Build
import java.io.File
import java.util.Date

/** Read Android-owned exit evidence on IO; API 21–29 retain the session-marker fallback. */
internal object ProcessExitDiagnostics {
    private val lock = Any()
    /** The newest exit Android recorded since the last call. */
    class Exit(val reason: Int, val report: String) {
        /** The user or an app update stopped the process; nothing went wrong. */
        val harmless get() = reason in HARMLESS
        val summary get() = "${reason(reason)}: ${explain(reason)}"
    }

    /**
     * Returns the newest exit since the last call, or null when Android has
     * none (always below API 30). Exits that are not [Exit.harmless] are also
     * saved for the diagnostics screen.
     */
    fun collect(context: Context): Exit? {
        if (Build.VERSION.SDK_INT < 30) return null
        synchronized(lock) {
            try {
                val prefs = context.getSharedPreferences("process_exit_diagnostics", Context.MODE_PRIVATE)
                val last = prefs.getLong("last_timestamp", 0L)
                val manager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
                val exit = manager.getHistoricalProcessExitReasons(context.packageName, 0, 8)
                    .filter { it.timestamp > last && it.processName == context.packageName }
                    .maxByOrNull { it.timestamp } ?: return null
                val trace = try {
                    exit.traceInputStream?.use { input ->
                        if (exit.reason == ApplicationExitInfo.REASON_ANR) {
                            val data = ByteArray(64 * 1024)
                            var size = 0
                            while (size < data.size) { val n = input.read(data, size, data.size - size); if (n < 0) break; size += n }
                            // Stack frames only: discard arbitrary thread/exception messages and application data.
                            stackFrames(String(data, 0, size, Charsets.UTF_8))
                        } else "Android native/system trace is available; raw binary trace is not copied."
                    }
                } catch (_: Exception) { null }
                val report = "ANDROID PROCESS EXIT\nTime: ${Date(exit.timestamp)}\n" +
                    "Reason: ${reason(exit.reason)}: ${explain(exit.reason)}\n" +
                    "Android's note: ${exit.description?.takeIf { it.isNotBlank() } ?: "none"}\n" +
                    "Process state when it ended: ${importance(exit.importance)}\n" +
                    "Status / signal: ${exit.status}\nPSS: ${exit.pss} KiB; RSS: ${exit.rss} KiB\n" +
                    (trace?.takeIf { it.isNotBlank() } ?: "No usable system trace available.")
                val result = Exit(exit.reason, report)
                if (!result.harmless) {
                    ScreensaverPostmortem.write(File(context.noBackupFilesDir, "screensaver-postmortem.txt.exit"), report)
                }
                prefs.edit().putLong("last_timestamp", exit.timestamp).commit()
                return result
            } catch (_: Exception) { return null /* System evidence is optional and must never prevent startup. */ }
        }
    }
    internal fun stackFrames(trace: String): String = trace.lineSequence().map { it.trim() }
        .filter { it.startsWith("at ") }.take(150).joinToString("\n")
    /** ApplicationExitInfo.REASON_* names; the three crash names predate this table. */
    internal fun reason(value: Int): String = when (value) {
        0 -> "UNKNOWN"; 1 -> "EXIT_SELF"; 2 -> "SIGNALED"; 3 -> "LOW_MEMORY"; 4 -> "JAVA_CRASH"
        5 -> "NATIVE_CRASH"; 6 -> "ANR"; 7 -> "INITIALIZATION_FAILURE"; 8 -> "PERMISSION_CHANGE"
        9 -> "EXCESSIVE_RESOURCE_USAGE"; 10 -> "USER_REQUESTED"; 11 -> "USER_STOPPED"
        12 -> "DEPENDENCY_DIED"; 13 -> "OTHER"; 14 -> "FREEZER"; 15 -> "PACKAGE_STATE_CHANGE"
        16 -> "PACKAGE_UPDATED"
        else -> "SYSTEM_REASON_$value"
    }
    internal fun explain(value: Int): String = when (value) {
        1 -> "the app ended its own process"
        2 -> "the process was killed by a signal (see Status / signal; 9 is a plain kill by the system)"
        3 -> "Android needed memory and removed the process"
        4 -> "an uncaught exception in the app"
        5 -> "a crash in native code, for example in the graphics driver"
        6 -> "the app did not respond in time"
        7 -> "the process could not be started"
        8 -> "a permission of the app changed"
        9 -> "the app used too much CPU, memory or battery"
        10 -> "stopped on request of the user or the system UI"
        11 -> "the app was force-stopped by the user"
        12 -> "a process the app depends on ended"
        13 -> "stopped by the system for another reason (see Android's note)"
        14 -> "the frozen process could not keep up and was removed"
        15 -> "the app was disabled or its package state changed"
        16 -> "the app was updated"
        else -> "Android gave no known reason"
    }
    /** ActivityManager.RunningAppProcessInfo.IMPORTANCE_* at the time of the exit. */
    internal fun importance(value: Int): String = when {
        value <= 100 -> "foreground ($value)"
        value <= 200 -> "visible ($value)"
        value <= 300 -> "service ($value)"
        value < 1000 -> "cached in the background ($value)"
        else -> "gone ($value)"
    }
    private val HARMLESS = setOf(8, 10, 11, 15, 16)
}
