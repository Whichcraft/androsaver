package com.androsaver

import com.androsaver.source.ImageSourceRegistry
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BundledPhotosTest {
    @Test fun withoutASetUpSourceTheExamplePhotosAreShown() {
        assertTrue(ImageSourceRegistry.showsBundled(readySources = 0))
    }

    @Test fun aSetUpSourceReplacesTheExamplePhotos() {
        assertFalse(ImageSourceRegistry.showsBundled(readySources = 1))
        assertFalse(ImageSourceRegistry.showsBundled(readySources = 3))
    }
}
