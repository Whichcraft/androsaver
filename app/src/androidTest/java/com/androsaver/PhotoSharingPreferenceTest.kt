package com.androsaver

import android.graphics.Bitmap
import android.net.Uri
import android.os.SystemClock
import android.view.KeyCharacterMap
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.View
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.androsaver.databinding.DreamLayoutBinding
import com.androsaver.source.ImageItem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class PhotoSharingPreferenceTest {
    @Test
    fun previewCapturesDownAndClosesWithoutCrashing() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val prefs = Prefs.get(instrumentation.targetContext)
        val hadValue = prefs.contains(Prefs.PHOTO_SHARING_ENABLED)
        val original = prefs.getBoolean(Prefs.PHOTO_SHARING_ENABLED, false)
        val photo = File.createTempFile("qr-test-", ".png", instrumentation.targetContext.cacheDir)
        try {
            val bitmap = Bitmap.createBitmap(2, 2, Bitmap.Config.ARGB_8888)
            try {
                photo.outputStream().use { assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
            } finally {
                bitmap.recycle()
            }
            prefs.edit().putBoolean(Prefs.PHOTO_SHARING_ENABLED, true).commit()
            val scenario = ActivityScenario.launch(PreviewActivity::class.java)
            try {
                scenario.onActivity { activity ->
                    val engine = PreviewActivity::class.java.getDeclaredField("engine")
                        .apply { isAccessible = true }.get(activity)
                    ScreensaverEngine::class.java.getDeclaredField("displayedItem")
                        .apply { isAccessible = true }
                        .set(engine, ImageItem(Uri.fromFile(photo).toString()))
                }
                for (closeKey in listOf(KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_BACK)) {
                    instrumentation.sendKeyDownUpSync(KeyEvent.KEYCODE_DPAD_DOWN)
                    val deadline = SystemClock.uptimeMillis() + 5_000
                    var ready = false
                    while (!ready && SystemClock.uptimeMillis() < deadline) {
                        scenario.onActivity { activity ->
                            val binding = PreviewActivity::class.java.getDeclaredField("binding")
                                .apply { isAccessible = true }.get(activity) as DreamLayoutBinding
                            ready = binding.shareQr.visibility == View.VISIBLE
                            if (ready) {
                                assertEquals(View.VISIBLE, binding.shareOverlay.visibility)
                                assertEquals(View.GONE, binding.shareText.visibility)
                            }
                            assertFalse(activity.isFinishing)
                        }
                        if (!ready) SystemClock.sleep(20)
                    }
                    assertTrue("The QR code should become visible", ready)
                    instrumentation.sendKeyDownUpSync(closeKey)
                    instrumentation.waitForIdleSync()
                    scenario.onActivity { activity ->
                        val binding = PreviewActivity::class.java.getDeclaredField("binding")
                            .apply { isAccessible = true }.get(activity) as DreamLayoutBinding
                        assertEquals(View.GONE, binding.shareOverlay.visibility)
                        assertFalse(activity.isFinishing)
                    }
                }
            } finally {
                scenario.close()
            }
            assertEquals(Lifecycle.State.DESTROYED, scenario.state)
        } finally {
            photo.delete()
            val editor = prefs.edit()
            if (hadValue) editor.putBoolean(Prefs.PHOTO_SHARING_ENABLED, original)
            else editor.remove(Prefs.PHOTO_SHARING_ENABLED)
            editor.commit()
        }
    }

    @Test
    fun downPressSharesOnlyWhenEnabled() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val prefs = Prefs.get(context)
        val hadValue = prefs.contains(Prefs.PHOTO_SHARING_ENABLED)
        val original = prefs.getBoolean(Prefs.PHOTO_SHARING_ENABLED, false)
        lateinit var binding: DreamLayoutBinding
        lateinit var scope: CoroutineScope
        lateinit var engine: ScreensaverEngine
        var scopeReady = false
        var engineReady = false
        var finished = false
        val key = KeyEvent.KEYCODE_DPAD_DOWN
        try {
            instrumentation.runOnMainSync {
                binding = DreamLayoutBinding.inflate(LayoutInflater.from(context))
                scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
                scopeReady = true
                engine = ScreensaverEngine(context, binding, scope) { finished = true }
                engineReady = true
                val displayed = ScreensaverEngine::class.java.getDeclaredField("displayedItem")
                    .apply { isAccessible = true }
                val shareActive = ScreensaverEngine::class.java.getDeclaredField("shareActive")
                    .apply { isAccessible = true }
                displayed.set(engine, ImageItem("file:///nonexistent.jpg"))

                prefs.edit().remove(Prefs.PHOTO_SHARING_ENABLED).commit()
                assertTrue(engine.handleKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, key)))
                assertEquals(View.GONE, binding.shareOverlay.visibility)
                assertTrue(finished)

                prefs.edit().putBoolean(Prefs.PHOTO_SHARING_ENABLED, true).commit()
                for (otherKey in listOf(
                    KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER,
                    KeyEvent.KEYCODE_PROG_YELLOW, KeyEvent.KEYCODE_F3
                )) {
                    finished = false
                    assertTrue(engine.handleKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, otherKey)))
                    assertTrue(finished)
                    assertEquals(View.GONE, binding.shareOverlay.visibility)
                }

                finished = false
                binding.imageView2.bringToFront()
                assertTrue(engine.handleKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, key)))
                assertTrue(shareActive.getBoolean(engine))
                assertEquals(View.GONE, binding.shareOverlay.visibility)
                assertEquals(View.GONE, binding.shareText.visibility)
                assertFalse(finished)
                assertTrue(binding.root.indexOfChild(binding.shareOverlay) > binding.root.indexOfChild(binding.imageView2))
                assertTrue(engine.handleKeyEvent(KeyEvent(
                    0, 0, KeyEvent.ACTION_DOWN, key, 1, 0,
                    KeyCharacterMap.VIRTUAL_KEYBOARD, 0, KeyEvent.FLAG_LONG_PRESS
                )))
                assertTrue(engine.handleKeyEvent(KeyEvent(KeyEvent.ACTION_UP, key)))
                assertTrue(shareActive.getBoolean(engine))
                assertFalse(finished)
                assertTrue(engine.handleKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, key)))
                assertFalse(shareActive.getBoolean(engine))
                assertEquals(View.GONE, binding.shareOverlay.visibility)
                assertFalse(finished)

                assertTrue(engine.handleKeyEvent(KeyEvent(0, 0, KeyEvent.ACTION_DOWN, key, 1)))
                assertFalse(shareActive.getBoolean(engine))
                assertEquals(View.GONE, binding.shareOverlay.visibility)
                assertFalse(finished)

                assertTrue(engine.handleKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, key)))
                assertTrue(shareActive.getBoolean(engine))
                assertTrue(engine.handleKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_BACK)))
                assertFalse(shareActive.getBoolean(engine))
                assertEquals(View.GONE, binding.shareOverlay.visibility)
                assertFalse(finished)

                assertTrue(engine.handleKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, key)))
                assertTrue(shareActive.getBoolean(engine))
                assertTrue(engine.handleKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_CENTER)))
                assertFalse(shareActive.getBoolean(engine))
                assertEquals(View.GONE, binding.shareOverlay.visibility)
                assertFalse(finished)

                displayed.set(engine, null)
                assertTrue(engine.handleKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, key)))
                assertEquals(View.GONE, binding.shareOverlay.visibility)
                assertTrue(finished)
            }
        } finally {
            instrumentation.runOnMainSync {
                if (engineReady) engine.stop()
                if (scopeReady) scope.cancel()
            }
            val editor = prefs.edit()
            if (hadValue) editor.putBoolean(Prefs.PHOTO_SHARING_ENABLED, original)
            else editor.remove(Prefs.PHOTO_SHARING_ENABLED)
            editor.commit()
        }
    }
}
