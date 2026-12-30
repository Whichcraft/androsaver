package com.androsaver

import okhttp3.Authenticator
import okhttp3.Request
import okhttp3.Response
import okhttp3.Route

internal class OneDrivePhotoAuthenticator(
    private val refresh: (String) -> String?
) : Authenticator {
    override fun authenticate(route: Route?, response: Response): Request? {
        if (!isPhotoRequest(response.request)) return null
        var prior = response.priorResponse
        while (prior != null) {
            if (prior.code == 401) return null
            prior = prior.priorResponse
        }
        val previous = response.request.header("Authorization")?.removePrefix("Bearer ") ?: return null
        val token = refresh(previous) ?: return null
        if (token == previous) return null
        return response.request.newBuilder().header("Authorization", "Bearer $token").build()
    }

    companion object {
        fun isPhotoRequest(request: Request): Boolean {
            val segments = request.url.pathSegments
            return request.url.isHttps && request.url.host == "graph.microsoft.com" &&
                request.url.port == 443 && segments.size == 6 &&
                segments[0] == "v1.0" && segments[1] == "drives" &&
                segments[3] == "items" && segments[5] == "content" &&
                request.header("Authorization")?.startsWith("Bearer ") == true
        }
    }
}
