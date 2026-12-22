package com.androsaver

import android.animation.ValueAnimator
import android.content.Context
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.RectF
import android.graphics.drawable.BitmapDrawable
import android.view.LayoutInflater
import android.widget.ImageView
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.androsaver.databinding.DreamLayoutBinding
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PhotoBackdropRenderingTest {
    @Test
    fun backdropStretchesFullSourceBeforeBlurringAndPreservesSource() {
        val resources = InstrumentationRegistry.getInstrumentation().targetContext.resources
        val bitmap = Bitmap.createBitmap(120, 40, Bitmap.Config.ARGB_8888).apply {
            for (x in 0 until width) {
                for (y in 0 until height) {
                    setPixel(x, y, when {
                        x < 30 -> Color.RED
                        x >= 90 -> Color.GREEN
                        else -> Color.BLUE
                    })
                }
            }
        }
        val drawable = BitmapDrawable(resources, bitmap).apply { setBounds(3, 4, 123, 44) }
        val originalBounds = drawable.copyBounds()
        try {
            val backdrop = PhotoBackdrop.create(resources, drawable, 100, 100).bitmap
            try {
                assertEquals(Color.RED, backdrop.getPixel(0, 0))
                assertEquals(Color.BLUE, backdrop.getPixel(backdrop.width / 2, backdrop.height / 2))
                assertEquals(Color.GREEN, backdrop.getPixel(backdrop.width - 1, backdrop.height - 1))
                assertEquals(originalBounds, drawable.bounds)
                assertEquals(Color.RED, bitmap.getPixel(0, 0))
                assertEquals(Color.GREEN, bitmap.getPixel(119, 39))
            } finally {
                backdrop.recycle()
            }
        } finally {
            bitmap.recycle()
        }
    }

    @Test
    fun fitKenBurnsAnimatesPhotoWithoutStretchingOrMovingBackdrop() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val prefs = context.getSharedPreferences("photo_fit_test", Context.MODE_PRIVATE)
        instrumentation.runOnMainSync {
            val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
            val binding = DreamLayoutBinding.inflate(LayoutInflater.from(context))
            val engine = ScreensaverEngine(context, binding, scope) {}
            val bitmap = Bitmap.createBitmap(2, 4, Bitmap.Config.ARGB_8888).apply {
                eraseColor(Color.RED)
            }
            val view = binding.imageView1
            view.layout(0, 0, 400, 200)
            view.setImageBitmap(bitmap)
            val backdrop = PhotoBackdrop.create(context.resources, view.drawable, 400, 200)
            view.background = backdrop
            try {
                ScreensaverEngine::class.java.getDeclaredMethod(
                    "startKenBurns", ImageView::class.java, SharedPreferences::class.java,
                    Boolean::class.javaPrimitiveType
                ).apply { isAccessible = true }.invoke(engine, view, prefs, true)
                @Suppress("UNCHECKED_CAST")
                val animators = ScreensaverEngine::class.java.getDeclaredField("kenBurnsAnimators")
                    .apply { isAccessible = true }.get(engine) as Map<ImageView, ValueAnimator>
                val animator = animators.getValue(view)
                val source = RectF(0f, 0f, view.drawable.intrinsicWidth.toFloat(), view.drawable.intrinsicHeight.toFloat())
                val first = RectF(source).also { view.imageMatrix.mapRect(it) }
                animator.currentPlayTime = animator.duration
                val last = RectF(source).also { view.imageMatrix.mapRect(it) }

                assertTrue("Ken Burns should change the photo size", first.width() != last.width())
                assertEquals(0.5f, last.width() / last.height(), 0.001f)
                assertTrue("Zoom should be relative to fit, not centerCrop", last.height() in 207f..217f)
                assertEquals(200f, last.centerX(), 0.001f)
                assertEquals(100f, last.centerY(), 0.001f)
                assertEquals(1f, view.scaleX, 0f)
                assertEquals(1f, view.scaleY, 0f)
                assertEquals(0f, view.translationX, 0f)
                assertEquals(0f, view.translationY, 0f)
                assertSame(backdrop, view.background)
            } finally {
                engine.stop()
                scope.cancel()
                view.setImageDrawable(null)
                view.background = null
                backdrop.bitmap.recycle()
                bitmap.recycle()
            }
        }
    }
}
