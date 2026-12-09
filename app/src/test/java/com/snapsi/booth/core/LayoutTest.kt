package com.snapsi.booth.core

import com.google.zxing.common.BitMatrix
import com.google.zxing.qrcode.decoder.Decoder
import com.snapsi.booth.core.layout.BuiltInLayouts
import com.snapsi.booth.core.layout.CompositeContext
import com.snapsi.booth.core.layout.FieldText
import com.snapsi.booth.core.layout.Fit
import com.snapsi.booth.core.layout.Layer
import com.snapsi.booth.core.layout.LayoutGeometry
import com.snapsi.booth.core.layout.LayoutPackage
import com.snapsi.booth.core.layout.LayoutParser
import com.snapsi.booth.core.qr.QrMatrix
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files
import java.util.Locale
import java.util.TimeZone
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class LayoutParserTest {
    private val specExample = """
    {
      "format": "boothlayout", "formatVersion": 1,
      "id": "6d0b7c52-1f4e-4a8e-b0f5-2e9a7c3d1b44", "name": "Two shots + logo",
      "canvas": { "width": 600, "height": 1800, "dpi": 300, "background": "#101820" },
      "print": { "media": "2x6in", "twoPerPage": true },
      "layers": [
        { "id": "s1", "type": "photo", "x": 40, "y": 40,  "w": 520, "h": 680, "z": 1, "shot": 1, "border": { "width": 8, "color": "#FFFFFF" } },
        { "id": "s2", "type": "photo", "x": 40, "y": 760, "w": 520, "h": 680, "z": 1, "shot": 2, "border": { "width": 8, "color": "#FFFFFF" } },
        { "id": "logo", "type": "image", "x": 150, "y": 1480, "w": 300, "h": 180, "z": 2, "src": "assets/logo.png", "fit": "contain" },
        { "id": "date", "type": "field", "x": 40, "y": 1680, "w": 520, "h": 80, "z": 3, "source": "date", "font": { "family": "sans-serif", "size": 40 }, "color": "#FFFFFF" }
      ]
    }
    """.trimIndent()

    private fun doc(layers: String, extra: String = "") = """
        { "format": "boothlayout", "formatVersion": 1, "id": "x", "name": "n",
          "canvas": { "width": 576, "height": 1000, "dpi": 203 }$extra, "layers": [ $layers ] }
    """.trimIndent()

    @Test fun parsesSpecExample() {
        val r = LayoutParser.parse(specExample)
        assertTrue(r.errors.toString(), r.ok)
        val l = r.layout!!
        assertEquals(2, l.shotCount)
        assertEquals(600, l.canvas.width)
        assertEquals(0xFF101820.toInt(), l.canvas.background)
        assertTrue(l.print.twoPerPage)
        assertEquals(Fit.CONTAIN, (l.layers[2] as Layer.Image).fit)
        assertEquals(8, (l.layers[0] as Layer.Photo).border!!.width)
    }

    @Test fun builtInsAreValidThermal() {
        for ((id, json) in BuiltInLayouts.ALL) {
            val r = LayoutParser.parse(json)
            assertTrue("$id: ${r.errors}", r.ok)
            assertEquals(id, r.layout!!.id)
            assertTrue(r.layout!!.isThermal)
            assertEquals(576, r.layout!!.canvas.width)
            assertTrue("$id warnings: ${r.warnings}", r.warnings.isEmpty())
        }
        assertEquals(3, LayoutParser.parse(BuiltInLayouts.THERMAL_STRIP).layout!!.shotCount)
        assertEquals(1, LayoutParser.parse(BuiltInLayouts.THERMAL_SINGLE).layout!!.shotCount)
        assertEquals(4, LayoutParser.parse(BuiltInLayouts.THERMAL_FOUR).layout!!.shotCount)
    }

    @Test fun shotCountIsDistinctVisibleShots() {
        val r = LayoutParser.parse(doc("""
            {"id":"a","type":"photo","x":0,"y":0,"w":10,"h":10,"shot":1},
            {"id":"b","type":"photo","x":0,"y":0,"w":10,"h":10,"shot":1},
            {"id":"c","type":"photo","x":0,"y":0,"w":10,"h":10,"shot":2},
            {"id":"d","type":"photo","x":0,"y":0,"w":10,"h":10,"shot":3,"visible":false}
        """))
        assertTrue(r.errors.toString(), r.ok)
        assertEquals(2, r.layout!!.shotCount)
    }

    @Test fun rejectsNonContiguousShots() {
        val r = LayoutParser.parse(doc("""
            {"id":"a","type":"photo","x":0,"y":0,"w":10,"h":10,"shot":1},
            {"id":"b","type":"photo","x":0,"y":0,"w":10,"h":10,"shot":3}
        """))
        assertFalse(r.ok)
        assertTrue(r.errors.any { "without gaps" in it })
    }

    @Test fun hardErrors() {
        assertFalse(LayoutParser.parse("nope").ok)
        assertFalse(LayoutParser.parse(doc("")).ok) // no layers
        assertTrue(LayoutParser.parse(doc("""{"id":"a","type":"photo","x":0,"y":0,"w":10,"h":10,"shot":0}""")).errors.any { "shot" in it })
        assertTrue(LayoutParser.parse(doc("""
            {"id":"a","type":"shape","x":0,"y":0,"w":10,"h":10},{"id":"a","type":"shape","x":0,"y":0,"w":10,"h":10}
        """)).errors.any { "Duplicate" in it })
        val missing = LayoutParser.parse(doc("""{"id":"i","type":"image","x":0,"y":0,"w":10,"h":10,"src":"assets/x.png"}""")) { false }
        assertTrue(missing.errors.any { "missing" in it })
        val traversal = LayoutParser.parse(doc("""{"id":"i","type":"image","x":0,"y":0,"w":10,"h":10,"src":"../../etc/passwd"}"""))
        assertTrue(traversal.errors.any { "unsafe" in it })
        val badCanvas = LayoutParser.parse("""{"format":"boothlayout","formatVersion":1,"id":"x","name":"n","canvas":{"width":0,"height":10},"layers":[{"id":"a","type":"shape","x":0,"y":0,"w":1,"h":1}]}""")
        assertTrue(badCanvas.errors.any { "canvas" in it })
        val wrongFormat = LayoutParser.parse(doc("""{"id":"a","type":"shape","x":0,"y":0,"w":1,"h":1}""").replace("boothlayout", "other"))
        assertFalse(wrongFormat.ok)
    }

    @Test fun newerVersionRefused() {
        val r = LayoutParser.parse(doc("""{"id":"a","type":"shape","x":0,"y":0,"w":1,"h":1}""").replace("\"formatVersion\": 1", "\"formatVersion\": 2"))
        assertFalse(r.ok)
        assertTrue(r.errors.single().contains("newer app"))
    }

    @Test fun warningsDoNotReject() {
        val r = LayoutParser.parse(doc("""
            {"id":"a","type":"photo","x":0,"y":0,"w":10,"h":10,"shot":1,"sparkle":true},
            {"id":"b","type":"hologram","x":0,"y":0,"w":10,"h":10},
            {"id":"c","type":"shape","x":0,"y":0,"w":10,"h":10,"fill":"red"},
            {"id":"d","type":"shape","x":5000,"y":0,"w":10,"h":10}
        """, extra = ""","futureKey": 1"""))
        assertTrue(r.errors.toString(), r.ok)
        assertEquals(1, r.layout!!.shotCount)
        assertEquals(3, r.layout!!.layers.size) // unknown type skipped
        val w = r.warnings.joinToString("|")
        assertTrue(w, "sparkle" in w)
        assertTrue(w, "hologram" in w)
        assertTrue(w, "colour" in w)
        assertTrue(w, "outside" in w)
        assertTrue(w, "futureKey" in w)
        assertEquals(0, (r.layout!!.layers[1] as Layer.Shape).fill) // invalid colour -> default transparent
    }

    @Test fun thermalSizeWarnings() {
        val r = LayoutParser.parse("""{"format":"boothlayout","formatVersion":1,"id":"x","name":"n",
            "canvas":{"width":600,"height":3200,"dpi":203},"print":{"media":"80mm"},
            "layers":[{"id":"a","type":"photo","x":0,"y":0,"w":10,"h":10,"shot":1}]}""")
        assertTrue(r.ok)
        assertEquals(2, r.warnings.count { "Thermal" in it })
    }

    @Test fun colours() {
        assertEquals(0xFFFFFFFF.toInt(), LayoutParser.parseColor("#FFFFFF"))
        assertEquals(0x80000000.toInt(), LayoutParser.parseColor("#80000000"))
        assertEquals(0xFF101820.toInt(), LayoutParser.parseColor("#101820"))
        assertNull(LayoutParser.parseColor("#FFF"))
        assertNull(LayoutParser.parseColor("FFFFFF"))
        assertNull(LayoutParser.parseColor("#GGGGGG"))
    }

    @Test fun safePaths() {
        assertTrue(LayoutParser.isSafeRelativePath("assets/logo.png"))
        assertFalse(LayoutParser.isSafeRelativePath("/etc/passwd"))
        assertFalse(LayoutParser.isSafeRelativePath("assets/../../x"))
        assertFalse(LayoutParser.isSafeRelativePath("C:/x.png"))
        assertFalse(LayoutParser.isSafeRelativePath("assets\\x.png"))
    }
}

