package com.androsaver

import android.content.Context
import android.graphics.Bitmap
import android.os.SystemClock
import android.view.LayoutInflater
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.androsaver.databinding.DreamLayoutBinding
import com.androsaver.source.ImageItem
import fi.iki.elonen.NanoHTTPD
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

@RunWith(AndroidJUnit4::class)
class SlowSlideshowTest {
    @Test
    fun firstPhotoCanLoadLongerThanSlideDuration() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val bytes = ByteArrayOutputStream().also {
            Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.PNG, 100, it)
        }.toByteArray()
        val server = object : NanoHTTPD("127.0.0.1", 0) {
            override fun serve(session: IHTTPSession): Response {
                SystemClock.sleep(900)
                return newFixedLengthResponse(Response.Status.OK, "image/png", ByteArrayInputStream(bytes), bytes.size.toLong())
            }
        }
        val preferencesName = "slow_slideshow_test"
        val prefs = context.getSharedPreferences(preferencesName, Context.MODE_PRIVATE)
        prefs.edit().putString(Prefs.SLIDE_DURATION, "200").commit()
        lateinit var scope: CoroutineScope
        lateinit var engine: ScreensaverEngine
        var scopeReady = false
        var engineReady = false
        val displayed = ScreensaverEngine::class.java.getDeclaredField("displayedItem").apply { isAccessible = true }
        try {
            server.start(NanoHTTPD.SOCKET_READ_TIMEOUT, true)
            instrumentation.runOnMainSync {
                scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
                scopeReady = true
                engine = ScreensaverEngine(context, DreamLayoutBinding.inflate(LayoutInflater.from(context)), scope) {}
                engineReady = true
                val items = ScreensaverEngine::class.java.getDeclaredField("imageItems").apply { isAccessible = true }
                @Suppress("UNCHECKED_CAST")
                val pool = items.get(engine) as MutableList<ImageItem>
                repeat(30) { pool.add(ImageItem("http://127.0.0.1:${server.listeningPort}/$it.png")) }
                ScreensaverEngine::class.java.getDeclaredMethod("startSlideshow", android.content.SharedPreferences::class.java)
                    .apply { isAccessible = true }.invoke(engine, prefs)
            }
            val deadline = SystemClock.elapsedRealtime() + 4_000
            var first: Any? = null
            while (first == null && SystemClock.elapsedRealtime() < deadline) {
                SystemClock.sleep(100)
                instrumentation.runOnMainSync { first = displayed.get(engine) }
            }
            assertNotNull("The first photo should not be superseded while loading", first)
        } finally {
            instrumentation.runOnMainSync {
                if (engineReady) engine.stop()
                if (scopeReady) scope.cancel()
            }
            server.stop()
            prefs.edit().clear().commit()
            if (android.os.Build.VERSION.SDK_INT >= 24) context.deleteSharedPreferences(preferencesName)
        }
    }
}
