package com.androsaver

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.io.IOException

class PhotoLocationDataTest {
    private val sourceDir = File("geodata/v1")

    @Test
    fun vendoredDatasetsMatchDownloadChecksums() {
        val cities = File(sourceDir, PhotoLocationData.CITIES_FILE)
        val countries = File(sourceDir, PhotoLocationData.COUNTRIES_FILE)
        assertEquals(PhotoLocationData.CITIES_BYTES, cities.length())
        assertEquals(PhotoLocationData.COUNTRIES_BYTES, countries.length())
        PhotoLocationData.verifyFile(cities, PhotoLocationData.CITIES_BYTES, PhotoLocationData.CITIES_SHA256)
        PhotoLocationData.verifyFile(countries, PhotoLocationData.COUNTRIES_BYTES, PhotoLocationData.COUNTRIES_SHA256)
    }

    @Test
    fun rejectsWrongSizeOrChecksum() {
        val file = File.createTempFile("photo-location-data-", ".bin")
        try {
            file.writeBytes(byteArrayOf(1, 2, 3))
            assertThrows(IOException::class.java) {
                PhotoLocationData.verifyFile(file, 4, PhotoLocationData.CITIES_SHA256)
            }
            assertThrows(IOException::class.java) {
                PhotoLocationData.verifyFile(file, 3, "0".repeat(64))
            }
            PhotoLocationData.verifyFile(file, 3, sha256(file))
        } finally {
            file.delete()
        }
    }

    @Test
    fun downloadUrlsUsePinnedHttpsSource() {
        val stable = PhotoLocationData.buildUrl(PhotoLocationData.CITIES_FILE, dev = false)
        val dev = PhotoLocationData.buildUrl(PhotoLocationData.CITIES_FILE, dev = true)
        assertEquals(
            "https://raw.githubusercontent.com/Whichcraft/androsaver/master/app/geodata/v1/cities.bin",
            stable
        )
        assertEquals(
            "https://raw.githubusercontent.com/Whichcraft/androsaver/dev/app/geodata/v1/cities.bin",
            dev
        )
        assertTrue(PhotoLocationData.buildUrl(PhotoLocationData.COUNTRIES_FILE, dev = false).startsWith("https://"))
    }

    private fun sha256(file: File): String {
        val digest = java.security.MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(4096)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}
