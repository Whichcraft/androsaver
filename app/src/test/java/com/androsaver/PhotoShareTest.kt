package com.androsaver

import com.androsaver.source.ImageItem
import com.androsaver.source.SourceScope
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
    fun otherSourcesAreAsked() {
        val scope = SourceScope.create("onedrive", "identity", listOf("client", "/Photos"))
        assertTrue(PhotoShare.carriesExif(SourceScope.bind(ImageItem(url = "https://example.invalid/b", stableId = "onedrive:b"), scope)))
        assertTrue(PhotoShare.carriesExif(ImageItem(url = "content://media/external/images/media/7", stableId = "media:7")))
        assertTrue(PhotoShare.carriesExif(ImageItem(url = "file:///android_asset/default_images/x.jpg", stableId = "asset:x.jpg")))
        // A file name that merely contains the word must not switch the details off.
        assertTrue(PhotoShare.carriesExif(SourceScope.bind(ImageItem(url = "https://example.invalid/c", stableId = "nextcloud:/immich:x.jpg"), SourceScope.create("nextcloud", "i", listOf("h")))))
    }
}
