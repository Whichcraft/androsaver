package com.androsaver.source

import android.content.Context
import com.androsaver.awaitResponse
import com.androsaver.stringLimited
import com.androsaver.HttpClients
import com.androsaver.Prefs
import com.google.gson.Gson
import com.google.gson.JsonObject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.FormBody
import java.net.URLEncoder

class SynologySource(private val context: Context) : ImageSource {

    override val name = "Synology NAS"

    private val gson = Gson()


    internal data class ConnectionConfig(
        val host: String,
        val port: String,
        val username: String,
        val password: String,
        val useHttps: Boolean,
        val allowInsecure: Boolean,
        val folder: String = "",
        /** DSM's token for this device, which stands in for the 2-step code. */
        val deviceId: String? = null,
        val recursive: Boolean = false
    )

    override fun isConfigured(): Boolean {
        val prefs = com.androsaver.Prefs.get(context)
        return !prefs.getString(Prefs.SYNOLOGY_HOST, null).isNullOrEmpty() &&
               !prefs.getString(Prefs.SYNOLOGY_USERNAME, null).isNullOrEmpty() &&
               !prefs.getString(Prefs.SYNOLOGY_PASSWORD, null).isNullOrEmpty()
    }

    /**
     * Signs in and lists the folder as a refresh would. Returns the number of
     * displayable photos found (at most 2000), or null when no folder is
     * entered and only the sign-in was checked.
     */
    internal suspend fun probeConnection(config: ConnectionConfig): Int? = withContext(Dispatchers.IO) {
        val host = com.androsaver.SourceSetupValidation.host(config.host) ?: throw java.io.IOException("Invalid configured host")
        val port = config.port
        val user = config.username
        val password = config.password
        val https = config.useHttps
        val insecure = config.allowInsecure
        TransportPolicy.requireAllowed(https, insecure)
        val base = "${if (https) "https" else "http"}://$host:$port".toHttpUrlOrNull()
            ?.takeIf { it.encodedPath == "/" && it.query == null }?.toString()?.removeSuffix("/")
            ?: throw java.io.IOException("Invalid Synology host or port")
        val session = loginWithPolicy(host, base, user, password, insecure, deviceId = config.deviceId)
        if (session.sid.isBlank()) throw java.io.IOException("Synology login returned no session")
        val folder = folderPath(config.folder)
        if (folder.isEmpty()) return@withContext null
        try {
            listImages(session.client, session.baseUrl, folder, session.sid, if (session.insecure) session.baseUrl else null, config.recursive).size
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            throw java.io.IOException("signed in, but the folder $folder could not be listed (${e.message ?: e::class.java.simpleName})", e)
        }
    }

    /**
     * Signs in once with a 2-step verification code and asks DSM to remember
     * this device. Returns DSM's device token; later sign-ins send it in
     * place of a code. The code itself is used once and never stored.
     */
    internal suspend fun registerDevice(config: ConnectionConfig, otpCode: String): String = withContext(Dispatchers.IO) {
        val host = com.androsaver.SourceSetupValidation.host(config.host) ?: throw java.io.IOException("Invalid configured host")
        TransportPolicy.requireAllowed(config.useHttps, config.allowInsecure)
        val base = "${if (config.useHttps) "https" else "http"}://$host:${config.port}".toHttpUrlOrNull()
            ?.takeIf { it.encodedPath == "/" && it.query == null }?.toString()?.removeSuffix("/")
            ?: throw java.io.IOException("Invalid Synology host or port")
        loginWithPolicy(host, base, config.username, config.password, config.allowInsecure, otpCode = otpCode).deviceId
            ?: throw java.io.IOException("the code was accepted, but this DSM version cannot remember the device, so the account cannot be used here")
    }

