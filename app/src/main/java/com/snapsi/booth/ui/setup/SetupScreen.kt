package com.snapsi.booth.ui.setup

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.navigation.NavHostController
import com.snapsi.booth.R
import com.snapsi.booth.core.event.EventConfig
import com.snapsi.booth.core.event.EventDates
import com.snapsi.booth.core.event.IdleMode
import com.snapsi.booth.core.event.PaymentMode
import com.snapsi.booth.core.event.VoiceLanguage
import com.snapsi.booth.core.money.Idr
import com.snapsi.booth.core.qris.Qris
import com.snapsi.booth.core.qris.QrisResult
import com.snapsi.booth.core.setup.EventSetup
import com.snapsi.booth.core.setup.SetupFacts
import com.snapsi.booth.core.setup.SetupStep
import com.snapsi.booth.data.db.LayoutEntity
import com.snapsi.booth.data.repo.Event
import com.snapsi.booth.ui.capture.AsyncThumb
import com.snapsi.booth.ui.components.FormColumn
import com.snapsi.booth.ui.components.SectionCard
import com.snapsi.booth.ui.components.SwitchRow
import com.snapsi.booth.ui.components.appContainer
import com.snapsi.booth.ui.nav.Routes
import com.snapsi.booth.ui.nav.resetTo
import com.snapsi.booth.ui.staff.StaffScaffold
import kotlinx.coroutines.launch

/**
 * 1.1.0 "Siapkan acara" (D162): a guided, per-event setup for staff who never tested the app. Each step shows the
 * current value ("Pakai ini") or opens the existing editor inline ("Ubah"); every confirmed step is saved at once,
 * so leaving mid-way keeps progress and reopening resumes at the first unfinished step. Staff only.
 *
 * [startKey]: a step key to open (from "perbaiki" in Cek kesiapan), blank = resume. [fresh]: a new event — show
 * "Mulai baru / Salin dari acara sebelumnya" first.
 */
