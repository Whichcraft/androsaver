package com.androsaver

import java.net.URLEncoder

/**
 * Builds the address of a pre-filled GitHub issue form for the QR code under
 * Settings, Advanced. The app sends nothing: the address is only shown, and
 * the user decides on their phone whether to submit the form.
 */
internal object IssueReport {
    private const val FORM = "https://github.com/Whichcraft/androsaver/issues/new"

    /** Longer addresses make a QR code too dense to scan from a TV screen. */
    const val MAX_URL_LENGTH = 1200

    /** Reports older than this say nothing about the problem being reported now. */
    const val MAX_AGE_MS = 7L * 24 * 60 * 60 * 1000

    /** Lines of a failure report that rarely explain it and cost room in the address. */
    private val SKIPPED = listOf(
        "ANDROSAVER DEV ERROR", "Views:", "Indices:", "Session/sequence:", "Thread:",
        "Configured transition:", "Audio capture:", "Static scale:", "URL:", "Header names:",
        "call GlideException#logRootCauses"
    )
    private const val MAX_STACK_FRAMES = 6

    /**
     * What goes into the form from the saved reports ([reports]: text and time
     * saved): the newest first, each shortened, none older than [MAX_AGE_MS].
     * The address holds a few hundred characters, so the report that was just
     * written must come first and without its bulk. Null when nothing is recent.
     */
    fun digest(reports: List<Pair<String, Long>>, now: Long): String? {
        val recent = reports.filter { now - it.second <= MAX_AGE_MS }.sortedByDescending { it.second }
            .map { condense(it.first) }.filter { it.isNotEmpty() }
        if (recent.isEmpty()) return null
        val older = reports.count { now - it.second > MAX_AGE_MS }
        return recent.joinToString("\n---\n") + if (older > 0) "\n---\n(older reports left out: $older)" else ""
    }

    /**
     * One report without blank lines, layout details, repeated lines and all
     * but the first stack frames. An image loader failure repeats its root
     * cause for every way it tried to decode the photo; once is enough.
     */
    internal fun condense(text: String): String {
        var frames = 0
        val seen = hashSetOf<String>()
        return text.lineSequence().map { it.trim() }.filter { line ->
            when {
                line.isEmpty() || SKIPPED.any { line.startsWith(it) } -> false
                line.startsWith("at ") -> ++frames <= MAX_STACK_FRAMES
                else -> seen.add(line)
            }
        }.joinToString("\n")
    }

    /** The text the form starts with; [excerpt] is the shortened saved reports, if any. */
    fun body(version: String, device: String, android: String, excerpt: String?): String = buildString {
        append("**What happened?**\n\n\n")
        append("**App:** AndroSaver ").append(version).append('\n')
        append("**Device:** ").append(device).append('\n')
        append("**Android:** ").append(android).append('\n')
        if (!excerpt.isNullOrBlank()) {
            append("\n**Latest saved reports, shortened** (Settings, Advanced, Saved diagnostics has the full text):\n")
            append("```\n").append(excerpt.trim().replace("```", "'''")).append("\n```\n")
        }
    }

    /**
     * The form address with as much of [report] as fits into [maxLength].
     * Version, device and Android version are always included.
     */
    fun url(version: String, device: String, android: String, report: String?, maxLength: Int = MAX_URL_LENGTH): String {
        fun build(excerpt: String?) = FORM + "?title=" + encode("Problem report: AndroSaver $version") +
            "&body=" + encode(body(version, device, android, excerpt))
        var excerpt = report?.trim()?.take(maxLength)?.takeIf { it.isNotEmpty() }
        while (excerpt != null) {
            val candidate = build(excerpt)
            if (candidate.length <= maxLength) return candidate
            // Percent-encoding makes the growth uneven, so shorten in steps.
            excerpt = excerpt.take(excerpt.length * 4 / 5 - 1).takeIf { it.length >= 40 }
        }
        return build(null)
    }

    private fun encode(text: String) = URLEncoder.encode(text, "UTF-8")
}
