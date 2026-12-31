package com.androsaver

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WeatherFetcherTest {
    @Test
    fun temperatureAndCapitalisedDescriptionAreRead() {
        val data = WeatherFetcher.parse("""{"main":{"temp":-3.6},"weather":[{"description":"light snow"}]}""")
        assertEquals(-3.6f, data!!.tempC, 0.001f)
        assertEquals("Light snow", data.description)
    }

    @Test
    fun aMissingDescriptionIsEmptyAndAMissingTemperatureIsNoWeather() {
        assertEquals("", WeatherFetcher.parse("""{"main":{"temp":21}}""")!!.description)
        assertEquals("", WeatherFetcher.parse("""{"main":{"temp":21},"weather":[]}""")!!.description)
        assertNull(WeatherFetcher.parse("""{"weather":[{"description":"rain"}]}"""))
        assertNull(WeatherFetcher.parse("""{"main":{"temp":null}}"""))
    }

    @Test
    fun anErrorAnswerOrBrokenTextIsNoWeather() {
        assertNull(WeatherFetcher.parse("""{"cod":"404","message":"city not found"}"""))
        assertNull(WeatherFetcher.parse(""))
        assertNull(WeatherFetcher.parse("<html>"))
        assertNull(WeatherFetcher.parse("[]"))
    }
}
