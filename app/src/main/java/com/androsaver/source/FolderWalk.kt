package com.androsaver.source

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Reads a folder and, for Include subfolders, the folders below it, level by
 * level. Bounded in photos, in folders and in time, and a folder is read once
 * even when a server names it twice. A refresh is cancelled after a minute
 * and would then deliver nothing, so the walk ends earlier and returns the
 * photos found so far. A subfolder still being read when the time is up is
 * left out; only the folder itself is always read to its end. A subfolder
 * the server refuses or has removed is left out as well, while the same
 * answer for the folder itself fails the listing.
 */
internal object FolderWalk {
    data class Listing<F, I>(val items: List<I>, val folders: List<F> = emptyList())

    /** A folder the server will not list or no longer has. Below the first folder it is left out. */
    class Unreadable(message: String) : java.io.IOException(message)

    const val MAX_FOLDERS = 200
    const val BUDGET_MS = 40_000L

    suspend fun <F, I> collect(
        root: F, recursive: Boolean, maxItems: Int = 2000, maxFolders: Int = MAX_FOLDERS,
        key: (F) -> Any? = { it }, budgetMs: Long = BUDGET_MS, now: () -> Long = { System.nanoTime() / 1_000_000 },
        list: suspend (F) -> Listing<F, I>
    ): List<I> {
        val started = now()
        val items = mutableListOf<I>()
        val seen = hashSetOf(key(root))
        val queue = ArrayDeque<F>()
        queue.add(root)
        var visited = 0
        while (queue.isNotEmpty() && items.size < maxItems && visited < maxFolders && (visited == 0 || now() - started < budgetMs)) {
            currentCoroutineContext().ensureActive()
            val folder = queue.removeFirst()
            val listing = if (visited == 0) list(folder) else {
                val remaining = (budgetMs - (now() - started)).coerceAtLeast(1L)
                try {
                    withTimeoutOrNull(remaining) { list(folder) } ?: break
                } catch (e: Unreadable) {
                    visited++
                    continue
                } catch (e: ImageSourceHttpException) {
                    // Gone since its parent was read. Other answers may be passing
                    // trouble, where the last complete list is the better one to keep.
                    if (e.code != 404) throw e
                    visited++
                    continue
                }
            }
            visited++
            items += listing.items.take(maxItems - items.size)
            if (recursive) for (folder in listing.folders) if (seen.add(key(folder))) queue.add(folder)
        }
        return items
    }
}
