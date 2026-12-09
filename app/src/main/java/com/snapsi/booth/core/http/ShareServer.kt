package com.snapsi.booth.core.http

import java.io.BufferedOutputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketException
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.random.Random

/** One file the server may stream for a share. */
data class ServedItem(val file: File, val thumb: File?, val isVideo: Boolean = false)

/** A resolved share (one guest session). */
data class Share(val title: String, val items: List<ServedItem>, val expired: Boolean)

/** Looks shares up by token; called on server threads (may block). */
interface ShareResolver {
    fun resolve(token: String): Share?
    fun testFile(): File?
    fun onDownload(token: String, index: Int) {}
    fun labels(): GuestPage.Labels = GuestPage.Labels()
    fun lang(): String = "en"
}

/**
 * Minimal HTTP/1.1 server for internet-free downloads (F18). GET/HEAD only, one request per connection,
 * token-scoped file access (D61), port strategy 8080 → 8081–8099 → OS-assigned (D60).
 */
class ShareServer(private val resolver: ShareResolver) {
    @Volatile private var server: ServerSocket? = null
    private var pool: ExecutorService? = null
    @Volatile var port: Int = 0
        private set

    val isRunning: Boolean get() = server?.isClosed == false

    @Synchronized
    fun start(preferredPorts: List<Int> = DEFAULT_PORTS): Int {
        if (isRunning) return port
        val ss = bindFirst(preferredPorts)
        server = ss
        port = ss.localPort
        val p = Executors.newFixedThreadPool(8) { r -> Thread(r, "share-http").apply { isDaemon = true } }
        pool = p
        Thread({ acceptLoop(ss, p) }, "share-accept").apply { isDaemon = true }.start()
        return port
    }

    @Synchronized
    fun stop() {
        runCatching { server?.close() }
        server = null
        pool?.shutdownNow()
        pool?.awaitTermination(1, TimeUnit.SECONDS)
        pool = null
        port = 0
    }

    private fun bindFirst(ports: List<Int>): ServerSocket {
        for (p in ports + 0) {
            try {
                return ServerSocket().apply {
                    reuseAddress = true
                    bind(InetSocketAddress(p))
                }
            } catch (e: IOException) {
                // try the next port
            }
        }
        throw IOException("Could not bind any port")
    }

    private fun acceptLoop(ss: ServerSocket, p: ExecutorService) {
        while (!ss.isClosed) {
            val s = try { ss.accept() } catch (e: IOException) { break }
            try {
                p.execute { handle(s) }
            } catch (e: Exception) {
                runCatching { s.close() }
            }
        }
    }

    private fun handle(socket: Socket) {
        socket.use { s ->
            try {
                s.soTimeout = 15_000
                val input = s.getInputStream()
                val line = readLine(input) ?: return
                // Drain headers (bounded).
                var headerBytes = 0
                while (true) {
                    val h = readLine(input) ?: break
                    headerBytes += h.length
                    if (h.isEmpty() || headerBytes > 16 * 1024) break
                }
                val out = BufferedOutputStream(s.getOutputStream(), 64 * 1024)
                val req = HttpRouting.parseRequestLine(line)
                when {
                    req == null -> text(out, 400, "text/plain", "Bad request", false)
                    req.method != "GET" && req.method != "HEAD" -> text(out, 405, "text/plain", "Method not allowed", false)
                    else -> serve(out, req.path, req.method == "HEAD")
                }
                out.flush()
                // Half-close so the client reads the whole response before the socket goes away.
                runCatching { s.shutdownOutput() }
            } catch (e: SocketException) {
                // client went away
            } catch (e: IOException) {
                // timeout or read error
            }
        }
    }

