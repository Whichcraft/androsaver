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
    fun theSignInUsesThePathAndVersionDsmNames() {
        val current = """{"success":true,"data":{"SYNO.API.Auth":{"path":"entry.cgi","minVersion":1,"maxVersion":7}}}"""
        assertEquals("entry.cgi" to 6, SynologySource.authEndpoint(current))
        val older = """{"success":true,"data":{"SYNO.API.Auth":{"path":"auth.cgi","minVersion":1,"maxVersion":4}}}"""
        assertEquals("auth.cgi" to 4, SynologySource.authEndpoint(older))
    }

    @Test
    fun withoutAUsableAnswerTheSignInKeepsTheFileStationEndpoint() {
        val fallback = "auth.cgi" to 3
        assertEquals(fallback, SynologySource.authEndpoint(null))
        assertEquals(fallback, SynologySource.authEndpoint("<html>"))
        assertEquals(fallback, SynologySource.authEndpoint("""{"success":false,"error":{"code":102}}"""))
        assertEquals(fallback, SynologySource.authEndpoint("""{"success":true,"data":{}}"""))
        assertEquals(fallback, SynologySource.authEndpoint(
            """{"success":true,"data":{"SYNO.API.Auth":{"path":"../other.cgi?x=","minVersion":1,"maxVersion":6}}}"""))
        assertEquals(fallback, SynologySource.authEndpoint(
            """{"success":true,"data":{"SYNO.API.Auth":{"path":"entry.cgi"}}}"""))
    }

    @Test
    fun aRefusedSignInNamesItsReason() {
        assertTrue(SynologySource.loginFailure(400).endsWith("wrong user name or password"))
        assertTrue(SynologySource.loginFailure(403).contains("2-step"))
        assertEquals("Synology login failed (DSM error 499)", SynologySource.loginFailure(499))
        assertEquals("Synology login failed", SynologySource.loginFailure(null))
    }
}
