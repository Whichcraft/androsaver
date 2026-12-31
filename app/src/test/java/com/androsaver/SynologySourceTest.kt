package com.androsaver

import com.androsaver.source.SynologySource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SynologySourceTest {
    @Test
    fun aFolderTypedWithoutItsSlashStillStartsAtTheSharedFolder() {
        assertEquals("/photo/2024", SynologySource.folderPath("photo/2024"))
        assertEquals("/photo/2024", SynologySource.folderPath(" /photo/2024/ "))
    }

    @Test
    fun thereIsNoDefaultFolder() {
        assertEquals("", SynologySource.folderPath(""))
        assertEquals("", SynologySource.folderPath(null))
        assertEquals("", SynologySource.folderPath("  "))
        assertEquals("", SynologySource.folderPath("/"))
    }

    @Test
    fun aRefusedSignInNamesItsReason() {
        assertTrue(SynologySource.loginFailure(400).endsWith("wrong user name or password"))
        assertTrue(SynologySource.loginFailure(403).contains("2-step"))
        assertEquals("Synology login failed (DSM error 499)", SynologySource.loginFailure(499))
        assertEquals("Synology login failed", SynologySource.loginFailure(null))
    }
}
