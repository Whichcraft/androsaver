package com.androsaver

import com.androsaver.source.DisplayableImages
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DisplayableImagesTest {
    @Test fun commonPhotoFormatsAreShown() {
        assertTrue(DisplayableImages.isDisplayable("image/jpeg", "a.jpg"))
        assertTrue(DisplayableImages.isDisplayable("IMAGE/PNG", "a.png"))
        assertTrue(DisplayableImages.isDisplayable("image/webp; charset=binary", "a.webp"))
        assertTrue(DisplayableImages.isDisplayable("image/heic", "a.heic"))
    }

    @Test fun formatsTheDecoderCannotReadAreLeftOut() {
        assertFalse(DisplayableImages.isDisplayable("image/tiff", "DSC_5927.tif"))
        assertFalse(DisplayableImages.isDisplayable("image/svg+xml", "logo.svg"))
        assertFalse(DisplayableImages.isDisplayable("image/vnd.adobe.photoshop", "edit.psd"))
        assertFalse(DisplayableImages.isDisplayable("image/x-nikon-nef", "DSC_0001.NEF"))
    }

    @Test fun theMimeTypeWinsOverAMisleadingName() {
        assertFalse(DisplayableImages.isDisplayable("image/tiff", "scan.jpg"))
        assertTrue(DisplayableImages.isDisplayable("image/jpeg", "export.tif"))
    }

    @Test fun theNameDecidesWhenNoImageMimeTypeIsKnown() {
        assertTrue(DisplayableImages.isDisplayable(null, "Holiday.JPEG"))
        assertTrue(DisplayableImages.isDisplayable("", "a.png"))
        assertTrue(DisplayableImages.isDisplayable("application/octet-stream", "a.jpg"))
        assertFalse(DisplayableImages.isDisplayable(null, "DSC_5927.tif"))
        assertFalse(DisplayableImages.isDisplayable(null, "noextension"))
        assertFalse(DisplayableImages.isDisplayable(null, null))
    }
}
