package com.androsaver

import android.graphics.Bitmap
import android.net.Uri
import android.os.SystemClock
import android.view.KeyEvent
import android.view.View
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import com.androsaver.databinding.DreamLayoutBinding
import com.androsaver.source.ImageItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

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
    fun downWithoutSharingEnabledDoesNotOpenOverlayOrFinish() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val prefs = Prefs.get(instrumentation.targetContext)
        val hadValue = prefs.contains(Prefs.PHOTO_SHARING_ENABLED)
        val original = prefs.getBoolean(Prefs.PHOTO_SHARING_ENABLED, false)
        val photo = File.createTempFile("qr-disabled-", ".png", instrumentation.targetContext.cacheDir)
        try {
            prefs.edit().putBoolean(Prefs.PHOTO_SHARING_ENABLED, false).commit()
            val scenario = ActivityScenario.launch(PreviewActivity::class.java)
            try {
                scenario.onActivity { activity ->
                    val engine = PreviewActivity::class.java.getDeclaredField("engine")
                        .apply { isAccessible = true }.get(activity)
                    ScreensaverEngine::class.java.getDeclaredField("displayedItem")
                        .apply { isAccessible = true }
                        .set(engine, ImageItem(Uri.fromFile(photo).toString()))
                }
                instrumentation.sendKeyDownUpSync(KeyEvent.KEYCODE_DPAD_DOWN)
                instrumentation.waitForIdleSync()
                scenario.onActivity { activity ->
                    val binding = PreviewActivity::class.java.getDeclaredField("binding")
                        .apply { isAccessible = true }.get(activity) as DreamLayoutBinding
                    assertEquals(View.GONE, binding.shareOverlay.visibility)
                    assertFalse(activity.isFinishing)
                }
            } finally {
                scenario.close()
            }
        } finally {
            photo.delete()
            val editor = prefs.edit()
            if (hadValue) editor.putBoolean(Prefs.PHOTO_SHARING_ENABLED, original)
            else editor.remove(Prefs.PHOTO_SHARING_ENABLED)
            editor.commit()
        }
    }
}