@Composable
fun SetupScreen(nav: NavHostController, eventId: String, startKey: String, fresh: Boolean) {
    val container = appContainer()
    val scope = rememberCoroutineScope()
    val event by remember(eventId) { container.events.observe(eventId) }.collectAsState(initial = null)
    val events by container.events.events.collectAsState(initial = emptyList())
    val device by container.settings.state.collectAsState(initial = null)
    var facts by remember { mutableStateOf<SetupFacts?>(null) }
    var showStart by rememberSaveable { mutableStateOf(fresh) }
    var stepKey by rememberSaveable { mutableStateOf(SetupStep.byKey(startKey)?.key) }
    var editing by rememberSaveable { mutableStateOf(false) }
    var testQr by remember { mutableStateOf(false) }
    var qrisTick by remember { mutableStateOf(0) }

    // The guide works on the event staff will run: make it the active one (frames and readiness use the active event).
    LaunchedEffect(eventId) { container.events.setActive(eventId) }
    LaunchedEffect(event, qrisTick) { event?.let { facts = container.setupFacts(it) } }
    val layouts by produceState(emptyList<LayoutEntity>(), event?.config?.layouts?.layoutIds) {
        value = event?.let { runCatching { container.layouts.forEvent(it) }.getOrDefault(emptyList()) }.orEmpty()
    }
    val qris by produceState<com.snapsi.booth.core.qris.QrisInfo?>(null, facts) {
        value = container.qrisPayload()?.let { (Qris.validate(it) as? QrisResult.Valid)?.info }
    }

    val e = event
    val f = facts
    val title = stringResource(R.string.g11_setup_title)
    if (e == null || f == null) {
        StaffScaffold(nav, title, null, onBack = { nav.popBackStack() }) { m ->
            Box(m.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        }
        return
    }
    val c = e.config
    val step = SetupStep.byKey(stepKey) ?: EventSetup.resumeStep(c, f)
    val index = EventSetup.STEPS.indexOf(step)
    val total = EventSetup.STEPS.size

    fun goTo(s: SetupStep, cfg: EventConfig = c, fa: SetupFacts = f) {
        stepKey = s.key
        // A required step whose facts aren't there yet opens its editor straight away.
        editing = EventSetup.isRequired(s, cfg) && !EventSetup.factsOk(s, cfg, fa)
    }
    LaunchedEffect(Unit) { if (stepKey == null) goTo(step) else editing = EventSetup.isRequired(step, c) && !EventSetup.factsOk(step, c, f) }

    fun next(from: SetupStep) = EventSetup.STEPS.getOrNull(EventSetup.STEPS.indexOf(from) + 1)
    fun confirmAndNext() {
        scope.launch {
            val cur = container.events.get(eventId) ?: return@launch
            val fa = container.setupFacts(cur)
            facts = fa
            if (!EventSetup.canConfirm(step, cur.config, fa)) { editing = true; return@launch }
            container.events.updateConfig(eventId) { EventSetup.confirm(it, step) }
            next(step)?.let { goTo(it, cur.config, fa) }
        }
    }
    fun skip() {
        scope.launch {
            container.events.updateConfig(eventId) { EventSetup.skip(it, step) }
            next(step)?.let { goTo(it) }
        }
    }
    fun back() {
        when {
            editing && EventSetup.factsOk(step, c, f) -> editing = false
            index > 0 -> goTo(EventSetup.STEPS[index - 1])
            fresh && !showStart -> showStart = true
            else -> if (!nav.popBackStack()) nav.resetTo(Routes.DASHBOARD)
        }
    }
    BackHandler(enabled = !showStart) { back() }

    StaffScaffold(nav, title, null, onBack = { if (showStart) { if (!nav.popBackStack()) nav.resetTo(Routes.DASHBOARD) } else back() }) { m ->
        when {
            showStart -> SetupStartContent(
                e.name, events.filter { it.id != eventId }.map { it.id to it.name },
                onFresh = { showStart = false; goTo(SetupStep.NAME) },
                onCopy = { src ->
                    scope.launch {
                        container.events.copySetup(src, eventId)
                        val cur = container.events.get(eventId) ?: return@launch
                        val fa = container.setupFacts(cur)
                        facts = fa
                        showStart = false
                        goTo(SetupStep.NAME, cur.config, fa)
                    }
                },
                modifier = m,
            )
            step == SetupStep.SUMMARY -> SetupSummaryContent(
                rows = EventSetup.STEPS.filter { it != SetupStep.SUMMARY }.map { s ->
                    SummaryRow(s, EventSetup.status(s, c, f), stepLines(s, e, f, layouts, qris, device).firstOrNull().orEmpty())
                },
                done = EventSetup.doneCount(c, f), total = total,
                onJump = { goTo(it) },
                onSave = {
                    scope.launch {
                        container.events.updateConfig(eventId) { EventSetup.confirm(it, SetupStep.SUMMARY) }
                        nav.navigate(Routes.READINESS) { popUpTo(Routes.SETUP) { inclusive = true } }
                    }
                },
                onBack = { back() },
                modifier = m,
            )
            else -> SetupStepContent(
                index = index + 1, total = total,
                title = stringResource(stepTitle(step)), help = stringResource(stepHelp(step)),
                required = EventSetup.isRequired(step, c),
                current = stepLines(step, e, f, layouts, qris, device),
                problem = if (EventSetup.isRequired(step, c) && !EventSetup.factsOk(step, c, f)) stringResource(problemText(step)) else null,
                editing = editing,
                onUse = { confirmAndNext() },
                onEdit = { editing = true },
                onCloseEditor = { editing = false; qrisTick++ },
                onBack = if (index > 0 || fresh) ({ back() }) else null,
                onSkip = if (!EventSetup.isRequired(step, c)) ({ skip() }) else null,
                // "Pakai ini" confirms and goes on; "Lanjut" only appears once the step is confirmed, and just moves on.
                onNext = { next(step)?.let { goTo(it) } },
                confirmed = EventSetup.status(step, c, f) == com.snapsi.booth.core.setup.StepStatus.DONE,
                preview = stepPreview(step, e, layouts, qris != null, onTestQr = { testQr = true }),
                editor = { StepEditor(step, e, nav) },
                modifier = m,
            )
        }
    }
    if (testQr) TestQrDialog(e, onClose = { testQr = false })
}

private fun problemText(s: SetupStep): Int = when (s) {
    SetupStep.NAME -> R.string.g11_name_problem
    SetupStep.LAYOUTS -> R.string.g11_layouts_problem
    SetupStep.PAYMENT -> R.string.g11_payment_problem
    else -> R.string.g11_problem_generic
}

/** The CURRENT value of a step as short lines. */
@Composable
internal fun stepLines(
    s: SetupStep, e: Event, f: SetupFacts, layouts: List<LayoutEntity>,
    qris: com.snapsi.booth.core.qris.QrisInfo?, device: com.snapsi.booth.data.settings.DeviceState?,
): List<String> {
    val c = e.config
    val on = stringResource(R.string.g11_on)
    val off = stringResource(R.string.g11_off)
    val dash = stringResource(R.string.g11_empty)
    return when (s) {
        SetupStep.NAME -> listOfNotNull(
            if (EventSetup.nameValid(f.name)) f.name else stringResource(R.string.g11_name_none),
            stringResource(R.string.g11_line_date, EventDates.label(c.date, LocalConfiguration.current.locales[0]) ?: stringResource(R.string.v1_event_date_none)),
            c.location.takeIf { it.isNotBlank() }?.let { stringResource(R.string.g11_line_location, it) },
        )
        // The names are shown under the large previews.
        SetupStep.LAYOUTS -> listOf(stringResource(R.string.g11_layouts_count, layouts.size))
        SetupStep.TEXTS -> listOf(
            stringResource(R.string.g11_line_title, c.texts.eventTitle.ifBlank { f.name }),
            stringResource(R.string.g11_line_couple, c.texts.coupleNames.ifBlank { dash }),
            stringResource(R.string.g11_line_hashtag, c.texts.hashtag.ifBlank { dash }),
            stringResource(R.string.g11_line_dateformat, c.texts.dateFormat.ifBlank { stringResource(R.string.g11_layout_default) }),
        )
        SetupStep.PACKAGES -> {
            val free = c.payment.mode == PaymentMode.OFF
            listOf(stringResource(if (free) R.string.g11_packages_free_line else R.string.g11_packages_paid_line)) + c.flow.packages.map { p ->
                if (free || p.price == 0L) stringResource(R.string.g11_package_line_free, p.name, p.prints)
                else stringResource(R.string.g11_package_line_paid, p.name, Idr.format(p.price), p.prints)
            }
        }
        SetupStep.PAYMENT -> if (!EventSetup.paid(c)) listOf(stringResource(R.string.g11_payment_free)) else listOfNotNull(
            qris?.let { stringResource(R.string.g11_payment_qris, it.merchantName, it.merchantCity) } ?: stringResource(R.string.g11_payment_qris_none),
            stringResource(if (c.payment.vouchersEnabled) R.string.g11_payment_vouchers_on else R.string.g11_payment_vouchers_off),
        )
        SetupStep.IDLE -> {
            val mode = stringResource(R.string.g11_line_idle_mode, stringResource(com.snapsi.booth.ui.settings.idleModeLabel(c.idle.mode)))
            val detail = when (c.idle.mode) {
                IdleMode.VIDEO -> appContainer().eventFiles.file(e.id, c.idle.videoFile)?.let { stringResource(R.string.g11_idle_video_line, (it.length() / (1024 * 1024)).toInt()) }
                    ?: stringResource(R.string.g11_idle_video_missing)
                IdleMode.IMAGE -> if (appContainer().eventFiles.file(e.id, c.idle.imageFile) != null)
                    stringResource(R.string.g11_idle_image_line, stringResource(if (c.idle.imageFill) R.string.g11_idle_image_fill else R.string.g11_idle_image_fit))
                else stringResource(R.string.g11_idle_image_none)
                else -> null
            }
            listOfNotNull(mode, detail, c.welcome.title.takeIf { it.isNotBlank() })
        }
        SetupStep.SOUND -> if (!c.sound.enabled) listOf(stringResource(R.string.g11_sound_off)) else listOf(
            when {
                !c.sound.countdownVoice -> stringResource(R.string.g11_sound_voice_off)
                c.sound.voiceFile != null -> stringResource(R.string.g11_sound_voice_rec)
                else -> stringResource(R.string.g11_sound_voice_tts, if (c.sound.voiceLanguage == VoiceLanguage.ID) "Indonesia" else "English")
            },
            stringResource(R.string.g11_sound_shutter, if (c.capture.shutterSound) on else off),
            stringResource(R.string.g11_sound_music, if (c.sound.idleMusic && c.sound.musicFile != null) on else stringResource(R.string.g11_music_none)),
        )
        SetupStep.SURVEY -> listOf(
            stringResource(R.string.g11_survey_consent, if (c.disclaimer.enabled) on else off),
            if (c.survey.active) stringResource(R.string.g11_survey_questions, c.survey.questions.count { it.text.isNotBlank() }) else stringResource(R.string.g11_survey_off),
        )
        SetupStep.FLOW -> {
            val unlimited = stringResource(R.string.g11_unlimited)
            val extra = device?.maxExtraPrints ?: com.snapsi.booth.core.print.PrintLimits.DEFAULT_MAX_EXTRA
            val staff = device?.maxStaffReprints ?: com.snapsi.booth.core.print.PrintLimits.DEFAULT_MAX_STAFF_REPRINTS
            listOf(
                stringResource(R.string.g11_flow_review, if (c.flow.review) on else off),
                if (c.sharing.retakeEnabled) stringResource(R.string.g11_flow_retake, c.sharing.retakesPerSession) else stringResource(R.string.g11_flow_retake_off),
                stringResource(R.string.g11_flow_anim, if (c.flow.animationModes) on else off),
                stringResource(R.string.g11_flow_timers, c.flow.qrScreenSec, c.flow.playAgainSec),
                stringResource(R.string.g11_flow_limits, if (extra == 0) unlimited else extra.toString(), if (staff == 0) unlimited else staff.toString()),
            )
        }
        SetupStep.SUMMARY -> emptyList()
    }
}

/** Extra content in the "Sekarang" card: layout thumbnails, the paid/free choice, the QR test, the idle image. */
@Composable
private fun stepPreview(s: SetupStep, e: Event, layouts: List<LayoutEntity>, qrisOk: Boolean, onTestQr: () -> Unit): (@Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit)? {
    val container = appContainer()
    val scope = rememberCoroutineScope()
    val c = e.config
    return when (s) {
        // Large previews with the name under each (2 per row on tablets, swipeable on phones).
        SetupStep.LAYOUTS -> if (layouts.isEmpty()) null else ({
            LayoutPreviews(layouts.map { l ->
                LayoutPreview(l.name, l.width.toFloat() / l.height.coerceAtLeast(1)) { m -> AsyncThumb(l.thumbPath, m, ContentScale.Fit, maxPx = 1200) }
            })
        })
        SetupStep.PACKAGES -> ({
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(c.payment.mode == PaymentMode.STATIC_QRIS, {
                    scope.launch { container.events.updateConfig(e.id) { it.copy(payment = it.payment.copy(mode = PaymentMode.STATIC_QRIS)) } }
                }, label = { Text(stringResource(R.string.g11_pay_paid)) })
                FilterChip(c.payment.mode == PaymentMode.OFF, {
                    scope.launch { container.events.updateConfig(e.id) { it.copy(payment = it.payment.copy(mode = PaymentMode.OFF)) } }
                }, label = { Text(stringResource(R.string.g11_pay_free)) })
            }
        })
        SetupStep.PAYMENT -> if (EventSetup.paid(c) && qrisOk) ({
            OutlinedButton(onClick = onTestQr) { Text(stringResource(R.string.g11_payment_test)) }
        }) else null
        SetupStep.IDLE -> container.eventFiles.file(e.id, c.idle.imageFile)?.takeIf { c.idle.mode == IdleMode.IMAGE }?.let { img ->
            ({ AsyncThumb(img.path, Modifier.width(120.dp).aspectRatio(9f / 16f), if (c.idle.imageFill) ContentScale.Crop else ContentScale.Fit) })
        }
        else -> null
    }
}

