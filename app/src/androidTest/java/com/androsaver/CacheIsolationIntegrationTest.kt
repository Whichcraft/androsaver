package com.androsaver

import android.graphics.Bitmap
import android.graphics.Color
import androidx.test.platform.app.InstrumentationRegistry
import com.androsaver.source.ImageItem
import com.androsaver.source.ImageSourceResult
import com.bumptech.glide.Glide
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.net.ServerSocket
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import kotlin.concurrent.thread

class CacheIsolationIntegrationTest {
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private fun png(color: Int): ByteArray {
        val bitmap = Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(color)
        return ByteArrayOutputStream().use { output -> bitmap.compress(Bitmap.CompressFormat.PNG, 100, output); bitmap.recycle(); output.toByteArray() }
    }
    @Test fun sameRemoteUrlCannotReuseAnotherAccountsPixelsOrLeaveAHiddenDiskCopy() = runBlocking(Dispatchers.IO) {
        val server = ServerSocket(0, 8, java.net.InetAddress.getByName("127.0.0.1"))
        val bytes = AtomicReference(png(Color.RED))
        val count = AtomicInteger()
        val serving = thread(isDaemon = true) {
            while (!server.isClosed) try {
                server.accept().use { socket ->
                    socket.soTimeout = 5000
                    val input = socket.getInputStream().bufferedReader()
                    while (!input.readLine().isNullOrEmpty()) { }
                    count.incrementAndGet()
                    val body = bytes.get()
                    socket.getOutputStream().apply {
                        write("HTTP/1.1 200 OK\r\nContent-Type: image/png\r\nContent-Length: ${body.size}\r\nConnection: close\r\n\r\n".toByteArray())
                        write(body); flush()
                    }
                }
            } catch (_: Exception) { if (server.isClosed) break }
        }
        try {
            Glide.get(context).clearDiskCache()
            val base = ImageItem("http://127.0.0.1:${server.localPort}/same.png", stableId = "photo", sourceScope = "account-one", contentVersion = "same")
            fun load(item: ImageItem): Int {
                val target = Glide.with(context).asBitmap().load(ImageModels.forItem(item))
                    .signature(ImageCachePolicy.signature(item)).submit(8, 8)
                return try { target.get(15, TimeUnit.SECONDS).getPixel(0, 0) } finally { Glide.with(context).clear(target) }
            }
            assertEquals(Color.RED, load(base))
            bytes.set(png(Color.BLUE))
            assertEquals(Color.BLUE, load(base.copy(sourceScope = "account-two")))
            assertEquals(2, count.get())
            assertTrue(Glide.getPhotoCacheDir(context)?.listFiles().orEmpty().isEmpty())
        } finally { server.close(); serving.join(5000) }
    }
    @Test fun nextcloudCarriesTheServerRevisionIntoItsImageIdentity() {
        val xml = """<d:multistatus xmlns:d="DAV:"><d:response><d:href>/photo.jpg</d:href><d:propstat><d:prop><d:getcontenttype>image/jpeg</d:getcontenttype><d:getetag>revision-two</d:getetag></d:prop></d:propstat></d:response></d:multistatus>"""
        val base = okhttp3.HttpUrl.Builder().scheme("https").host("example.invalid").build()
        val item = com.androsaver.source.NextcloudSource(context).parseResponse(xml, base, "nonfunctional-placeholder").single()
        assertEquals("revision-two", item.contentVersion)
    }

    @Test fun nextcloudReportsOnlyTheFoldersInsideTheListedFolder() {
        fun entry(href: String, folder: Boolean) = "<d:response><d:href>$href</d:href><d:propstat><d:prop>" +
            (if (folder) "<d:resourcetype><d:collection/></d:resourcetype>" else "<d:getcontenttype>image/jpeg</d:getcontenttype><d:resourcetype/>") +
            "</d:prop></d:propstat></d:response>"
        val xml = """<d:multistatus xmlns:d="DAV:">""" +
            entry("/remote.php/dav/files/alice/My%20Photos%20%282024%29/", true) +
            entry("/remote.php/dav/files/alice/My%20Photos%20%282024%29/Trip/", true) +
            entry("/remote.php/dav/files/alice/My%20Photos%20%282024%29/a.jpg", false) +
            entry("/remote.php/dav/files/alice/Other/", true) +
            entry("https://elsewhere.invalid/remote.php/dav/files/alice/My%20Photos%20%282024%29/Far/", true) +
            "</d:multistatus>"
        val base = okhttp3.HttpUrl.Builder().scheme("https").host("example.invalid").build()
        val listed = base.newBuilder().addPathSegments("remote.php/dav/files/alice").addPathSegment("My Photos (2024)").build()
        val source = com.androsaver.source.NextcloudSource(context)
        val listing = source.parseListing(xml, base, "nonfunctional-placeholder", null, listed)
        assertEquals(listOf("a.jpg"), listing.items.map { it.name })
        assertEquals(listOf(listOf("remote.php", "dav", "files", "alice", "My Photos (2024)", "Trip")),
            listing.folders.map { folder -> folder.pathSegments.filter { it.isNotEmpty() } })
        // The former entry point still returns photos only.
        assertEquals(listOf("a.jpg"), source.parseResponse(xml, base, "nonfunctional-placeholder").map { it.name })
    }

    @Test fun nextcloudSkipsEntriesOutsideTheConfiguredOriginAndStillFinishes() {
        val xml = """<d:multistatus xmlns:d="DAV:"><d:response><d:href>https://elsewhere.invalid/stolen.jpg</d:href><d:propstat><d:prop><d:getcontenttype>image/jpeg</d:getcontenttype></d:prop></d:propstat></d:response><d:response><d:href>/kept.jpg</d:href><d:propstat><d:prop><d:getcontenttype>image/jpeg</d:getcontenttype></d:prop></d:propstat></d:response></d:multistatus>"""
        val base = okhttp3.HttpUrl.Builder().scheme("https").host("example.invalid").build()
        val result = AtomicReference<List<ImageItem>>()
        // Parsed on its own thread: the former parser never returned on such an entry.
        val worker = thread(isDaemon = true) {
            result.set(com.androsaver.source.NextcloudSource(context).parseResponse(xml, base, "nonfunctional-placeholder"))
        }
        worker.join(10_000)
        assertFalse("Parser did not finish", worker.isAlive)
        assertEquals(listOf("kept.jpg"), result.get().map { it.name })
    }

    @Test fun healthyRefreshTimesRemainVisibleAndFailurePreservesTheLastSuccess() {
        val prefs = context.getSharedPreferences("source_health", android.content.Context.MODE_PRIVATE)
        val name = "Integration source"
        try {
            SourceHealthStore.record(context, name, ImageSourceResult.Success(emptyList()))
            val success = prefs.getLong("$name.success", 0)
            assertTrue(success > 0)
            assertTrue(SourceHealthStore.report(context).contains(context.getString(R.string.source_last_success, java.util.Date(success).toString())))
            SourceHealthStore.record(context, name, ImageSourceResult.Failure(ImageSourceResult.FailureKind.TLS_EXPIRED,
                listOf("java.security.cert.CertificateExpiredException")))
            assertEquals(success, prefs.getLong("$name.success", 0))
            assertTrue(SourceHealthStore.report(context).contains("TLS_EXPIRED"))
        } finally {
            prefs.edit().apply { prefs.all.keys.filter { it.startsWith("$name.") }.forEach { remove(it) } }.commit()
        }
    }
}
