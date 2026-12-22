package com.androsaver.source

import android.content.Context
import android.util.Log
import com.androsaver.BuildConfig
import com.androsaver.Prefs
import com.google.gson.Gson
import com.google.gson.JsonObject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import com.androsaver.HttpClients
import okhttp3.FormBody
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.net.URLEncoder
import java.util.concurrent.TimeUnit
import kotlin.coroutines.coroutineContext

/** Fetches images from OneDrive (personal or work) via Microsoft Graph API. */
class OneDriveSource internal constructor(
    private val context: Context,
    private val client: OkHttpClient
) : ImageSource {

    override val name = "OneDrive"

    constructor(context: Context) :
        this(context, HttpClients.standard.newBuilder().callTimeout(8, TimeUnit.SECONDS).build())

    private val gson = Gson()

    override fun isConfigured(): Boolean {
        val prefs = com.androsaver.Prefs.get(context)
        return !prefs.getString(Prefs.ONEDRIVE_REFRESH_TOKEN, null).isNullOrEmpty()
    }

    override suspend fun getImageUrls(): List<ImageItem> = withContext(Dispatchers.IO) {
        indexMutex.withLock { getIndexedImages() }
    }

    suspend fun refreshIndex() = withContext(Dispatchers.IO) {
        indexMutex.withLock { getIndexedImages(requireAccessToken = true) }
    }

    internal suspend fun getCachedImageCount(): IndexedPhotoCount? = withContext(Dispatchers.IO) {
        val prefs = Prefs.get(context)
        if (prefs.getString(Prefs.ONEDRIVE_REFRESH_TOKEN, null).isNullOrEmpty()) return@withContext null
        OneDriveIndex(context).use { index ->
            index.cachedImageCount(
                folderPath(),
                prefs.getBoolean(Prefs.ONEDRIVE_RECURSIVE, true),
                prefs.getLong(Prefs.ONEDRIVE_AUTH_GENERATION, 0L)
            )
        }
    }

    suspend fun getCachedImageUrls(): List<ImageItem> = withContext(Dispatchers.IO) {
        val prefs = Prefs.get(context)
        if (prefs.getString(Prefs.ONEDRIVE_REFRESH_TOKEN, null).isNullOrEmpty()) return@withContext emptyList()
        val token = prefs.getString(Prefs.ONEDRIVE_ACCESS_TOKEN, null) ?: return@withContext emptyList()
        val folder = folderPath()
        val recursive = prefs.getBoolean(Prefs.ONEDRIVE_RECURSIVE, true)
        val generation = prefs.getLong(Prefs.ONEDRIVE_AUTH_GENERATION, 0L)
        OneDriveIndex(context).use { index ->
            val (drive, items) = index.cachedImages(folder, recursive, generation) ?: return@use emptyList()
            items.map { (id, name) -> imageItem(drive, id, name, token) }
        }
    }

    private fun folderPath() = Prefs.get(context).getString(Prefs.ONEDRIVE_FOLDER, "")?.trim()?.trim('/') ?: ""

    private suspend fun getIndexedImages(requireAccessToken: Boolean = false): List<ImageItem> {
        val accessToken = refreshAccessTokenSilently() ?: run {
            if (requireAccessToken) throw IOException("Could not refresh OneDrive access token")
            if (BuildConfig.DEBUG_LOGGING) Log.w(TAG, "No valid access token")
            return emptyList()
        }
        val prefs = com.androsaver.Prefs.get(context)
        val folder = folderPath()
        val recursive = prefs.getBoolean(Prefs.ONEDRIVE_RECURSIVE, true)
        val generation = prefs.getLong(Prefs.ONEDRIVE_AUTH_GENERATION, 0L)
        val folderUrl = if (folder.isEmpty()) {
            "$GRAPH_ROOT/me/drive/root?\$select=id,folder"
        } else {
            val encodedPath = folder.split("/").joinToString("/") { encodePathSegment(it) }
            "$GRAPH_ROOT/me/drive/root:/$encodedPath:?\$select=id,folder"
        }

        val drive = getJson("$GRAPH_ROOT/me/drive?\$select=id", accessToken)
        val driveId = requireNotNull(drive.get("id")?.asString) { "OneDrive drive has no ID" }
        val selectedFolder = getJson(folderUrl, accessToken)
        require(selectedFolder.has("folder") && !selectedFolder.get("folder").isJsonNull) {
            "OneDrive path is not a folder"
        }
        val folderId = requireNotNull(selectedFolder.get("id")?.asString) { "OneDrive folder has no ID" }

        return OneDriveIndex(context).use { index ->
            try {
                if (index.state("drive") != driveId || index.state("folder_path") != folder ||
                    (index.state("auth_generation") ?: "0") != generation.toString()) {
                    index.reset(driveId, DELTA_START, folder, generation)
                }
                val previousIds = index.beginRefresh(folderId, recursive)
                indexUpdateVersion.update { it + 1 }
                var url = index.state("next") ?: index.state("delta") ?: DELTA_START
                repeat(MAX_PAGES_PER_REFRESH) {
                    coroutineContext.ensureActive()
                    val response = client.newCall(graphRequest(url, accessToken)).execute()
                    val page = response.use {
                        if (it.code == 410) {
                            val restart = it.header("Location") ?: DELTA_START
                            validateGraphUrl(restart)
                            index.reset(driveId, restart, folder, generation)
                            url = restart
                            return@repeat
                        }
                        if (!it.isSuccessful) throw IOException("OneDrive delta request failed: ${it.code}")
                        gson.fromJson(it.body?.string(), JsonObject::class.java)
                            ?: throw IOException("OneDrive delta response was empty")
                    }
                    index.applyPage(page)
                    url = index.state("next") ?: return@use index.finishRefresh(folderId, recursive, previousIds).map { (id, name) ->
                        imageItem(driveId, id, name, accessToken)
                    }
                }
                index.finishRefresh(folderId, recursive, previousIds).map { (id, name) ->
                    imageItem(driveId, id, name, accessToken)
                }
            } finally {
                indexUpdateVersion.update { it + 1 }
            }
        }
    }

    private fun getJson(url: String, token: String): JsonObject =
        client.newCall(graphRequest(url, token)).execute().use {
            if (!it.isSuccessful) throw IOException("OneDrive request failed: ${it.code}")
            gson.fromJson(it.body?.string(), JsonObject::class.java)
                ?: throw IOException("OneDrive response was empty")
        }

    private fun graphRequest(url: String, token: String): Request {
        validateGraphUrl(url)
        return Request.Builder().url(url).header("Authorization", "Bearer $token").build()
    }

    private fun validateGraphUrl(url: String) {
        val parsed = url.toHttpUrlOrNull()
        require(parsed != null && parsed.isHttps && parsed.host == "graph.microsoft.com" && parsed.port == 443) {
            "Invalid OneDrive Graph continuation URL"
        }
    }

    private fun imageItem(driveId: String, id: String, name: String, token: String) = ImageItem(
        url = "$GRAPH_ROOT/drives/${encodePathSegment(driveId)}/items/${encodePathSegment(id)}/content",
        name = name,
        headers = mapOf("Authorization" to "Bearer $token")
    )

    private fun encodePathSegment(value: String) =
        URLEncoder.encode(value, "UTF-8").replace("+", "%20")

    internal fun refreshAccessTokenSilently(previousToken: String? = null): String? = synchronized(tokenRefreshLock) {
        val prefs = com.androsaver.Prefs.get(context)
        if (previousToken != null) {
            val current = prefs.getString(Prefs.ONEDRIVE_ACCESS_TOKEN, null)
            if (!current.isNullOrEmpty() && current != previousToken) return@synchronized current
        }
        val refreshToken = prefs.getString(Prefs.ONEDRIVE_REFRESH_TOKEN, null) ?: return@synchronized null
        val clientId     = prefs.getString(Prefs.ONEDRIVE_CLIENT_ID, null) ?: return@synchronized null

        val body = FormBody.Builder()
            .add("client_id", clientId)
            .add("refresh_token", refreshToken)
            .add("grant_type", "refresh_token")
            .add("scope", "Files.Read offline_access")
            .build()

        try {
            val json = client.newCall(
                Request.Builder()
                    .url("https://login.microsoftonline.com/common/oauth2/v2.0/token")
                    .post(body).build()
            ).execute().use { gson.fromJson(it.body?.string(), JsonObject::class.java) }

            val token = json.get("access_token")?.asString
            if (token != null) {
                val edit = prefs.edit().putString(Prefs.ONEDRIVE_ACCESS_TOKEN, token)
                json.get("refresh_token")?.asString?.let { edit.putString(Prefs.ONEDRIVE_REFRESH_TOKEN, it) }
                edit.apply()
            }
            token
        } catch (e: Exception) {
            if (BuildConfig.DEBUG_LOGGING) Log.e(TAG, "Token refresh failed", e)
            null
        }
    }

    companion object {
        private const val TAG = "OneDriveSource"
        private const val GRAPH_ROOT = "https://graph.microsoft.com/v1.0"
        private const val DELTA_START =
            "$GRAPH_ROOT/me/drive/root/delta?\$select=id,name,parentReference,folder,file,deleted&\$top=1000"
        private const val MAX_PAGES_PER_REFRESH = 4
        private val indexMutex = Mutex()
        private val tokenRefreshLock = Any()
        private val indexUpdateVersion = MutableStateFlow(0L)
        internal val indexUpdates = indexUpdateVersion.asStateFlow()
    }
}
