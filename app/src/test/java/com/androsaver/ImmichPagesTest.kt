package com.androsaver

import com.androsaver.source.ImmichPages
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.google.gson.JsonParseException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class ImmichPagesTest {
    private fun fixture(name: String) = JsonParser.parseString(
        requireNotNull(javaClass.getResource("/immich/$name-search.json")).readText()).asJsonObject.getAsJsonArray("pages")
    @Test fun aServerBefore32ThatRejectsTheFilterIsAskedInItsOwnForm() = runBlocking {
        val pages = fixture("v2")
        val requests = mutableListOf<JsonObject>()
        val images = ImmichPages.list("placeholder-album") { payload ->
            requests += payload
            if (payload.has("filter")) throw com.androsaver.source.ImageSourceHttpException(400)
            pages[payload.get("page").asInt - 1].asJsonObject
        }
        assertEquals(listOf("one", "two"), images.map { it.id })
        assertTrue(requests[0].has("filter"))
        assertEquals("placeholder-album", requests[1].getAsJsonArray("albumIds")[0].asString)
        assertEquals("IMAGE", requests[1].get("type").asString)
        assertEquals(1, requests[1].get("page").asInt)
        assertEquals(2, requests[2].get("page").asInt)
        assertEquals(3, requests.size)
    }
    @Test fun aServerBefore32ThatIgnoresTheFilterIsAskedAgainSoTheAlbumStillApplies() = runBlocking {
        val pages = fixture("v2")
        val requests = mutableListOf<JsonObject>()
        val images = ImmichPages.list("placeholder-album") { payload ->
            requests += payload
            // No nextCursor in the answer: the filter object was not understood.
            pages[(payload.get("page")?.asInt ?: 1) - 1].asJsonObject
        }
        assertEquals(listOf("one", "two"), images.map { it.id })
        assertFalse(requests[1].has("filter"))
        assertEquals("placeholder-album", requests[1].getAsJsonArray("albumIds")[0].asString)
    }
    @Test fun otherHttpErrorsAreNotTakenForAnOlderServer() = runBlocking {
        var calls = 0
        try {
            ImmichPages.list(null) { calls++; throw com.androsaver.source.ImageSourceHttpException(401) }
            fail("Refused key accepted")
        } catch (e: com.androsaver.source.ImageSourceHttpException) { assertEquals(401, e.code) }
        assertEquals(1, calls)
    }
    @Test fun currentSearchUsesTheFilterObjectAndTheOpaqueCursor() = runBlocking {
        val pages = fixture("v3")
        val requests = mutableListOf<JsonObject>()
        val images = ImmichPages.list(null) { requests += it; pages[requests.size - 1].asJsonObject }
        assertEquals(2, images.size)
        assertEquals(2, requests.size)
        val filter = requests[0].getAsJsonObject("filter")
        assertEquals("IMAGE", filter.getAsJsonObject("type").get("eq").asString)
        assertEquals("timeline", filter.getAsJsonObject("visibility").get("eq").asString)
        assertFalse(filter.has("albumIds"))
        assertTrue(requests[0].get("withExif").asBoolean)
        for (deprecated in listOf("type", "visibility", "albumIds", "withDeleted", "page")) {
            assertFalse(deprecated, requests[0].has(deprecated))
            assertFalse(deprecated, requests[1].has(deprecated))
        }
        assertFalse(requests[0].has("cursor"))
        assertEquals("opaque+/=cursor", requests[1].get("cursor").asString)
        assertTrue(requests[1].has("filter"))
    }
    @Test fun anAlbumIsAFilterOnItsIdAndReplacesTheTimelineFilter() {
        val filter = ImmichPages.payload(" placeholder-album ", 500, modern = true).getAsJsonObject("filter")
        assertEquals("placeholder-album", filter.getAsJsonObject("albumIds").getAsJsonArray("any")[0].asString)
        assertFalse(filter.has("visibility"))
    }
    @Test fun captureDateAndPlaceComeFromTheListingOnlyForPhotosWithExifData() {
        fun asset(json: String) = JsonParser.parseString(json).asJsonObject
        assertEquals("2024-07-03T18:22:05" to "Zermatt, Switzerland", ImmichPages.details(asset(
            """{"localDateTime":"2024-07-03T18:22:05.000Z","exifInfo":{"dateTimeOriginal":"2024-07-03T16:22:05.000Z","city":"Zermatt","state":"Valais","country":"Switzerland"}}""")))
        // Without an EXIF date Immich fills localDateTime from the file date; that is not a capture date.
        assertEquals(null to "Japan", ImmichPages.details(asset(
            """{"localDateTime":"2024-07-03T18:22:05.000Z","exifInfo":{"dateTimeOriginal":null,"city":null,"country":"Japan"}}""")))
        assertEquals(null to null, ImmichPages.details(asset("""{"localDateTime":"2024-07-03T18:22:05.000Z"}""")))
        assertEquals(null to null, ImmichPages.details(asset("""{"exifInfo":{"dateTimeOriginal":"x","city":" "},"localDateTime":"yesterday"}""")))
    }
    @Test fun repeatedPagesAreBoundedAndMalformedResultsAreNotEmptyLibraries() = runBlocking {
        var calls = 0
        val page = JsonParser.parseString("""{"assets":{"items":[{"id":"one","type":"IMAGE"}],"nextCursor":"repeat"}}""").asJsonObject
        assertEquals(1, ImmichPages.list(null) { calls++; page }.size)
        assertEquals(2, calls)
        try { ImmichPages.list(null) { JsonObject() }; fail("Missing result accepted") }
        catch (_: JsonParseException) { }
    }
    @Test fun connectionTestSearchesTheConfiguredAlbumOrTheTimelineForOneImage() = runBlocking {
        val found = JsonParser.parseString("""{"assets":{"items":[{"id":"one","type":"IMAGE"}],"nextCursor":null}}""").asJsonObject
        val empty = JsonParser.parseString("""{"assets":{"items":[],"nextCursor":null}}""").asJsonObject
        val requests = mutableListOf<JsonObject>()
        assertTrue(ImmichPages.hasImage(" placeholder-album ") { requests += it; found })
        assertEquals(1, requests.single().get("size").asInt)
        assertEquals("placeholder-album",
            requests.single().getAsJsonObject("filter").getAsJsonObject("albumIds").getAsJsonArray("any")[0].asString)
        assertFalse(ImmichPages.hasImage(null) { empty })
        // An older server: the first form is refused, the second one answers.
        assertTrue(ImmichPages.hasImage(null) { payload ->
            if (payload.has("filter")) throw com.androsaver.source.ImageSourceHttpException(400)
            assertEquals("timeline", payload.get("visibility").asString)
            JsonParser.parseString("""{"assets":{"items":[{"id":"one","type":"IMAGE"}],"nextPage":null}}""").asJsonObject
        })
    }
}