class LayoutGeometryTest {
    @Test fun coverCropsCentre() {
        // 4:3 landscape image into a square slot: crop the middle 3000x3000.
        val r = LayoutGeometry.coverSource(4000, 3000, 500, 500)
        assertEquals(500, r.left); assertEquals(0, r.top); assertEquals(3500, r.right); assertEquals(3000, r.bottom)
    }

    @Test fun coverMatchesSlotAspect() {
        val r = LayoutGeometry.coverSource(4000, 3000, 544, 408) // same 4:3 aspect -> full image
        assertEquals(0, r.left); assertEquals(0, r.top); assertEquals(4000, r.width); assertEquals(3000, r.height)
        val tall = LayoutGeometry.coverSource(3000, 4000, 544, 408) // portrait into landscape slot
        assertEquals(3000, tall.width)
        assertEquals(2250, tall.height)
        assertEquals(875, tall.top)
    }

    @Test fun coverFocusIsClamped() {
        val top = LayoutGeometry.coverSource(3000, 4000, 544, 408, focusY = 0f)
        assertEquals(0, top.top)
        val bottom = LayoutGeometry.coverSource(3000, 4000, 544, 408, focusY = 1f)
        assertEquals(4000, bottom.bottom)
    }

    @Test fun containLetterboxes() {
        val d = LayoutGeometry.containDest(4000, 3000, 0f, 0f, 500f, 500f)
        assertEquals(0f, d.left, 0.01f); assertEquals(500f, d.width, 0.01f)
        assertEquals(375f, d.height, 0.01f); assertEquals(62.5f, d.top, 0.01f)
    }

