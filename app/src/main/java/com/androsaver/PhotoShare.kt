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
import com.bumptech.glide.Glide
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

internal object PhotoShare {
    private fun model(item: ImageItem): Any = ImageModels.forItem(item)

    // Only sharing links (1drv.ms) open in the OneDrive app; this needs Files.ReadWrite.
    /**
     * [token] is the current access token. The header stored in the item dates
     * from the last listing and may have expired; it is used only without one.
     */
    suspend fun createShareLink(item: ImageItem, token: String? = null): String = withContext(Dispatchers.IO) {
        val openUrl = item.openUrl ?: throw IllegalStateException("Photo cannot be opened in OneDrive")
        val request = Request.Builder().url(openUrl)
            .post("""{"type":"view"}""".toRequestBody("application/json".toMediaType()))
            .apply { item.headers.forEach { (key, value) -> header(key, value) } }
            .apply { if (!token.isNullOrEmpty()) header("Authorization", "Bearer $token") }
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
        val request = Request.Builder().url(endpoint)
            .apply { item.headers.forEach { (key, value) -> header(key, value) } }
            .apply { if (!token.isNullOrEmpty()) header("Authorization", "Bearer $token") }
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

    fun qrBitmap(url: String, sizePx: Int): Bitmap {
        val matrix = QRCodeWriter().encode(url, BarcodeFormat.QR_CODE, sizePx, sizePx)
        val pixels = IntArray(matrix.width * matrix.height) { i ->
            if (matrix[i % matrix.width, i / matrix.width]) android.graphics.Color.BLACK else android.graphics.Color.WHITE
        }
        return Bitmap.createBitmap(pixels, matrix.width, matrix.height, Bitmap.Config.ARGB_8888)
    }

    suspend fun copyOriginal(context: Context, item: ImageItem, destination: File) = withContext(Dispatchers.IO) {
        val uri = Uri.parse(item.url)
        when (uri.scheme?.lowercase()) {
            "file" -> {
                val source = uri.path?.let(::File)
                if (source == null || !source.isFile) throw IOException("Photo file is unavailable")
                source.inputStream().use { input ->
                    destination.outputStream().use { output -> input.copyTo(output) }
                }
            }
            "content" -> {
                val input = context.contentResolver.openInputStream(uri)
                    ?: throw IOException("Photo is unavailable")
                input.use { source ->
                    destination.outputStream().use { output -> source.copyTo(output) }
                }
            }
            else -> {
                val request = Glide.with(context.applicationContext).downloadOnly().load(model(item)).submit()
                try {
                    request.get(60, TimeUnit.SECONDS).inputStream().use { input ->
                        destination.outputStream().use { output -> input.copyTo(output) }
                    }
                } finally {
                    Glide.with(context.applicationContext).clear(request)
                }
            }
        }
    }

    fun withOriginalLocation(context: Context, item: ImageItem): ImageItem {
        val uri = Uri.parse(item.url)
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q || uri.scheme != "content" ||
            uri.authority != MediaStore.AUTHORITY ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_MEDIA_LOCATION) != PackageManager.PERMISSION_GRANTED
        ) return item
        return item.copy(url = MediaStore.setRequireOriginal(uri).toString())
    }

    fun photoDate(file: File): Date? {
        val exif = try {
            ExifInterface(file.absolutePath)
        } catch (_: IOException) {
            return null
        }

        val input = SimpleDateFormat("yyyy:MM:dd HH:mm:ss", Locale.US).apply { isLenient = false }
        return listOf(ExifInterface.TAG_DATETIME_ORIGINAL, ExifInterface.TAG_DATETIME_DIGITIZED, ExifInterface.TAG_DATETIME)
            .asSequence().mapNotNull { exif.getAttribute(it) }
            .mapNotNull { value ->
                val position = java.text.ParsePosition(0)
                input.parse(value, position)?.takeIf { position.index == value.length }
            }.firstOrNull()
    }

    fun photoCoordinates(file: File): DoubleArray? =
        try {
            ExifInterface(file.absolutePath).latLong
        } catch (_: IOException) {
            null
        }
}
