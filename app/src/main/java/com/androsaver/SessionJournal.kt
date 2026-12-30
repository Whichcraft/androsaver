package com.androsaver

import java.io.File
import java.util.Date

/** Detect unclean process endings without guessing a cause or requiring a JVM crash. */
internal class SessionJournal {
    /** [previousState] is the last state the interrupted session recorded, if any. */
    data class Start(val id: Long, val previousInterruption: String?, val previousState: String? = null)
    private class Active(val file: File, val mode: String) {
        val started = Date(); var state: String? = null; var settled = false
        val events = ArrayDeque<String>()
    }
    private val active = linkedMapOf<Long, Active>()
    private val failedModes = mutableMapOf<File, MutableSet<String>>()
    private var sequence = 0L
    private fun marker(file: File) = File(file.parentFile, "${file.name}.active")
    private fun interruption(file: File) = File(file.parentFile, "${file.name}.interrupted")

    @Synchronized fun begin(file: File, mode: String): Start {
        val previous = if (active.values.none { it.file == file }) {
            try { ScreensaverPostmortem.read(marker(file)) } catch (_: Exception) { null }
        } else null
        // A session whose screensaver had already stopped showing ended normally,
        // even when Android then removed the process without detaching the window.
        val report = previous?.takeUnless { SETTLED in it }?.let {
            "PREVIOUS SESSION ENDED WITHOUT A CLEAN SHUTDOWN\n" +
                "The app process stopped while the screensaver was still showing.\n" +
                "Android's own exit record, when there is one, is listed with this report.\n" +
                "Last recorded state of that session:\n$it"
        }
        if (report != null) ScreensaverPostmortem.write(interruption(file), report)
        if (active.values.none { it.file == file }) failedModes.remove(file)
        val id = ++sequence
        active[id] = Active(file, mode)
        writeMarker(file)
        return Start(id, report, report?.let { STATE.find(previous.orEmpty())?.groupValues?.get(1) })
    }

    /** Records what the session is doing, so an interruption report can say where it stopped. */
    @Synchronized fun note(id: Long, state: String) {
        val session = active[id] ?: return
        session.state = "${Date()}: $state"
        writeMarker(session.file)
    }

    /**
     * Records a warning that preceded a possible end of the process: a memory
     * warning, a render error, slow frames. The newest [MAX_EVENTS] are kept.
     */
    @Synchronized fun event(id: Long, text: String) {
        val session = active[id] ?: return
        session.events.addLast("${Date()}: $text")
        while (session.events.size > MAX_EVENTS) session.events.removeFirst()
        writeMarker(session.file)
    }

    /**
     * The screensaver stopped (or resumed) showing. A process that ends after a
     * stop is a normal end, not an interruption.
     */
    @Synchronized fun settle(id: Long, settled: Boolean) {
        val session = active[id] ?: return
        if (session.settled == settled) return
        session.settled = settled
        writeMarker(session.file)
    }

    @Synchronized fun end(id: Long, clean: Boolean = true) {
        val session = active.remove(id) ?: return
        if (!clean) {
            failedModes.getOrPut(session.file) { mutableSetOf() }.add(session.mode)
            ScreensaverPostmortem.write(interruption(session.file),
                "SCREENSAVER CLEANUP DID NOT COMPLETE\nMode: ${session.mode}\n" +
                    "The session was not marked clean. Consult any captured failure report separately.")
        }
        if (active.values.any { it.file == session.file } || failedModes.containsKey(session.file)) writeMarker(session.file)
        else try { marker(session.file).delete() } catch (_: Exception) { }
    }

    private fun writeMarker(file: File) {
        val sessions = active.values.filter { it.file == file }
        ScreensaverPostmortem.write(marker(file), "Started: ${sessions.minOfOrNull { it.started } ?: Date()}\nActive modes: " +
            sessions.joinToString { it.mode } +
            sessions.mapNotNull { it.state }.joinToString("") { "\nLast state: $it" } +
            sessions.flatMap { it.events }.joinToString("") { "\nWarning: $it" } +
            (if (sessions.isNotEmpty() && sessions.all { it.settled }) "\n$SETTLED ${Date()}" else "") +
            (failedModes[file]?.let { "\nIncomplete cleanup modes: ${it.joinToString()}" } ?: ""))
    }

    private companion object {
        const val SETTLED = "Screensaver stopped showing:"
        const val MAX_EVENTS = 12
        val STATE = Regex("(?m)^Last state: (.*)$")
    }
}
