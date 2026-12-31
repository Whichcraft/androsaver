package com.androsaver.source

import android.content.Context
import android.content.ContextWrapper
import android.database.DatabaseErrorHandler
import android.database.sqlite.SQLiteDatabase
import androidx.preference.PreferenceManager
import androidx.test.core.app.ApplicationProvider
import com.androsaver.Prefs
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class OneDriveIndexTest {
    companion object {
        private const val TEST_PREFIX = "onedrive_index_test_"
    }

    private class IsolatedContext(base: Context) : ContextWrapper(base) {
        override fun getApplicationContext(): Context = this
        override fun getDatabasePath(name: String) = super.getDatabasePath(TEST_PREFIX + name)
        override fun deleteDatabase(name: String) = super.deleteDatabase(TEST_PREFIX + name)
        override fun getSharedPreferences(name: String, mode: Int) =
            super.getSharedPreferences(TEST_PREFIX + name, mode)
        override fun openOrCreateDatabase(name: String, mode: Int, factory: SQLiteDatabase.CursorFactory?) =
            super.openOrCreateDatabase(TEST_PREFIX + name, mode, factory)
        override fun openOrCreateDatabase(
            name: String, mode: Int, factory: SQLiteDatabase.CursorFactory?, errorHandler: DatabaseErrorHandler?
        ) = super.openOrCreateDatabase(TEST_PREFIX + name, mode, factory, errorHandler)
    }

    private lateinit var context: Context
    private lateinit var index: OneDriveIndex

    @Before
    fun setUp() {
        val base = ApplicationProvider.getApplicationContext<Context>()
        context = IsolatedContext(base)
        // Prefs keeps one instance per process; an earlier test's would use the real files.
        com.androsaver.SecurePreferences.resetForTest()
        val probe = "onedrive_index_test_isolation_probe"
        Prefs.get(context).edit().putBoolean(probe, true).commit()
        val realPrefs = PreferenceManager.getDefaultSharedPreferences(base)
        val leaked = realPrefs.contains(probe)
        Prefs.get(context).edit().remove(probe).commit()
        if (leaked) realPrefs.edit().remove(probe).commit()
        assertFalse("OneDrive tests must use isolated preferences", leaked)
        Prefs.get(context).edit().remove(Prefs.ONEDRIVE_AUTH_GENERATION).commit()
        context.deleteDatabase("onedrive-index.db")
        index = OneDriveIndex(context)
        index.reset("drive", "start")
    }

    @After
    fun tearDown() {
        try {
            if (::index.isInitialized) index.close()
            context.deleteDatabase("onedrive-index.db")
            Prefs.get(context).edit()
                .remove(Prefs.ONEDRIVE_REFRESH_TOKEN)
                .remove(Prefs.ONEDRIVE_CLIENT_ID)
                .remove(Prefs.ONEDRIVE_ACCESS_TOKEN)
                .remove(Prefs.ONEDRIVE_FOLDER)
                .remove(Prefs.ONEDRIVE_RECURSIVE)
                .remove(Prefs.ONEDRIVE_AUTH_GENERATION)
                .commit()
        } finally {
            // Later tests must get the app's own preferences again.
            com.androsaver.SecurePreferences.resetForTest()
        }
    }

    @Test
    fun pagesPersistAndFoldersCanMoveOrBeDeleted() {
        index.applyPage(page("next", folder("root"), folder("photos", "root"), folder("nested", "photos")))
        index.close()
        index = OneDriveIndex(context)
        assertEquals("next", index.state("next"))

        index.applyPage(page(null, image("a", "photos"), image("b", "nested"), image("c", "root")))
        assertEquals("delta", index.state("delta"))
        assertEquals(setOf("a", "b"), index.selectImages("photos", true).map { it.first }.toSet())

        index.applyPage(page(null, folder("nested", "root")))
        assertEquals(setOf("a"), index.selectImages("photos", true).map { it.first }.toSet())
        index.applyPage(page(null, folder("nested", "photos")))
        assertEquals(setOf("a", "b"), index.selectImages("photos", true).map { it.first }.toSet())

        val deleted = JsonObject().apply {
            addProperty("id", "nested")
            add("deleted", JsonObject())
        }
        index.applyPage(page(null, deleted))
        assertEquals(setOf("a"), index.selectImages("photos", true).map { it.first }.toSet())
    }

    @Test
    fun subfolderSelectionCanBeChangedWithoutReindexing() {
        index.applyPage(page(null, folder("root"), folder("nested", "root"),
            folder("deep", "nested"), image("a", "root"), image("b", "nested"), image("c", "deep")))

        assertEquals(setOf("a", "b", "c"), index.selectImages("root", true).map { it.first }.toSet())
        assertEquals(setOf("a"), index.selectImages("root", false).map { it.first }.toSet())
        assertEquals(setOf("a", "b", "c"), index.selectImages("root", true).map { it.first }.toSet())
        assertEquals(setOf("b"), index.selectImages("nested", false).map { it.first }.toSet())
        assertEquals("delta", index.state("delta"))
    }

    @Test
    fun allIndexedPhotosAreAvailableBeyondTheOldPoolLimit() {
        val items = mutableListOf(folder("root"))
        repeat(650) { items.add(image("image-$it", "root")) }
        index.applyPage(page(null, *items.toTypedArray()))

        val selected = index.selectImages("root", true).map { it.first }.toSet()
        assertEquals((0 until 650).map { "image-$it" }.toSet(), selected)
        assertEquals(selected, index.cachedImages("", true, 0)!!.second.map { it.first }.toSet())
    }

    @Test
    fun cachedCountMatchesSelectedFolderAndAuthorization() {
        index.applyPage(page(null, folder("root"), folder("nested", "root"),
            image("a", "root"), image("b", "nested")))
        assertNull(index.cachedImageCount("", true, 0))
        index.selectImages("root", true)
        assertEquals(IndexedPhotoCount(2, false), index.cachedImageCount("", true, 0))
        assertEquals(IndexedPhotoCount(1, false), index.cachedImageCount("", false, 0))
        assertNull(index.cachedImageCount("Other", true, 0))
        assertNull(index.cachedImageCount("", true, 1))

        val deleted = JsonObject().apply {
            addProperty("id", "b")
            add("deleted", JsonObject())
        }
        index.applyPage(page(null, deleted))
        assertEquals(IndexedPhotoCount(1, false), index.cachedImageCount("", true, 0))
    }

    @Test
    fun refreshTracksNewPhotosRatherThanOnlyCountChanges() {
        index.applyPage(page(null, folder("root"), folder("nested", "root"),
            image("a", "root"), image("b", "nested")))
        index.selectImages("root", true)
        var previous = index.beginRefresh("root", true)
        index.applyPage(page(null, image("a", "root")))
        index.finishRefresh("root", true, previous)
        assertEquals(IndexedPhotoCount(2, true), index.cachedImageCount("", true, 0))
        assertEquals(IndexedPhotoCount(1, false), index.cachedImageCount("", false, 0))
        index.close()
        index = OneDriveIndex(context)
        assertEquals(IndexedPhotoCount(2, true), index.cachedImageCount("", true, 0))

        previous = index.beginRefresh("root", true)
        assertEquals(IndexedPhotoCount(2, false), index.cachedImageCount("", true, 0))
        val deleted = JsonObject().apply {
            addProperty("id", "a")
            add("deleted", JsonObject())
        }
        index.applyPage(page(null, deleted, image("c", "root")))
        index.finishRefresh("root", true, previous)
        assertEquals(IndexedPhotoCount(2, false), index.cachedImageCount("", true, 0))

        previous = index.beginRefresh("root", true)
        index.applyPage(page(null, deleted))
        index.finishRefresh("root", true, previous)
        assertEquals(IndexedPhotoCount(2, true), index.cachedImageCount("", true, 0))
        previous = index.beginRefresh("root", true)
        val deletedC = JsonObject().apply {
            addProperty("id", "c")
            add("deleted", JsonObject())
        }
        index.applyPage(page(null, deletedC))
        index.finishRefresh("root", true, previous)
        assertEquals(IndexedPhotoCount(1, true), index.cachedImageCount("", true, 0))
    }

    @Test
    fun upgradesOldPoolWithoutLosingIndexedPhotos() {
        index.close()
        context.deleteDatabase("onedrive-index.db")
        context.openOrCreateDatabase("onedrive-index.db", Context.MODE_PRIVATE, null).use { db ->
            db.execSQL("CREATE TABLE state (key TEXT PRIMARY KEY, value TEXT NOT NULL)")
            db.execSQL(
                "CREATE TABLE items (id TEXT PRIMARY KEY, parent_id TEXT, name TEXT, " +
                    "is_folder INTEGER NOT NULL, is_image INTEGER NOT NULL, deleted INTEGER NOT NULL)"
            )
            db.execSQL("CREATE INDEX items_parent ON items(parent_id)")
            db.execSQL("CREATE TABLE pool (id TEXT PRIMARY KEY)")
            db.execSQL("INSERT INTO state VALUES ('drive', 'drive'), ('folder', 'root'), ('folder_path', '')")
            db.execSQL("INSERT INTO items VALUES ('root', NULL, 'root', 1, 0, 0), ('photo', 'root', 'photo', 0, 1, 0), " +
                "('scan', 'root', 'DSC_5927.TIF', 0, 1, 0)")
            db.execSQL("INSERT INTO pool VALUES ('photo')")
            db.version = 1
        }
        index = OneDriveIndex(context)
        assertEquals(listOf("photo"), index.cachedImages("", true, 0)!!.second.map { it.first })
        index.readableDatabase.rawQuery("SELECT name FROM sqlite_master WHERE type = 'table' AND name = 'pool'", null).use {
            assertEquals(0, it.count)
        }
    }

    @Test
    fun foreignVersionThreeLayoutIsRebuiltOnOpen() {
        index.close()
        context.deleteDatabase("onedrive-index.db")
        context.openOrCreateDatabase("onedrive-index.db", Context.MODE_PRIVATE, null).use { db ->
            db.execSQL("CREATE TABLE state (key TEXT PRIMARY KEY, value TEXT NOT NULL)")
            db.execSQL(
                "CREATE TABLE items (id TEXT PRIMARY KEY, parent_id TEXT, name TEXT, " +
                    "is_folder INTEGER NOT NULL, is_image INTEGER NOT NULL, deleted INTEGER NOT NULL, " +
                    "viewed INTEGER NOT NULL DEFAULT 0)"
            )
            db.execSQL("CREATE INDEX items_parent ON items(parent_id)")
            db.execSQL("INSERT INTO state VALUES ('drive', 'drive'), ('folder', 'root'), ('folder_path', '')")
            db.version = 3
        }
        index = OneDriveIndex(context)
        assertNull(index.state("next"))
        index.applyPage(page("next", folder("root")))
        assertEquals("next", index.state("next"))
    }

    @Test
    fun malformedPageDoesNotAdvanceTheCursorOrPartiallyApply() {
        val badItem = JsonObject().apply { add("folder", JsonObject()) }
        try {
            index.applyPage(page("next", folder("root"), badItem))
            throw AssertionError("Expected malformed delta item to fail")
        } catch (_: IllegalArgumentException) {
            assertEquals("start", index.state("next"))
            assertTrue(index.selectImages("root", true).isEmpty())
        }
    }

    @Test
    fun sourceResumesPagesAndRebuildsAfterExpiredDelta() = runBlocking {
        index.reset("different-drive", "start")
        Prefs.get(context).edit()
            .putString(Prefs.ONEDRIVE_REFRESH_TOKEN, "test-refresh")
            .putString(Prefs.ONEDRIVE_CLIENT_ID, "test-client")
            .commit()
        val requests = mutableListOf<String>()
        var expireDelta = false
        val graph = "https://graph.microsoft.com/v1.0"
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            val request = chain.request()
            val url = request.url.toString()
            requests.add(url)
            var status = 200
            var location: String? = null
            val body = when {
                request.url.host == "login.microsoftonline.com" -> """{"access_token":"test-access"}"""
                request.url.encodedPath == "/v1.0/me/drive" -> """{"id":"drive"}"""
                request.url.encodedPath == "/v1.0/me/drive/root" -> """{"id":"root","folder":{}}"""
                request.url.encodedPath == "/v1.0/me/drive/root/delta" -> {
                    if (request.url.queryParameter("restart") != null) {
                        page(null, folder("root"), image("new", "root")).toString()
                    } else {
                        page(
                            "$graph/me/drive/page1", folder("root"), image("old", "root"),
                            folder("nested", "root"), image("nested-image", "nested")
                        ).toString()
                    }
                }
                request.url.encodedPath.startsWith("/v1.0/me/drive/page") -> {
                    val number = request.url.encodedPath.substringAfterLast("page").toInt()
                    page(if (number < 4) "$graph/me/drive/page${number + 1}" else null).toString()
                }
                request.url.encodedPath == "/v1.0/me/drive/delta" && expireDelta -> {
                    status = 410
                    location = "$graph/me/drive/root/delta?restart=1"
                    "{}"
                }
                request.url.encodedPath == "/v1.0/me/drive/delta" -> page(null).toString()
                else -> throw AssertionError("Unexpected request: $url")
            }
            Response.Builder().request(request).protocol(Protocol.HTTP_1_1)
                .code(status).message("test")
                .apply { location?.let { header("Location", it) } }
                .body(body.toResponseBody("application/json".toMediaType()))
                .build()
        }.build()
        val source = OneDriveSource(context, client)
        assertEquals(setOf("old", "nested-image"), source.refreshIndex().map { it.name }.toSet())
        assertEquals(4, requests.count { it.contains("/delta?") || it.contains("/page") })
        assertEquals(IndexedPhotoCount(2, false), source.getCachedImageCount())
        assertEquals("$graph/me/drive/page4", index.state("next"))
        Prefs.get(context).edit().putBoolean(Prefs.ONEDRIVE_RECURSIVE, false).commit()
        assertEquals(IndexedPhotoCount(1, false), source.getCachedImageCount())
        assertEquals(listOf("old"), source.getImageUrls().map { it.name })
        assertEquals(IndexedPhotoCount(1, true), source.getCachedImageCount())
        assertEquals("delta", index.state("delta"))

        index.applyPage(JsonObject().apply {
            add("value", JsonArray())
            addProperty("@odata.deltaLink", "$graph/me/drive/delta")
        })
        expireDelta = true
        val updated = source.getImageUrls()
        assertEquals(listOf("new"), updated.map { it.name })
        assertEquals(IndexedPhotoCount(1, false), source.getCachedImageCount())
        assertTrue(updated.single().url.endsWith("/drives/drive/items/new/content"))
        assertEquals("$graph/drives/drive/items/new/createLink", updated.single().openUrl)
        assertEquals("$graph/drives/drive/items/new", updated.single().downloadUrlEndpoint)
        assertEquals("Bearer test-access", updated.single().headers["Authorization"])
        assertTrue(requests.any { it.contains("restart=1") })
    }

    @Test
    fun manualRefreshReportsMissingAuthorization() = runBlocking {
        Prefs.get(context).edit().remove(Prefs.ONEDRIVE_REFRESH_TOKEN).commit()
        val source = OneDriveSource(context)
        assertNull(source.getCachedImageCount())
        try {
            source.refreshIndex()
            throw AssertionError("Expected missing authorization to fail")
        } catch (_: java.io.IOException) {
            assertEquals("start", index.state("next"))
        }
    }

    @Test
    fun sourceRebuildsIndexWhenFolderPathChanges() = runBlocking {
        index.reset("different-drive", "start")
        Prefs.get(context).edit()
            .putString(Prefs.ONEDRIVE_REFRESH_TOKEN, "test-refresh")
            .putString(Prefs.ONEDRIVE_CLIENT_ID, "test-client")
            .commit()
        val graph = "https://graph.microsoft.com/v1.0"
        var indexStarts = 0
        var requestCount = 0
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            requestCount++
            val request = chain.request()
            val body = when {
                request.url.host == "login.microsoftonline.com" -> """{"access_token":"test-access"}"""
                request.url.encodedPath == "/v1.0/me/drive" -> """{"id":"drive"}"""
                request.url.encodedPath == "/v1.0/me/drive/root" -> """{"id":"root","folder":{}}"""
                request.url.encodedPath == "/v1.0/me/drive/root:/Other:" -> """{"id":"other","folder":{}}"""
                request.url.encodedPath == "/v1.0/me/drive/root/delta" -> {
                    indexStarts++
                    val photo = if (indexStarts == 1) "old" else "new"
                    page(null, folder("root"), folder("other", "root"), image(photo, "other")).apply {
                        addProperty("@odata.deltaLink", "$graph/me/drive/delta")
                    }.toString()
                }
                request.url.encodedPath == "/v1.0/me/drive/delta" -> page(null).apply {
                    addProperty("@odata.deltaLink", "$graph/me/drive/delta")
                }.toString()
                else -> throw AssertionError("Unexpected request: ${request.url}")
            }
            Response.Builder().request(request).protocol(Protocol.HTTP_1_1)
                .code(200).message("test")
                .body(body.toResponseBody("application/json".toMediaType()))
                .build()
        }.build()
        val source = OneDriveSource(context, client)
        assertEquals(listOf("old"), source.getImageUrls().map { it.name })
        val afterRefresh = requestCount
        assertEquals(listOf("old"), source.getCachedImageUrls().map { it.name })
        assertEquals(afterRefresh, requestCount)
        Prefs.get(context).edit().putBoolean(Prefs.ONEDRIVE_RECURSIVE, false).commit()
        assertTrue(source.getCachedImageUrls().isEmpty())
        Prefs.get(context).edit().putBoolean(Prefs.ONEDRIVE_RECURSIVE, true)
            .putLong(Prefs.ONEDRIVE_AUTH_GENERATION, 1L).commit()
        assertTrue(source.getCachedImageUrls().isEmpty())
        Prefs.get(context).edit().putLong(Prefs.ONEDRIVE_AUTH_GENERATION, 0L).commit()
        Prefs.get(context).edit().putString(Prefs.ONEDRIVE_FOLDER, "/").commit()
        assertEquals(listOf("old"), source.getImageUrls().map { it.name })
        assertEquals(1, indexStarts)

        Prefs.get(context).edit().putString(Prefs.ONEDRIVE_FOLDER, "/Other/").commit()
        assertTrue(source.getCachedImageUrls().isEmpty())
        assertEquals(listOf("new"), source.getImageUrls().map { it.name })
        assertEquals(2, indexStarts)
        assertEquals("Other", index.state("folder_path"))
        assertEquals(listOf("new"), index.selectImages("root", true).map { it.first })
    }

    private fun page(next: String?, vararg items: JsonObject) = JsonObject().apply {
        add("value", JsonArray().apply { items.forEach { add(it) } })
        if (next != null) addProperty("@odata.nextLink", next)
        else addProperty("@odata.deltaLink", "delta")
    }

    private fun folder(id: String, parent: String? = null) = item(id, parent).apply {
        add("folder", JsonObject())
    }

    private fun image(id: String, parent: String) = item(id, parent).apply {
        add("file", JsonObject().apply { addProperty("mimeType", "image/jpeg") })
    }

    private fun item(id: String, parent: String?) = JsonObject().apply {
        addProperty("id", id)
        addProperty("name", id)
        if (parent != null) {
            add("parentReference", JsonObject().apply { addProperty("id", parent) })
        }
    }
}
