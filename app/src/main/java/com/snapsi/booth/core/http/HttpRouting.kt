package com.snapsi.booth.core.http

import com.snapsi.booth.core.id.Tokens
import java.net.URLDecoder

/** Parsed request line. */
data class RequestLine(val method: String, val path: String, val query: String?)

/** Routes served by the offline share server (F18, D61). Nothing else is served: no arbitrary paths. */
sealed interface Route {
    data object Root : Route
    data object Health : Route
    data class Page(val token: String) : Route
    data class File(val token: String, val index: Int) : Route
    data class Thumb(val token: String, val index: Int) : Route
    data class Download(val token: String, val index: Int) : Route
    data object TestPage : Route
    data object TestFile : Route
    data object NotFound : Route
}

object HttpRouting {
    private val requestLine = Regex("^([A-Z]+) (\\S+) HTTP/1\\.[01]$")

    fun parseRequestLine(line: String?): RequestLine? {
        val m = requestLine.matchEntire(line?.trim() ?: return null) ?: return null
        val target = m.groupValues[2]
        if (!target.startsWith("/")) return null
        val q = target.indexOf('?')
        val rawPath = if (q >= 0) target.substring(0, q) else target
        val path = try { URLDecoder.decode(rawPath.replace("+", "%2B"), "UTF-8") } catch (e: IllegalArgumentException) { return null }
        return RequestLine(m.groupValues[1], path, if (q >= 0) target.substring(q + 1) else null)
    }

    fun route(path: String): Route {
        val p = path.trimEnd('/').ifEmpty { "/" }
        if (p == "/") return Route.Root
        if (p == "/health") return Route.Health
        if (p == "/test") return Route.TestPage
        if (p == "/test/f") return Route.TestFile
        val parts = p.removePrefix("/").split('/')
        if (parts.firstOrNull() != "s" || parts.size < 2) return Route.NotFound
        val token = parts[1]
        if (!Tokens.isWellFormed(token)) return Route.NotFound
        if (parts.size == 2) return Route.Page(token)
        if (parts.size != 4) return Route.NotFound
        val n = parts[3].toIntOrNull()?.takeIf { it in 0..999 } ?: return Route.NotFound
        return when (parts[2]) {
            "f" -> Route.File(token, n)
            "t" -> Route.Thumb(token, n)
            "d" -> Route.Download(token, n)
            else -> Route.NotFound
        }
    }

    fun mimeFor(name: String): String = when (name.substringAfterLast('.', "").lowercase()) {
        "jpg", "jpeg" -> "image/jpeg"
        "png" -> "image/png"
        "gif" -> "image/gif"
        "mp4" -> "video/mp4"
        else -> "application/octet-stream"
    }

    fun statusText(code: Int): String = when (code) {
        200 -> "OK"
        400 -> "Bad Request"
        404 -> "Not Found"
        405 -> "Method Not Allowed"
        410 -> "Gone"
        500 -> "Internal Server Error"
        else -> "Status"
    }
}
