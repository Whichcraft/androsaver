package com.androsaver

import com.androsaver.source.ImageItem
import com.androsaver.source.SourceScope
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PhotoShareTest {
    @Test
    fun immichPhotosAreNotAskedForExifAsTheRegistryDeliversThem() {
        val scope = SourceScope.create("immich", "identity", listOf("host", "2283", null))
        val listed = SourceScope.bind(ImageItem(url = "https://example.invalid/a", stableId = "immich:a"), scope)
        assertTrue(listed.stableId.startsWith("source:immich:"))
        assertFalse(PhotoShare.carriesExif(listed))
        // The offline cache hands the photo back as a local file with the same scope.
        assertFalse(PhotoShare.carriesExif(listed.copy(url = "file:/cache/a.jpg")))
        assertFalse(PhotoShare.carriesExif(ImageItem(url = "https://example.invalid/a", stableId = "immich:a")))
    }

    @Test
    fun detailsReportedByTheSourceAreUsedWithoutReadingThePicture() {
        val plain = ImageItem(url = "https://example.invalid/a", stableId = "immich:a")
        assertFalse(PhotoShare.mayHaveDetails(plain))
        assertTrue(PhotoShare.mayHaveDetails(plain.copy(takenAt = "2024-07-03T18:22:05")))
        assertTrue(PhotoShare.mayHaveDetails(plain.copy(place = "Zermatt, Switzerland")))
        val date = PhotoShare.sourceDate("2024-07-03T18:22:05")!!
        val calendar = java.util.Calendar.getInstance().apply { time = date }
        // Wall-clock time at the place of capture, whatever zone the TV is in.
        assertEquals(18, calendar.get(java.util.Calendar.HOUR_OF_DAY))
        assertEquals(3, calendar.get(java.util.Calendar.DAY_OF_MONTH))
        assertEquals(null, PhotoShare.sourceDate("2024-07-03"))
        assertEquals(null, PhotoShare.sourceDate("2024-13-40T18:22:05"))
        assertEquals(null, PhotoShare.sourceDate(null))
    }

    @Test
    fun otherSourcesAreAsked() {
        val scope = SourceScope.create("onedrive", "identity", listOf("client", "/Photos"))
        assertTrue(PhotoShare.carriesExif(SourceScope.bind(ImageItem(url = "https://example.invalid/b", stableId = "onedrive:b"), scope)))
        assertTrue(PhotoShare.carriesExif(ImageItem(url = "content://media/external/images/media/7", stableId = "media:7")))
        assertTrue(PhotoShare.carriesExif(ImageItem(url = "file:///android_asset/default_images/x.jpg", stableId = "asset:x.jpg")))
        // A file name that merely contains the word must not switch the details off.
        assertTrue(PhotoShare.carriesExif(SourceScope.bind(ImageItem(url = "https://example.invalid/c", stableId = "nextcloud:/immich:x.jpg"), SourceScope.create("nextcloud", "i", listOf("h")))))
    }
}
