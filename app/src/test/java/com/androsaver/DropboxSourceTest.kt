package com.androsaver

import com.androsaver.source.DropboxSource
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DropboxSourceTest {
    @Test
    fun theRootIsAnEmptyPathAndOtherFoldersStartWithASlash() {
        assertEquals("", DropboxSource.folderPath(null))
        assertEquals("", DropboxSource.folderPath("  "))
        assertEquals("", DropboxSource.folderPath("/"))
        assertEquals("/Photos", DropboxSource.folderPath("Photos"))
        assertEquals("/Photos/2024", DropboxSource.folderPath(" /Photos/2024 "))
    }

    @Test
    fun aListingPageKeepsDisplayableFilesAndCountsEverythingScanned() {
        val page = DropboxSource.parseListResponse(
            """{"entries":[
                {".tag":"folder","name":"Sub","path_lower":"/photos/sub"},
                {".tag":"file","name":"A.JPG","path_lower":"/photos/a.jpg","rev":"rev-1","server_modified":"2024-01-01T00:00:00Z"},
                {".tag":"file","name":"c.png","path_lower":"/photos/sub/c.png","server_modified":"2024-02-02T00:00:00Z"},
                {".tag":"file","name":"scan.tif","path_lower":"/photos/scan.tif"},
                {".tag":"file","name":"notes.txt","path_lower":"/photos/notes.txt"},
                {".tag":"file","name":"b.png"},
                {".tag":"deleted","name":"old.jpg","path_lower":"/photos/old.jpg"}
            ],"cursor":"c1","has_more":true}"""
        )
        assertEquals(listOf(
            DropboxSource.Companion.ListEntry("/photos/a.jpg", "A.JPG", "rev-1"),
            DropboxSource.Companion.ListEntry("/photos/sub/c.png", "c.png", "2024-02-02T00:00:00Z")), page.entries)
        assertEquals("c1", page.cursor)
        assertTrue(page.hasMore)
        assertEquals(7, page.scannedEntries)
    }

    @Test
    fun aPhotoIsDownloadedFromTheContentEndpointWithItsPathAsArgument() {
        val url = DropboxSource.downloadUrl("/photos/süd & nord/a \"1\".jpg").toHttpUrl()
        assertEquals("https", url.scheme)
        assertEquals("content.dropboxapi.com", url.host)
        assertEquals("/2/files/download", url.encodedPath)
        val arg = com.google.gson.JsonParser.parseString(url.queryParameter("arg")).asJsonObject
        assertEquals("/photos/süd & nord/a \"1\".jpg", arg.get("path").asString)
        assertEquals(1, url.querySize)
    }

    @Test
    fun aShortRetryAfterIsWaitedOutAndALongOrMissingOneIsNot() {
        assertEquals(3000L, DropboxSource.retryAfterMs("3"))
        assertEquals(250L, DropboxSource.retryAfterMs(" 0 "))
        assertEquals(20_000L, DropboxSource.retryAfterMs("20"))
        assertNull(DropboxSource.retryAfterMs("21"))
        assertNull(DropboxSource.retryAfterMs("-1"))
        assertNull(DropboxSource.retryAfterMs("Wed, 21 Oct 2026 07:28:00 GMT"))
        assertNull(DropboxSource.retryAfterMs(null))
    }

    @Test
    fun anAnswerWithoutEntriesIsAnEmptyLastPage() {
        val page = DropboxSource.parseListResponse("{}")
        assertTrue(page.entries.isEmpty())
        assertNull(page.cursor)
        assertFalse(page.hasMore)
        assertEquals(0, page.scannedEntries)
    }
}
