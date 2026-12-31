package com.androsaver.auth

import android.content.Context
import com.androsaver.HttpClients
import com.androsaver.awaitResponse
import com.androsaver.stringLimited
import com.androsaver.Prefs
import com.google.gson.Gson
import com.google.gson.JsonObject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.Request

data class DeviceCodeResponse(
    val deviceCode: String,
    val userCode: String,
    val verificationUrl: String,
    val expiresIn: Int,
    val interval: Int
)

sealed class AuthResult {
    data class Success(val accessToken: String, val refreshToken: String) : AuthResult()
    object Pending : AuthResult()
    object SlowDown : AuthResult()
    object Expired : AuthResult()
    data class Error(val message: String) : AuthResult()
}

class GoogleAuthManager(private val context: Context) {

    private val client = HttpClients.standard
    private val gson = Gson()
    private var deviceAccount: AccountTransactions.Ticket? = null

    suspend fun requestDeviceCode(): DeviceCodeResponse? = withContext(Dispatchers.IO) {
        val prefs = com.androsaver.Prefs.get(context)
        deviceAccount = OAuthAccounts.capture(prefs, "google")
        val clientId = prefs.getString(Prefs.GOOGLE_CLIENT_ID, null) ?: return@withContext null

        val body = FormBody.Builder()
            .add("client_id", clientId)
            .add("scope", "https://www.googleapis.com/auth/drive.readonly")
            .build()

        val request = Request.Builder()
            .url("https://oauth2.googleapis.com/device/code")
            .post(body)
            .build()

        try {
            val json = client.newCall(request).awaitResponse().use { response ->
                // Error answers carry the reason in the body; keep it for the sign-in screen.
                val parsed = try { gson.fromJson(response.body?.stringLimited(64 * 1024L), JsonObject::class.java) }
                    catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (_: Exception) { null }
                DeviceAuthResponses.rejection(parsed)?.let { throw it }
                if (!response.isSuccessful) return@withContext null
                parsed ?: return@withContext null
            }
            DeviceAuthResponses.device(json, google = true)
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException || e is DeviceCodeRejected) throw e
            null
        }
    }

    suspend fun pollForToken(deviceCode: String): AuthResult = withContext(Dispatchers.IO) {
        val prefs = com.androsaver.Prefs.get(context)
        val account = deviceAccount
            ?: return@withContext AuthResult.Error("Start sign-in again")
        val clientId = prefs.getString(Prefs.GOOGLE_CLIENT_ID, null)
            ?: return@withContext AuthResult.Error("No client ID configured")
        val clientSecret = prefs.getString(Prefs.GOOGLE_CLIENT_SECRET, null)
            ?: return@withContext AuthResult.Error("No client secret configured")

        val body = FormBody.Builder()
            .add("client_id", clientId)
            .add("client_secret", clientSecret)
            .add("device_code", deviceCode)
            .add("grant_type", "urn:ietf:params:oauth:grant-type:device_code")
            .build()

        val request = Request.Builder()
            .url("https://oauth2.googleapis.com/token")
            .post(body)
            .build()

        try {
            val json = client.newCall(request).awaitResponse().use { response ->
                gson.fromJson(response.body?.stringLimited(64 * 1024L), JsonObject::class.java)
            }

            when {
                json.has("access_token") -> {
                    val credentials = DeviceAuthResponses.success(json)
                    val accessToken = credentials.accessToken
                    val refreshToken = credentials.refreshToken
                    if (!OAuthAccounts.publish(prefs, account) {
                        prefs.edit()
                            .putString(Prefs.GOOGLE_ACCESS_TOKEN, accessToken)
                            .putString(Prefs.GOOGLE_REFRESH_TOKEN, refreshToken)
                            .putString(com.androsaver.source.SourceIdentity.key("google"), java.util.UUID.randomUUID().toString())
                            .apply()
                    }) return@withContext AuthResult.Error("Account changed; please sign in again")
                    AuthResult.Success(accessToken, refreshToken)
                }
                json.has("error") -> when (json.get("error").asString) {
                    "authorization_pending" -> AuthResult.Pending
                    "slow_down" -> AuthResult.SlowDown
                    "expired_token" -> AuthResult.Expired
                    else -> AuthResult.Error(json.get("error").asString)
                }
                else -> AuthResult.Error("Unexpected response")
            }
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            // A dropped connection during the wait must not end the sign-in;
            // the next poll retries until the code expires.
            // The same holds for an unreadable answer, such as a gateway error page.
            if (e is java.io.IOException || e is com.google.gson.JsonParseException) AuthResult.Pending
            else AuthResult.Error("Authorization request failed")
        }
    }

    fun isAuthorized(): Boolean {
        val prefs = com.androsaver.Prefs.get(context)
        return !prefs.getString(Prefs.GOOGLE_REFRESH_TOKEN, null).isNullOrEmpty()
    }

    fun clearAuth() {
        OAuthAccounts.invalidate("google") {
            com.androsaver.Prefs.get(context).edit()
                .remove(Prefs.GOOGLE_ACCESS_TOKEN)
                .remove(Prefs.GOOGLE_REFRESH_TOKEN)
                .remove(com.androsaver.source.SourceIdentity.key("google"))
                .apply()
        }
    }
}