    override suspend fun getImageUrls(): List<ImageItem> = withContext(Dispatchers.IO) {
        val prefs = com.androsaver.Prefs.get(context)
        val host = com.androsaver.SourceSetupValidation.host(prefs.getString(Prefs.SYNOLOGY_HOST, null).orEmpty())
                ?: throw java.io.IOException("Invalid configured host; edit source settings")
        val port = prefs.getString(Prefs.SYNOLOGY_PORT, "5000") ?: "5000"
        val useHttps = prefs.getBoolean(Prefs.SYNOLOGY_USE_HTTPS, true)
        val allowInsecure = prefs.getBoolean(Prefs.SYNOLOGY_ALLOW_INSECURE, false)
        val username = prefs.getString(Prefs.SYNOLOGY_USERNAME, null) ?: return@withContext emptyList()
        val password = prefs.getString(Prefs.SYNOLOGY_PASSWORD, null) ?: return@withContext emptyList()
        val folder = folderPath(prefs.getString(Prefs.SYNOLOGY_FOLDER, null))
        if (folder.isEmpty()) throw java.io.IOException("No Synology image folder set; edit source settings")

        TransportPolicy.requireAllowed(useHttps, allowInsecure)
        val scheme = if (useHttps) "https" else "http"
        val baseUrl = "$scheme://$host:$port".toHttpUrlOrNull()
            ?.takeIf { it.encodedPath == "/" && it.query == null }
            ?.toString()?.removeSuffix("/")
            ?: throw java.io.IOException("Invalid Synology host or port")
        val session = loginWithPolicy(host, baseUrl, username, password, allowInsecure,
            deviceId = prefs.getString(Prefs.SYNOLOGY_DEVICE_ID, null))
        val client = session.client
        val sid = session.sid
        // Don't logout here — the SID is embedded in image URLs, and Glide loads images
        // after getImageUrls() returns.  Let the Synology session expire naturally (~30 min).
        listImages(client, session.baseUrl, folder, sid, if (session.insecure) session.baseUrl else null,
            prefs.getBoolean(Prefs.SYNOLOGY_RECURSIVE, false))
    }

    private data class LoginSession(
        val client: okhttp3.OkHttpClient,
        val baseUrl: String,
        val sid: String,
        val insecure: Boolean,
        val deviceId: String? = null
    )

    /** Use the selected endpoint exactly; certificate and protocol failures never weaken it. */
    private suspend fun loginWithPolicy(
        host: String, configuredBase: String,
        username: String, password: String, explicitlyInsecure: Boolean,
        otpCode: String? = null, deviceId: String? = null
    ): LoginSession {
        return TransportPolicy.connect(configuredBase.startsWith("https://"), explicitlyInsecure) { insecure ->
            val client = HttpClients.forHost(context, host, insecure)
            val (sid, did) = login(client, configuredBase, username, password, otpCode, deviceId)
            LoginSession(client, configuredBase, sid, insecure, did)
        }
    }

    /** The session ID and, when a device was registered, DSM's device token. */
    private suspend fun login(
        client: okhttp3.OkHttpClient, baseUrl: String, username: String, password: String,
        otpCode: String?, deviceId: String?
    ): Pair<String, String?> {
        // DSM names the sign-in path and its versions itself (DSM Login Web API guide).
        val info = client.newCall(Request.Builder()
            .url("$baseUrl/webapi/query.cgi?api=SYNO.API.Info&version=1&method=query&query=SYNO.API.Auth").build()
        ).awaitResponse().use { if (it.isSuccessful) it.body?.stringLimited(MAX_RESPONSE_BYTES) else null }
        val (path, version) = authEndpoint(info)
        val url = "$baseUrl/webapi/$path"
        val body = FormBody.Builder().apply {
            loginForm(version, username, password, otpCode, deviceId).forEach { (name, value) -> add(name, value) }
        }.build()

        val response = client.newCall(Request.Builder().url(url).post(body).build()).awaitResponse()
        if (!response.isSuccessful) {
            val code = response.code
            response.close()
            throw ImageSourceHttpException(code)
        }
        val json = response.use { gson.fromJson(it.body?.stringLimited(MAX_RESPONSE_BYTES), JsonObject::class.java) }
        if (json.get("success")?.asBoolean == true) {
            val data = json.getAsJsonObject("data")
            val sid = data?.get("sid")?.asString
                ?: throw java.io.IOException("Invalid API response: missing SID")
            return sid to data?.get("did")?.takeIf { it.isJsonPrimitive }?.asString?.takeIf { it.isNotBlank() }
        } else {
            val code = json.getAsJsonObject("error")?.get("code")?.takeIf { it.isJsonPrimitive }?.asString?.toIntOrNull()
            throw ImageSourceAuthenticationException(loginFailure(code))
        }
    }

