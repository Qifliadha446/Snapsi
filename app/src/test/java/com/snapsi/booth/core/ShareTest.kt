package com.snapsi.booth.core

import com.snapsi.booth.core.http.GuestPage
import com.snapsi.booth.core.http.HttpRouting
import com.snapsi.booth.core.http.Route
import com.snapsi.booth.core.http.ServedItem
import com.snapsi.booth.core.http.Share
import com.snapsi.booth.core.http.ShareResolver
import com.snapsi.booth.core.http.ShareServer
import com.snapsi.booth.core.id.Tokens
import com.snapsi.booth.core.qr.WifiConfig
import com.snapsi.booth.core.qr.WifiQr
import com.snapsi.booth.core.qr.WifiSecurity
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.net.HttpURLConnection
import java.net.Socket
import java.net.URL
import java.nio.file.Files

class WifiQrTest {
    @Test fun wpaPayload() {
        assertEquals("WIFI:T:WPA;S:Booth;P:secret123;;", WifiQr.payload(WifiConfig("Booth", WifiSecurity.WPA, "secret123", false)))
    }

    @Test fun openNetworkHasNoPassword() {
        assertEquals("WIFI:T:nopass;S:Cafe;;", WifiQr.payload(WifiConfig("Cafe", WifiSecurity.NONE, "ignored", false)))
    }

    @Test fun hiddenAndWep() {
        assertEquals("WIFI:T:WEP;S:H;P:abcde;H:true;;", WifiQr.payload(WifiConfig("H", WifiSecurity.WEP, "abcde", true)))
    }

    @Test fun escapesSpecialCharacters() {
        assertEquals("a\\;b\\,c\\:d\\\"e\\\\f", WifiQr.escape("a;b,c:d\"e\\f"))
        assertEquals("WIFI:T:WPA;S:My\\;Net;P:p\\:w;;", WifiQr.payload(WifiConfig("My;Net", WifiSecurity.WPA, "p:w", false)))
    }

    @Test fun cleanSsid() {
        assertEquals("Home", WifiQr.cleanSsid("\"Home\""))
        assertNull(WifiQr.cleanSsid("<unknown ssid>"))
        assertNull(WifiQr.cleanSsid(""))
        assertNull(WifiQr.cleanSsid(null))
    }

    @Test fun usable() {
        assertTrue(WifiConfig("A", WifiSecurity.NONE, "", false).isUsable)
        assertFalse(WifiConfig("A", WifiSecurity.WPA, "", false).isUsable)
        assertFalse(WifiConfig(" ", WifiSecurity.NONE, "", false).isUsable)
    }
}

class HttpRoutingTest {
    private val tok = "abcdefghijklmnopqrstuvwxyz"

    @Test fun parsesRequestLine() {
        val r = HttpRouting.parseRequestLine("GET /s/$tok?x=1 HTTP/1.1")!!
        assertEquals("GET", r.method); assertEquals("/s/$tok", r.path); assertEquals("x=1", r.query)
        assertNull(HttpRouting.parseRequestLine("GARBAGE"))
        assertNull(HttpRouting.parseRequestLine("GET http://evil/ HTTP/1.1"))
        assertNull(HttpRouting.parseRequestLine(null))
    }

    @Test fun routes() {
        assertEquals(Route.Root, HttpRouting.route("/"))
        assertEquals(Route.Health, HttpRouting.route("/health"))
        assertEquals(Route.Page(tok), HttpRouting.route("/s/$tok"))
        assertEquals(Route.Page(tok), HttpRouting.route("/s/$tok/"))
        assertEquals(Route.File(tok, 2), HttpRouting.route("/s/$tok/f/2"))
        assertEquals(Route.Thumb(tok, 0), HttpRouting.route("/s/$tok/t/0"))
        assertEquals(Route.Download(tok, 1), HttpRouting.route("/s/$tok/d/1"))
        assertEquals(Route.TestPage, HttpRouting.route("/test"))
        assertEquals(Route.TestFile, HttpRouting.route("/test/f"))
    }

    @Test fun rejectsAnythingElse() {
        assertEquals(Route.NotFound, HttpRouting.route("/s/short"))
        assertEquals(Route.NotFound, HttpRouting.route("/s/$tok/x/1"))
        assertEquals(Route.NotFound, HttpRouting.route("/s/$tok/f/-1"))
        assertEquals(Route.NotFound, HttpRouting.route("/s/$tok/f/abc"))
        assertEquals(Route.NotFound, HttpRouting.route("/s/$tok/f/1/extra"))
        assertEquals(Route.NotFound, HttpRouting.route("/data/data/com.snapsi.booth/files/a.jpg"))
        assertEquals(Route.NotFound, HttpRouting.route("/s/../../etc/passwd"))
        val decoded = HttpRouting.parseRequestLine("GET /s/%2e%2e/%2e%2e/x HTTP/1.1")!!
        assertEquals(Route.NotFound, HttpRouting.route(decoded.path))
    }

    @Test fun mime() {
        assertEquals("image/jpeg", HttpRouting.mimeFor("a.JPG"))
        assertEquals("video/mp4", HttpRouting.mimeFor("b.mp4"))
        assertEquals("image/png", HttpRouting.mimeFor("c.png"))
    }

    @Test fun pageEscapesTitleAndListsItems() {
        val html = GuestPage.page("<b>A&B</b>", "/s/$tok", listOf(GuestPage.Item(0, false, "a.jpg"), GuestPage.Item(1, false, "b.jpg")))
        assertTrue(html.contains("&lt;b&gt;A&amp;B&lt;/b&gt;"))
        assertFalse(html.contains("<b>A&B</b>"))
        assertTrue(html.contains("/s/$tok/f/0"))
        assertTrue(html.contains("/s/$tok/f/1"))
        assertTrue(html.contains("/s/$tok/d/0"))
        assertTrue(html.contains("id=\"all\"")) // download all for >1 item
        assertFalse(GuestPage.page("x", "/s/$tok", listOf(GuestPage.Item(0, false, "a.jpg"))).contains("id=\"all\""))
    }
}

