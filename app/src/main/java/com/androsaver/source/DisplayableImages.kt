package com.androsaver.source

/**
 * Image formats Android can decode for the slideshow. Sources that list
 * "anything with an image MIME type" also return TIFF, SVG, Photoshop and
 * camera raw files, which fail in the decoder every time they come up.
 */
internal object DisplayableImages {
    private val mimeTypes = setOf(
        "image/jpeg", "image/jpg", "image/png", "image/gif", "image/webp",
        "image/bmp", "image/x-ms-bmp", "image/heic", "image/heif", "image/avif"
    )
    private val extensions = setOf(
        "jpg", "jpeg", "png", "gif", "webp", "bmp", "heic", "heif", "avif"
    )

    /** The MIME type decides when the source reports one; the file name decides otherwise. */
    fun isDisplayable(mimeType: String?, name: String?): Boolean {
        val mime = mimeType?.substringBefore(';')?.trim()?.lowercase()
        if (!mime.isNullOrEmpty() && mime.startsWith("image/")) return mime in mimeTypes
        return name.orEmpty().substringAfterLast('.', "").lowercase() in extensions
    }
}
