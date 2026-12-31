package com.androsaver

import android.graphics.Bitmap
import com.androsaver.source.ImageItem
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException

internal object PhotoShare {
    // Only sharing links (1drv.ms) open in the OneDrive app; this needs Files.ReadWrite.
    /**
     * [token] is the current access token. The header stored in the item dates
     * from the last listing and may have expired; it is used only without one.
     */
    suspend fun createShareLink(item: ImageItem, token: String? = null): String = withContext(Dispatchers.IO) {
        val openUrl = item.openUrl ?: throw IllegalStateException("Photo cannot be opened in OneDrive")
        validateGraphEndpoint(openUrl)
        val headers = authorizationHeaders(item, token)
        val request = Request.Builder().url(openUrl)
            .post("""{"type":"view"}""".toRequestBody("application/json".toMediaType()))
            .apply { headers.forEach { (key, value) -> header(key, value) } }
            .build()
        HttpClients.standard.newCall(request).awaitResponse().use { response ->
            check(response.isSuccessful) { "Graph returned ${response.code}" }
            val body = response.body?.stringLimited(256L * 1024) ?: throw IOException("Empty OneDrive link response")
            org.json.JSONObject(body).getJSONObject("link").getString("webUrl")
        }
    }

    /** Fetches a fresh preauthenticated download URL, which Microsoft expires after a short time. */
    suspend fun resolveDownloadUrl(item: ImageItem, token: String? = null): String = withContext(Dispatchers.IO) {
        val endpoint = item.downloadUrlEndpoint
            ?: throw IllegalStateException("Photo cannot be downloaded from OneDrive")
        validateGraphEndpoint(endpoint)
        val headers = authorizationHeaders(item, token)
        val request = Request.Builder().url(endpoint)
            .apply { headers.forEach { (key, value) -> header(key, value) } }
            .build()
        HttpClients.standard.newCall(request).awaitResponse().use { response ->
            check(response.isSuccessful) { "Graph returned ${response.code}" }
            val body = response.body?.stringLimited(256L * 1024) ?: throw IOException("Empty OneDrive download response")
            val url = org.json.JSONObject(body).optString("@microsoft.graph.downloadUrl")
            if (url.isEmpty()) throw IOException("OneDrive did not return a download URL")
            check(url.startsWith("https://")) { "OneDrive returned an unexpected download URL" }
            url
        }
    }

    /** Cached items keep their stable Graph endpoints but never their bearer token. */
    private fun authorizationHeaders(item: ImageItem, token: String?): Map<String, String> {
        val headers = item.headers.toMutableMap()
        if (!token.isNullOrEmpty()) headers["Authorization"] = "Bearer $token"
        if (headers.keys.none { it.equals("Authorization", ignoreCase = true) }) {
            throw IOException("OneDrive authorization is required")
        }
        return headers
    }

    private fun validateGraphEndpoint(endpoint: String) {
        val parsed = endpoint.toHttpUrlOrNull()
        require(parsed != null && parsed.isHttps && parsed.host == "graph.microsoft.com" && parsed.port == 443) {
            "Unexpected OneDrive Graph endpoint"
        }
    }

    fun qrBitmap(url: String, sizePx: Int): Bitmap {
        val matrix = QRCodeWriter().encode(url, BarcodeFormat.QR_CODE, sizePx, sizePx)
        val pixels = IntArray(matrix.width * matrix.height) { i ->
            if (matrix[i % matrix.width, i / matrix.width]) android.graphics.Color.BLACK else android.graphics.Color.WHITE
        }
        return Bitmap.createBitmap(pixels, matrix.width, matrix.height, Bitmap.Config.ARGB_8888)
    }
}
