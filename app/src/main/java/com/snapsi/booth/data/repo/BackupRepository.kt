package com.snapsi.booth.data.repo

import com.snapsi.booth.AppContainer
import com.snapsi.booth.core.backup.BackupEntry
import com.snapsi.booth.core.backup.BackupZip
import com.snapsi.booth.core.csv.Csv
import com.snapsi.booth.core.event.EventConfig
import com.snapsi.booth.core.report.EventReports
import com.snapsi.booth.core.survey.AnswerRow
import com.snapsi.booth.core.survey.SurveyRules
import com.snapsi.booth.data.files.AppLog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.time.ZoneId

/** What goes into an end-of-event backup (Round D5). */
data class BackupContents(val eventName: String, val entries: List<BackupEntry>, val photoFiles: Int, val totalBytes: Long)

class BackupRepository(private val container: AppContainer) {
    /** Photos/strips/animations (the event's media folder) + every record as CSV + the event settings as JSON. */
    suspend fun contents(eventId: String, csvFiles: suspend () -> List<File>): BackupContents = withContext(Dispatchers.IO) {
        val db = container.db
        val event = container.events.get(eventId) ?: error("Event not found")
        val mediaRoot = container.files.eventMedia(eventId)
        val media = BackupZip.folder(mediaRoot, "media")
        fun zipPath(path: String?): String? {
            if (path == null) return null
            val f = File(path)
            return if (f.path.startsWith(mediaRoot.path)) "media/" + f.relativeTo(mediaRoot).invariantSeparatorsPath else null
        }
        val sessions = db.sessions().forEvent(eventId)
        val mediaRows = db.media().forEvent(eventId)
        val prints = db.printUsage().forEvent(eventId)
        val vouchers = db.vouchers().forEvent(eventId)
        val survey = db.survey().forEvent(eventId)
        val records = mutableListOf<BackupEntry>()
        records += BackupEntry.Text(
            "records/sessions.csv",
            Csv.write(
                listOf("id", "layout", "mode", "state", "shots", "payment", "retakes", "package", "package_price_idr", "package_prints", "created_at", "updated_at"),
                sessions.sortedBy { it.createdAt }.map {
                    listOf(it.id, it.layoutId, it.mode, it.state, it.shotCount.toString(), it.paymentId, it.retakeCount.toString(), it.packageName,
                        it.packagePrice.toString(), it.packagePrints.toString(), Csv.time(it.createdAt), Csv.time(it.updatedAt))
                },
            ),
        )
        records += BackupEntry.Text(
            "records/media.csv",
            Csv.write(
                listOf("session", "kind", "file_name", "file_in_backup", "width", "height", "bytes", "shot", "deleted", "captured_at"),
                mediaRows.sortedBy { it.createdAt }.map {
                    listOf(it.sessionId, it.kind, it.fileName, zipPath(it.path), it.width.toString(), it.height.toString(), it.sizeBytes.toString(),
                        it.shotIndex.toString(), it.deleted.toString(), Csv.time(it.captureTime))
                },
            ),
        )
        records += BackupEntry.Text(
            "records/print_usage.csv",
            Csv.write(listOf("session", "record", "copies", "paper_mm", "at"), prints.map { listOf(it.sessionId, it.recordId, it.sheets.toString(), it.paperMm.toString(), Csv.time(it.at)) }),
        )
        records += BackupEntry.Text(
            "records/vouchers.csv",
            Csv.write(listOf("code", "uses_total", "uses_left", "prints", "expires_at", "created_at"),
                vouchers.map { listOf(it.code, it.usesTotal.toString(), it.usesLeft.toString(), it.prints.toString(), Csv.time(it.expiresAt), Csv.time(it.createdAt)) }),
        )
        if (survey.isNotEmpty()) {
            records += BackupEntry.Text("records/survey.csv", SurveyRules.csv(survey.map { AnswerRow(it.id, it.at, it.sessionId, it.mediaFileName, it.question, it.answer) }))
        }
        // shares.csv and payments.csv exactly as Settings → Records exports them.
        runCatching { csvFiles() }.onFailure { AppLog.w("Backup", "Records CSV failed", it) }.getOrDefault(emptyList())
            .forEach { records += BackupEntry.Text("records/" + it.name, it.readText()) }
        val data = container.reports.load(eventId)
        records += BackupEntry.Text(
            "records/report.csv",
            EventReports.csv(EventReports.build(event.name, data.sessions, data.payments, data.prints, null, ZoneId.systemDefault())),
        )
        records += BackupEntry.Text("event.json", EventConfig.encode(event.config))
        records += BackupEntry.Text(
            "README.txt",
            "Snapsi backup of \"${event.name}\" (${Csv.time(System.currentTimeMillis())}).\r\n" +
                "media/originals: camera photos; media/composites: printed strips and shared photos; media/animations: GIF/boomerang;\r\n" +
                "records/*.csv: sessions, media, payments, shares, prints, vouchers, survey and the event report (UTF-8, open in a spreadsheet);\r\n" +
                "layouts/: the event layouts and frames; eventfiles/: idle video, music and voice files;\r\n" +
                "event.json: the event settings.\r\n",
        )
        // V1: the event's own layouts/frames and its idle video, music and voice files, so the event can be rebuilt.
        val design = mutableListOf<BackupEntry>()
        event.config.layouts.layoutIds.distinct().forEach { lid ->
            val l = db.layouts().get(lid) ?: return@forEach
            design += BackupZip.folder(File(l.folder), "layouts/" + lid.take(40).replace(Regex("[^A-Za-z0-9._-]"), "_"))
        }
        design += BackupZip.folder(container.files.eventFiles(eventId), "eventfiles")
        val all = media + design + records
        BackupContents(event.name, all, media.count { it.name.startsWith("media/originals/") || it.name.startsWith("media/composites/") }, BackupZip.totalBytes(all))
    }
}
