package com.androsaver.source

/**
 * Image formats Android can decode for the slideshow. Sources that list
 * "anything with an image MIME type" also return TIFF, SVG, Photoshop and
 * camera raw files, which fail in the decoder every time they come up.
 */
internal object DisplayableImages {
    private val mimeTypes = setOf(
        "image/jpeg", "image/jpg", "image/png", "image/gif", "image/webp",
        "image/bmp", "image/x-ms-bmp"
    )
    private val extensions = setOf("jpg", "jpeg", "png", "gif", "webp", "bmp")
    // Android decodes HEIF from 9 (API 28) and AVIF from 12 (API 31); older
    // devices would fail on every such photo.
    private const val HEIF_API = 28
    private const val AVIF_API = 31

    /** The MIME type decides when the source reports one; the file name decides otherwise. */
    fun isDisplayable(mimeType: String?, name: String?, sdk: Int = android.os.Build.VERSION.SDK_INT): Boolean {
        val mime = mimeType?.substringBefore(';')?.trim()?.lowercase()
        if (!mime.isNullOrEmpty() && mime.startsWith("image/")) return when (mime) {
            "image/heic", "image/heif" -> sdk >= HEIF_API
            "image/avif" -> sdk >= AVIF_API
            else -> mime in mimeTypes
        }
        return when (val extension = name.orEmpty().substringAfterLast('.', "").lowercase()) {
            "heic", "heif" -> sdk >= HEIF_API
            "avif" -> sdk >= AVIF_API
            else -> extension in extensions
        }
    }

    /**
     * False only for a HEIF or AVIF file name on an Android version that cannot
     * decode it. For lists whose type was checked earlier, where a name without
     * an extension is still a photo.
     */
    fun decodableHere(name: String?, sdk: Int = android.os.Build.VERSION.SDK_INT): Boolean =
        when (name.orEmpty().substringAfterLast('.', "").lowercase()) {
            "heic", "heif" -> sdk >= HEIF_API
            "avif" -> sdk >= AVIF_API
            else -> true
        }
}
