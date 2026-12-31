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

class OneDriveAuthManager(private val context: Context) {

    private val client = HttpClients.standard
    private val gson = Gson()
    private var deviceAccount: AccountTransactions.Ticket? = null
    private var deviceScope = READ_SCOPE

    suspend fun requestDeviceCode(): DeviceCodeResponse? = withContext(Dispatchers.IO) {
        val prefs = com.androsaver.Prefs.get(context)
        deviceAccount = OAuthAccounts.capture(prefs, "onedrive")
        val clientId = prefs.getString(Prefs.ONEDRIVE_CLIENT_ID, null) ?: return@withContext null
        deviceScope = scopeFor(prefs.getBoolean(Prefs.ONEDRIVE_APP_LINK_ENABLED, false))

        val body = FormBody.Builder()
            .add("client_id", clientId)
            .add("scope", deviceScope)
            .build()

        try {
            val json = client.newCall(
                Request.Builder()
                    .url("https://login.microsoftonline.com/common/oauth2/v2.0/devicecode")
                    .post(body).build()
            ).awaitResponse().use { response ->
                // Error answers carry the reason in the body; keep it for the sign-in screen.
                val parsed = try { gson.fromJson(response.body?.stringLimited(64 * 1024L), JsonObject::class.java) }
                    catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (_: Exception) { null }
                DeviceAuthResponses.rejection(parsed)?.let { throw it }
                if (!response.isSuccessful) return@withContext null
                parsed ?: return@withContext null
            }
            DeviceAuthResponses.device(json, google = false)
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException || e is DeviceCodeRejected) throw e
            null
        }
    }

    suspend fun pollForToken(deviceCode: String): AuthResult = withContext(Dispatchers.IO) {
        val prefs = com.androsaver.Prefs.get(context)
        val account = deviceAccount
            ?: return@withContext AuthResult.Error("Start sign-in again")
        val clientId = prefs.getString(Prefs.ONEDRIVE_CLIENT_ID, null)
            ?: return@withContext AuthResult.Error("No client ID configured")

        val body = FormBody.Builder()
            .add("client_id", clientId)
            .add("device_code", deviceCode)
            .add("grant_type", "urn:ietf:params:oauth:grant-type:device_code")
            .build()

        try {
            val json = client.newCall(
                Request.Builder()
                    .url("https://login.microsoftonline.com/common/oauth2/v2.0/token")
                    .post(body).build()
            ).awaitResponse().use { gson.fromJson(it.body?.stringLimited(64 * 1024L), JsonObject::class.java) }

            when {
                json.has("access_token") -> {
                    val credentials = DeviceAuthResponses.success(json)
                    val accessToken = credentials.accessToken
                    val refreshToken = credentials.refreshToken
                    if (!OAuthAccounts.publish(prefs, account) {
                        prefs.edit()
                            .putString(Prefs.ONEDRIVE_ACCESS_TOKEN, accessToken)
                            .putString(Prefs.ONEDRIVE_REFRESH_TOKEN, refreshToken)
                            .putLong(Prefs.ONEDRIVE_AUTH_GENERATION, prefs.getLong(Prefs.ONEDRIVE_AUTH_GENERATION, 0L) + 1L)
                            .putString(Prefs.ONEDRIVE_AUTH_SCOPE, deviceScope)
                            .putString(com.androsaver.source.SourceIdentity.key("onedrive"), java.util.UUID.randomUUID().toString())
                            .apply()
                    }) return@withContext AuthResult.Error("Account changed; please sign in again")
                    AuthResult.Success(accessToken, refreshToken)
                }
                json.has("error") -> when (json.get("error").asString) {
                    "authorization_pending" -> AuthResult.Pending
                    "slow_down"             -> AuthResult.SlowDown
                    "expired_token"         -> AuthResult.Expired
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
        if (prefs.getString(Prefs.ONEDRIVE_REFRESH_TOKEN, null).isNullOrEmpty()) return false
        val required = scopeFor(prefs.getBoolean(Prefs.ONEDRIVE_APP_LINK_ENABLED, false))
        val granted = prefs.getString(Prefs.ONEDRIVE_AUTH_SCOPE, null) ?: READ_SCOPE
        return granted == required
    }

    fun clearAuth() {
        OAuthAccounts.invalidate("onedrive") {
            com.androsaver.Prefs.get(context).edit()
                .remove(Prefs.ONEDRIVE_ACCESS_TOKEN)
                .remove(Prefs.ONEDRIVE_REFRESH_TOKEN)
                .remove(Prefs.ONEDRIVE_AUTH_SCOPE)
                .remove(com.androsaver.source.SourceIdentity.key("onedrive"))
                .apply()
        }
    }

    companion object {
        const val READ_SCOPE = "Files.Read offline_access"
        const val WRITE_SCOPE = "Files.ReadWrite offline_access"
        fun scopeFor(linkEnabled: Boolean): String = if (linkEnabled) WRITE_SCOPE else READ_SCOPE
    }
}
