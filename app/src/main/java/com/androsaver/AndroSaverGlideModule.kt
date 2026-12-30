package com.androsaver

import android.content.Context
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
 * Registers a custom OkHttpUrlLoader that uses the standard validating client unless
 * the exact configured self-hosted host has an explicit insecure opt-in.
 */
@GlideModule
class AndroSaverGlideModule : AppGlideModule() {
    override fun applyOptions(context: Context, builder: com.bumptech.glide.GlideBuilder) {
        // ImageCache is the sole persistent remote-photo cache: scoped, bounded and manageable.
        builder.setDefaultRequestOptions(com.bumptech.glide.request.RequestOptions()
            .diskCacheStrategy(com.bumptech.glide.load.engine.DiskCacheStrategy.NONE))
    }

    override fun registerComponents(context: Context, glide: Glide, registry: Registry) {
        val oneDriveClient = HttpClients.standard.newBuilder()
            .authenticator(OneDrivePhotoAuthenticator { previous ->
                OneDriveSource(context.applicationContext).refreshAccessTokenSilently(previous)
            }).build()
        val dynamicCallFactory = object : Call.Factory {
            override fun newCall(request: Request): Call {
                if (OneDrivePhotoAuthenticator.isPhotoRequest(request)) {
                    val token = Prefs.get(context).getString(Prefs.ONEDRIVE_ACCESS_TOKEN, null)
                    val updated = if (token.isNullOrEmpty()) request else
                        request.newBuilder().header("Authorization", "Bearer $token").build()
                    return oneDriveClient.newCall(updated)
                }
                val client = HttpClients.forGlideRequest(context, request)
                return client.newCall(request.newBuilder()
                    .removeHeader(HttpClients.INSECURE_ENDPOINT_HEADER)
                    .removeHeader(HttpClients.CREDENTIAL_ENDPOINT_HEADER)
                    .build())
            }
        }

        registry.replace(
            GlideUrl::class.java,
            InputStream::class.java,
            OkHttpUrlLoader.Factory(dynamicCallFactory)
        )
    }
}
