package com.androsaver

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.assertFalse
import org.junit.Test
import java.io.File
import java.io.RandomAccessFile
import java.net.HttpURLConnection
import java.net.Socket
import java.net.URL
import java.net.URLDecoder
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong

class PhotoDownloadServerTest {
    private fun connect(url: String): HttpURLConnection =
        (URL(url).openConnection() as HttpURLConnection).apply {
            setRequestProperty("Connection", "close")
        }

    @Test
    fun servesOnlyTheTokenUntilExpiry() {
        val now = AtomicLong(1000)
        val contents = byteArrayOf(1, 2, 3, 4)
        val file = File.createTempFile("photo", ".jpg").apply { writeBytes(contents) }
        val server = PhotoDownloadServer("127.0.0.1", file, "20201231-235959", "IMG_1234.JPG", "jpg", "image/jpeg", now::get)
        try {
            val url = server.open()
            val response = connect(url)
            assertEquals(200, response.responseCode)
            assertArrayEquals(contents, response.inputStream.use { it.readBytes() })
            assertTrue(response.getHeaderField("Content-Disposition").matches(
                Regex("attachment; filename=\"20201231-235959_\\d{8}-\\d{6}_IMG_1234\\.JPG\"; " +
                    "filename\\*=UTF-8''20201231-235959_\\d{8}-\\d{6}_IMG_1234\\.JPG")
            ))
            assertEquals("no-store", response.getHeaderField("Cache-Control"))
            response.disconnect()

            val wrong = connect("$url-wrong")
            assertEquals(404, wrong.responseCode)
            wrong.disconnect()

            val head = connect(url)
            head.requestMethod = "HEAD"
            assertEquals(404, head.responseCode)
            head.disconnect()

            now.set(121_000)
            val expired = connect(url)
            assertEquals(404, expired.responseCode)
            expired.disconnect()
        } finally {
            server.close()
        }
        assertTrue(!file.exists())
    }

    @Test
    fun expiresAndDeletesSnapshotWithoutARequest() {
        val file = File.createTempFile("photo", ".jpg")
        val server = PhotoDownloadServer("127.0.0.1", file, "unknown", "photo.jpg", "jpg", "image/jpeg",
            { System.nanoTime() / 1_000_000 }, 100)
        try {
            server.open()
            val limit = System.nanoTime() + 5_000_000_000L
            while (file.exists() && System.nanoTime() < limit) Thread.sleep(20)
            assertFalse(file.exists())
        } finally {
            server.close()
        }
    }

    @Test
    fun reportsCompletedDownload() {
        val file = File.createTempFile("photo", ".jpg").apply { writeBytes(byteArrayOf(1, 2, 3, 4)) }
        val completed = CountDownLatch(1)
        val server = PhotoDownloadServer(
            "127.0.0.1", file, "unknown", "photo.jpg", "jpg", "image/jpeg",
            { System.nanoTime() / 1_000_000 }, onDownloaded = { completed.countDown() }
        )
        try {
            val response = connect(server.open())
            assertEquals(200, response.responseCode)
            assertArrayEquals(byteArrayOf(1, 2, 3, 4), response.inputStream.use { it.readBytes() })
            assertTrue(completed.await(2, TimeUnit.SECONDS))
            response.disconnect()
        } finally {
            server.close()
        }
    }

    @Test
    fun disconnectedDownloadDoesNotReportCompletion() {
        val file = File.createTempFile("photo", ".jpg")
        RandomAccessFile(file, "rw").use { it.setLength(16L * 1024 * 1024) }
        val completed = CountDownLatch(1)
        val server = PhotoDownloadServer(
            "127.0.0.1", file, "unknown", "photo.jpg", "jpg", "image/jpeg",
            { System.nanoTime() / 1_000_000 }, onDownloaded = { completed.countDown() }
        )
        try {
            val url = URL(server.open())
            Socket(url.host, url.port).use { socket ->
                socket.setSoLinger(true, 0)
                socket.getOutputStream().write("GET ${url.path} HTTP/1.1\r\nHost: localhost\r\n\r\n".toByteArray())
                assertTrue(socket.getInputStream().read() >= 0)
            }
            assertFalse(completed.await(1, TimeUnit.SECONDS))
        } finally {
            server.close()
        }
    }

    @Test
    fun encodesUnicodeAndSanitizesUnsafeFilenameCharacters() {
        val file = File.createTempFile("photo", ".jpg")
        val server = PhotoDownloadServer(
            "127.0.0.1", file, "unknown", "café + %\r\n\"/雪.jpg", "jpg", "image/jpeg",
            { System.nanoTime() / 1_000_000 }
        )
        try {
            val response = connect(server.open())
            assertEquals(200, response.responseCode)
            val header = response.getHeaderField("Content-Disposition")
            assertTrue(header.matches(Regex("attachment; filename=\"[ -~]+\"; filename\\*=UTF-8''[!-~]+")))
            val encoded = header.substringAfter("filename*=UTF-8''")
            assertTrue(URLDecoder.decode(encoded, "UTF-8").matches(
                Regex("unknown_\\d{8}-\\d{6}_café \\+ %____雪\\.jpg")
            ))
            response.disconnect()
        } finally {
            server.close()
        }
    }

    @Test
    fun usesDetectedExtensionWhenOriginalNameIsMissing() {
        val file = File.createTempFile("photo", ".png")
        val server = PhotoDownloadServer(
            "127.0.0.1", file, "unknown", "", "png", "image/png",
            { System.nanoTime() / 1_000_000 }
        )
        try {
            val response = connect(server.open())
            assertEquals(200, response.responseCode)
            assertTrue(response.getHeaderField("Content-Disposition").contains("_photo.png\";"))
            response.disconnect()
        } finally {
            server.close()
        }
    }
}
