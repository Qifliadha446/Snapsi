package com.snapsi.booth.design

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.view.View
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.navigation.compose.rememberNavController
import androidx.compose.ui.graphics.asImageBitmap
import com.snapsi.booth.compose.LayoutPreviewRenderer
import com.snapsi.booth.core.layout.BuiltInLayouts
import com.snapsi.booth.core.layout.LayoutParser
import com.snapsi.booth.core.qr.WifiQr
import com.snapsi.booth.ui.components.QrCache
import com.snapsi.booth.core.event.DisclaimerConfig
import com.snapsi.booth.core.event.EventConfig
import com.snapsi.booth.core.filter.PhotoFilter
import com.snapsi.booth.core.print.PrintPhase
import com.snapsi.booth.core.qr.WifiConfig
import com.snapsi.booth.core.qr.WifiSecurity
import com.snapsi.booth.core.readiness.ReadyCheck
import com.snapsi.booth.data.repo.Event
import com.snapsi.booth.ui.capture.CameraChrome
import com.snapsi.booth.ui.capture.CameraPhase
import com.snapsi.booth.ui.capture.GateFlow
import com.snapsi.booth.ui.components.GuestScaffold
import com.snapsi.booth.ui.components.GuestTheme
import com.snapsi.booth.ui.components.GuestTitle
import com.snapsi.booth.ui.flow.PackageCard
import com.snapsi.booth.ui.flow.PackageChoiceContent
import com.snapsi.booth.ui.flow.PlayAgainContent
import com.snapsi.booth.ui.layout.ChoiceCard
import com.snapsi.booth.ui.layout.LayoutChoiceContent
import com.snapsi.booth.ui.layout.StripPlaceholder
import com.snapsi.booth.ui.payment.PaymentContent
import com.snapsi.booth.ui.pin.PinPad
import com.snapsi.booth.ui.review.PrintingContent
import com.snapsi.booth.ui.review.ReviewContent
import com.snapsi.booth.ui.sharing.DownloadQrContent
import com.snapsi.booth.ui.sharing.QrPairContent
import com.snapsi.booth.ui.staff.DashboardContent
import com.snapsi.booth.ui.staff.DashboardState
import com.snapsi.booth.ui.staff.EndEventContent
import com.snapsi.booth.ui.staff.EndStep
import com.snapsi.booth.ui.staff.PauseContent
import com.snapsi.booth.ui.staff.ReadinessContent
import com.snapsi.booth.ui.staff.ReadyRow
import com.snapsi.booth.ui.staff.StaffDest
import com.snapsi.booth.ui.staff.StaffScaffold
import com.snapsi.booth.ui.theme.BoothTheme
import com.snapsi.booth.ui.theme.SnapsiTheme
import com.snapsi.booth.ui.welcome.IdleContent
import com.snapsi.booth.core.readiness.EventCheck
import com.snapsi.booth.core.setup.SetupStep
import com.snapsi.booth.core.setup.StepStatus
import com.snapsi.booth.ui.setup.SetupStepContent
import com.snapsi.booth.ui.setup.SetupSummaryContent
import com.snapsi.booth.ui.setup.SummaryRow
import com.snapsi.booth.ui.staff.EventRow
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.Robolectric
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Plain application so the design check never starts the booth (database, printer, server). */
class DesignCheckApp : Application()

/**
 * V1 design check: renders every guest screen and the main staff screens with sample data at phone and tablet
 * sizes (Indonesian, the default language) into docs/design-check/<size>/<screen>.png. Each render must succeed.
 */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = DesignCheckApp::class)
