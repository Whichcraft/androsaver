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

    /** The text the form starts with; [excerpt] is the beginning of the saved report, if any. */
    fun body(version: String, device: String, android: String, excerpt: String?): String = buildString {
        append("**What happened?**\n\n\n")
        append("**App:** AndroSaver ").append(version).append('\n')
        append("**Device:** ").append(device).append('\n')
        append("**Android:** ").append(android).append('\n')
        if (!excerpt.isNullOrBlank()) {
            append("\n**Start of the saved report** (Settings, Advanced, Saved diagnostics has the full text):\n")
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