    @Test fun drawOrderIsStableByZ() {
        val l = LayoutParser.parse("""{"format":"boothlayout","formatVersion":1,"id":"x","name":"n","canvas":{"width":10,"height":10},
            "layers":[
              {"id":"a","type":"shape","x":0,"y":0,"w":1,"h":1,"z":2},
              {"id":"b","type":"shape","x":0,"y":0,"w":1,"h":1,"z":1},
              {"id":"c","type":"shape","x":0,"y":0,"w":1,"h":1,"z":2},
              {"id":"d","type":"shape","x":0,"y":0,"w":1,"h":1}
            ]}""").layout!!
        assertEquals(listOf("d", "b", "a", "c"), LayoutGeometry.drawOrder(l.layers).map { it.common.id })
    }

    @Test fun scaleToPrinterWidth() {
        assertEquals(576 to 864, LayoutGeometry.scaledToWidth(1200, 1800, 576))
        assertEquals(384 to 1307, LayoutGeometry.scaledToWidth(576, 1960, 384))
    }
}

class LayoutPackageTest {
    private fun zip(entries: Map<String, ByteArray>): ByteArray {
        val bos = ByteArrayOutputStream()
        ZipOutputStream(bos).use { z -> entries.forEach { (n, b) -> z.putNextEntry(ZipEntry(n)); z.write(b); z.closeEntry() } }
        return bos.toByteArray()
    }

    private fun tmp(): File = Files.createTempDirectory("lp").toFile()

    private val validJson = """{"format":"boothlayout","formatVersion":1,"id":"p1","name":"P",
        "canvas":{"width":576,"height":800,"dpi":203},
        "layers":[{"id":"a","type":"photo","x":0,"y":0,"w":10,"h":10,"shot":1},
                  {"id":"i","type":"image","x":0,"y":0,"w":10,"h":10,"src":"assets/logo.png"}]}"""

    @Test fun extractsValidPackage() {
        val dir = tmp()
        val bytes = zip(mapOf("layout.json" to validJson.toByteArray(), "thumbnail.png" to byteArrayOf(1), "assets/logo.png" to byteArrayOf(2)))
        val ex = LayoutPackage.extract(ByteArrayInputStream(bytes), File(dir, "out"))
        assertEquals("p1", ex.layout.id)
        assertTrue(File(dir, "out/assets/logo.png").isFile)
    }

    @Test fun rejectsZipSlip() {
        val bytes = zip(mapOf("../evil.txt" to byteArrayOf(1)))
        expectImportError(bytes, "Unsafe path")
        expectImportError(zip(mapOf("/abs.txt" to byteArrayOf(1))), "Unsafe path")
    }