/** "Ubah": the existing editor of the step, inline. */
@Composable
private fun StepEditor(s: SetupStep, e: Event, nav: NavHostController) {
    val container = appContainer()
    val scope = rememberCoroutineScope()
    val update: ((EventConfig) -> EventConfig) -> Unit = { t -> scope.launch { container.events.updateConfig(e.id, t) } }
    when (s) {
        SetupStep.NAME -> NameStepEditor(e, update)
        SetupStep.LAYOUTS -> com.snapsi.booth.ui.settings.LayoutsTab(e.id, onImportFrame = { nav.navigate(Routes.FRAME_EDITOR) }, showTexts = false)
        SetupStep.TEXTS -> com.snapsi.booth.ui.settings.StripTextTab(e.id)
        SetupStep.PACKAGES -> com.snapsi.booth.ui.settings.PaymentTab(e.id, packagesOnly = true)
        SetupStep.PAYMENT -> FormColumn {
            Text(stringResource(R.string.v1_wizard_qris_help), style = MaterialTheme.typography.bodyMedium)
            com.snapsi.booth.ui.settings.QrisSection()
            SectionCard(stringResource(R.string.g11_vouchers_section)) {
                SwitchRow(stringResource(R.string.pay_vouchers_enabled), e.config.payment.vouchersEnabled, { v -> update { it.copy(payment = it.payment.copy(vouchersEnabled = v)) } })
                OutlinedButton(onClick = { nav.navigate(Routes.settings("payment")) }) { Text(stringResource(R.string.g11_vouchers_open)) }
            }
        }
        SetupStep.IDLE -> com.snapsi.booth.ui.settings.IdleTab(e.id)
        SetupStep.SOUND -> com.snapsi.booth.ui.settings.SoundTab(e.id)
        SetupStep.SURVEY -> com.snapsi.booth.ui.settings.SurveyTab(e.id)
        SetupStep.FLOW -> FormColumn {
            com.snapsi.booth.ui.events.GuestFlowSection(e.config, update)
            if (e.config.flow.animationModes) com.snapsi.booth.ui.events.ModesSection(e.config, update)
            SectionCard(stringResource(R.string.g11_retake_section)) { com.snapsi.booth.ui.events.RetakeRows(e.config, update) }
            com.snapsi.booth.ui.settings.LimitsSection()
        }
        SetupStep.SUMMARY -> Unit
    }
}

