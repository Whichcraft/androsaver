package com.androsaver

import android.os.SystemClock
import android.view.KeyCharacterMap
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.View
import android.view.ViewConfiguration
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

@RunWith(AndroidJUnit4::class)
class PhotoSharingPreferenceTest {
    @Test
    fun longPressSharesOnlyWhenEnabled() {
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
        val key = KeyEvent.KEYCODE_DPAD_CENTER
        try {
            instrumentation.runOnMainSync {
                binding = DreamLayoutBinding.inflate(LayoutInflater.from(context))
                scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
                scopeReady = true
                engine = ScreensaverEngine(context, binding, scope) { finished = true }
                engineReady = true
                val displayed = ScreensaverEngine::class.java.getDeclaredField("displayedItem")
                displayed.isAccessible = true
                displayed.set(engine, ImageItem("file:///nonexistent.jpg"))

                prefs.edit().remove(Prefs.PHOTO_SHARING_ENABLED).commit()
                assertTrue(engine.handleKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, key)))
                assertEquals(View.GONE, binding.shareOverlay.visibility)
                assertTrue(finished)

                finished = false
                prefs.edit().putBoolean(Prefs.PHOTO_SHARING_ENABLED, true).commit()
                assertTrue(engine.handleKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, key)))
                assertFalse(finished)
                assertTrue(engine.handleKeyEvent(KeyEvent(KeyEvent.ACTION_UP, key)))
                assertTrue(finished)
                assertEquals(View.GONE, binding.shareOverlay.visibility)

                finished = false
                binding.imageView2.bringToFront()
                assertTrue(engine.handleKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, key)))
                assertTrue(engine.handleKeyEvent(KeyEvent(
                    0, 0, KeyEvent.ACTION_DOWN, key, 1, 0,
                    KeyCharacterMap.VIRTUAL_KEYBOARD, 0, KeyEvent.FLAG_LONG_PRESS,
                )))
                assertTrue(engine.handleKeyEvent(KeyEvent(KeyEvent.ACTION_UP, key)))
                assertEquals(View.VISIBLE, binding.shareOverlay.visibility)
                assertTrue(binding.root.indexOfChild(binding.shareOverlay) > binding.root.indexOfChild(binding.imageView2))
                assertFalse(finished)
                assertTrue(engine.handleKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, key)))
                assertEquals(View.GONE, binding.shareOverlay.visibility)

                assertTrue(engine.handleKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, key)))
                assertTrue(engine.handleKeyEvent(KeyEvent(0, 0, KeyEvent.ACTION_DOWN, key, 1)))
            }
            SystemClock.sleep(ViewConfiguration.getLongPressTimeout().toLong() + 300)
            instrumentation.runOnMainSync {
                assertEquals(View.VISIBLE, binding.shareOverlay.visibility)
                assertFalse(finished)
                assertTrue(engine.handleKeyEvent(KeyEvent(KeyEvent.ACTION_UP, key)))
                assertEquals(View.VISIBLE, binding.shareOverlay.visibility)
                assertFalse(finished)
                assertTrue(engine.handleKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, key)))
                assertEquals(View.GONE, binding.shareOverlay.visibility)

                assertTrue(engine.handleKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, key)))
                engine.stop()
            }
            SystemClock.sleep(ViewConfiguration.getLongPressTimeout().toLong() + 300)
            instrumentation.runOnMainSync {
                assertEquals(View.GONE, binding.shareOverlay.visibility)
                assertFalse(finished)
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
