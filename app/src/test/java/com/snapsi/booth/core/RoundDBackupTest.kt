package com.snapsi.booth.core

import com.snapsi.booth.core.backup.BackupCancelled
import com.snapsi.booth.core.backup.BackupEntry
import com.snapsi.booth.core.backup.BackupZip
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipInputStream

/** Round D5: end-of-event backup zip. */
class RoundDBackupTest {
    @get:Rule val tmp = TemporaryFolder()

    private fun mediaFolder(): File {
        val root = tmp.newFolder("event1")
        File(root, "originals").mkdirs()
        File(root, "composites").mkdirs()
        File(root, "originals/IMG_1.jpg").writeBytes(ByteArray(150_000) { (it % 251).toByte() })
        File(root, "originals/IMG_2.jpg").writeBytes(ByteArray(10) { 7 })
        File(root, "composites/strip_1.jpg").writeBytes(ByteArray(80_000) { (it % 13).toByte() })
        return root
    }

    private fun unzip(bytes: ByteArray): Map<String, ByteArray> {
        val out = LinkedHashMap<String, ByteArray>()
        ZipInputStream(ByteArrayInputStream(bytes)).use { z ->
            while (true) {
                val e = z.nextEntry ?: break
                out[e.name] = z.readBytes()
            }
        }
        return out
    }

    @Test fun folderEntriesAreRelativeAndSorted() {
        val entries = BackupZip.folder(mediaFolder(), "media")
        assertEquals(listOf("media/composites/strip_1.jpg", "media/originals/IMG_1.jpg", "media/originals/IMG_2.jpg"), entries.map { it.name })
        assertEquals(230_010L, BackupZip.totalBytes(entries))
        assertTrue(BackupZip.folder(File(tmp.root, "missing"), "media").isEmpty())
    }

    @Test fun zipHoldsEveryFileAndReportsProgress() {
        val root = mediaFolder()
        val entries = BackupZip.folder(root, "media") + BackupEntry.Text("records/sessions.csv", "id\r\ns1\r\n") + BackupEntry.Text("README.txt", "hello")
        val total = BackupZip.totalBytes(entries)
        var last = 0L
        var calls = 0
        val bytes = ByteArrayOutputStream().also { out ->
            BackupZip.write(entries, out, onProgress = { done, t ->
                assertEquals(total, t)
                assertTrue(done >= last)
                last = done
                calls++
            })
        }.toByteArray()
        assertEquals(total, last)
        assertTrue(calls >= entries.size)
        val files = unzip(bytes)
        assertEquals(entries.map { it.name }, files.keys.toList())
        assertTrue(File(root, "originals/IMG_1.jpg").readBytes().contentEquals(files.getValue("media/originals/IMG_1.jpg")))
        assertEquals("hello", String(files.getValue("README.txt")))
    }

    @Test fun duplicateNamesGetANumber() {
        val bytes = ByteArrayOutputStream().also {
            BackupZip.write(listOf(BackupEntry.Text("a/x.csv", "1"), BackupEntry.Text("a/x.csv", "2"), BackupEntry.Text("a/x.csv", "3"), BackupEntry.Text("noext", "4"), BackupEntry.Text("noext", "5")), it)
        }.toByteArray()
        assertEquals(listOf("a/x.csv", "a/x-2.csv", "a/x-3.csv", "noext", "noext-2"), unzip(bytes).keys.toList())
    }

    @Test(expected = BackupCancelled::class) fun cancelStops() {
        val entries = BackupZip.folder(mediaFolder(), "media")
        var n = 0
        BackupZip.write(entries, ByteArrayOutputStream(), cancelled = { n++ > 1 })
    }

    @Test fun fileNameIsSafe() {
        val at = java.util.GregorianCalendar(2026, 11, 9, 12, 0).timeInMillis
        assertEquals("snapsi-backup-Rina_Dimas_Wedding-2026-12-09.zip", BackupZip.fileName("Rina & Dimas / Wedding", at))
        assertEquals("snapsi-backup-event-2026-12-09.zip", BackupZip.fileName("✨✨", at))
    }
}