    private fun serve(out: OutputStream, path: String, head: Boolean) {
        val labels = resolver.labels()
        val lang = resolver.lang()
        when (val r = HttpRouting.route(path)) {
            Route.Root -> text(out, 200, HTML, GuestPage.message(labels.welcome, ""), head)
            Route.Health -> text(out, 200, "application/json", """{"ok":true}""", head)
            Route.TestPage -> {
                val html = GuestPage.page(labels.welcome, "/test", listOf(GuestPage.Item(0, false, "test.jpg")), labels, lang)
                    .replace("/test/f/0", "/test/f").replace("/test/t/0", "/test/f").replace("/test/d/0", "/test/f")
                text(out, 200, HTML, html, head)
            }
            Route.TestFile -> resolver.testFile()?.takeIf { it.isFile }?.let { file(out, it, null, head) } ?: notFound(out, labels, head)
            is Route.Page -> withShare(out, r.token, labels, head) { share ->
                val items = share.items.mapIndexed { i, it -> GuestPage.Item(i, it.isVideo, it.file.name) }
                text(out, 200, HTML, GuestPage.page(share.title, "/s/${r.token}", items, labels, lang), head)
            }
            is Route.File -> withShare(out, r.token, labels, head) { share ->
                share.items.getOrNull(r.index)?.file?.takeIf { it.isFile }?.let { file(out, it, null, head) } ?: notFound(out, labels, head)
            }
            is Route.Thumb -> withShare(out, r.token, labels, head) { share ->
                val item = share.items.getOrNull(r.index)
                (item?.thumb?.takeIf { it.isFile } ?: item?.file?.takeIf { it.isFile })?.let { file(out, it, null, head) } ?: notFound(out, labels, head)
            }
            is Route.Download -> withShare(out, r.token, labels, head) { share ->
                val f = share.items.getOrNull(r.index)?.file?.takeIf { it.isFile }
                if (f == null) notFound(out, labels, head) else {
                    // Random numeric file name, like the observed page (F18 phase 3b).
                    val name = "snapsi_" + Random.nextInt(100_000, 999_999) + "." + f.extension.ifEmpty { "jpg" }
                    file(out, f, name, head)
                    if (!head) resolver.onDownload(r.token, r.index)
                }
            }
            Route.NotFound -> notFound(out, labels, head)
        }
    }

    private inline fun withShare(out: OutputStream, token: String, labels: GuestPage.Labels, head: Boolean, block: (Share) -> Unit) {
        val share = resolver.resolve(token)
        when {
            share == null -> notFound(out, labels, head)
            share.expired -> text(out, 410, HTML, GuestPage.message(labels.welcome, labels.expired), head)
            else -> block(share)
        }
    }

    private fun notFound(out: OutputStream, labels: GuestPage.Labels, head: Boolean) =
        text(out, 404, HTML, GuestPage.message(labels.notFound, ""), head)

    private fun text(out: OutputStream, code: Int, type: String, body: String, head: Boolean) {
        val bytes = body.toByteArray(Charsets.UTF_8)
        headers(out, code, if (type.startsWith("text") || type == "application/json") "$type; charset=utf-8" else type, bytes.size.toLong(), null)
        if (!head) out.write(bytes)
    }

    private fun file(out: OutputStream, f: File, downloadName: String?, head: Boolean) {
        headers(out, 200, HttpRouting.mimeFor(f.name), f.length(), downloadName)
        if (!head) f.inputStream().use { it.copyTo(out, 64 * 1024) }
    }

    private fun headers(out: OutputStream, code: Int, type: String, length: Long, downloadName: String?) {
        val sb = StringBuilder()
        sb.append("HTTP/1.1 ").append(code).append(' ').append(HttpRouting.statusText(code)).append("\r\n")
        sb.append("Content-Type: ").append(type).append("\r\n")
        sb.append("Content-Length: ").append(length).append("\r\n")
        sb.append("Cache-Control: no-store\r\n")
        sb.append("X-Content-Type-Options: nosniff\r\n")
        if (downloadName != null) sb.append("Content-Disposition: attachment; filename=\"").append(downloadName).append("\"\r\n")
        sb.append("Connection: close\r\n\r\n")
        out.write(sb.toString().toByteArray(Charsets.ISO_8859_1))
    }

    private fun readLine(input: InputStream): String? {
        val sb = StringBuilder()
        while (true) {
            val b = input.read()
            if (b < 0) return if (sb.isEmpty()) null else sb.toString()
            if (b == '\n'.code) return sb.toString().trimEnd('\r')
            if (sb.length > 8192) return null
            sb.append(b.toChar())
        }
    }

    companion object {
        const val HTML = "text/html"
        val DEFAULT_PORTS: List<Int> = listOf(8080) + (8081..8099)
    }
}
