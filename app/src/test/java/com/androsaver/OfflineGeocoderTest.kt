package com.androsaver

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.io.File
import java.util.zip.GZIPOutputStream

class OfflineGeocoderTest {
    private fun compressed(write: (DataOutputStream) -> Unit): ByteArray =
        ByteArrayOutputStream().also { bytes ->
            DataOutputStream(GZIPOutputStream(bytes)).use(write)
        }.toByteArray()

    @Test
    fun nearestCityWithinTwentyKilometresOtherwiseCountry() {
        val cities = compressed { out ->
            out.writeUTF("Town")
            out.writeDouble(0.0)
            out.writeDouble(0.0)
            out.writeUTF("AA")
            out.writeUTF("")
        }
        val countries = compressed { out ->
            out.writeInt(1)
            out.writeUTF("AA")
            out.writeUTF("Country")
            out.writeInt(1)
            out.writeInt(1)
            out.writeInt(5)
            for ((x, y) in listOf(-1 to -1, 1 to -1, 1 to 1, -1 to 1, -1 to -1)) {
                out.writeInt(x * 1_000_000)
                out.writeInt(y * 1_000_000)
            }
        }
        val geocoder = OfflineGeocoder({ ByteArrayInputStream(cities) }, { ByteArrayInputStream(countries) })
        assertEquals("Town, Country", geocoder.lookup(0.179, 0.0))
        assertEquals("Country", geocoder.lookup(0.181, 0.0))
        assertNull(geocoder.lookup(5.0, 5.0))
    }

    @Test
    fun generatedDatasetsResolveRealPlaces() {
        val dir = File("build/generated/geodata")
        val geocoder = OfflineGeocoder(
            { File(dir, "cities.bin").inputStream() },
            { File(dir, "countries.bin").inputStream() }
        )
        assertEquals("Amsterdam, Netherlands", geocoder.lookup(52.37403, 4.88969))
        assertEquals("United States of America", geocoder.lookup(37.5, -116.5))
    }
}