/** Step 1 editor: name (pre-filled "Snapsi x "), date, optional location. */
@Composable
private fun NameStepEditor(e: Event, update: ((EventConfig) -> EventConfig) -> Unit) {
    val container = appContainer()
    val scope = rememberCoroutineScope()
    var name by remember(e.id) { mutableStateOf(if (EventSetup.nameValid(e.name)) e.name else EventSetup.NAME_PREFIX) }
    var location by remember(e.id) { mutableStateOf(e.config.location) }
    FormColumn {
        SectionCard(stringResource(R.string.g11_step_name)) {
            OutlinedTextField(
                name, { v -> name = v.take(60); if (v.isNotBlank()) scope.launch { container.events.rename(e.id, v.take(60)) } },
                label = { Text(stringResource(R.string.event_name)) }, singleLine = true, modifier = Modifier.fillMaxWidth(),
            )
            com.snapsi.booth.ui.events.EventDateRow(e, update)
            OutlinedTextField(
                location, { v -> location = v.take(80); update { it.copy(location = v.take(80)) } },
                label = { Text(stringResource(R.string.g11_location_label)) }, singleLine = true, modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/** "Tes tampilan QR": the guest payment screen with this tablet's QRIS, closed with the back arrow. */
@Composable
private fun TestQrDialog(e: Event, onClose: () -> Unit) {
    val container = appContainer()
    val payload by produceState<String?>(null) { value = container.qrisPayload() }
    val info = payload?.let { (Qris.validate(it) as? QrisResult.Valid)?.info }
    val pkg = e.config.flow.packages.firstOrNull { it.price > 0 } ?: e.config.flow.packages.first()
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        com.snapsi.booth.ui.components.GuestTheme {
            com.snapsi.booth.ui.payment.PaymentContent(
                title = stringResource(R.string.pay_title), amount = Idr.format(pkg.price),
                packageLine = stringResource(R.string.package_summary, pkg.name, pkg.prints),
                qrText = payload, merchant = info?.merchantName, secondsLeft = { e.config.payment.timeoutSec },
                vouchers = e.config.payment.vouchersEnabled, staffConfirm = true,
                onCancel = onClose, onVoucher = {}, onStaffPaid = {},
            )
        }
    }
}
