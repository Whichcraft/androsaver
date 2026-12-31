package com.androsaver

import com.androsaver.source.GoogleDrivePages
import com.google.gson.JsonParser
import okhttp3.HttpUrl.Companion.toHttpUrl
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class GoogleDrivePagesTest {
    @Test fun repeatedCursorsStopWithoutRepeatingRequestsForever() = runBlocking {
        var requests = 0
        val files = GoogleDrivePages().list {
            requests++
            JsonParser.parseString("""{"files":[],"nextPageToken":"repeat"}""").asJsonObject
        }
        assertTrue(files.isEmpty())
        assertEquals(2, requests)
    }

    @Test fun emptyPagesStillConsumeThePageBudget() = runBlocking {
        var requests = 0
        GoogleDrivePages(maxPages = 3).list {
            requests++
            JsonParser.parseString("""{"files":[],"nextPageToken":"next-$requests"}""").asJsonObject
        }
        assertEquals(3, requests)
    }

    @Test fun malformedEntriesStillConsumeTheScanBudget() = runBlocking {
        var requests = 0
        val files = GoogleDrivePages(maxScanned = 3).list {
            requests++
            JsonParser.parseString("""{"files":[{},null],"nextPageToken":"next-$requests"}""").asJsonObject
        }
        assertTrue(files.isEmpty())
        assertEquals(2, requests)
    }

    @Test fun duplicatesDoNotConsumeTheAcceptedImageBudget() = runBlocking {
        var requests = 0
        val files = GoogleDrivePages(maxItems = 2).list {
            requests++
            JsonParser.parseString(if (requests == 1) {
                """{"files":[{"id":"a","name":"first","mimeType":"image/jpeg"},{"id":"a","name":"duplicate","mimeType":"image/jpeg"}],"nextPageToken":"second"}"""
            } else {
                """{"files":[{"id":"b","name":"second","mimeType":"image/jpeg"},{"id":"c","name":"third","mimeType":"image/jpeg"}],"nextPageToken":"third"}"""
            }).asJsonObject
        }
        assertEquals(listOf("a", "b"), files.map { it.id })
        assertEquals(2, requests)
    }

    @Test fun formatsAndroidCannotDecodeAreLeftOut() = runBlocking {
        val files = GoogleDrivePages().list {
            JsonParser.parseString(
                """{"files":[{"id":"t","name":"DSC_5927.tif","mimeType":"image/tiff"},""" +
                    """{"id":"s","name":"logo.svg","mimeType":"image/svg+xml"},""" +
                    """{"id":"j","name":"photo.jpg","mimeType":"image/jpeg"},""" +
                    """{"id":"n","name":"untyped.png"}]}"""
            ).asJsonObject
        }
        assertEquals(listOf("j", "n"), files.map { it.id })
    }

    @Test fun foldersAreReportedAndNotListedAsPhotos() = runBlocking {
        val folders = mutableListOf<String>()
        val files = GoogleDrivePages().list({ folders += it }) {
            JsonParser.parseString("""{"files":[
                {"id":"f1","name":"2024","mimeType":"application/vnd.google-apps.folder"},
                {"id":"p1","name":"a.jpg","mimeType":"image/jpeg"},
                {"id":"f2","name":"b.jpg","mimeType":"application/vnd.google-apps.folder"}]}""").asJsonObject
        }
        assertEquals(listOf("p1"), files.map { it.id })
        assertEquals(listOf("f1", "f2"), folders)
    }

    @Test fun theListingAsksForSharedDrivesAndForFoldersOnlyWithSubfolders() {
        fun query(url: String) = url.toHttpUrl()
        val plain = query(com.androsaver.source.GoogleDriveSource.listUrl("folder'id", withFolders = false))
        assertEquals("true", plain.queryParameter("supportsAllDrives"))
        assertEquals("true", plain.queryParameter("includeItemsFromAllDrives"))
        assertEquals("mimeType contains 'image/' and 'folder\\'id' in parents and trashed = false", plain.queryParameter("q"))
        val walk = query(com.androsaver.source.GoogleDriveSource.listUrl("root", withFolders = true))
        assertEquals("(mimeType contains 'image/' or mimeType = 'application/vnd.google-apps.folder') and 'root' in parents and trashed = false",
            walk.queryParameter("q"))
    }
}
