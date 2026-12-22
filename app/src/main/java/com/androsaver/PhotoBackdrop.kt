package com.androsaver

import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.view.Gravity
import kotlin.math.roundToInt

internal object PhotoBackdrop {
    fun create(
        resources: Resources,
        drawable: Drawable,
        viewportWidth: Int,
        viewportHeight: Int
    ): BitmapDrawable {
        val ratio = 64f / maxOf(viewportWidth, viewportHeight)
        val width = (viewportWidth * ratio).roundToInt().coerceAtLeast(1)
        val height = (viewportHeight * ratio).roundToInt().coerceAtLeast(1)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val sourceWidth = drawable.intrinsicWidth.coerceAtLeast(1)
        val sourceHeight = drawable.intrinsicHeight.coerceAtLeast(1)
        canvas.scale(width.toFloat() / sourceWidth, height.toFloat() / sourceHeight)
        val originalBounds = drawable.copyBounds()
        try {
            drawable.setBounds(0, 0, sourceWidth, sourceHeight)
            drawable.draw(canvas)
        } finally {
            drawable.bounds = originalBounds
        }

        val pixels = IntArray(width * height)
        bitmap.getPixels(pixels, 0, width, 0, 0, width, height)
        blur(pixels, width, height)
        bitmap.setPixels(pixels, 0, width, 0, 0, width, height)
        return BitmapDrawable(resources, bitmap).apply {
            gravity = Gravity.FILL
            isFilterBitmap = true
        }
    }

    internal fun blur(pixels: IntArray, width: Int, height: Int) {
        val scratch = IntArray(pixels.size)
        // Three small box blurs approximate a Gaussian at thumbnail resolution.
        repeat(3) {
            blurPass(pixels, scratch, width, height, horizontal = true)
            blurPass(scratch, pixels, width, height, horizontal = false)
        }
    }

    private fun blurPass(
        source: IntArray,
        destination: IntArray,
        width: Int,
        height: Int,
        horizontal: Boolean
    ) {
        for (y in 0 until height) {
            for (x in 0 until width) {
                var alpha = 0
                var red = 0
                var green = 0
                var blue = 0
                for (offset in -3..3) {
                    val sampleX = if (horizontal) (x + offset).coerceIn(0, width - 1) else x
                    val sampleY = if (horizontal) y else (y + offset).coerceIn(0, height - 1)
                    val color = source[sampleY * width + sampleX]
                    alpha += color ushr 24
                    red += (color ushr 16) and 255
                    green += (color ushr 8) and 255
                    blue += color and 255
                }
                destination[y * width + x] = ((alpha / 7) shl 24) or
                    ((red / 7) shl 16) or ((green / 7) shl 8) or (blue / 7)
            }
        }
    }
}
