package com.androsaver

import com.androsaver.source.DropboxSource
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
                {".tag":"file","name":"A.JPG","path_lower":"/photos/a.jpg"},
                {".tag":"file","name":"scan.tif","path_lower":"/photos/scan.tif"},
                {".tag":"file","name":"notes.txt","path_lower":"/photos/notes.txt"},
                {".tag":"file","name":"b.png"},
                {".tag":"deleted","name":"old.jpg","path_lower":"/photos/old.jpg"}
            ],"cursor":"c1","has_more":true}"""
        )
        assertEquals(listOf("/photos/a.jpg" to "A.JPG"), page.entries)
        assertEquals("c1", page.cursor)
        assertTrue(page.hasMore)
        assertEquals(6, page.scannedEntries)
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
