package com.androsaver

import android.content.Context
import android.content.ContextWrapper
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.androsaver.source.ImageItem
import fi.iki.elonen.NanoHTTPD
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class ImageCacheTest {
    @Test
    fun preservesOriginalNamesAndUpdatesOlderCacheEntries() = runBlocking {
        val base = ApplicationProvider.getApplicationContext<Context>()
        val root = File(base.cacheDir, "image-cache-test-${System.nanoTime()}")
        val context = object : ContextWrapper(base) {
            override fun getCacheDir(): File = root
        }
        val directory = File(root, "image_cache").apply { mkdirs() }
        File(directory, "old.jpg").apply { writeBytes(byteArrayOf(1, 2, 3)) }
        File(directory, "manifest.json").apply {
            writeText("""[{"url":"https://example.invalid/old","file":"old.jpg","source":"test","ts":1,"size":3}]""")
        }
        val server = object : NanoHTTPD("127.0.0.1", 0) {
            override fun serve(session: IHTTPSession): Response =
                newFixedLengthResponse(Response.Status.OK, "image/jpeg", "image")
        }
        try {
            val cache = ImageCache(context)
            assertEquals("old.jpg", cache.getCachedItems().single().name)
            server.start()
            val newUrl = "http://127.0.0.1:${server.listeningPort}/photo"
            cache.saveImages(listOf(
                ImageItem("https://example.invalid/old", "original.jpg"),
                ImageItem(newUrl, "new photo.jpg")
            ), "test")
            assertEquals(setOf("original.jpg", "new photo.jpg"), ImageCache(context).getCachedItems().map { it.name }.toSet())
        } finally {
            server.stop()
            directory.listFiles()?.forEach { it.delete() }
            directory.delete()
            root.delete()
        }
        Unit
    }
}
