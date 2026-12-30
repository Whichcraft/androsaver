package com.androsaver

import android.content.Context
import android.content.ContextWrapper
import androidx.test.core.app.ApplicationProvider
import com.androsaver.source.ImageItem
import com.google.gson.Gson
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

class ImageCacheTest {
    @Test
    fun preservesOriginalNamesAndFillsOlderEntriesFromFile() = runBlocking {
        val base = ApplicationProvider.getApplicationContext<Context>()
        val root = File(base.cacheDir, "image-cache-test-${System.nanoTime()}")
        val context = object : ContextWrapper(base) {
            override fun getCacheDir(): File = root
        }
        val directory = File(root, "image_cache").apply { mkdirs() }
        File(directory, "old.jpg").apply { writeBytes(byteArrayOf(1, 2, 3)) }
        File(directory, "manifest.json").writeText(Gson().toJson(listOf(
            ImageCache.Entry("old-key", "old.jpg", "test", 1L, 3L)
        )))
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1)
                .code(200).message("OK").body("image".toResponseBody()).build()
        }.build()
        try {
            val cache = ImageCache(directory, { it.length() > 0 }, { client })
            assertEquals("old.jpg", cache.getCachedItems().single().name)
            val result = cache.saveImages(listOf(ImageItem("https://example.invalid/new", "new photo.jpg")), "test")
            assertEquals(1, result.downloaded)
            val recreated = ImageCache(directory, { it.length() > 0 }, { client })
            assertEquals(setOf("old.jpg", "new photo.jpg"), recreated.getCachedItems().map { it.name }.toSet())
            assertEquals("new photo.jpg", recreated.getCachedItems().first { it.name == "new photo.jpg" }.name)
        } finally {
            client.dispatcher.executorService.shutdown()
            client.connectionPool.evictAll()
            directory.deleteRecursively()
            root.delete()
        }
        Unit
    }
}
