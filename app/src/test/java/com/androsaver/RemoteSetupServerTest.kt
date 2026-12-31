package com.androsaver

import java.net.InetAddress
import java.net.Socket
import java.net.URLEncoder
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RemoteSetupServerTest {
    private val stored = mutableMapOf<String, String>()
    private val saved = mutableListOf<String>()
    private var locked = 0
    private val state = object : RemoteSetup.State {
        override fun text(key: String) = stored[key]
        override fun switch(key: String, default: Boolean) = default
    }
    private val server = RemoteSetupServer(
        InetAddress.getLoopbackAddress(), "246810", { state },
        save = { source, changes -> stored.putAll(changes.strings); saved += source.id; true },
        onLocked = { locked++ }, token = "test-token"
    ).also { it.start() }

    @After fun close() = server.close()

    private fun request(method: String, path: String, form: Map<String, String>? = null, host: String? = null): String {
        val body = form?.entries?.joinToString("&") { "${URLEncoder.encode(it.key, "UTF-8")}=${URLEncoder.encode(it.value, "UTF-8")}" }.orEmpty()
        Socket(InetAddress.getLoopbackAddress(), server.port).use { socket ->
            socket.soTimeout = 5000
            val head = "$method $path HTTP/1.1\r\nHost: ${host ?: server.url.removePrefix("http://")}\r\n" +
                (if (form != null) "Content-Type: application/x-www-form-urlencoded\r\nContent-Length: ${body.length}\r\n" else "") +
                "Connection: close\r\n\r\n"
            socket.getOutputStream().apply { write((head + body).toByteArray(Charsets.US_ASCII)); flush() }
            return socket.getInputStream().readBytes().toString(Charsets.UTF_8)
        }
    }

    private val synologyForm = mapOf(
        "source" to "synology", Prefs.SYNOLOGY_HOST to "nas.example", Prefs.SYNOLOGY_USERNAME to "alice",
        Prefs.SYNOLOGY_PASSWORD to "place holder & more", Prefs.SYNOLOGY_FOLDER to "/photo")

    @Test
    fun thePinPageIsServedWithProtectiveHeaders() {
        val response = request("GET", "/")
        assertTrue(response.startsWith("HTTP/1.1 200 OK"))
        assertTrue(response.contains("PIN shown on the TV"))
        assertTrue(response.contains("Cache-Control: no-store"))
        assertTrue(response.contains("X-Frame-Options: DENY"))
        assertFalse(response.contains("test-token"))
        assertTrue(request("GET", "/other").startsWith("HTTP/1.1 404"))
    }

    @Test
    fun nothingIsSavedBeforeThePinWasEntered() {
        val response = request("POST", "/save", synologyForm + ("t" to "test-token"))
        assertTrue(response.startsWith("HTTP/1.1 403"))
        assertTrue(saved.isEmpty())
    }

    @Test
    fun afterThePinAFormIsSavedOnlyWithTheToken() {
        val forms = request("POST", "/unlock", mapOf("pin" to " 246810 "))
        assertTrue(forms.startsWith("HTTP/1.1 200 OK"))
        assertTrue(forms.contains("name=\"t\" value=\"test-token\""))

        assertTrue(request("POST", "/save", synologyForm + ("t" to "guessed")).startsWith("HTTP/1.1 403"))
        assertTrue(saved.isEmpty())

        val refused = request("POST", "/save", synologyForm + ("t" to "test-token") + (Prefs.SYNOLOGY_PORT to "0"))
        assertTrue(refused.contains("Synology NAS: Port must be a number from 1 to 65535."))
        assertTrue(saved.isEmpty())

        val done = request("POST", "/save", synologyForm + ("t" to "test-token"))
        assertTrue(done.contains("Synology NAS saved."))
        assertEquals(listOf("synology"), saved)
        assertEquals("place holder & more", stored[Prefs.SYNOLOGY_PASSWORD])
        assertEquals("5000", stored[Prefs.SYNOLOGY_PORT])
        // The saved password is not sent back.
        assertFalse(done.contains("place holder"))
    }

    @Test
    fun fiveWrongPinsCloseThePageEvenForTheRightPin() {
        repeat(RemoteSetupServer.MAX_WRONG_PINS - 1) {
            assertTrue(request("POST", "/unlock", mapOf("pin" to "000000")).contains("That is not the PIN"))
        }
        assertEquals(0, locked)
        assertTrue(request("POST", "/unlock", mapOf("pin" to "000000")).contains("Too many wrong PINs"))
        assertEquals(1, locked)
        assertTrue(request("POST", "/unlock", mapOf("pin" to "246810")).startsWith("HTTP/1.1 403"))
        assertTrue(request("GET", "/").startsWith("HTTP/1.1 403"))
    }

    @Test
    fun aRequestUnderAnotherNameIsRefused() {
        val response = request("POST", "/unlock", mapOf("pin" to "246810"), host = "evil.example")
        assertTrue(response.startsWith("HTTP/1.1 400"))
        assertFalse(response.contains("test-token"))
    }

    @Test
    fun anOversizedOrMalformedRequestGetsNoForms() {
        // The server answers without reading such a body, which may reset the connection.
        val big = runCatching { request("POST", "/unlock", mapOf("pin" to "2".repeat(40_000))) }.getOrDefault("")
        assertFalse(big.contains("test-token"))
        Socket(InetAddress.getLoopbackAddress(), server.port).use { socket ->
            socket.soTimeout = 5000
            socket.getOutputStream().apply { write("nonsense\r\n\r\n".toByteArray()); flush() }
            assertEquals(0, socket.getInputStream().readBytes().size)
        }
        // The server is still there afterwards.
        assertTrue(request("GET", "/").startsWith("HTTP/1.1 200 OK"))
    }
}