class DesignCheckTest(private val size: String, private val qualifiers: String, private val fontScale: Float) {

    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}")
        fun sizes(): List<Array<Any>> = listOf(
            arrayOf("phone-360x800", "in-sw360dp-w360dp-h800dp-port-xhdpi", 1.0f),
            arrayOf("phone-360x800-font115", "in-sw360dp-w360dp-h800dp-port-xhdpi", 1.15f),
            // Phone polish round: Redmi Note 14 5G class phone (≈ 393 × 873 dp) at normal and large text.
            arrayOf("phone-393x873", "in-sw393dp-w393dp-h873dp-port-xxhdpi", 1.0f),
            arrayOf("phone-393x873-font130", "in-sw393dp-w393dp-h873dp-port-xxhdpi", 1.3f),
            arrayOf("tablet-600x960", "in-sw600dp-w600dp-h960dp-port-hdpi", 1.0f),
            arrayOf("tablet-768x1024", "in-sw768dp-w768dp-h1024dp-port-hdpi", 1.0f),
            arrayOf("tablet-800x1280", "in-sw800dp-w800dp-h1280dp-port-hdpi", 1.0f),
            arrayOf("tablet-800x1280-font130", "in-sw800dp-w800dp-h1280dp-port-hdpi", 1.3f),
        )

        private val outDir: File by lazy {
            // Unit tests run in the app module folder.
            val root = generateSequence(File("").absoluteFile) { it.parentFile }.first { File(it, "settings.gradle.kts").isFile }
            File(root, "docs/design-check")
        }
        private val noop: () -> Unit = {}
        private const val PAY_QR = "00020101021126570011ID.SNAPSI.SAMPLE5204581253033605802ID5906SNAPSI6007JAKARTA6304ABCD"
    }

    private fun shot(name: String, content: @Composable () -> Unit) {
        RuntimeEnvironment.setQualifiers(qualifiers)
        RuntimeEnvironment.setFontScale(fontScale)
        val controller = Robolectric.buildActivity(ComponentActivity::class.java).setup()
        val activity = controller.get()
        activity.setContent { SnapsiTheme { content() } }
        shadowOf(Looper.getMainLooper()).idle()
        val dm = activity.resources.displayMetrics
        val root: View = activity.window.decorView
        root.measure(View.MeasureSpec.makeMeasureSpec(dm.widthPixels, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(dm.heightPixels, View.MeasureSpec.EXACTLY))
        root.layout(0, 0, dm.widthPixels, dm.heightPixels)
        shadowOf(Looper.getMainLooper()).idle()
        val bmp = Bitmap.createBitmap(dm.widthPixels, dm.heightPixels, Bitmap.Config.ARGB_8888)
        root.draw(Canvas(bmp))
        val dir = File(outDir, size).apply { mkdirs() }
        File(dir, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        controller.pause().stop().destroy()
    }

    @Composable
    private fun FakeCamera() {
        val c = BoothTheme.colors
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(c.cameraScrim, c.camera, c.cameraScrim))))
    }

    /** Real previews of the three built-in layouts, rendered by the app's preview renderer (camera slots). */
    private fun builtInCards(): List<ChoiceCard> {
        val ctx = LayoutPreviewRenderer.sampleContext(null, now = 1_765_500_000_000L)
        return BuiltInLayouts.ALL.mapIndexed { i, (_, json) ->
            val layout = LayoutParser.parse(json).layout!!
            val bmp = LayoutPreviewRenderer.render(layout, null, ctx, 1000).asImageBitmap()
            ChoiceCard(
                layout.name, "${layout.shotCount} foto", bmp, layout.canvas.width.toFloat() / layout.canvas.height,
                favourite = i == 0, shots = layout.shotCount,
            )
        }
    }

    // ---- Guest screens ----

    @Test fun g01Idle() = shot("g01-idle") { IdleContent("", "", attract = true, background = null, onStart = noop) }

    @Test fun g01IdleMedia() = shot("g01b-idle-live-camera") {
        IdleContent("Pernikahan Ayu & Bima", "", attract = true, background = { FakeCamera() }, onStart = noop)
    }

    @Test fun g02Layout() {
        val cards = builtInCards()
        shot("g02-layout") { LayoutChoiceContent(cards, 0, {}, noop, noop) }
    }

    @Test fun g02LayoutMiddle() {
        val cards = builtInCards()
        shot("g02d-layout-middle") { LayoutChoiceContent(cards, 1, {}, noop, noop) }
    }

    @Test fun g02LayoutSingle() {
        val cards = builtInCards().take(1)
        shot("g02b-layout-single") { LayoutChoiceContent(cards, 0, {}, noop, noop) }
    }

    @Test fun g02LayoutLoading() = shot("g02c-layout-rendering") {
        // Previews still rendering: placeholder slots, never an empty white card.
        LayoutChoiceContent(listOf(ChoiceCard("strip klasik", "3 foto", shots = 3), ChoiceCard("grid 2×2", "4 foto", aspect = 0.75f, shots = 4)), 0, {}, noop, noop)
    }

    @Test fun g03Package() = shot("g03-package") {
        PackageChoiceContent(
            listOf(PackageCard("a", "1 strip", 1, 15_000), PackageCard("b", "2 strip", 2, 25_000, bestSeller = true), PackageCard("c", "3 strip", 3, 35_000)),
            showPrice = true, selectedId = "b", onSelect = {}, onBack = noop, onNext = noop,
        )
    }

    @Test fun g04Payment() {
        QrCache.getOrCreate(PAY_QR)
        g04Shot()
    }

    private fun g04Shot() = shot("g04-payment") {
        PaymentContent(
            "bayar dulu yuk", "Rp 25.000", "2 strip · cetak 2", PAY_QR,
            "SNAPSI BOOTH", { 287 }, vouchers = true, staffConfirm = true, onCancel = noop, onVoucher = noop, onStaffPaid = noop,
        )
    }

    @Test fun g05CameraTap() = shot("g05-camera-tap") {
        Box(Modifier.fillMaxSize()) {
            FakeCamera()
            CameraChrome(CameraPhase.TAP, shot = 1, total = 3, secondsLeft = 0, thumbs = listOf(null, null, null), showCancel = true, onCancel = noop, onTap = noop)
        }
    }

    @Test fun g06Countdown() = shot("g06-countdown") {
        Box(Modifier.fillMaxSize()) {
            FakeCamera()
            CameraChrome(CameraPhase.COUNTDOWN, shot = 2, total = 3, secondsLeft = 3, thumbs = listOf(null, null, null), showCancel = true, onCancel = noop, onTap = noop)
        }
    }

    @Test fun g06Consent() = shot("g06b-consent") {
        val e = Event("e", "Pernikahan Ayu & Bima", 0, 0, EventConfig(disclaimer = DisclaimerConfig(enabled = true, text = "Foto boleh dipakai untuk album acara.")))
        GuestTheme { GateFlow(e, onDone = { _, _, _ -> }, onDecline = noop) }
    }

    @Test fun g07Review() = shot("g07-review") {
        GuestTheme {
            ReviewContent(
                progress = { 0.7f }, busy = false, preview = { StripPlaceholder(Modifier.fillMaxHeight().aspectRatio(0.34f)) },
                filters = PhotoFilter.entries, currentFilter = PhotoFilter.entries.first(), onFilter = {},
                printLabel = "cetak 2 strip", onPrint = noop, manualPrint = null,
                retakeLabel = "foto ulang", onRetake = noop, continueLabel = null, onContinue = noop,
            )
        }
    }

    @Test fun g07Printing() = shot("g07b-printing") { PrintingContent(PrintPhase.PRINTING, 0.45f, noop, noop) }

    @Test fun g07PaperOut() = shot("g07c-printing-call-staff") { PrintingContent(PrintPhase.PAPER_OUT, 0f, noop, noop) }

    @Test fun g08DownloadQr() {
        // QR codes are encoded off the main thread in the app; pre-generate them here so the render is complete.
        QrCache.getOrCreate("http://192.168.1.20:8080/s/ab12cd34")
        QrCache.getOrCreate(WifiQr.payload(WifiConfig("Snapsi Booth", WifiSecurity.WPA, "fotobareng", false)))
        g08Shot()
    }

    private fun g08Shot() = shot("g08-download-qr") {
        DownloadQrContent("simpan fotomu", { 24 }, offline = true, onDone = noop, onDelete = noop) {
            QrPairContent("http://192.168.1.20:8080/s/ab12cd34", WifiConfig("Snapsi Booth", WifiSecurity.WPA, "fotobareng", false))
        }
    }

    @Test fun g09PlayAgain() = shot("g09-play-again") { PlayAgainContent({ 42 }, 60, "2 strip · Rp 25.000", noop, noop, noop) }

    @Test fun g10Pause() = shot("g10-pause") { PauseContent(onTap = noop) }

    // ---- Staff screens ----

    @Test fun s01Dashboard() = shot("s01-dashboard") {
        StaffScaffold(rememberNavController(), "Dasbor staf", StaffDest.HOME, onBack = null) { m ->
            DashboardContent(
                DashboardState(
                    "Pernikahan Ayu & Bima", "12 Desember 2026", listOf("x" to "Ulang tahun Raka"),
                    sessionsToday = 37, revenueToday = 925_000, stripsToday = 61, stripsLeft = 12,
                    readiness = listOf(ReadyRow(ReadyCheck.PRINTER, true, "Terhubung"), ReadyRow(ReadyCheck.TEST_PRINT, false, "Belum ada tes cetak hari ini")),
                    setupDone = 7, setupComplete = false, setupMissing = "Pembayaran",
                    eventReadiness = listOf(
                        EventRow(EventCheck.NAME, com.snapsi.booth.core.readiness.CheckState.OK, "Snapsi x Ayu & Bima"),
                        EventRow(EventCheck.QRIS, com.snapsi.booth.core.readiness.CheckState.PROBLEM, "Tamu membayar tapi belum ada QRIS yang valid"),
                        EventRow(EventCheck.SURVEY, com.snapsi.booth.core.readiness.CheckState.OPTIONAL, "Belum diatur"),
                    ),
                ),
                onSwitch = {}, onNewEvent = noop, onStart = noop, onReadiness = noop, onTile = {}, onMedia = noop, onSlideshow = noop, onEndEvent = noop, modifier = m,
            )
        }
    }

    @Test fun s02Readiness() = shot("s02-readiness") {
        StaffScaffold(rememberNavController(), "Cek kesiapan", StaffDest.READY, onBack = noop) { m ->
            ReadinessContent(
                eventRows = listOf(
                    EventRow(EventCheck.NAME, com.snapsi.booth.core.readiness.CheckState.OK, "Snapsi x Ayu & Bima"),
                    EventRow(EventCheck.LAYOUTS, com.snapsi.booth.core.readiness.CheckState.OK, "2 layout dipilih"),
                    EventRow(EventCheck.PACKAGES, com.snapsi.booth.core.readiness.CheckState.OK, "Sudah dipilih"),
                    EventRow(EventCheck.QRIS, com.snapsi.booth.core.readiness.CheckState.PROBLEM, "Tamu membayar tapi belum ada QRIS yang valid"),
                    EventRow(EventCheck.IDLE, com.snapsi.booth.core.readiness.CheckState.SKIPPED, "dilewati"),
                    EventRow(EventCheck.SURVEY, com.snapsi.booth.core.readiness.CheckState.OPTIONAL, "Belum diatur"),
                ),
                rows = listOf(
                    ReadyRow(ReadyCheck.PRINTER, true, "Terhubung"),
                    ReadyRow(ReadyCheck.TEST_PRINT, false, "Belum ada tes cetak hari ini — ketuk perbaiki untuk mencetak"),
                    ReadyRow(ReadyCheck.PAPER, true, "Sekitar 84 strip tersisa · Rol cadangan: 2"),
                    ReadyRow(ReadyCheck.WIFI, false, "Tes unduh gagal"),
                    ReadyRow(ReadyCheck.CAMERA, true, "2 kamera ditemukan"),
                    ReadyRow(ReadyCheck.STORAGE, true, "23 GB kosong"),
                    ReadyRow(ReadyCheck.BATTERY, true, "78 % • mengisi"),
                ),
                loading = false, message = null, onFix = {}, onStart = noop, modifier = m,
            )
        }
    }

    // ---- 1.1.0 "Siapkan acara" (guided per-event setup) ----

    @Test fun s05SetupName() = shot("s05-setup-1-name") {
        StaffScaffold(rememberNavController(), "Siapkan acara", null, onBack = noop) { m ->
            SetupStepContent(
                index = 1, total = 10, title = "Nama acara",
                help = "Nama yang dilihat staf di daftar acara dan laporan. Tanggal dan lokasi membantu menemukan acara nanti.",
                required = true, current = listOf("Snapsi x Ayu & Bima", "Tanggal: Sabtu, 12 Desember 2026", "Lokasi: Gedung Serbaguna Bandung"),
                problem = null, editing = false, onUse = noop, onEdit = noop, onCloseEditor = noop, onBack = noop, onSkip = null, onNext = noop, modifier = m,
            )
        }
    }

    @Test fun s05SetupLayouts() {
        val cards = builtInCards()
        shot("s05b-setup-2-layouts") {
            StaffScaffold(rememberNavController(), "Siapkan acara", null, onBack = noop) { m ->
                SetupStepContent(
                    index = 2, total = 10, title = "Template & frame",
                    help = "Layout strip yang bisa dipilih tamu (minimal 1). Impor frame sendiri (PNG/JPG) juga di sini.",
                    required = true, current = listOf("2 layout dipilih"),
                    problem = null, editing = false, onUse = noop, onEdit = noop, onCloseEditor = noop, onBack = noop, onSkip = null, onNext = noop, modifier = m,
                    preview = {
                        com.snapsi.booth.ui.setup.LayoutPreviews(cards.take(2).map { c ->
                            com.snapsi.booth.ui.setup.LayoutPreview(c.title, c.aspect) { im ->
                                c.preview?.let { androidx.compose.foundation.Image(it, null, im, contentScale = androidx.compose.ui.layout.ContentScale.Fit) }
                            }
                        })
                    },
                )
            }
        }
    }

    /** A step already confirmed: "✓ Sudah dipakai" + Ubah, and only "Lanjut" at the bottom. */
    @Test fun s05SetupConfirmed() = shot("s05e-setup-7-confirmed") {
        StaffScaffold(rememberNavController(), "Siapkan acara", null, onBack = noop) { m ->
            SetupStepContent(
                index = 7, total = 10, title = "Suara",
                help = "Suara hitung mundur, suara rana dan musik idle. Pakai tombol tes di Ubah.",
                required = false, current = listOf("Hitung mundur: suara (Indonesia)", "Suara rana: aktif", "Musik idle: tidak ada file"),
                problem = null, editing = false, onUse = noop, onEdit = noop, onCloseEditor = noop, onBack = noop, onSkip = noop, onNext = noop,
                confirmed = true, modifier = m,
            )
        }
    }

    @Test fun s05SetupPackages() = shot("s05c-setup-4-packages") {
        StaffScaffold(rememberNavController(), "Siapkan acara", null, onBack = noop) { m ->
            SetupStepContent(
                index = 4, total = 10, title = "Paket & harga",
                help = "Yang didapat tamu: 1 sampai 3 paket (nama, harga, jumlah cetak). Pilih berbayar atau gratis.",
                required = true, current = listOf("Berbayar dengan QRIS", "1 strip · Rp 15.000 · cetak 1", "2 strip · Rp 25.000 · cetak 2", "3 strip · Rp 35.000 · cetak 3"),
                problem = null, editing = false, onUse = noop, onEdit = noop, onCloseEditor = noop, onBack = noop, onSkip = null, onNext = noop, modifier = m,
                preview = {
                    androidx.compose.foundation.layout.Row(horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(androidx.compose.ui.unit.Dp(8f))) {
                        androidx.compose.material3.FilterChip(true, {}, label = { Text("Berbayar (QRIS)") })
                        androidx.compose.material3.FilterChip(false, {}, label = { Text("Gratis") })
                    }
                },
            )
        }
    }

    @Test fun s05SetupSummary() = shot("s05d-setup-10-summary") {
        StaffScaffold(rememberNavController(), "Siapkan acara", null, onBack = noop) { m ->
            SetupSummaryContent(
                rows = listOf(
                    SummaryRow(SetupStep.NAME, StepStatus.DONE, "Snapsi x Ayu & Bima"),
                    SummaryRow(SetupStep.LAYOUTS, StepStatus.DONE, "2 layout dipilih"),
                    SummaryRow(SetupStep.TEXTS, StepStatus.SKIPPED, "Judul: Snapsi x Ayu & Bima"),
                    SummaryRow(SetupStep.PACKAGES, StepStatus.DONE, "Berbayar dengan QRIS"),
                    SummaryRow(SetupStep.PAYMENT, StepStatus.MISSING, "Belum ada QRIS di tablet ini"),
                    SummaryRow(SetupStep.IDLE, StepStatus.DONE, "Tampilan: Gambar"),
                    SummaryRow(SetupStep.SOUND, StepStatus.DONE, "Hitung mundur: suara (Indonesia)"),
                    SummaryRow(SetupStep.SURVEY, StepStatus.SKIPPED, "Persetujuan: mati"),
                    SummaryRow(SetupStep.FLOW, StepStatus.TODO, "Layar lihat hasil: mati"),
                ),
                done = 7, total = 10, onJump = {}, onSave = noop, onBack = noop, modifier = m,
            )
        }
    }

    @Test fun s03EndEvent() = shot("s03-end-event") {
        StaffScaffold(rememberNavController(), "Selesai acara", null, onBack = noop) { m ->
            EndEventContent(
                listOf(
                    EndStep("Laporan acara", "Sesi, pendapatan, cetakan dan kertas; simpan sebagai PDF atau CSV.", true, "Buka"),
                    EndStep("Backup", "Simpan semua foto, catatan, layout dan file media acara ini dalam satu zip.", false, "Buka"),
                    EndStep("Keluar kiosk", "Matikan penyematan layar agar tablet bisa dipakai biasa.", false, "Keluar kiosk"),
                    EndStep("Hapus foto acara", "Hapus foto acara ini dari tablet setelah backup (PIN).", false, "Hapus", optional = true),
                ),
                onStep = {}, onFinish = noop, finishEnabled = true, modifier = m,
            )
        }
    }

    @Test fun s04PinPad() = shot("s04-pin-pad") {
        GuestScaffold {
            GuestTitle("masukkan PIN staf")
            Text("● ● ● ○", style = BoothTheme.type.guestTitle, color = BoothTheme.colors.onGuest)
            PinPad(onDigit = {}, onBackspace = noop)
        }
    }
}
