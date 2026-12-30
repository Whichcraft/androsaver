package com.androsaver.source

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.google.gson.JsonObject

internal data class IndexedPhotoCount(val count: Int, val noNewPhotos: Boolean)

internal class OneDriveIndex(context: Context) :
    SQLiteOpenHelper(context.applicationContext, "onedrive-index.db", null, 2) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE state (key TEXT PRIMARY KEY, value TEXT NOT NULL)")
        db.execSQL(
            "CREATE TABLE items (id TEXT PRIMARY KEY, parent_id TEXT, name TEXT, " +
                "is_folder INTEGER NOT NULL, is_image INTEGER NOT NULL, deleted INTEGER NOT NULL, " +
                "version TEXT)"
        )
        db.execSQL("CREATE INDEX items_parent ON items(parent_id)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion != 1 || newVersion != 2) {
            error("Unsupported OneDrive index upgrade from $oldVersion to $newVersion")
        }
        db.execSQL("DROP TABLE IF EXISTS pool")
        db.execSQL("ALTER TABLE items ADD COLUMN version TEXT")
    }

    /**
     * Runs [block] and closes the index. SQLiteOpenHelper is AutoCloseable only
     * from API 29, so the standard `use` must not be applied to it on minSdk 21;
     * this member takes precedence over that extension.
     */
    inline fun <T> use(block: (OneDriveIndex) -> T): T = try { block(this) } finally { close() }

    fun state(key: String): String? =
        readableDatabase.rawQuery("SELECT value FROM state WHERE key = ?", arrayOf(key)).use {
            if (it.moveToFirst()) it.getString(0) else null
        }

    fun contentVersion(id: String): String? =
        readableDatabase.rawQuery("SELECT version FROM items WHERE id = ?", arrayOf(id)).use {
            if (it.moveToFirst()) it.getString(0) else null
        }

    private fun setState(db: SQLiteDatabase, key: String, value: String) {
        val values = ContentValues().apply {
            put("key", key)
            put("value", value)
        }
        db.replaceOrThrow("state", null, values)
    }

    fun reset(driveId: String, startUrl: String, folderPath: String = "", authGeneration: Long = 0L) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete("items", null, null)
            db.delete("state", null, null)
            setState(db, "drive", driveId)
            setState(db, "folder_path", folderPath)
            setState(db, "auth_generation", authGeneration.toString())
            setState(db, "next", startUrl)
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun cachedImages(folderPath: String, recursive: Boolean, authGeneration: Long): Pair<String, List<Pair<String, String>>>? {
        val db = writableDatabase
        db.beginTransactionNonExclusive()
        try {
            if (state("folder_path") != folderPath ||
                (state("auth_generation") ?: "0") != authGeneration.toString()) return null
            val drive = state("drive") ?: return null
            val folder = state("folder") ?: return null
            val result = imagesInFolder(db, folder, recursive)
            db.setTransactionSuccessful()
            return drive to result
        } finally {
            db.endTransaction()
        }
    }

    fun cachedImageCount(folderPath: String, recursive: Boolean, authGeneration: Long): IndexedPhotoCount? {
        val db = writableDatabase
        db.beginTransactionNonExclusive()
        try {
            if (state("folder_path") != folderPath ||
                (state("auth_generation") ?: "0") != authGeneration.toString()) return null
            val folder = state("folder") ?: return null
            val count = db.rawQuery(
                "${folderTree(recursive)} SELECT COUNT(*) FROM items " +
                    "JOIN tree ON items.parent_id = tree.id WHERE items.is_image = 1 AND items.deleted = 0",
                arrayOf(folder)
            ).use { cursor ->
                check(cursor.moveToFirst()) { "OneDrive image count query returned no result" }
                cursor.getInt(0)
            }
            val noNewPhotos = state("refresh_no_new_photos") == "1" &&
                state("refresh_folder") == folder &&
                state("refresh_recursive") == recursive.toString()
            db.setTransactionSuccessful()
            return IndexedPhotoCount(count, noNewPhotos)
        } finally {
            db.endTransaction()
        }
    }

    fun beginRefresh(folderId: String, recursive: Boolean): Set<String> {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete("state", "key = ?", arrayOf("refresh_no_new_photos"))
            val ids = mutableSetOf<String>()
            db.rawQuery(
                "${folderTree(recursive)} SELECT items.id FROM items " +
                    "JOIN tree ON items.parent_id = tree.id WHERE items.is_image = 1 AND items.deleted = 0",
                arrayOf(folderId)
            ).use { cursor ->
                while (cursor.moveToNext()) ids.add(cursor.getString(0))
            }
            db.setTransactionSuccessful()
            return ids
        } finally {
            db.endTransaction()
        }
    }

    fun finishRefresh(folderId: String, recursive: Boolean, previousIds: Set<String>): List<Pair<String, String>> {
        val db = writableDatabase
        db.beginTransaction()
        try {
            val result = imagesInFolder(db, folderId, recursive)
            setState(db, "folder", folderId)
            setState(db, "refresh_folder", folderId)
            setState(db, "refresh_recursive", recursive.toString())
            setState(db, "refresh_no_new_photos", if (result.all { it.first in previousIds }) "1" else "0")
            db.setTransactionSuccessful()
            return result
        } finally {
            db.endTransaction()
        }
    }

    fun applyPage(page: JsonObject) {
        val next = page.get("@odata.nextLink")?.asString
        val delta = page.get("@odata.deltaLink")?.asString
        require((next == null) != (delta == null)) { "OneDrive delta page has no unique continuation" }
        val changes = requireNotNull(page.getAsJsonArray("value")) { "OneDrive delta page has no items" }
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete("state", "key = ?", arrayOf("refresh_no_new_photos"))
            for (element in changes) {
                val item = element.asJsonObject
                val id = requireNotNull(item.get("id")?.asString) { "OneDrive item has no ID" }
                if (item.has("deleted") && !item.get("deleted").isJsonNull) {
                    db.execSQL("UPDATE items SET deleted = 1 WHERE id = ?", arrayOf(id))
                    continue
                }
                val isFolder = item.has("folder") && !item.get("folder").isJsonNull
                val file = item.getAsJsonObject("file")
                val isImage = file?.get("mimeType")?.asString?.startsWith("image/") == true
                if (!isFolder && !isImage) {
                    db.delete("items", "id = ?", arrayOf(id))
                    continue
                }
                val values = ContentValues().apply {
                    put("id", id)
                    put("parent_id", item.getAsJsonObject("parentReference")?.get("id")?.asString)
                    put("name", item.get("name")?.asString)
                    put("is_folder", if (isFolder) 1 else 0)
                    put("is_image", if (isImage) 1 else 0)
                    put("deleted", 0)
                    put("version", item.get("eTag")?.asString ?: item.get("lastModifiedDateTime")?.asString)
                }
                db.replaceOrThrow("items", null, values)
            }
            if (next != null) {
                setState(db, "next", next)
            } else {
                db.delete("state", "key = ?", arrayOf("next"))
                setState(db, "delta", requireNotNull(delta))
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun selectImages(folderId: String, recursive: Boolean): List<Pair<String, String>> {
        val db = writableDatabase
        db.beginTransaction()
        try {
            if (state("folder") != folderId) {
                setState(db, "folder", folderId)
            }
            val result = imagesInFolder(db, folderId, recursive)
            db.setTransactionSuccessful()
            return result
        } finally {
            db.endTransaction()
        }
    }

    private fun imagesInFolder(db: SQLiteDatabase, folderId: String, recursive: Boolean): List<Pair<String, String>> {
        val result = mutableListOf<Pair<String, String>>()
        db.rawQuery(
            "${folderTree(recursive)} SELECT items.id, items.name FROM items " +
                "JOIN tree ON items.parent_id = tree.id WHERE items.is_image = 1 AND items.deleted = 0",
            arrayOf(folderId)
        ).use { cursor ->
            while (cursor.moveToNext()) result.add(cursor.getString(0) to (cursor.getString(1) ?: ""))
        }
        return result
    }

    private fun folderTree(recursive: Boolean): String {
        val descendants = if (recursive) """
            UNION
            SELECT items.id FROM items JOIN tree ON items.parent_id = tree.id
            WHERE items.is_folder = 1 AND items.deleted = 0
        """.trimIndent() else ""
        return """
            WITH RECURSIVE tree(id) AS (
                SELECT id FROM items WHERE id = ? AND is_folder = 1 AND deleted = 0
                $descendants
            )
        """.trimIndent()
    }

}
