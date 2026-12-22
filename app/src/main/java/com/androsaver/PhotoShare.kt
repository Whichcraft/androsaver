package com.androsaver

import android.content.Context
import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.ConnectivityManager
import android.os.Build
import android.os.SystemClock
import android.provider.MediaStore
import androidx.core.content.ContextCompat
import androidx.exifinterface.media.ExifInterface
import com.androsaver.source.ImageItem
import com.bumptech.glide.Glide
import com.bumptech.glide.load.model.GlideUrl
import com.bumptech.glide.load.model.LazyHeaders
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.Inet4Address
import java.net.NetworkInterface
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

internal object PhotoShare {
    fun model(item: ImageItem): Any = if (item.url.startsWith("content://") || item.url.startsWith("file://")) {
        android.net.Uri.parse(item.url)
    } else if (item.headers.isNotEmpty()) {
        val headers = LazyHeaders.Builder()
        item.headers.forEach { (key, value) -> headers.addHeader(key, value) }
        GlideUrl(item.url, headers.build())
    } else {
        GlideUrl(item.url)
    }

    suspend fun copyOriginal(context: Context, item: ImageItem, destination: File) = withContext(Dispatchers.IO) {
        val request = Glide.with(context.applicationContext).downloadOnly().load(model(item)).submit()
        try {
            request.get(60, TimeUnit.SECONDS).inputStream().use { input ->
                destination.outputStream().use { output -> input.copyTo(output) }
            }
        } finally {
            Glide.with(context.applicationContext).clear(request)
        }
    }

    fun withOriginalLocation(context: Context, item: ImageItem): ImageItem {
        val uri = android.net.Uri.parse(item.url)
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q || uri.scheme != "content" ||
            uri.authority != MediaStore.AUTHORITY ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_MEDIA_LOCATION) != PackageManager.PERMISSION_GRANTED
        ) return item
        return item.copy(url = MediaStore.setRequireOriginal(uri).toString())
    }

    fun start(
        context: Context,
        file: File,
        originalName: String,
        onDownloaded: (PhotoDownloadServer) -> Unit
    ): Pair<PhotoDownloadServer, Bitmap> {
        val address = localAddress(context)
        val (extension, mime) = imageType(file)
        val server = PhotoDownloadServer(
            address, file, photoDate(file)?.let {
                SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(it)
            } ?: "unknown", originalName, extension, mime, SystemClock::elapsedRealtime,
            onDownloaded = onDownloaded
        )
        try {
            val url = server.open()
            val matrix = QRCodeWriter().encode(url, BarcodeFormat.QR_CODE, 600, 600)
            val pixels = IntArray(matrix.width * matrix.height) { i ->
                if (matrix[i % matrix.width, i / matrix.width]) android.graphics.Color.BLACK else android.graphics.Color.WHITE
            }
            return server to Bitmap.createBitmap(pixels, matrix.width, matrix.height, Bitmap.Config.ARGB_8888)
        } catch (e: Exception) {
            server.close()
            throw e
        }
    }

    private fun localAddress(context: Context): String {
        val connectivity = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val addresses = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            connectivity.getLinkProperties(connectivity.activeNetwork)?.linkAddresses?.map { it.address }.orEmpty()
        } else {
            NetworkInterface.getNetworkInterfaces().toList().filter { it.isUp && !it.isLoopback }
                .flatMap { it.inetAddresses.toList() }
        }
        return addresses.filterIsInstance<Inet4Address>().firstOrNull { it.isSiteLocalAddress }?.hostAddress
            ?: throw IllegalStateException("No local IPv4 address on the active network")
    }

    fun photoDate(file: File): Date? {
        val exif = try {
            ExifInterface(file.absolutePath)
        } catch (_: java.io.IOException) {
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
        ExifInterface(file.absolutePath).latLong

    private fun imageType(file: File): Pair<String, String> {
        val bytes = ByteArray(12)
        val count = file.inputStream().use { it.read(bytes) }
        fun matches(offset: Int, signature: ByteArray) =
            count >= offset + signature.size && signature.indices.all { bytes[offset + it] == signature[it] }
        return when {
            matches(0, byteArrayOf(0xff.toByte(), 0xd8.toByte(), 0xff.toByte())) -> "jpg" to "image/jpeg"
            matches(0, byteArrayOf(0x89.toByte(), 0x50, 0x4e, 0x47)) -> "png" to "image/png"
            matches(0, "GIF8".toByteArray()) -> "gif" to "image/gif"
            matches(0, "RIFF".toByteArray()) && matches(8, "WEBP".toByteArray()) -> "webp" to "image/webp"
            matches(0, "BM".toByteArray()) -> "bmp" to "image/bmp"
            matches(0, byteArrayOf(0x49, 0x49, 0x2a, 0x00)) ||
                matches(0, byteArrayOf(0x4d, 0x4d, 0x00, 0x2a)) -> "tif" to "image/tiff"
            matches(4, "ftyp".toByteArray()) && (matches(8, "heic".toByteArray()) ||
                matches(8, "heix".toByteArray()) || matches(8, "hevc".toByteArray()) ||
                matches(8, "hevx".toByteArray())) -> "heic" to "image/heic"
            matches(4, "ftyp".toByteArray()) && (matches(8, "mif1".toByteArray()) ||
                matches(8, "msf1".toByteArray())) -> "heif" to "image/heif"
            matches(4, "ftyp".toByteArray()) && matches(8, "avif".toByteArray()) -> "avif" to "image/avif"
            else -> "bin" to "application/octet-stream"
        }
    }
}
