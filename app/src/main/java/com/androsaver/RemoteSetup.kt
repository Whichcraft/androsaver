package com.androsaver

import com.androsaver.source.SynologySource

/**
 * The form behind "Set up from another device": which values of each image
 * source can be entered in a browser, how they are checked, and the pages
 * themselves. Pure, so it can be tested without a device.
 *
 * Saved secrets are never written into a page. An empty secret field means
 * "keep what is saved".
 */
internal object RemoteSetup {
    enum class Kind { TEXT, TOKEN, PASSWORD, HOST, PORT, SWITCH }

    data class Field(
        val key: String,
        val label: String,
        val kind: Kind,
        /** Used for an empty text or port field, and as the state of an unsaved switch ("true"). */
        val default: String = "",
        val required: Boolean = false,
        val hint: String = "",
        val transform: (String) -> String = { it }
    ) {
        val secret get() = kind == Kind.TOKEN || kind == Kind.PASSWORD
    }

    data class Source(val id: String, val title: String, val fields: List<Field>, val next: String)

    /** What is saved now: read to pre-fill the form and to know which secrets exist. */
    interface State {
        fun text(key: String): String?
        fun switch(key: String, default: Boolean): Boolean
    }

    data class Changes(val strings: Map<String, String>, val switches: Map<String, Boolean>)

    /** Exactly one of the two is set. */
    data class Outcome(val changes: Changes?, val error: String?)

    private const val SUBFOLDERS = "Include subfolders"
    private const val HTTPS = "Use HTTPS"
    private const val INSECURE = "Allow plain HTTP or an unverified certificate"

    val sources: List<Source> = listOf(
        Source("google", "Google Drive", listOf(
            Field(Prefs.GOOGLE_CLIENT_ID, "OAuth Client ID", Kind.TOKEN, required = true),
            Field(Prefs.GOOGLE_CLIENT_SECRET, "OAuth Client Secret", Kind.TOKEN, required = true),
            Field(Prefs.GOOGLE_FOLDER_ID, "Folder ID", Kind.TEXT, hint = "empty for My Drive"),
            Field(Prefs.GOOGLE_RECURSIVE, SUBFOLDERS, Kind.SWITCH, "false")
        ), "On the TV, open Google Drive Setup and choose Authorize with Google."),
        Source("onedrive", "OneDrive", listOf(
            Field(Prefs.ONEDRIVE_CLIENT_ID, "Application (client) ID", Kind.TOKEN, required = true),
            Field(Prefs.ONEDRIVE_FOLDER, "Folder path", Kind.TEXT, hint = "empty for the whole drive"),
            Field(Prefs.ONEDRIVE_RECURSIVE, SUBFOLDERS, Kind.SWITCH, "true")
        ), "On the TV, open OneDrive Setup and choose the authorize button."),
        Source("dropbox", "Dropbox", listOf(
            Field(Prefs.DROPBOX_APP_KEY, "App key", Kind.TOKEN, required = true),
            Field(Prefs.DROPBOX_APP_SECRET, "App secret", Kind.TOKEN, required = true),
            Field(Prefs.DROPBOX_FOLDER, "Folder path", Kind.TEXT, hint = "empty for the whole Dropbox"),
            Field(Prefs.DROPBOX_RECURSIVE, SUBFOLDERS, Kind.SWITCH, "false")
        ), "On the TV, open Dropbox Setup and choose the authorize button."),
        Source("immich", "Immich", listOf(
            Field(Prefs.IMMICH_HOST, "Host", Kind.HOST, required = true, hint = "name or address, without http://"),
            Field(Prefs.IMMICH_PORT, "Port", Kind.PORT, "2283"),
            Field(Prefs.IMMICH_API_KEY, "API key", Kind.TOKEN, required = true),
            Field(Prefs.IMMICH_ALBUM_ID, "Album ID", Kind.TEXT, hint = "empty for the whole library"),
            Field(Prefs.IMMICH_USE_HTTPS, HTTPS, Kind.SWITCH, "true"),
            Field(Prefs.IMMICH_ALLOW_INSECURE, INSECURE, Kind.SWITCH, "false")
        ), "On the TV, open Immich Setup, choose Test Connection and switch the source on."),
        Source("nextcloud", "Nextcloud", listOf(
            Field(Prefs.NEXTCLOUD_HOST, "Host", Kind.HOST, required = true, hint = "name or address, without http://"),
            Field(Prefs.NEXTCLOUD_PORT, "Port", Kind.PORT, "443"),
            Field(Prefs.NEXTCLOUD_USERNAME, "User name", Kind.TEXT, required = true),
            Field(Prefs.NEXTCLOUD_PASSWORD, "Password or app password", Kind.PASSWORD, required = true),
            Field(Prefs.NEXTCLOUD_FOLDER, "Folder", Kind.TEXT, "/Photos"),
            Field(Prefs.NEXTCLOUD_RECURSIVE, SUBFOLDERS, Kind.SWITCH, "false"),
            Field(Prefs.NEXTCLOUD_USE_HTTPS, HTTPS, Kind.SWITCH, "true"),
            Field(Prefs.NEXTCLOUD_ALLOW_INSECURE, INSECURE, Kind.SWITCH, "false")
        ), "On the TV, open Nextcloud Setup, choose Test Connection and switch the source on."),
        Source("synology", "Synology NAS", listOf(
            Field(Prefs.SYNOLOGY_HOST, "Host", Kind.HOST, required = true, hint = "name or address, without http://"),
            Field(Prefs.SYNOLOGY_PORT, "Port", Kind.PORT, "5000"),
            Field(Prefs.SYNOLOGY_USERNAME, "User name", Kind.TEXT, required = true),
            Field(Prefs.SYNOLOGY_PASSWORD, "Password", Kind.PASSWORD, required = true),
            Field(Prefs.SYNOLOGY_FOLDER, "Folder", Kind.TEXT, required = true, hint = "for example /photo/2024",
                transform = { SynologySource.folderPath(it) }),
            Field(Prefs.SYNOLOGY_RECURSIVE, SUBFOLDERS, Kind.SWITCH, "false"),
            Field(Prefs.SYNOLOGY_USE_HTTPS, HTTPS, Kind.SWITCH, "true"),
            Field(Prefs.SYNOLOGY_ALLOW_INSECURE, INSECURE, Kind.SWITCH, "false")
        ), "On the TV, open Synology Setup, choose Test Connection and switch the source on. " +
            "A 2-step verification code is entered there.")
    )

