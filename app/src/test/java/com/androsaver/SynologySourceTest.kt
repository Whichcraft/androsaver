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
        assertTrue(SynologySource.loginFailure(403).contains("enter a current code"))
        assertTrue(SynologySource.loginFailure(404).contains("not accepted"))
        assertTrue(SynologySource.loginFailure(406).contains("set it up in DSM"))
        assertEquals("Synology login failed (DSM error 499)", SynologySource.loginFailure(499))
        assertEquals("Synology login failed", SynologySource.loginFailure(null))
    }

    @Test
    fun aTwoStepCodeRegistersTheDeviceAndItsTokenReplacesTheCodeLater() {
        fun form(version: Int, otp: String?, device: String?) =
            SynologySource.loginForm(version, "alice", "placeholder", otp, device).toMap()

        val plain = form(6, null, null)
        assertEquals("login", plain["method"])
        assertEquals("sid", plain["format"])
        assertEquals(setOf("api", "version", "method", "account", "passwd", "session", "format"), plain.keys)

        val first = form(6, " 123456 ", "old-token")
        assertEquals("123456", first["otp_code"])
        assertEquals("yes", first["enable_device_token"])
        assertEquals(SynologySource.DEVICE_NAME, first["device_name"])
        assertTrue("device_id" !in first)

        val later = form(6, "", "device-token")
        assertEquals("device-token", later["device_id"])
        assertEquals(SynologySource.DEVICE_NAME, later["device_name"])
        assertTrue("otp_code" !in later && "enable_device_token" !in later)

        // Device tokens exist from version 6; an older DSM gets the code alone.
        assertEquals(plain.keys + "otp_code", form(3, "123456", null).keys)
        assertEquals(plain.keys, form(3, null, "device-token").keys)
    }
}
