package com.androsaver

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.security.MessageDigest

/**
 * Optional offline city/country datasets for photo location details. The
 * datasets are not bundled in the APK: Settings downloads them on request and
 * verifies each file against the checksums pinned here before installing.
 */
internal object PhotoLocationData {
    const val VERSION = 1
    const val CITIES_FILE = "cities.bin"
    const val COUNTRIES_FILE = "countries.bin"
    const val CITIES_SHA256 = "717f9e614ae7e9d855873f3cd19275673bc6b9849d560aa67aa9a3c6655f1872"
    const val COUNTRIES_SHA256 = "0e5a803d536f2670851aed6e5b53252df8cc813299f9ce4c006a64ac3a83a49d"
    const val CITIES_BYTES = 667556L
    const val COUNTRIES_BYTES = 73867L
    val TOTAL_BYTES = CITIES_BYTES + COUNTRIES_BYTES

    private const val REPO = "Whichcraft/androsaver"
    private const val REPO_PATH = "app/geodata"

    fun isInstalled(context: Context): Boolean {
        val directory = directory(context)
        return File(directory, CITIES_FILE).let { it.isFile && it.length() == CITIES_BYTES } &&
            File(directory, COUNTRIES_FILE).let { it.isFile && it.length() == COUNTRIES_BYTES }
    }

    fun openCities(context: Context): InputStream =
        File(directory(context), CITIES_FILE).inputStream()

    fun openCountries(context: Context): InputStream =
        File(directory(context), COUNTRIES_FILE).inputStream()

    suspend fun download(context: Context) = withContext(Dispatchers.IO) {
        val base = File(context.filesDir, "geodata")
        base.listFiles()
            ?.filter { it.name.startsWith("v$VERSION.tmp-") }
            ?.forEach { it.deleteRecursively() }
        val target = File(base, "v$VERSION")
        val staging = File(base, "v$VERSION.tmp-${System.nanoTime()}")
        if (!staging.mkdirs()) throw IOException("Cannot create location data directory")
        try {
            downloadFile(CITIES_FILE, CITIES_BYTES, CITIES_SHA256, File(staging, CITIES_FILE))
            downloadFile(COUNTRIES_FILE, COUNTRIES_BYTES, COUNTRIES_SHA256, File(staging, COUNTRIES_FILE))
            currentCoroutineContext().ensureActive()
            if (target.exists() && !target.deleteRecursively()) {
                throw IOException("Cannot replace location data")
            }
            if (!staging.renameTo(target)) throw IOException("Cannot install location data")
        } finally {
            if (staging.exists()) staging.deleteRecursively()
        }
    }

    internal fun buildUrl(name: String, dev: Boolean): String {
        require(name == CITIES_FILE || name == COUNTRIES_FILE)
        val branch = if (dev) "dev" else "master"
        return "https://raw.githubusercontent.com/$REPO/$branch/$REPO_PATH/v$VERSION/$name"
    }

    private suspend fun downloadFile(
        name: String,
        expectedBytes: Long,
        expectedSha256: String,
        destination: File
    ) {
        val url = buildUrl(name, BuildConfig.IS_DEV).toHttpUrl()
        if (url.scheme != "https" || url.host != "raw.githubusercontent.com" || url.port != 443) {
            throw IOException("Invalid location data URL")
        }
        val request = Request.Builder().url(url).build()
        HttpClients.standard.newCall(request).awaitResponse().use { response ->
            if (!response.isSuccessful) throw IOException("Location data HTTP ${response.code}")
            if (!response.request.url.isHttps) throw IOException("Refusing insecure location data download")
            val body = response.body ?: throw IOException("Empty location data response")
            val declared = body.contentLength()
            if (declared > expectedBytes) {
                throw IOException("Location data size mismatch")
            }
            body.byteStream().use { input ->
                destination.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var total = 0L
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val read = input.read(buffer)
                        if (read < 0) break
                        total += read
                        if (total > expectedBytes) throw IOException("Location data exceeds size limit")
                        output.write(buffer, 0, read)
                    }
                }
            }
        }
        verifyFile(destination, expectedBytes, expectedSha256)
    }

    internal fun verifyFile(file: File, expectedBytes: Long, expectedSha256: String) {
        if (!file.isFile || file.length() != expectedBytes) throw IOException("Location data size mismatch")
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                digest.update(buffer, 0, read)
            }
        }
        val actual = digest.digest().joinToString("") { "%02x".format(it) }
        if (actual != expectedSha256) throw IOException("Location data checksum mismatch")
    }

    private fun directory(context: Context): File = File(context.filesDir, "geodata/v$VERSION")
}
