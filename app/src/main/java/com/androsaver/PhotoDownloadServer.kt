package com.androsaver

import fi.iki.elonen.NanoHTTPD
import java.io.Closeable
import java.io.File
import java.io.FileInputStream
import java.io.FilterInputStream
import java.io.FilterOutputStream
import java.io.IOException
import java.io.OutputStream
import java.net.URLEncoder
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

internal class PhotoDownloadServer(
    host: String,
    private val photo: File,
    private val photoDate: String,
    private val originalName: String,
    private val extension: String,
    private val mimeType: String,
    private val elapsedMillis: () -> Long,
    private val lifetimeMillis: Long = 120_000L,
    private val onDownloaded: (PhotoDownloadServer) -> Unit = {}
) : NanoHTTPD(host, 0), Closeable {
    private val random = SecureRandom()
    private val token = ByteArray(16).also(random::nextBytes).joinToString("") { "%02x".format(it) }
    private val scheduler = Executors.newSingleThreadScheduledExecutor()
    private val closed = AtomicBoolean(false)
    private val downloadReported = AtomicBoolean(false)
    private var expiresAt = 0L

    fun open(): String {
        expiresAt = elapsedMillis() + lifetimeMillis
        start(SOCKET_READ_TIMEOUT, true)
        scheduler.schedule({ close() }, lifetimeMillis, TimeUnit.MILLISECONDS)
        return "http://${hostname}:${listeningPort}/$token"
    }

    override fun serve(session: IHTTPSession): Response {
        if (closed.get() || elapsedMillis() >= expiresAt || session.uri != "/$token" || session.method != Method.GET) {
            return newFixedLengthResponse(Response.Status.NOT_FOUND, MIME_PLAINTEXT, "Not found")
        }
        val date = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
        val name = originalName.map {
            if (it.isISOControl() || it in "\\/:*?\"<>|") '_' else it
        }.joinToString("").ifBlank { "photo.$extension" }
        val filename = "${photoDate}_${date}_$name"
        val asciiFilename = filename.map { if (it.code in 32..126) it else '_' }.joinToString("")
        val encodedFilename = URLEncoder.encode(filename, "UTF-8").replace("+", "%20").replace("*", "%2A")
        val length = photo.length()
        val input = object : FilterInputStream(FileInputStream(photo)) {
            var bytesRead = 0L

            override fun read(): Int = super.read().also { if (it >= 0) bytesRead++ }

            override fun read(buffer: ByteArray, offset: Int, count: Int): Int =
                super.read(buffer, offset, count).also { if (it > 0) bytesRead += it }
        }
        val response = object : Response(Response.Status.OK, mimeType, input, length) {
            override fun send(outputStream: OutputStream) {
                var failed = false
                val output = object : FilterOutputStream(outputStream) {
                    override fun write(value: Int) {
                        try { out.write(value) } catch (e: IOException) { failed = true; throw e }
                    }

                    override fun write(buffer: ByteArray, offset: Int, count: Int) {
                        try { out.write(buffer, offset, count) } catch (e: IOException) { failed = true; throw e }
                    }

                    override fun flush() {
                        try { out.flush() } catch (e: IOException) { failed = true; throw e }
                    }
                }
                super.send(output)
                if (!failed && input.bytesRead == length && !closed.get() && downloadReported.compareAndSet(false, true)) {
                    onDownloaded(this@PhotoDownloadServer)
                }
            }
        }
        response.addHeader(
            "Content-Disposition",
            "attachment; filename=\"$asciiFilename\"; filename*=UTF-8''$encodedFilename"
        )
        response.addHeader("Cache-Control", "no-store")
        response.addHeader("X-Content-Type-Options", "nosniff")
        return response
    }

    override fun close() {
        if (closed.compareAndSet(false, true)) {
            stop()
            scheduler.shutdownNow()
            photo.delete()
        }
    }
}
