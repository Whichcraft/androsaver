package com.androsaver

import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OneDrivePhotoAuthenticatorTest {
    private fun response(request: Request, prior: Response? = null) =
        Response.Builder().request(request).protocol(Protocol.HTTP_1_1)
            .code(401).message("Unauthorized").priorResponse(prior).build()

    @Test
    fun refreshesPhotoTokenOnlyOnce() {
        var refreshes = 0
        val authenticator = OneDrivePhotoAuthenticator { previous ->
            assertEquals("old", previous)
            refreshes++
            "new"
        }
        val request = Request.Builder()
            .url("https://graph.microsoft.com/v1.0/drives/drive/items/photo/content")
            .header("Authorization", "Bearer old").build()
        val retried = authenticator.authenticate(null, response(request))
        assertEquals("Bearer new", retried?.header("Authorization"))
        assertEquals(1, refreshes)
        assertNull(authenticator.authenticate(null, response(retried!!, response(request))))
        assertEquals(1, refreshes)
    }

    @Test
    fun doesNotRefreshForOtherRequests() {
        val authenticator = OneDrivePhotoAuthenticator { throw AssertionError("Unexpected refresh") }
        val request = Request.Builder().url("https://example.com/v1.0/drives/drive/items/photo/content")
            .header("Authorization", "Bearer old").build()
        assertNull(authenticator.authenticate(null, response(request)))
    }
}
