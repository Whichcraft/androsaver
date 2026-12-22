package com.androsaver

import android.content.Context
import androidx.preference.PreferenceManager
import com.bumptech.glide.Glide
import com.bumptech.glide.Registry
import com.bumptech.glide.annotation.GlideModule
import com.bumptech.glide.integration.okhttp3.OkHttpUrlLoader
import com.bumptech.glide.load.model.GlideUrl
import com.bumptech.glide.module.AppGlideModule
import com.androsaver.source.OneDriveSource
import okhttp3.Call
import okhttp3.Request
import java.io.InputStream

/**
 * Registers a custom OkHttpUrlLoader that dynamically chooses between a trust-all OkHttpClient
 * (for self-hosted local NAS servers with self-signed certificates) and a standard validating
 * OkHttpClient (for public cloud storage and API endpoints) to prevent MITM vulnerabilities.
 */
@GlideModule
class AndroSaverGlideModule : AppGlideModule() {
    override fun registerComponents(context: Context, glide: Glide, registry: Registry) {
        val oneDriveClient = HttpClients.standard.newBuilder()
            .authenticator(OneDrivePhotoAuthenticator { previous ->
                OneDriveSource(context.applicationContext).refreshAccessTokenSilently(previous)
            }).build()
        val dynamicCallFactory = object : Call.Factory {
            override fun newCall(request: Request): Call {
                val host = request.url.host
                val prefs = com.androsaver.Prefs.get(context)
                if (OneDrivePhotoAuthenticator.isPhotoRequest(request)) {
                    val token = prefs.getString(Prefs.ONEDRIVE_ACCESS_TOKEN, null)
                    val updated = if (token.isNullOrEmpty()) request else
                        request.newBuilder().header("Authorization", "Bearer $token").build()
                    return oneDriveClient.newCall(updated)
                }
                val selfHosted = setOf(
                    prefs.getString(Prefs.NEXTCLOUD_HOST, null)?.trim(),
                    prefs.getString(Prefs.SYNOLOGY_HOST, null)?.trim(),
                    prefs.getString(Prefs.IMMICH_HOST, null)?.trim()
                ).filter { !it.isNullOrBlank() }
                
                val client = if (host in selfHosted) HttpClients.trustAll else HttpClients.standard
                return client.newCall(request)
            }
        }

        registry.replace(
            GlideUrl::class.java,
            InputStream::class.java,
            OkHttpUrlLoader.Factory(dynamicCallFactory)
        )
    }
}
