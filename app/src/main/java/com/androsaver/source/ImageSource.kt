package com.androsaver.source

import kotlinx.coroutines.CancellationException

class ImageSourceHttpException(val code: Int) : java.io.IOException("Image source HTTP $code")
class ImageSourceAuthenticationException(message: String) : java.io.IOException(message)
class ImageSourcePermissionException(message: String) : java.io.IOException(message)

sealed class ImageSourceResult {
    data class Success(val items: List<ImageItem>, val retryableFailures: Boolean = false) : ImageSourceResult()
    object Empty : ImageSourceResult()
    data class Failure(val kind: FailureKind, val exceptionTypes: List<String> = emptyList(), val httpStatus: Int? = null) : ImageSourceResult()

    enum class FailureKind { NETWORK, AUTHENTICATION, PERMISSION, PARSE, TIMEOUT, UNKNOWN, TLS_EXPIRED, TLS_NOT_YET_VALID, TLS_UNTRUSTED, TLS_IDENTITY, TLS }
}

data class ImageItem(
    val url: String,
    val name: String = "",
    val headers: Map<String, String> = emptyMap(),
    /** Stable provider identity; never contains a temporary fetch URL or secret. */
    val stableId: String = url,
    /** Exact configured self-hosted endpoint allowed to use the insecure client. */
    val insecureEndpoint: String? = null,
    /** Non-secret provider revision or modification time, separate from identity. */
    val contentVersion: String? = null,
    /** Configured origin to which provider credentials are confined, even with valid TLS. */
    val credentialEndpoint: String? = null,
    /** Opaque account/configuration scope; never a credential or credential hash. */
    val sourceScope: String? = null,
    /** Graph createLink URL for a link the provider's app opens; null if unsupported. */
    val openUrl: String? = null,
    /** Graph item metadata URL that returns a fresh preauthenticated download URL; null if unsupported. */
    val downloadUrlEndpoint: String? = null,
    /**
     * Capture date and time as the source itself reports them, local to the
     * place of capture and without a zone (`yyyy-MM-ddTHH:mm:ss`). For sources
     * whose pictures carry no EXIF data (Immich previews).
     */
    val takenAt: String? = null,
    /** Place of capture as the source itself reports it, e.g. "Zermatt, Switzerland". */
    val place: String? = null
)

interface ImageSource {
    val name: String
    val cacheScope: String? get() = null
    suspend fun getImageUrls(): List<ImageItem>
    fun isConfigured(): Boolean

    /** Converts provider exceptions into a non-secret outcome for UI/worker callers. */
    suspend fun enumerate(): ImageSourceResult = imageSourceResult {
        val items = getImageUrls()
        if (items.isEmpty()) ImageSourceResult.Empty else ImageSourceResult.Success(items)
    }
}

internal suspend fun imageSourceResult(block: suspend () -> ImageSourceResult): ImageSourceResult = try {
    block()
} catch (e: CancellationException) {
    throw e
} catch (e: Exception) {
    sourceFailure(e)
}