    private suspend fun listImages(
        client: okhttp3.OkHttpClient, baseUrl: String, folder: String, sid: String, insecureEndpoint: String?, recursive: Boolean
    ): List<ImageItem> = FolderWalk.collect(folder, recursive) { listFolder(client, baseUrl, it, sid, insecureEndpoint, recursive) }

    /** The photos of one folder and, for Include subfolders, the folders in it. */
    private suspend fun listFolder(
        client: okhttp3.OkHttpClient, baseUrl: String, folder: String, sid: String, insecureEndpoint: String?, withFolders: Boolean
    ): FolderWalk.Listing<String, ImageItem> {
        val encodedFolder = URLEncoder.encode(folder, "UTF-8")
        val fileType = if (withFolders) "all" else "file"
        val folders = mutableListOf<String>()
        val result = mutableListOf<ImageItem>()
        val pageSize = 200
        var offset = 0
        var total = Int.MAX_VALUE
        var scanned = 0
        var pages = 0
        while (result.size < 2000 && offset < total && scanned < MAX_SCANNED_ENTRIES && pages < MAX_PAGES) {
            val url = "$baseUrl/webapi/entry.cgi?api=SYNO.FileStation.List&version=2&method=list" +
                    "&folder_path=$encodedFolder&filetype=$fileType&additional=%5B%22time%22%2C%22size%22%5D&offset=$offset&limit=$pageSize&_sid=$sid"
            val response = client.newCall(Request.Builder().url(url).build()).awaitResponse()
            if (!response.isSuccessful) {
                val code = response.code
                response.close()
                throw ImageSourceHttpException(code)
            }
            val json = response.use { gson.fromJson(it.body?.stringLimited(MAX_RESPONSE_BYTES), JsonObject::class.java) }
            if (json.get("success")?.asBoolean != true) {
                val error = json.get("error")?.toString() ?: "Unknown error"
                // File Station: 407 operation not permitted, 408 no such file or directory.
                val code = (json.get("error") as? JsonObject)?.get("code")?.takeIf { it.isJsonPrimitive }?.asString?.toIntOrNull()
                if (code == 407 || code == 408) throw FolderWalk.Unreadable("List files failed: $error")
                throw java.io.IOException("List files failed: $error")
            }
            val data = json.getAsJsonObject("data")
                ?: throw java.io.IOException("Invalid API response: missing data")
            val files = data.getAsJsonArray("files")
                ?: throw java.io.IOException("Invalid API response: missing files array")
            total = data.get("total")?.asInt ?: (offset + files.size())
            scanned += files.size()
            pages++
            if (files.isEmpty()) break
            val before = result.size
            result += files.mapNotNull { file ->
            val obj = file.asJsonObject
            if (obj.get("isdir")?.takeIf { it.isJsonPrimitive }?.asBoolean == true) {
                // DSM's recycle bin and its thumbnail folders are not the user's photos.
                val folderName = obj.get("name")?.takeIf { it.isJsonPrimitive }?.asString.orEmpty()
                if (folderName != "#recycle" && folderName != "@eaDir") {
                    obj.get("path")?.takeIf { it.isJsonPrimitive }?.asString?.takeIf { it.isNotBlank() }?.let { folders += it }
                }
                return@mapNotNull null
            }
            val name = obj.get("name")?.asString ?: return@mapNotNull null
            if (!DisplayableImages.isDisplayable(null, name)) return@mapNotNull null

            val path = obj.get("path")?.asString ?: return@mapNotNull null
            val encodedPath = URLEncoder.encode(path, "UTF-8")
            val downloadUrl = "$baseUrl/webapi/entry.cgi?api=SYNO.FileStation.Download" +
                    "&version=2&method=download&path=$encodedPath&mode=download&_sid=$sid"

            val additional = obj.getAsJsonObject("additional")
            val modified = additional?.getAsJsonObject("time")?.get("mtime")?.takeUnless { it.isJsonNull }?.asString
            val size = additional?.get("size")?.takeUnless { it.isJsonNull }?.asString
            ImageItem(url = downloadUrl, name = name, stableId = "synology:$path", contentVersion = modified?.let { "$it:${size.orEmpty()}" }, insecureEndpoint = insecureEndpoint, credentialEndpoint = baseUrl)
            }.take(2000 - result.size)
            offset += files.size()
            if (result.size == before && files.size() < pageSize) break
        }
        return FolderWalk.Listing(result, folders)
    }

