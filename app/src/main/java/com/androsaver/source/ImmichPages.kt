package com.androsaver.source

import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParseException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

/**
 * Metadata search shared by library and album listing. Immich 3.2 moved the
 * search criteria into a `filter` object and pages by cursor; the former
 * top-level fields and page numbers are deprecated there. A server before 3.2
 * either rejects the new form (HTTP 400) or ignores the object, which shows in
 * an answer without `nextCursor`; it is then asked in the form it knows.
 */
internal object ImmichPages {
    /**
     * [takenAt] is the local date and time the photo was taken, without a zone
     * (`yyyy-MM-ddTHH:mm:ss`), present only when the photo has an EXIF date.
     */
    data class Asset(val id: String, val name: String, val version: String?,
                     val takenAt: String? = null, val place: String? = null)

    /** One request in the 3.2 form ([modern]) or in the form of older servers. */
    fun payload(album: String?, size: Int, modern: Boolean, cursor: String? = null, page: Int = 1): JsonObject = JsonObject().apply {
        val albumId = album?.trim()?.takeIf { it.isNotEmpty() }
        addProperty("size", size)
        addProperty("withExif", true)
        if (modern) {
            add("filter", JsonObject().apply {
                add("type", JsonObject().apply { addProperty("eq", "IMAGE") })
                if (albumId == null) add("visibility", JsonObject().apply { addProperty("eq", "timeline") })
                else add("albumIds", JsonObject().apply { add("any", JsonArray().apply { add(albumId) }) })
            })
            if (cursor != null) addProperty("cursor", cursor)
        } else {
            addProperty("type", "IMAGE")
            addProperty("withDeleted", false)
            if (albumId == null) addProperty("visibility", "timeline")
            else add("albumIds", JsonArray().apply { add(albumId) })
            addProperty("page", page)
        }
    }

    /** The first page and whether the server understood the 3.2 form. */
    private suspend fun firstPage(album: String?, size: Int, fetch: suspend (JsonObject) -> JsonObject): Pair<JsonObject, Boolean> {
        val answer = try { fetch(payload(album, size, modern = true)) } catch (e: ImageSourceHttpException) {
            if (e.code != 400) throw e
            null
        }
        if (answer != null) {
            val assets = answer.getAsJsonObject("assets") ?: throw JsonParseException("Missing Immich assets result")
            if (assets.has("nextCursor")) return assets to true
        }
        val legacy = fetch(payload(album, size, modern = false))
        return (legacy.getAsJsonObject("assets") ?: throw JsonParseException("Missing Immich assets result")) to false
    }

    /** One-image search with the listing's filters, for the connection test. */
    suspend fun hasImage(album: String?, fetch: suspend (JsonObject) -> JsonObject): Boolean {
        val items = firstPage(album, 1, fetch).first.getAsJsonArray("items")
            ?: throw JsonParseException("Missing Immich asset items")
        return items.any { it.isJsonObject && it.asJsonObject.get("type")?.asString == "IMAGE" }
    }

    /** Capture date and place as Immich read them from the photo; null without EXIF data. */
    internal fun details(asset: JsonObject): Pair<String?, String?> {
        val exif = asset.get("exifInfo")?.takeIf { it.isJsonObject }?.asJsonObject ?: return null to null
        fun text(source: JsonObject, key: String) =
            source.get(key)?.takeIf { it.isJsonPrimitive }?.asString?.trim()?.takeIf { it.isNotEmpty() }
        // localDateTime is the wall-clock time at the place of capture; without an
        // EXIF date Immich fills it from the file date, which is not shown.
        val takenAt = if (text(exif, "dateTimeOriginal") != null) {
            text(asset, "localDateTime")?.take(19)?.takeIf { Regex("\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}").matches(it) }
        } else null
        val place = listOfNotNull(text(exif, "city"), text(exif, "country")).joinToString(", ").takeIf { it.isNotEmpty() }
        return takenAt to place
    }

    suspend fun list(album: String?, fetch: suspend (JsonObject) -> JsonObject): List<Asset> {
        val images = linkedMapOf<String, Asset>()
        val seenTokens = mutableSetOf<String>()
        var page = 1
        var scanned = 0
        var (assets, modern) = firstPage(album, 500, fetch)
        repeat(40) {
            currentCoroutineContext().ensureActive()
            val items = assets.getAsJsonArray("items") ?: throw JsonParseException("Missing Immich asset items")
            if (items.size() == 0) return images.values.toList()
            val before = images.size
            for (element in items) {
                currentCoroutineContext().ensureActive()
                if (++scanned > 20_000) return images.values.toList()
                val asset = element.asJsonObject
                if (asset.get("type")?.asString != "IMAGE" || asset.get("isTrashed")?.asBoolean == true) continue
                val id = asset.get("id")?.asString?.takeIf { it.isNotBlank() }
                    ?: throw JsonParseException("Missing Immich asset ID")
                val (takenAt, place) = details(asset)
                images[id] = Asset(id, asset.get("originalFileName")?.asString ?: id,
                    asset.get("updatedAt")?.takeUnless { it.isJsonNull }?.asString, takenAt, place)
                if (images.size == 2000) return images.values.toList()
            }
            val nextCursor = assets.get("nextCursor")?.takeUnless { it.isJsonNull }?.asString?.takeIf { it.isNotBlank() }
            val nextPage = assets.get("nextPage")?.takeUnless { it.isJsonNull }?.asString?.toIntOrNull()
            val token = when {
                modern && nextCursor != null -> "cursor:$nextCursor"
                !modern && nextPage != null && nextPage > page -> "page:$nextPage"
                else -> return images.values.toList()
            }
            if (!seenTokens.add(token) || (images.size == before && items.all { e -> e.asJsonObject.get("type")?.asString == "IMAGE" })) {
                return images.values.toList()
            }
            if (!modern && nextPage != null) page = nextPage
            val next = fetch(payload(album, 500, modern, cursor = nextCursor, page = page))
            assets = next.getAsJsonObject("assets") ?: throw JsonParseException("Missing Immich assets result")
        }
        return images.values.toList()
    }
}
