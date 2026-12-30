package com.androsaver

import java.io.DataInputStream
import java.io.InputStream
import java.util.Locale
import java.util.zip.GZIPInputStream
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.sqrt

internal class OfflineGeocoder(
    cities: () -> InputStream,
    countries: () -> InputStream
) {
    private data class City(val name: String, val lat: Double, val lon: Double, val country: String)
    private data class Ring(val points: IntArray, val minX: Int, val maxX: Int, val minY: Int, val maxY: Int)
    private data class Country(val code: String, val name: String, val polygons: List<List<Ring>>)

    private val citiesByLatitude by lazy {
        val result = Array(180) { mutableListOf<City>() }
        DataInputStream(GZIPInputStream(cities())).use { input ->
            while (true) {
                val name = input.readUTF()
                if (name.isEmpty()) break
                val city = City(name, input.readDouble(), input.readDouble(), input.readUTF())
                result[floor(city.lat + 90).toInt().coerceIn(0, 179)].add(city)
            }
        }
        result
    }

    private val countryData by lazy {
        DataInputStream(GZIPInputStream(countries())).use { input ->
            List(input.readInt()) {
                val code = input.readUTF()
                val name = input.readUTF()
                val polygons = List(input.readInt()) {
                    List(input.readInt()) {
                        val points = IntArray(input.readInt() * 2) { input.readInt() }
                        var minX = Int.MAX_VALUE
                        var maxX = Int.MIN_VALUE
                        var minY = Int.MAX_VALUE
                        var maxY = Int.MIN_VALUE
                        for (i in points.indices step 2) {
                            minX = minOf(minX, points[i])
                            maxX = maxOf(maxX, points[i])
                            minY = minOf(minY, points[i + 1])
                            maxY = maxOf(maxY, points[i + 1])
                        }
                        Ring(points, minX, maxX, minY, maxY)
                    }
                }
                Country(code, name, polygons)
            }
        }
    }

    fun lookup(latitude: Double, longitude: Double): String? {
        require(latitude.isFinite() && latitude in -90.0..90.0 && longitude.isFinite() && longitude in -180.0..180.0)
        val x = longitude * 1_000_000
        val y = latitude * 1_000_000
        val country = countryData.firstOrNull { country ->
            country.polygons.any { polygon ->
                polygon.isNotEmpty() && contains(polygon[0], x, y) &&
                    polygon.drop(1).none { contains(it, x, y) }
            }
        }
        val bucket = floor(latitude + 90).toInt().coerceIn(0, 179)
        var nearest: City? = null
        var distance = 20.0
        for (index in maxOf(0, bucket - 1)..minOf(179, bucket + 1)) {
            for (city in citiesByLatitude[index]) {
                val candidate = distanceKm(latitude, longitude, city.lat, city.lon)
                if (candidate <= distance) {
                    distance = candidate
                    nearest = city
                }
            }
        }
        if (nearest == null) return country?.name
        val countryName = country?.name ?: Locale("", nearest.country).getDisplayCountry(Locale.getDefault())
        return listOf(nearest.name, countryName).filter { it.isNotBlank() }.joinToString(", ")
    }

    private fun contains(ring: Ring, x: Double, y: Double): Boolean {
        if (x < ring.minX || x > ring.maxX || y < ring.minY || y > ring.maxY || ring.points.size < 6) return false
        var inside = false
        val points = ring.points
        var previous = points.size - 2
        for (i in points.indices step 2) {
            val x1 = points[i].toDouble()
            val y1 = points[i + 1].toDouble()
            val x2 = points[previous].toDouble()
            val y2 = points[previous + 1].toDouble()
            if ((y1 > y) != (y2 > y) && x < (x2 - x1) * (y - y1) / (y2 - y1) + x1) inside = !inside
            previous = i
        }
        return inside
    }

    private fun distanceKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val latDelta = Math.toRadians(lat2 - lat1) / 2
        val lonDelta = Math.toRadians(lon2 - lon1) / 2
        val a = sin(latDelta) * sin(latDelta) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(lonDelta) * sin(lonDelta)
        return 12_742.0 * asin(sqrt(a.coerceIn(0.0, 1.0)))
    }
}