    companion object {
        /**
         * File Station paths start with a slash and the shared folder; a typed "photo/2024" gets its slash.
         * There is no default: shared folder names differ per NAS, so an unset folder is empty.
         */
        internal fun folderPath(saved: String?): String {
            val folder = saved?.trim().orEmpty().trimEnd('/')
            return when {
                folder.isEmpty() -> ""
                folder.startsWith("/") -> folder
                else -> "/$folder"
            }
        }

        /**
         * Path and version of `SYNO.API.Auth` from DSM's answer to `SYNO.API.Info`:
         * `entry.cgi` and version 6 on current DSM, or the highest version an
         * older DSM offers. Without a usable answer, the `auth.cgi` version 3
         * of the File Station guide.
         */
        internal fun authEndpoint(info: String?): Pair<String, Int> {
            val fallback = "auth.cgi" to 3
            return try {
                val auth = Gson().fromJson(info, JsonObject::class.java)
                    ?.takeIf { it.get("success")?.asBoolean == true }
                    ?.getAsJsonObject("data")?.getAsJsonObject("SYNO.API.Auth") ?: return fallback
                // The path is put into a URL; accept a plain script name only.
                val path = auth.get("path")?.asString?.takeIf { Regex("[A-Za-z0-9_]+\\.cgi").matches(it) } ?: return fallback
                val max = auth.get("maxVersion")?.asInt ?: return fallback
                val min = auth.get("minVersion")?.asInt ?: 1
                if (max < min || max < 1) return fallback
                path to 6.coerceIn(min, max)
            } catch (_: Exception) { fallback }
        }

        /**
         * The sign-in fields (DSM Login Web API guide, SYNO.API.Auth). With a
         * 2-step code, DSM is asked to remember this device and answers with a
         * device token (`did`); that token and the device name then replace the
         * code. Both need version 6; an older DSM gets the code alone.
         */
        internal fun loginForm(version: Int, username: String, password: String,
                               otpCode: String?, deviceId: String?): List<Pair<String, String>> = mutableListOf<Pair<String, String>>().apply {
            add("api" to "SYNO.API.Auth")
            add("version" to version.toString())
            add("method" to "login")
            add("account" to username)
            add("passwd" to password)
            add("session" to "AndroSaver")
            add("format" to "sid")
            val code = otpCode?.trim()?.takeIf { it.isNotEmpty() }
            if (code != null) {
                add("otp_code" to code)
                if (version >= 6) {
                    add("enable_device_token" to "yes")
                    add("device_name" to DEVICE_NAME)
                }
            } else if (!deviceId.isNullOrBlank() && version >= 6) {
                add("device_name" to DEVICE_NAME)
                add("device_id" to deviceId)
            }
        }

        /** The name under which DSM remembers this device for 2-step verification. */
        internal const val DEVICE_NAME = "AndroSaver"

        /** DSM's sign-in error codes, so Test Connection can say what is wrong. */
        internal fun loginFailure(code: Int?): String = "Synology login failed" + when (code) {
            null -> ""
            400 -> ": wrong user name or password"
            401 -> ": the account is disabled"
            402 -> ": the account has no permission"
            403 -> ": the account uses 2-step verification; enter a current code once in Synology setup"
            404 -> ": the 2-step verification code was not accepted"
            406 -> ": DSM requires 2-step verification for this account; set it up in DSM first"
            407 -> ": DSM has blocked this device's address after failed attempts"
            408, 409, 410 -> ": the password has expired or must be changed"
            else -> " (DSM error $code)"
        }

        private const val TAG = "SynologySource"
        private const val MAX_PAGES = 100
        private const val MAX_SCANNED_ENTRIES = 20_000
        private const val MAX_RESPONSE_BYTES = 8L * 1024 * 1024
    }
}
