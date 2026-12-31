package com.androsaver.auth

import android.content.Context
import com.androsaver.HttpClients
import com.androsaver.awaitResponse
import com.androsaver.Prefs
import com.androsaver.stringLimited
import com.google.gson.Gson
import com.google.gson.JsonObject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.Credentials
import okhttp3.FormBody
import okhttp3.Request

class DropboxAuthManager(private val context: Context) {

    private val client = HttpClients.standard
    private val gson = Gson()
    private var authorizationAccount: AccountTransactions.Ticket? = null

    /** Returns the URL the user must visit on another device to authorize. */
    fun buildAuthUrl(): String? {
        authorizationAccount = OAuthAccounts.capture(Prefs.get(context), "dropbox")
        val appKey = com.androsaver.Prefs.get(context)
            .getString(Prefs.DROPBOX_APP_KEY, null) ?: return null
        return "https://www.dropbox.com/oauth2/authorize" +
               "?client_id=$appKey&response_type=code&token_access_type=offline"
    }

    /** Exchanges the authorization code shown by Dropbox for access + refresh tokens. */
    suspend fun exchangeCode(code: String): AuthResult = withContext(Dispatchers.IO) {
        val prefs = com.androsaver.Prefs.get(context)
        val account = authorizationAccount
            ?: return@withContext AuthResult.Error("Start sign-in again")
        val appKey    = prefs.getString(Prefs.DROPBOX_APP_KEY, null)
            ?: return@withContext AuthResult.Error("No App Key configured")
        val appSecret = prefs.getString(Prefs.DROPBOX_APP_SECRET, null)
            ?: return@withContext AuthResult.Error("No App Secret configured")

        val body = FormBody.Builder()
            .add("code", code)
            .add("grant_type", "authorization_code")
            .build()

        try {
            val json = client.newCall(
                Request.Builder()
                    .url("https://api.dropboxapi.com/oauth2/token")
                    .header("Authorization", Credentials.basic(appKey, appSecret))
                    .post(body).build()
            ).awaitResponse().use { response ->
                // Dropbox explains a refused code in the body of its 400 answer.
                val parsed = try { gson.fromJson(response.body?.stringLimited(64 * 1024L), JsonObject::class.java) }
                    catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (_: Exception) { null }
                fun field(key: String) = parsed?.get(key)?.takeIf { it.isJsonPrimitive }?.asString?.takeIf { it.isNotBlank() }
                if (!response.isSuccessful) return@withContext AuthResult.Error(
                    (field("error_description") ?: field("error"))?.take(160) ?: "HTTP ${response.code}"
                )
                parsed ?: return@withContext AuthResult.Error("Unexpected response")
            }

            if (json.has("error")) return@withContext AuthResult.Error(
                json.get("error_description")?.asString ?: json.get("error").asString
            )

            val accessToken  = json.get("access_token").asString
            val refreshToken = json.get("refresh_token").asString
            if (!OAuthAccounts.publish(prefs, account) {
                prefs.edit()
                    .putString(Prefs.DROPBOX_ACCESS_TOKEN, accessToken)
                    .putString(Prefs.DROPBOX_REFRESH_TOKEN, refreshToken)
                            .putString(com.androsaver.source.SourceIdentity.key("dropbox"), java.util.UUID.randomUUID().toString())
                    .apply()
            }) return@withContext AuthResult.Error("Account changed; please sign in again")
            AuthResult.Success(accessToken, refreshToken)
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            AuthResult.Error(e.message ?: "Network error")
        }
    }

    /** Returns a valid access token, refreshing silently if necessary. */
    suspend fun getValidAccessToken(): String? = refreshMutex.withLock {
        withContext(Dispatchers.IO) {
            val prefs = com.androsaver.Prefs.get(context)
            val account = OAuthAccounts.capture(prefs, "dropbox", replacement = false)
            val appKey = prefs.getString(Prefs.DROPBOX_APP_KEY, null)
                ?: return@withContext null
            val appSecret = prefs.getString(Prefs.DROPBOX_APP_SECRET, null)
                ?: return@withContext null
            val refreshToken = prefs.getString(Prefs.DROPBOX_REFRESH_TOKEN, null)
                ?: return@withContext null

            val body = FormBody.Builder()
                .add("grant_type", "refresh_token")
                .add("refresh_token", refreshToken)
                .build()

            try {
                val json = client.newCall(
                    Request.Builder()
                        .url("https://api.dropboxapi.com/oauth2/token")
                        .header("Authorization", Credentials.basic(appKey, appSecret))
                        .post(body).build()
                ).awaitResponse().use { response ->
                    if (!response.isSuccessful) {
                        if (com.androsaver.PrefetchRetryPolicy.http(response.code)) {
                            throw com.androsaver.source.ImageSourceHttpException(response.code)
                        }
                        return@withContext null
                    }
                    gson.fromJson(response.body?.stringLimited(64 * 1024L), JsonObject::class.java)
                }

                if (json.has("error")) return@withContext null
                val newToken = json.get("access_token").asString
                if (!OAuthAccounts.publish(prefs, account) {
                    prefs.edit().putString(Prefs.DROPBOX_ACCESS_TOKEN, newToken).apply()
                }) return@withContext null
                newToken
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                if (e is java.io.IOException || e is com.google.gson.JsonParseException) throw e
                null
            }
        }
    }

    fun isAuthorized(): Boolean =
        !com.androsaver.Prefs.get(context)
            .getString(Prefs.DROPBOX_REFRESH_TOKEN, null).isNullOrEmpty()

    fun clearAuth() {
        OAuthAccounts.invalidate("dropbox") {
            com.androsaver.Prefs.get(context).edit()
                .remove(Prefs.DROPBOX_ACCESS_TOKEN)
                .remove(Prefs.DROPBOX_REFRESH_TOKEN)
                .remove(com.androsaver.source.SourceIdentity.key("dropbox"))
                .apply()
        }
    }

    companion object {
        private val refreshMutex = Mutex()
    }
}
