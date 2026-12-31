package com.androsaver

import java.io.Closeable
import java.io.InputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder
import java.security.MessageDigest
import java.security.SecureRandom

/**
 * The small web server behind "Set up from another device". It runs only
 * while that screen is open, listens on one address of the home network and
 * serves two things: a page that asks for the PIN shown on the screen, and,
 * after the right PIN, the source forms of [RemoteSetup].
 *
 * It speaks plain HTTP, so everything it accepts is guarded in other ways:
 * the PIN (five attempts), a random token every form must carry, callers from
 * the local network only, the expected Host header (a web page elsewhere
 * cannot reach it under another name), and small size and time limits.
 */
internal class RemoteSetupServer(
    private val address: InetAddress,
    private val pin: String,
    private val state: () -> RemoteSetup.State,
    private val save: (RemoteSetup.Source, RemoteSetup.Changes) -> Boolean,
    private val onSaved: (RemoteSetup.Source) -> Unit = {},
    private val onLocked: () -> Unit = {},
    private val token: String = randomToken()
) : Closeable {
    private val socket = ServerSocket(0, 4, address)
    val port: Int get() = socket.localPort
    /** The address to open in a browser. */
    val url: String get() = "http://${hostName()}"

    @Volatile private var unlocked = false
    @Volatile private var locked = false
    @Volatile private var closed = false
    private var wrongPins = 0

    private fun hostName(): String {
        val host = address.hostAddress.orEmpty().substringBefore('%')
        return if (':' in host) "[$host]:$port" else "$host:$port"
    }

    fun start() {
        Thread({
            while (!closed) {
                val client = try { socket.accept() } catch (_: Exception) { break }
                try {
                    client.soTimeout = SOCKET_TIMEOUT_MS
                    client.use { handle(it) }
                } catch (_: Exception) {
                    // A broken or slow request ends its own connection only.
                }
            }
        }, "remote-setup").apply { isDaemon = true }.start()
    }

    override fun close() {
        closed = true
        try { socket.close() } catch (_: Exception) { }
    }

    private class Response(val status: String, val body: String)

    private fun handle(client: Socket) {
        val peer = client.inetAddress
        if (!(peer.isSiteLocalAddress || peer.isLinkLocalAddress || peer.isLoopbackAddress)) return
        val input = client.getInputStream()
        val head = readHead(input) ?: return
        val lines = head.split("\r\n")
        val request = lines.first().split(' ')
        if (request.size != 3) return
        val headers = lines.drop(1).mapNotNull { line ->
            val colon = line.indexOf(':')
            if (colon <= 0) null else line.substring(0, colon).trim().lowercase() to line.substring(colon + 1).trim()
        }.toMap()
        val response = try {
            route(request[0], request[1].substringBefore('?'), headers, input)
        } catch (_: Exception) {
            Response("500 Internal Server Error", RemoteSetup.closedPage("The TV could not handle this request."))
        }
        val body = response.body.toByteArray(Charsets.UTF_8)
        val header = "HTTP/1.1 ${response.status}\r\nContent-Type: text/html; charset=utf-8\r\n" +
            "Content-Length: ${body.size}\r\nConnection: close\r\nCache-Control: no-store\r\n" +
            "X-Frame-Options: DENY\r\nX-Content-Type-Options: nosniff\r\nReferrer-Policy: no-referrer\r\n" +
            "Content-Security-Policy: default-src 'none'; style-src 'unsafe-inline'; form-action 'self'\r\n\r\n"
        client.getOutputStream().apply {
            write(header.toByteArray(Charsets.US_ASCII))
            write(body)
            flush()
        }
    }

    private fun route(method: String, path: String, headers: Map<String, String>, input: InputStream): Response {
        // Under any other name the request did not come from a page of this server.
        if (!headers["host"].equals(hostName(), ignoreCase = true)) {
            return Response("400 Bad Request", RemoteSetup.closedPage("Open the address exactly as the TV shows it."))
        }
        if (locked) return Response("403 Forbidden", RemoteSetup.closedPage(LOCKED_MESSAGE))
        return when {
            method == "GET" && path == "/" -> Response("200 OK", RemoteSetup.pinPage())
            method == "POST" && path == "/unlock" -> handleUnlock(form(headers, input))
            method == "POST" && path == "/save" -> handleSave(form(headers, input))
            else -> Response("404 Not Found", RemoteSetup.closedPage("There is no such page."))
        }
    }

    private fun handleUnlock(form: Map<String, String>?): Response {
        form ?: return Response("400 Bad Request", RemoteSetup.pinPage("The request could not be read."))
        if (same(form["pin"].orEmpty().trim(), pin)) {
            unlocked = true
            wrongPins = 0
            return Response("200 OK", RemoteSetup.formsPage(token, state()))
        }
        if (++wrongPins >= MAX_WRONG_PINS) {
            locked = true
            onLocked()
            return Response("403 Forbidden", RemoteSetup.closedPage(LOCKED_MESSAGE))
        }
        return Response("403 Forbidden", RemoteSetup.pinPage("That is not the PIN shown on the TV."))
    }

    private fun handleSave(form: Map<String, String>?): Response {
        if (form == null || !unlocked || !same(form["t"].orEmpty(), token)) {
            return Response("403 Forbidden", RemoteSetup.pinPage("Enter the PIN shown on the TV first."))
        }
        val current = state()
        val source = RemoteSetup.source(form["source"])
            ?: return Response("400 Bad Request", RemoteSetup.formsPage(token, current, "Unknown source.", good = false))
        val outcome = RemoteSetup.changes(source, form, current)
        val changes = outcome.changes ?: return Response("200 OK", RemoteSetup.formsPage(
            token, current, "${source.title}: ${outcome.error}", good = false, submittedSource = source.id, submitted = form))
        if (!save(source, changes)) {
            return Response("200 OK", RemoteSetup.formsPage(token, current,
                "${source.title} could not be saved on the TV.", good = false, submittedSource = source.id, submitted = form))
        }
        onSaved(source)
        return Response("200 OK", RemoteSetup.formsPage(token, state(), "${source.title} saved. ${source.next}"))
    }

    /** The request line and headers, or null when they are too long or incomplete. */
    private fun readHead(input: InputStream): String? {
        val bytes = java.io.ByteArrayOutputStream()
        var matched = 0
        while (bytes.size() < MAX_HEAD_BYTES) {
            val next = input.read()
            if (next < 0) return null
            bytes.write(next)
            matched = if (next == END[matched].code) matched + 1 else if (next == '\r'.code) 1 else 0
            if (matched == END.length) return bytes.toString("ISO-8859-1").dropLast(END.length)
        }
        return null
    }

    /** The fields of a form post; null when the body is missing, too large or not a form. */
    private fun form(headers: Map<String, String>, input: InputStream): Map<String, String>? {
        val length = headers["content-length"]?.toIntOrNull() ?: return null
        if (length !in 0..MAX_BODY_BYTES) return null
        if (headers["content-type"]?.startsWith("application/x-www-form-urlencoded", ignoreCase = true) != true) return null
        val body = ByteArray(length)
        var read = 0
        while (read < length) {
            val count = input.read(body, read, length - read)
            if (count < 0) return null
            read += count
        }
        return try {
            String(body, Charsets.US_ASCII).split('&').filter { it.isNotEmpty() }.associate { pair ->
                val name = URLDecoder.decode(pair.substringBefore('='), "UTF-8")
                name to URLDecoder.decode(pair.substringAfter('=', ""), "UTF-8")
            }
        } catch (_: IllegalArgumentException) { null }
    }

    private fun same(a: String, b: String) =
        MessageDigest.isEqual(a.toByteArray(Charsets.UTF_8), b.toByteArray(Charsets.UTF_8))

    companion object {
        const val MAX_WRONG_PINS = 5
        private const val SOCKET_TIMEOUT_MS = 5_000
        private const val MAX_HEAD_BYTES = 8 * 1024
        private const val MAX_BODY_BYTES = 32 * 1024
        private const val END = "\r\n\r\n"
        private const val LOCKED_MESSAGE =
            "Too many wrong PINs. Close the setup screen on the TV and open it again for a new PIN."

        fun randomPin(): String = (SecureRandom().nextInt(900_000) + 100_000).toString()

        fun randomToken(): String = ByteArray(24).also { SecureRandom().nextBytes(it) }
            .joinToString("") { "%02x".format(it) }
    }
}
