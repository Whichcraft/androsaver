package com.androsaver

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PhotoBackdropTest {
    @Test
    fun blurSoftensEdgesButPreservesSpatialColorVariation() {
        val red = 0xFFFF0000.toInt()
        val blue = 0xFF0000FF.toInt()
        val pixels = IntArray(64 * 32) { if (it % 64 < 32) red else blue }

        PhotoBackdrop.blur(pixels, 64, 32)

        assertEquals(red, pixels[0])
        assertEquals(blue, pixels[63])
        val boundary = pixels[16 * 64 + 31]
        assertTrue("The boundary should blend both regions", (boundary and 255) in 1..254)
        assertTrue("The boundary should retain red as well", ((boundary ushr 16) and 255) in 1..254)
        assertTrue(pixels.all { (it ushr 24) == 255 })
    }

    @Test
    fun blurHandlesNarrowImagesAndKeepsUniformColors() {
        for ((width, height) in listOf(1 to 1, 1 to 32, 32 to 1)) {
            val pixels = IntArray(width * height) { 0xFF123456.toInt() }
            val expected = pixels.copyOf()

            PhotoBackdrop.blur(pixels, width, height)

            assertArrayEquals(expected, pixels)
        }
    }
}
