package com.androsaver.source

import android.content.Context
import com.androsaver.awaitResponse
import com.androsaver.stringLimited
import com.androsaver.HttpClients
import com.androsaver.Prefs
import com.androsaver.auth.DropboxAuthManager
import com.google.gson.Gson
import com.google.gson.JsonObject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

/** Fetches images from Dropbox via the Dropbox API v2. */
class DropboxSource(private val context: Context) : ImageSource {

    override val name = "Dropbox"

    private val client = HttpClients.standard
    private val gson = Gson()
    private val authManager = DropboxAuthManager(context)

    private val maxFetch = 2000

    override fun isConfigured(): Boolean = authManager.isAuthorized()

    override suspend fun getImageUrls(): List<ImageItem> = loadImages().items

    override suspend fun enumerate(): ImageSourceResult = imageSourceResult {
        val result = loadImages()
        if (result.items.isEmpty() && !result.retryableFailures) ImageSourceResult.Empty else result
    }

    private suspend fun loadImages(): ImageSourceResult.Success = withContext(Dispatchers.IO) {
        if (!isConfigured()) throw ImageSourceAuthenticationException("Dropbox is disconnected")
        val accessToken = authManager.getValidAccessToken()
            ?: throw ImageSourceAuthenticationException("Dropbox authentication failed")
        val prefs = com.androsaver.Prefs.get(context)
        val dropboxPath = folderPath(prefs.getString(Prefs.DROPBOX_FOLDER, ""))

        val recursive = prefs.getBoolean(Prefs.DROPBOX_RECURSIVE, false)
        // The files are fetched straight from the content endpoint with the
        // account's token, so no link has to be requested per photo.
        val items = listImageFiles(accessToken, dropboxPath, recursive).map { file ->
            ImageItem(url = downloadUrl(file.path), name = file.name,
                headers = mapOf("Authorization" to "Bearer $accessToken"),
                stableId = "dropbox:${file.path.lowercase()}", contentVersion = file.version)
        }
        ImageSourceResult.Success(items, false)
    }

    /** One listing request; a short `Retry-After` on HTTP 429 is waited out, a long one is left to the next refresh. */
    private suspend fun listPage(accessToken: String, endpoint: String, payload: JsonObject): String? {
        var attempt = 0
        while (true) {
            val request = Request.Builder()
                .url("https://api.dropboxapi.com/2/files/$endpoint")
                .header("Authorization", "Bearer $accessToken")
                .post(gson.toJson(payload).toRequestBody("application/json".toMediaType())).build()
            val wait = client.newCall(request).awaitResponse().use { response ->
                if (response.isSuccessful) return response.body?.stringLimited(MAX_RESPONSE_BYTES)
                val pause = if (response.code == 429 && attempt < MAX_THROTTLE_RETRIES) retryAfterMs(response.header("Retry-After")) else null
                pause ?: throw ImageSourceHttpException(response.code)
            }
            attempt++
            kotlinx.coroutines.delay(wait)
        }
    }

    private suspend fun listImageFiles(accessToken: String, path: String, recursive: Boolean): List<ListEntry> {
        val files = mutableListOf<ListEntry>()
        var cursor: String? = null
        var hasMore = true
        var scanned = 0
        var pages = 0
        while (hasMore && files.size < maxFetch && scanned < MAX_SCANNED_ENTRIES && pages < MAX_PAGES) {
            val current = cursor
            val json = (if (current == null) {
                listPage(accessToken, "list_folder", JsonObject().apply {
                    addProperty("path", path)
                    addProperty("recursive", recursive)
                    addProperty("limit", 2000)
                })
            } else {
                listPage(accessToken, "list_folder/continue", JsonObject().apply { addProperty("cursor", current) })
            }) ?: return files
            val (entries, nextCursor, more, scannedEntries) = parseListResponse(json)
            files.addAll(entries.take(maxFetch - files.size))
            scanned += scannedEntries
            pages++
            if (files.size >= maxFetch) break
            if (nextCursor != null && nextCursor == cursor) break
            cursor = nextCursor
            hasMore = more
        }
        return files
    }

    companion object {
        private const val TAG = "DropboxSource"

        /** Dropbox wants the root as an empty string and every other folder with a leading slash. */
        internal fun folderPath(saved: String?): String {
            val folder = saved?.trim() ?: ""
            return when {
                folder.isEmpty() || folder == "/" -> ""
                folder.startsWith("/") -> folder
                else -> "/$folder"
            }
        }

        /** [version] is the file revision, or its modification time when Dropbox sends no revision. */
        internal data class ListEntry(val path: String, val name: String, val version: String? = null)

        /** GET on the content endpoint with the file named in the `arg` parameter, as Dropbox documents for downloads. */
        internal fun downloadUrl(path: String): String =
            "https://content.dropboxapi.com/2/files/download".toHttpUrl().newBuilder()
                .addQueryParameter("arg", JsonObject().apply { addProperty("path", path) }.toString()).build().toString()

        /**
         * Milliseconds to wait before repeating a throttled request, from the
         * `Retry-After` seconds. Null when there is no usable value or the wait
         * is longer than a refresh should block.
         */
        internal fun retryAfterMs(header: String?): Long? {
            val seconds = header?.trim()?.toLongOrNull() ?: return null
            return if (seconds in 0..MAX_THROTTLE_WAIT_SECONDS) (seconds * 1000).coerceAtLeast(250) else null
        }

        internal data class ListResult(
            val entries: List<ListEntry>,
            val cursor: String?,
            val hasMore: Boolean,
            val scannedEntries: Int
        )

        /** The displayable files of one listing page; folders and other formats only count as scanned. */
        internal fun parseListResponse(json: String): ListResult {
            val obj = Gson().fromJson(json, JsonObject::class.java)
            val entries = mutableListOf<ListEntry>()
            val allEntries = obj.getAsJsonArray("entries")
            allEntries?.forEach { el ->
                val entry = el.asJsonObject
                if (entry.get(".tag")?.asString == "file") {
                    val name = entry.get("name")?.asString ?: return@forEach
                    if (DisplayableImages.isDisplayable(null, name)) {
                        val path = entry.get("path_lower")?.asString ?: return@forEach
                        fun text(key: String) = entry.get(key)?.takeIf { it.isJsonPrimitive }?.asString
                        entries.add(ListEntry(path, name, text("rev") ?: text("server_modified")))
                    }
                }
            }
            return ListResult(
                entries  = entries,
                cursor   = obj.get("cursor")?.asString,
                hasMore  = obj.get("has_more")?.asBoolean ?: false,
                scannedEntries = allEntries?.size() ?: 0
            )
        }
        private const val MAX_PAGES = 100
        private const val MAX_THROTTLE_RETRIES = 2
        private const val MAX_THROTTLE_WAIT_SECONDS = 20L
        private const val MAX_SCANNED_ENTRIES = 20_000
        private const val MAX_RESPONSE_BYTES = 8L * 1024 * 1024
    }
}