    fun source(id: String?): Source? = sources.firstOrNull { it.id == id }

    /** Checks a submitted form. [state] tells which secrets are saved already. */
    fun changes(source: Source, form: Map<String, String>, state: State): Outcome {
        val strings = linkedMapOf<String, String>()
        val switches = linkedMapOf<String, Boolean>()
        for (field in source.fields) {
            val raw = form[field.key].orEmpty()
            when (field.kind) {
                Kind.SWITCH -> switches[field.key] = form.containsKey(field.key)
                Kind.TOKEN, Kind.PASSWORD -> {
                    val value = if (field.kind == Kind.TOKEN) raw.trim() else raw
                    if (value.length > MAX_VALUE_LENGTH) return failure(field, "is too long")
                    if (value.isNotEmpty()) strings[field.key] = value
                    else if (field.required && state.text(field.key).isNullOrEmpty()) return failure(field, "is required")
                }
                Kind.HOST -> strings[field.key] = SourceSetupValidation.host(raw)
                    ?: return failure(field, "is not a valid host name or address (enter the port separately)")
                Kind.PORT -> {
                    val value = raw.trim().ifEmpty { field.default }
                    if (value.toIntOrNull()?.let { it in 1..65535 } != true) return failure(field, "must be a number from 1 to 65535")
                    strings[field.key] = value
                }
                Kind.TEXT -> {
                    val value = field.transform(raw.trim().ifEmpty { field.default })
                    if (value.length > MAX_VALUE_LENGTH) return failure(field, "is too long")
                    if (field.required && value.isEmpty()) return failure(field, "is required")
                    strings[field.key] = value
                }
            }
        }
        return Outcome(Changes(strings, switches), null)
    }

    private fun failure(field: Field, problem: String) = Outcome(null, "${field.label} $problem.")

    const val MAX_VALUE_LENGTH = 2048

    fun escape(text: String): String = buildString(text.length + 16) {
        for (c in text) when (c) {
            '&' -> append("&amp;"); '<' -> append("&lt;"); '>' -> append("&gt;")
            '"' -> append("&quot;"); '\'' -> append("&#39;")
            else -> append(c)
        }
    }

