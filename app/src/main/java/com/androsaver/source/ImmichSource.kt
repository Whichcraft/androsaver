package com.androsaver.source

import android.content.Context
import com.androsaver.HttpClients
import com.androsaver.Prefs
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/** Fetches images from a self-hosted Immich instance via its REST API. */
class ImmichSource(private val context: Context) : ImageSource {

    override val name = "Immich"

    internal data class ConnectionConfig(
        val host: String,
        val port: String,
        val apiKey: String,
        val useHttps: Boolean,
        val allowInsecure: Boolean,
        /** Album the test looks into; blank tests the whole library. */
        val albumId: String = ""
    )

    override fun isConfigured(): Boolean {
        val prefs = com.androsaver.Prefs.get(context)
        return !prefs.getString(Prefs.IMMICH_HOST, null).isNullOrEmpty() &&
               !prefs.getString(Prefs.IMMICH_API_KEY, null).isNullOrEmpty()
    }

    /**
     * Runs the same metadata search as the listing, for one image of the
     * configured album or library. Returns whether an image was found, so a
     * wrong or empty album is not reported as a working source.
     */
    internal suspend fun probeConnection(config: ConnectionConfig): Boolean = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        val host = com.androsaver.SourceSetupValidation.host(config.host) ?: throw java.io.IOException("Invalid configured host")
        val port = config.port
        val key = config.apiKey
        val https = config.useHttps
        val insecure = config.allowInsecure
        if (!https && !insecure) throw java.io.IOException("HTTP is disabled")
        val base = "${if (https) "https" else "http"}://$host:$port".toHttpUrlOrNull()
            ?.takeIf { it.encodedPath == "/" && it.query == null }?.toString()?.removeSuffix("/")
            ?: throw java.io.IOException("Invalid Immich host or port")
        val response = ImmichApi(HttpClients.forHost(context, host, insecure), base, key)
            .search(ImmichPages.probePayload(config.albumId))
        val items = response.getAsJsonObject("assets")?.getAsJsonArray("items")
            ?: throw com.google.gson.JsonParseException("Missing Immich metadata-search assets")
        items.size() > 0
    }

    override suspend fun getImageUrls(): List<ImageItem> =
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            val prefs    = com.androsaver.Prefs.get(context)
            val host = com.androsaver.SourceSetupValidation.host(prefs.getString(Prefs.IMMICH_HOST, null).orEmpty())
                ?: throw java.io.IOException("Invalid configured host; edit source settings")
            val port     = prefs.getString(Prefs.IMMICH_PORT, "2283") ?: "2283"
            val useHttps = prefs.getBoolean(Prefs.IMMICH_USE_HTTPS, true)
            val allowInsecure = prefs.getBoolean(Prefs.IMMICH_ALLOW_INSECURE, false)
            val apiKey   = prefs.getString(Prefs.IMMICH_API_KEY, null) ?: return@withContext emptyList()
            val albumId  = prefs.getString(Prefs.IMMICH_ALBUM_ID, "")?.trim() ?: ""

            val scheme  = if (useHttps) "https" else "http"
            if (!useHttps && !allowInsecure) throw java.io.IOException("HTTP is disabled; enable insecure connections explicitly")
            val baseUrl = "$scheme://$host:$port".toHttpUrlOrNull()
                ?.takeIf { it.encodedPath == "/" && it.query == null }
                ?.toString()?.removeSuffix("/")
                ?: throw java.io.IOException("Invalid Immich host or port")
            val client = HttpClients.forHost(context, host, allowInsecure)

            val api = ImmichApi(client, baseUrl, apiKey)
            ImmichPages.list(albumId.takeIf { it.isNotBlank() }, api::search).map { asset ->
                val url = baseUrl.toHttpUrlOrNull()!!.newBuilder()
                    .addPathSegments("api/assets").addPathSegment(asset.id)
                    .addPathSegment("thumbnail").addQueryParameter("size", "preview").build()
                ImageItem(url.toString(), asset.name, headers = mapOf("x-api-key" to apiKey),
                    stableId = "immich:${asset.id}", contentVersion = asset.version,
                    insecureEndpoint = if (allowInsecure) baseUrl else null, credentialEndpoint = baseUrl)
            }
        }

}
