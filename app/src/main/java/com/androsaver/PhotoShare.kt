package com.androsaver

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.core.content.ContextCompat
import androidx.exifinterface.media.ExifInterface
import com.androsaver.source.ImageItem
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** [place] is set when the source itself named the place; [coordinates] need the offline lookup. */
internal data class PhotoMetadata(val date: Date?, val coordinates: DoubleArray?, val place: String? = null)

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

    fun withOriginalLocation(context: Context, item: ImageItem): ImageItem {
        val uri = Uri.parse(item.url)
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q || uri.scheme != "content" ||
            uri.authority != MediaStore.AUTHORITY ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_MEDIA_LOCATION) != PackageManager.PERMISSION_GRANTED
        ) return item
        return item.copy(url = MediaStore.setRequireOriginal(uri).toString())
    }

    /**
     * False for sources whose pictures never carry EXIF, so they are not asked
     * at all. Immich delivers re-encoded previews. The source scope names the
     * provider, also for a photo shown from the offline cache; the registry
     * puts that scope in front of the stable ID as well.
     */
    fun carriesExif(item: ImageItem): Boolean =
        com.androsaver.source.SourceScope.provider(item.sourceScope) != "immich" &&
            !item.stableId.startsWith("immich:") && !item.stableId.startsWith("source:immich:")

    /**
     * Reads the EXIF header without copying the photo: local files and content
     * URIs are read directly, and remote sources are asked for a bounded
     * header range instead of downloading the complete image again.
     */
    suspend fun photoMetadata(context: Context, item: ImageItem): PhotoMetadata = withContext(Dispatchers.IO) {
        if (hasSourceDetails(item)) return@withContext PhotoMetadata(sourceDate(item.takenAt), null, item.place)
        if (!carriesExif(item)) return@withContext PhotoMetadata(null, null)
        val uri = Uri.parse(item.url)
        val exif = when (uri.scheme?.lowercase()) {
            "file" -> {
                val path = uri.path ?: return@withContext PhotoMetadata(null, null)
                if (path.startsWith("/android_asset/")) {
                    context.assets.open(path.removePrefix("/android_asset/")).use { stream ->
                        ExifInterface(java.io.BufferedInputStream(stream))
                    }
                } else {
                    ExifInterface(path)
                }
            }
            "content" -> {
                val original = Uri.parse(withOriginalLocation(context, item).url)
                context.contentResolver.openInputStream(original)?.use { stream ->
                    ExifInterface(java.io.BufferedInputStream(stream))
                } ?: return@withContext PhotoMetadata(null, null)
            }
            else -> {
                val header = fetchHeader(context, item)
                if (header.isEmpty()) return@withContext PhotoMetadata(null, null)
                ExifInterface(java.io.ByteArrayInputStream(header))
            }
        }
        PhotoMetadata(readDate(exif), exif.latLong)
    }

    private suspend fun fetchHeader(context: Context, item: ImageItem): ByteArray {
        var request = Request.Builder().url(item.url)
            .apply { item.headers.forEach { (key, value) -> header(key, value) } }
            .build()
        if (OneDrivePhotoAuthenticator.isPhotoRequest(request)) {
            val token = Prefs.get(context).getString(Prefs.ONEDRIVE_ACCESS_TOKEN, null)
            if (!token.isNullOrEmpty()) {
                request = request.newBuilder().header("Authorization", "Bearer $token").build()
            }
        }
        request = request.newBuilder().header("Range", "bytes=0-${HEADER_BYTES - 1}").build()
        val client = if (OneDrivePhotoAuthenticator.isPhotoRequest(request)) {
            HttpClients.standard.newBuilder()
                .authenticator(OneDrivePhotoAuthenticator { previous ->
                    com.androsaver.source.OneDriveSource(context.applicationContext)
                        .refreshAccessTokenSilently(previous)
                }).build()
        } else HttpClients.forImageItem(context, item)
        return client.newCall(request).awaitResponse().use { response ->
            if (!response.isSuccessful) throw IOException("Photo metadata HTTP ${response.code}")
            val body = response.body ?: return@use ByteArray(0)
            val output = java.io.ByteArrayOutputStream()
            val buffer = ByteArray(16 * 1024)
            var total = 0
            body.byteStream().use { input ->
                while (total < HEADER_BYTES) {
                    currentCoroutineContext().ensureActive()
                    val read = input.read(buffer, 0, minOf(buffer.size, HEADER_BYTES - total))
                    if (read < 0) break
                    output.write(buffer, 0, read)
                    total += read
                }
            }
            output.toByteArray()
        }
    }

    /** The source delivered date or place with its listing, so the picture is not read for them. */
    fun hasSourceDetails(item: ImageItem): Boolean = item.takenAt != null || item.place != null

    /** Whether Show Photo Details can show anything for this photo at all. */
    fun mayHaveDetails(item: ImageItem): Boolean = hasSourceDetails(item) || carriesExif(item)

    /** A source's zone-less local time, read like an EXIF date: as wall-clock time. */
    internal fun sourceDate(takenAt: String?): Date? {
        val value = takenAt ?: return null
        val input = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US).apply { isLenient = false }
        val position = java.text.ParsePosition(0)
        return input.parse(value, position)?.takeIf { position.index == value.length }
    }

    private fun readDate(exif: ExifInterface): Date? {
        val input = SimpleDateFormat("yyyy:MM:dd HH:mm:ss", Locale.US).apply { isLenient = false }
        return listOf(ExifInterface.TAG_DATETIME_ORIGINAL, ExifInterface.TAG_DATETIME_DIGITIZED, ExifInterface.TAG_DATETIME)
            .asSequence().mapNotNull { exif.getAttribute(it) }
            .mapNotNull { value ->
                val position = java.text.ParsePosition(0)
                input.parse(value, position)?.takeIf { position.index == value.length }
            }.firstOrNull()
    }

    // EXIF sits at the start of a JPEG and is at most 64 KiB there; the rest is
    // margin for HEIC. Files that keep it at the end (WebP) show nothing.
    private const val HEADER_BYTES = 128 * 1024
}