    private const val STYLE = "body{font-family:sans-serif;max-width:40em;margin:1.5em auto;padding:0 1em;color:#222}" +
        "h1{font-size:1.4em}h2{font-size:1.1em;margin:0 0 .6em}form{border:1px solid #ccc;border-radius:8px;padding:1em;margin:1em 0}" +
        "label{display:block;margin:.6em 0 .2em}input[type=text],input[type=password]{width:100%;box-sizing:border-box;padding:.5em;font-size:1em}" +
        "button{margin-top:1em;padding:.6em 1.4em;font-size:1em}.ok{background:#e3f6e5;padding:.8em;border-radius:8px}" +
        ".bad{background:#fde7e7;padding:.8em;border-radius:8px}.note{color:#555;font-size:.9em}"

    private fun page(body: String) = "<!DOCTYPE html><html lang=\"en\"><head><meta charset=\"utf-8\">" +
        "<meta name=\"viewport\" content=\"width=device-width,initial-scale=1\"><title>AndroSaver setup</title>" +
        "<style>$STYLE</style></head><body><h1>AndroSaver setup</h1>$body</body></html>"

    private fun notice(message: String?, good: Boolean) =
        if (message.isNullOrEmpty()) "" else "<p class=\"${if (good) "ok" else "bad"}\">${escape(message)}</p>"

    fun pinPage(error: String? = null): String = page(
        notice(error, false) + "<form method=\"post\" action=\"/unlock\"><label for=\"pin\">PIN shown on the TV</label>" +
            "<input type=\"text\" id=\"pin\" name=\"pin\" inputmode=\"numeric\" autocomplete=\"off\" autofocus>" +
            "<button type=\"submit\">Continue</button></form>" +
            "<p class=\"note\">This page is served by the TV itself and works only inside your home network, " +
            "while the setup screen is open on the TV.</p>"
    )

    fun closedPage(message: String): String = page(notice(message, false))

    /** All source forms. [token] proves the PIN was entered; [submitted] re-fills a refused form. */
    fun formsPage(
        token: String, state: State, message: String? = null, good: Boolean = true,
        submittedSource: String? = null, submitted: Map<String, String> = emptyMap()
    ): String = page(buildString {
        append(notice(message, good))
        append("<p class=\"note\">Fill in one source and save it. Saved passwords and keys are not shown here; ")
        append("leave such a field empty to keep what is saved. Signing in and switching a source on happen on the TV.</p>")
        for (source in sources) {
            val refill = if (source.id == submittedSource) submitted else null
            append("<form method=\"post\" action=\"/save\" autocomplete=\"off\"><h2>").append(escape(source.title)).append("</h2>")
            append("<input type=\"hidden\" name=\"t\" value=\"").append(escape(token)).append("\">")
            append("<input type=\"hidden\" name=\"source\" value=\"").append(escape(source.id)).append("\">")
            for (field in source.fields) {
                val id = escape("${source.id}-${field.key}")
                val name = escape(field.key)
                if (field.kind == Kind.SWITCH) {
                    val on = if (refill != null) refill.containsKey(field.key) else state.switch(field.key, field.default == "true")
                    append("<label><input type=\"checkbox\" name=\"").append(name).append("\" value=\"1\"")
                    if (on) append(" checked")
                    append("> ").append(escape(field.label)).append("</label>")
                    continue
                }
                append("<label for=\"").append(id).append("\">").append(escape(field.label)).append("</label>")
                val saved = state.text(field.key)
                val value = when {
                    field.secret -> ""
                    refill != null -> refill[field.key].orEmpty()
                    else -> saved ?: field.default
                }
                val hint = when {
                    field.secret && !saved.isNullOrEmpty() -> "saved; leave empty to keep"
                    else -> field.hint
                }
                append("<input type=\"").append(if (field.kind == Kind.PASSWORD) "password" else "text")
                append("\" id=\"").append(id).append("\" name=\"").append(name)
                append("\" value=\"").append(escape(value)).append("\" placeholder=\"").append(escape(hint))
                append("\" maxlength=\"").append(MAX_VALUE_LENGTH).append("\" autocomplete=\"off\">")
            }
            append("<button type=\"submit\">Save ").append(escape(source.title)).append("</button>")
            append("<p class=\"note\">").append(escape(source.next)).append("</p></form>")
        }
    })
}