class ShareServerTest {
    private lateinit var server: ShareServer
    private lateinit var dir: File
    private val good = Tokens.next()
    private val expired = Tokens.next()
    private var downloads = 0
    private var port = 0

    @Before fun setUp() {
        dir = Files.createTempDirectory("srv").toFile()
        val photo = File(dir, "c_1.jpg").apply { writeBytes(ByteArray(5000) { (it % 256).toByte() }) }
        val thumb = File(dir, "t_c_1.jpg").apply { writeBytes(byteArrayOf(1, 2, 3)) }
        File(dir, "secret.txt").writeText("do not serve")
        server = ShareServer(object : ShareResolver {
            override fun resolve(token: String): Share? = when (token) {
                good -> Share("Wedding <A&B>", listOf(ServedItem(photo, thumb)), expired = false)
                expired -> Share("Old", listOf(ServedItem(photo, thumb)), expired = true)
                else -> null
            }
            override fun testFile(): File = photo
            override fun onDownload(token: String, index: Int) { downloads++ }
        })
        port = server.start(listOf(0))
    }

    @After fun tearDown() {
        server.stop()
        dir.deleteRecursively()
    }

    private fun get(path: String, method: String = "GET"): Triple<Int, Map<String, List<String>>, ByteArray> {
        val c = URL("http://127.0.0.1:$port$path").openConnection() as HttpURLConnection
        c.requestMethod = method
        c.instanceFollowRedirects = false
        val code = c.responseCode
        val body = (if (code >= 400) c.errorStream else c.inputStream)?.use { it.readBytes() } ?: ByteArray(0)
        val headers = c.headerFields.filterKeys { it != null }.mapKeys { it.key.lowercase() }
        c.disconnect()
        return Triple(code, headers, body)
    }

    @Test fun healthAndRoot() {
        val (code, h, body) = get("/health")
        assertEquals(200, code)
        assertEquals("""{"ok":true}""", String(body))
        assertTrue(h["content-type"]!!.first().startsWith("application/json"))
        assertEquals(200, get("/").first)
    }

    @Test fun sharePageAndFiles() {
        val (code, _, body) = get("/s/$good")
        assertEquals(200, code)
        val html = String(body)
        assertTrue(html.contains("Wedding &lt;A&amp;B&gt;"))
        val (fc, fh, fb) = get("/s/$good/f/0")
        assertEquals(200, fc)
        assertEquals("image/jpeg", fh["content-type"]!!.first())
        assertArrayEquals(File(dir, "c_1.jpg").readBytes(), fb)
        assertArrayEquals(byteArrayOf(1, 2, 3), get("/s/$good/t/0").third)
    }

    @Test fun downloadIsAttachmentAndCounted() {
        val (code, h, body) = get("/s/$good/d/0")
        assertEquals(200, code)
        assertEquals(5000, body.size)
        val cd = h["content-disposition"]!!.first()
        assertTrue(cd, cd.startsWith("attachment; filename=\"snapsi_") && cd.endsWith(".jpg\""))
        assertEquals(1, downloads)
    }

    @Test fun unknownExpiredAndOutOfRange() {
        assertEquals(404, get("/s/${Tokens.next()}").first)
        assertEquals(410, get("/s/$expired").first)
        assertEquals(410, get("/s/$expired/f/0").first)
        assertEquals(404, get("/s/$good/f/5").first)
        assertEquals(404, get("/secret.txt").first)
        assertEquals(404, get("/s/$good/../secret.txt").first)
    }

    @Test fun onlyGetAndHead() {
        Socket("127.0.0.1", port).use { s ->
            s.getOutputStream().write("POST /health HTTP/1.1\r\nHost: x\r\nContent-Length: 0\r\n\r\n".toByteArray())
            val resp = s.getInputStream().readBytes().toString(Charsets.ISO_8859_1)
            assertTrue(resp, resp.startsWith("HTTP/1.1 405"))
        }
        val (code, h, body) = get("/s/$good/f/0", "HEAD")
        assertEquals(200, code)
        assertEquals("5000", h["content-length"]!!.first())
        assertEquals(0, body.size)
        assertEquals(0, downloads)
    }

    @Test fun rawTraversalRequestIsRejected() {
        Socket("127.0.0.1", port).use { s ->
            s.getOutputStream().write("GET /../../../etc/passwd HTTP/1.1\r\nHost: x\r\n\r\n".toByteArray())
            val resp = s.getInputStream().readBytes().toString(Charsets.ISO_8859_1)
            assertTrue(resp, resp.startsWith("HTTP/1.1 404"))
        }
    }

    @Test fun testRoute() {
        assertEquals(200, get("/test").first)
        assertEquals(5000, get("/test/f").third.size)
    }

    @Test fun prefersFirstFreePortAndRestarts() {
        server.stop()
        val p = server.start(listOf(0))
        assertTrue(p > 0)
        assertTrue(server.isRunning)
        // A second server can't take the same port and falls back to another one.
        val other = ShareServer(object : ShareResolver {
            override fun resolve(token: String): Share? = null
            override fun testFile(): File? = null
        })
        val p2 = other.start(listOf(p))
        assertTrue(p2 != p)
        other.stop()
        port = p
        assertEquals(200, get("/health").first)
    }
}