    @Test fun rejectsMissingParts() {
        expectImportError(zip(mapOf("thumbnail.png" to byteArrayOf(1))), "layout.json")
        expectImportError(zip(mapOf("layout.json" to validJson.toByteArray(), "assets/logo.png" to byteArrayOf(2))), "thumbnail.png")
        expectImportError(zip(mapOf("layout.json" to validJson.toByteArray(), "thumbnail.png" to byteArrayOf(1))), "missing from the package")
    }

    @Test fun rejectsTooManyEntries() {
        val many = (0..LayoutPackage.MAX_ENTRIES).associate { "f$it.txt" to byteArrayOf(1) }
        expectImportError(zip(many), "more than")
    }

    @Test fun safeTargetResolves() {
        val d = tmp()
        assertNotNull(LayoutPackage.safeTarget(d, "assets/a.png"))
        assertNull(LayoutPackage.safeTarget(d, "../a.png"))
        assertNull(LayoutPackage.safeTarget(d, "a/../../b"))
        assertNull(LayoutPackage.safeTarget(d, "C:/x"))
    }

    private fun expectImportError(bytes: ByteArray, contains: String) {
        try {
            LayoutPackage.extract(ByteArrayInputStream(bytes), File(tmp(), "out"))
            fail("expected ImportException containing '$contains'")
        } catch (e: LayoutPackage.ImportException) {
            assertTrue("${e.message}", e.message!!.contains(contains))
        }
    }
}

class FieldAndQrTest {
    private val ctx = CompositeContext("Wedding A&B", "abc1234567", "c_1.jpg", 1_700_000_000_000, offlineLink = "http://10.0.0.5:8080/s/tok",
        timeZone = TimeZone.getTimeZone("Asia/Jakarta"), locale = Locale.US)

    private fun field(source: String, extra: String = "") = LayoutParser.parse("""{"format":"boothlayout","formatVersion":1,"id":"x","name":"n",
        "canvas":{"width":10,"height":10},"layers":[{"id":"f","type":"field","x":0,"y":0,"w":5,"h":5,"source":"$source"$extra}]}""").layout!!.layers[0] as Layer.Field

    @Test fun fieldValues() {
        // 1_700_000_000_000 = 2023-11-14 22:13:20 UTC = 2023-11-15 05:13 WIB
        assertEquals("11/15/2023", FieldText.display(field("date"), ctx))
        assertEquals("11/15/2023 5:13 AM", FieldText.display(field("datetime"), ctx))
        assertEquals("15/11/2023 05:13", FieldText.display(field("datetime", ""","format":"dd/MM/yyyy HH:mm""""), ctx))
        assertEquals("Wedding A&B", FieldText.display(field("eventName"), ctx))
        assertEquals("abc1234567", FieldText.display(field("sessionId"), ctx))
        assertEquals("c_1.jpg", FieldText.display(field("fileName"), ctx))
        assertEquals("sign here", FieldText.display(field("signature", ""","placeholder":"sign here""""), ctx))
    }

    @Test fun qrContent() {
        val l = LayoutParser.parse("""{"format":"boothlayout","formatVersion":1,"id":"x","name":"n","canvas":{"width":10,"height":10},"layers":[
            {"id":"a","type":"qr","x":0,"y":0,"w":5,"h":5},
            {"id":"b","type":"qr","x":0,"y":0,"w":5,"h":5,"content":"shareLink"},
            {"id":"c","type":"qr","x":0,"y":0,"w":5,"h":5,"content":"custom","value":"hello"}]}""").layout!!
        val q = l.layers.map { it as Layer.Qr }
        assertEquals("http://10.0.0.5:8080/s/tok", FieldText.qrContent(q[0], ctx))
        assertNull(FieldText.qrContent(q[1], ctx)) // no online link offline -> skip
        assertEquals("hello", FieldText.qrContent(q[2], ctx))
    }

    @Test fun qrMatrixRoundTrip() {
        val text = "WIFI:T:WPA;S:Booth;P:secret;;"
        val m = QrMatrix.encode(text, 'M', quietZone = 4)
        val inner = m.size - 8
        assertEquals(0, (inner - 21) % 4) // QR sizes are 21 + 4k
        for (i in 0 until m.size) { assertFalse(m[i, 0]); assertFalse(m[0, i]); assertFalse(m[m.size - 1, i]) }
        val bm = BitMatrix(inner)
        for (y in 0 until inner) for (x in 0 until inner) if (m[x + 4, y + 4]) bm.set(x, y)
        assertEquals(text, Decoder().decode(bm).text)
    }
}
