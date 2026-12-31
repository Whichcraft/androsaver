package com.androsaver

import com.androsaver.source.FolderWalk
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class FolderWalkTest {
    private val tree = mapOf(
        "/" to FolderWalk.Listing(listOf("a.jpg"), listOf("/x", "/y")),
        "/x" to FolderWalk.Listing(listOf("b.jpg"), listOf("/x/deep", "/")),
        "/y" to FolderWalk.Listing(listOf("c.jpg"), listOf("/x")),
        "/x/deep" to FolderWalk.Listing(listOf("d.jpg", "e.jpg"), emptyList<String>())
    )

    @Test
    fun withoutSubfoldersOnlyTheFolderItselfIsRead() = runBlocking {
        val read = mutableListOf<String>()
        assertEquals(listOf("a.jpg"), FolderWalk.collect("/", recursive = false) { read += it; tree.getValue(it) })
        assertEquals(listOf("/"), read)
    }

    @Test
    fun subfoldersAreReadLevelByLevelAndEachFolderOnce() = runBlocking {
        val read = mutableListOf<String>()
        val photos = FolderWalk.collect("/", recursive = true) { read += it; tree.getValue(it) }
        assertEquals(listOf("a.jpg", "b.jpg", "c.jpg", "d.jpg", "e.jpg"), photos)
        assertEquals(listOf("/", "/x", "/y", "/x/deep"), read)
    }

    @Test
    fun photosAndFoldersAreBounded() = runBlocking {
        assertEquals(listOf("a.jpg", "b.jpg"),
            FolderWalk.collect("/", recursive = true, maxFolders = 2) { tree.getValue(it) })
        val read = mutableListOf<String>()
        assertEquals(listOf("a.jpg", "b.jpg", "c.jpg", "d.jpg"),
            FolderWalk.collect("/", recursive = true, maxItems = 4) { read += it; tree.getValue(it) })
        // An endless tree ends at the folder limit.
        var folders = 0
        FolderWalk.collect(0, recursive = true) { folders++; FolderWalk.Listing(emptyList<String>(), listOf(it + 1)) }
        assertEquals(FolderWalk.MAX_FOLDERS, folders)
    }

    @Test
    fun aSlowServerEndsTheWalkWithThePhotosFoundSoFar() = runBlocking {
        var clock = 0L
        val photos = FolderWalk.collect("/", recursive = true, budgetMs = 25, now = { clock }) { clock += 10; tree.getValue(it) }
        // Three folders fit into the time; the first one is always read.
        assertEquals(listOf("a.jpg", "b.jpg", "c.jpg"), photos)
        assertEquals(listOf("a.jpg"), FolderWalk.collect("/", recursive = true, budgetMs = 0, now = { 0L }) { tree.getValue(it) })
    }

    @Test
    fun aSubfolderThatDoesNotAnswerInTimeIsLeftOut() = runBlocking {
        val photos = FolderWalk.collect("/", recursive = true, budgetMs = 200) {
            if (it == "/x") kotlinx.coroutines.delay(60_000)
            tree.getValue(it)
        }
        assertEquals(listOf("a.jpg"), photos)
    }

    @Test
    fun aSubfolderTheServerRefusesOrHasRemovedIsLeftOut() = runBlocking {
        val photos = FolderWalk.collect("/", recursive = true) {
            if (it == "/x") throw FolderWalk.Unreadable("not permitted")
            if (it == "/y") throw com.androsaver.source.ImageSourceHttpException(404)
            tree.getValue(it)
        }
        assertEquals(listOf("a.jpg"), photos)
    }

    @Test
    fun theSameAnswerForTheFolderItselfFailsTheListing() {
        val failure = runCatching {
            runBlocking { FolderWalk.collect<String, String>("/", recursive = true) { throw FolderWalk.Unreadable("not permitted") } }
        }.exceptionOrNull()
        assertEquals(FolderWalk.Unreadable::class.java, failure?.javaClass)
        val busy = runCatching {
            runBlocking {
                FolderWalk.collect("/", recursive = true) {
                    if (it == "/x") throw com.androsaver.source.ImageSourceHttpException(503)
                    tree.getValue(it)
                }
            }
        }.exceptionOrNull()
        assertEquals(503, (busy as? com.androsaver.source.ImageSourceHttpException)?.code)
    }
}
