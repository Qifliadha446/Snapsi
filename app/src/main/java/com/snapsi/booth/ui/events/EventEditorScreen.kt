@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.snapsi.booth.ui.events

import androidx.compose.ui.Alignment
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.TextButton
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import com.snapsi.booth.core.filter.PhotoFilter
import com.snapsi.booth.ui.review.filterLabel

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import androidx.navigation.NavHostController
import com.snapsi.booth.R
import com.snapsi.booth.core.event.ButtonPosition
import com.snapsi.booth.core.event.EventConfig
import com.snapsi.booth.core.event.ShotTrigger
import com.snapsi.booth.data.repo.Event
import com.snapsi.booth.ui.components.FormColumn
import com.snapsi.booth.ui.components.NumberField
import com.snapsi.booth.ui.components.SectionCard
import com.snapsi.booth.ui.components.SwitchRow
import com.snapsi.booth.ui.components.appContainer
import com.snapsi.booth.ui.nav.Routes
import com.snapsi.booth.ui.nav.resetTo
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EventEditorScreen(nav: NavHostController, eventId: String) {
    val container = appContainer()
    val scope = rememberCoroutineScope()
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.event_edit_title)) },
                navigationIcon = { IconButton(onClick = { nav.popBackStack() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back)) } },
                actions = {
                    IconButton(onClick = {
                        scope.launch {
                            container.events.setActive(eventId)
                            nav.resetTo(Routes.DASHBOARD) // V1: "mulai booth" on the dashboard starts the guest screens
                        }
                    }) { Icon(Icons.Default.PlayArrow, stringResource(R.string.event_start)) }
                },
            )
        },
    ) { pad ->
        EventEditorContent(eventId, Modifier.padding(pad))
    }
}

/** The event editor sections (F03 step 5). Also embedded as the "Event" settings tab. */
@Composable
fun EventEditorContent(eventId: String, modifier: Modifier = Modifier, onStart: (() -> Unit)? = null, onSetup: (() -> Unit)? = null) {
    val container = appContainer()
    val event by remember(eventId) { container.events.observe(eventId) }.collectAsState(initial = null)
    val e = event ?: return
    val scope = rememberCoroutineScope()
    val update: ((EventConfig) -> EventConfig) -> Unit = { t -> scope.launch { container.events.updateConfig(eventId, t) } }

    FormColumn(modifier) {
        // 1.1.0: the guided setup for this event.
        if (onSetup != null) com.snapsi.booth.ui.components.PillButton(
            stringResource(R.string.g11_setup_open), onSetup, Modifier.fillMaxWidth(), kind = com.snapsi.booth.ui.components.PillKind.Red, arrow = true,
        )
        GeneralSection(e, update) { name -> scope.launch { container.events.rename(eventId, name) } }
        if (onStart != null) Button(onClick = onStart, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.event_start)) }
        EditorExtraSections(e, update)
        GuestFlowSection(e.config, update)
        ModesSection(e.config, update)
        TriggersSection(e.config, update)
        CaptureSection(e.config, update)
        SharingSection(e.config, update)
        PrintSection(e.config, update)
    }
}

@Composable
private fun GeneralSection(e: Event, update: ((EventConfig) -> EventConfig) -> Unit, onRename: (String) -> Unit) {
    var name by remember(e.id) { mutableStateOf(e.name) }
    var custom by remember(e.id) { mutableStateOf(e.config.texts.customText) }
    SectionCard(stringResource(R.string.event_section_general)) {
        OutlinedTextField(
            value = name,
            onValueChange = { name = it.take(60); if (it.isNotBlank()) onRename(it) },
            label = { Text(stringResource(R.string.event_name)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        // V1: event date and the custom strip text (the {custom} field on strips).
        EventDateRow(e, update)
        OutlinedTextField(
            value = custom,
            onValueChange = { v -> custom = v.take(80); update { it.copy(texts = it.texts.copy(customText = v.take(80))) } },
            label = { Text(stringResource(R.string.v1_event_custom_text)) },
            supportingText = { Text(stringResource(R.string.v1_event_custom_text_help)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/** V1 event date with a date picker (shared by the event editor and the "Siapkan acara" name step). */
@Composable
internal fun EventDateRow(e: Event, update: ((EventConfig) -> EventConfig) -> Unit) {
    var picking by remember { mutableStateOf(false) }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            stringResource(R.string.v1_event_date) + ": " + (com.snapsi.booth.core.event.EventDates.label(e.config.date, LocalConfiguration.current.locales[0]) ?: stringResource(R.string.v1_event_date_none)),
            modifier = Modifier.weight(1f),
        )
        OutlinedButton(onClick = { picking = true }) { Text(stringResource(R.string.v1_event_date_pick)) }
        if (e.config.date != null) TextButton(onClick = { update { it.copy(date = null) } }) { Text(stringResource(R.string.v1_event_date_clear)) }
    }
    if (picking) {
        val state = androidx.compose.material3.rememberDatePickerState(initialSelectedDateMillis = com.snapsi.booth.core.event.EventDates.toUtcMillis(e.config.date))
        androidx.compose.material3.DatePickerDialog(
            onDismissRequest = { picking = false },
            confirmButton = {
                TextButton(onClick = {
                    picking = false
                    val iso = state.selectedDateMillis?.let { com.snapsi.booth.core.event.EventDates.fromUtcMillis(it) }
                    if (iso != null) update { it.copy(date = iso) }
                }) { Text(stringResource(R.string.ok)) }
            },
            dismissButton = { TextButton(onClick = { picking = false }) { Text(stringResource(R.string.cancel)) } },
        ) { androidx.compose.material3.DatePicker(state) }
    }
}

@Composable
internal fun ModesSection(c: EventConfig, update: ((EventConfig) -> EventConfig) -> Unit) {
    SectionCard(stringResource(R.string.event_section_modes)) {
        SwitchRow(stringResource(R.string.mode_photo), c.modes.photo, { v -> update { it.copy(modes = it.modes.copy(photo = v)) } })
        // Round C: GIF/boomerang are hidden behind "Show GIF and boomerang" (guest flow section).
        if (c.flow.animationModes) {
            SwitchRow(stringResource(R.string.mode_gif), c.modes.gif, { v -> update { it.copy(modes = it.modes.copy(gif = v)) } }, help = stringResource(R.string.mode_gif_help))
            SwitchRow(stringResource(R.string.mode_boomerang), c.modes.boomerang, { v -> update { it.copy(modes = it.modes.copy(boomerang = v)) } }, help = stringResource(R.string.mode_boomerang_help))
        }
    }
}

/** Hands-free starts (F06 volume keys, F07 motion). */
@Composable
private fun TriggersSection(c: EventConfig, update: ((EventConfig) -> EventConfig) -> Unit) {
    val t = c.triggers
    SectionCard(stringResource(R.string.trigger_section)) {
        SwitchRow(stringResource(R.string.trigger_volume), t.volumeKeys, { v -> update { it.copy(triggers = it.triggers.copy(volumeKeys = v)) } },
            help = stringResource(R.string.trigger_volume_help))
        SwitchRow(stringResource(R.string.trigger_motion), t.motion, { v -> update { it.copy(triggers = it.triggers.copy(motion = v)) } },
            help = stringResource(R.string.trigger_motion_help))
        if (t.motion) {
            Text(stringResource(R.string.trigger_sensitivity, (t.motionSensitivity * 100).roundToInt()))
            androidx.compose.material3.Slider(
                t.motionSensitivity, { v -> update { it.copy(triggers = it.triggers.copy(motionSensitivity = (v * 20).roundToInt() / 20f)) } },
                valueRange = 0f..1f,
            )
            Text(stringResource(R.string.trigger_motion_mode))
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(t.motionMode == null, { update { it.copy(triggers = it.triggers.copy(motionMode = null)) } }, label = { Text(stringResource(R.string.trigger_mode_first)) })
                c.enabledModes.filter { it != com.snapsi.booth.core.event.CaptureMode.VIDEO }.forEach { m ->
                    FilterChip(t.motionMode == m, { update { it.copy(triggers = it.triggers.copy(motionMode = m)) } }, label = { Text(stringResource(com.snapsi.booth.ui.welcome.modeLabel(m))) })
                }
            }
        }
    }
}

@Composable
internal fun CaptureSection(c: EventConfig, update: ((EventConfig) -> EventConfig) -> Unit) {
    val sec = stringResource(R.string.unit_seconds)
    SectionCard(stringResource(R.string.event_section_capture)) {
        Text(stringResource(R.string.capture_shot_trigger), style = MaterialTheme.typography.bodyMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(c.capture.shotTrigger == ShotTrigger.TAP, { update { it.copy(capture = it.capture.copy(shotTrigger = ShotTrigger.TAP)) } },
                label = { Text(stringResource(R.string.capture_trigger_tap)) })
            FilterChip(c.capture.shotTrigger == ShotTrigger.AUTO, { update { it.copy(capture = it.capture.copy(shotTrigger = ShotTrigger.AUTO)) } },
                label = { Text(stringResource(R.string.capture_trigger_auto)) })
        }
        NumberField(stringResource(R.string.capture_first_delay), c.capture.firstDelaySec.toLong(), 0L..30L, { v -> update { it.copy(capture = it.capture.copy(firstDelaySec = v.toInt())) } }, suffix = sec)
        NumberField(stringResource(R.string.capture_between_delay), c.capture.betweenDelaySec.toLong(), 0L..30L, { v -> update { it.copy(capture = it.capture.copy(betweenDelaySec = v.toInt())) } }, suffix = sec)
        NumberField(stringResource(R.string.capture_display_time), c.capture.displaySec.toLong(), 0L..10L, { v -> update { it.copy(capture = it.capture.copy(displaySec = v.toInt())) } }, suffix = sec)
        SwitchRow(stringResource(R.string.capture_publish_gallery), c.capture.publishToGallery, { v -> update { it.copy(capture = it.capture.copy(publishToGallery = v)) } })
        SwitchRow(stringResource(R.string.capture_flash), c.capture.flash, { v -> update { it.copy(capture = it.capture.copy(flash = v)) } })
        SwitchRow(stringResource(R.string.capture_shutter_sound), c.capture.shutterSound, { v -> update { it.copy(capture = it.capture.copy(shutterSound = v)) } })
        SwitchRow(stringResource(R.string.capture_slot_overlay), c.capture.slotOverlay, { v -> update { it.copy(capture = it.capture.copy(slotOverlay = v)) } }, help = stringResource(R.string.capture_slot_overlay_help))
        Text(stringResource(R.string.filter_default), style = MaterialTheme.typography.bodyMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
            PhotoFilter.entries.forEach { f ->
                FilterChip(c.capture.filter == f, { update { it.copy(capture = it.capture.copy(filter = f)) } }, label = { Text(stringResource(filterLabel(f))) })
            }
        }
        SwitchRow(stringResource(R.string.filter_guest_choice), c.capture.guestFilterChoice, { v -> update { it.copy(capture = it.capture.copy(guestFilterChoice = v)) } }, help = stringResource(R.string.filter_thermal_note))
    }
}

@Composable
fun ColorChoice(label: String, value: String, onPick: (String) -> Unit) {
    Text(label, style = MaterialTheme.typography.bodyMedium)
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
        com.snapsi.booth.ui.theme.EventColorPresets.forEach { hex ->
            FilterChip(
                selected = value.equals(hex, ignoreCase = true),
                onClick = { onPick(hex) },
                label = { ColorDot(hex) },
            )
        }
    }
}

/** Round C guest flow: optional review, QR and "Play again?" times, extra modes. Packages are in Settings → Payment. */
@Composable
internal fun GuestFlowSection(c: EventConfig, update: ((EventConfig) -> EventConfig) -> Unit) {
    val sec = stringResource(R.string.unit_seconds)
    SectionCard(stringResource(R.string.flow_section)) {
        Text(stringResource(R.string.flow_help), style = MaterialTheme.typography.bodySmall)
        SwitchRow(stringResource(R.string.flow_review), c.flow.review, { v -> update { it.copy(flow = it.flow.copy(review = v)) } }, help = stringResource(R.string.flow_review_help))
        NumberField(stringResource(R.string.flow_qr_seconds), c.flow.qrScreenSec.toLong(), 10L..600L, { v -> update { it.copy(flow = it.flow.copy(qrScreenSec = v.toInt())) } }, suffix = sec)
        NumberField(stringResource(R.string.flow_play_again_seconds), c.flow.playAgainSec.toLong(), 10L..600L, { v -> update { it.copy(flow = it.flow.copy(playAgainSec = v.toInt())) } }, suffix = sec)
        SwitchRow(stringResource(R.string.flow_animation_modes), c.flow.animationModes, { v -> update { it.copy(flow = it.flow.copy(animationModes = v)) } }, help = stringResource(R.string.flow_animation_modes_help))
    }
}

@Composable
private fun SharingSection(c: EventConfig, update: ((EventConfig) -> EventConfig) -> Unit) {
    var title by remember { mutableStateOf(c.sharing.title) }
    SectionCard(stringResource(R.string.event_section_sharing)) {
        OutlinedTextField(title, { title = it.take(80); update { cfg -> cfg.copy(sharing = cfg.sharing.copy(title = title)) } },
            label = { Text(stringResource(R.string.sharing_title_label)) }, modifier = Modifier.fillMaxWidth())
        NumberField(stringResource(R.string.sharing_timeout), c.sharing.timeoutSec.toLong(), 5L..600L,
            { v -> update { it.copy(sharing = it.sharing.copy(timeoutSec = v.toInt())) } }, suffix = stringResource(R.string.unit_seconds))
        SwitchRow(stringResource(R.string.sharing_offline_qr), c.sharing.offlineQr, { v -> update { it.copy(sharing = it.sharing.copy(offlineQr = v)) } })
        NumberField(stringResource(R.string.sharing_link_hours), c.sharing.offlineLinkHours.toLong(), 1L..336L,
            { v -> update { it.copy(sharing = it.sharing.copy(offlineLinkHours = v.toInt())) } }, suffix = stringResource(R.string.unit_hours))
        RetakeRows(c, update)
        Text(stringResource(R.string.sharing_button_position), style = MaterialTheme.typography.bodyMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(c.sharing.buttonPosition == ButtonPosition.BOTTOM, { update { it.copy(sharing = it.sharing.copy(buttonPosition = ButtonPosition.BOTTOM)) } },
                label = { Text(stringResource(R.string.position_bottom)) })
            FilterChip(c.sharing.buttonPosition == ButtonPosition.SIDE, { update { it.copy(sharing = it.sharing.copy(buttonPosition = ButtonPosition.SIDE)) } },
                label = { Text(stringResource(R.string.position_side)) })
        }
    }
}

/** Retake on/off, retakes per session and the button label (event editor sharing section and the guide's guest-flow step). */
@Composable
internal fun RetakeRows(c: EventConfig, update: ((EventConfig) -> EventConfig) -> Unit) {
    var retakeLabel by remember { mutableStateOf(c.sharing.retakeLabel) }
    SwitchRow(stringResource(R.string.sharing_retake), c.sharing.retakeEnabled, { v -> update { it.copy(sharing = it.sharing.copy(retakeEnabled = v)) } })
    if (c.sharing.retakeEnabled) {
        NumberField(stringResource(R.string.sharing_retakes_per_session), c.sharing.retakesPerSession.toLong(), 0L..5L,
            { v -> update { it.copy(sharing = it.sharing.copy(retakesPerSession = v.toInt())) } })
        OutlinedTextField(retakeLabel, { retakeLabel = it.take(30); update { cfg -> cfg.copy(sharing = cfg.sharing.copy(retakeLabel = retakeLabel)) } },
            label = { Text(stringResource(R.string.sharing_retake_label)) }, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
private fun PrintSection(c: EventConfig, update: ((EventConfig) -> EventConfig) -> Unit) {
    SectionCard(stringResource(R.string.event_section_print)) {
        SwitchRow(stringResource(R.string.print_enabled), c.print.enabled, { v -> update { it.copy(print = it.print.copy(enabled = v)) } })
        SwitchRow(stringResource(R.string.print_automatic), c.print.automatic, { v -> update { it.copy(print = it.print.copy(automatic = v)) } }, enabled = c.print.enabled)
        NumberField(stringResource(R.string.print_max_copies), c.print.maxCopiesPerGuest.toLong(), 1L..10L,
            { v -> update { it.copy(print = it.print.copy(maxCopiesPerGuest = v.toInt())) } })
        SwitchRow(stringResource(R.string.print_limit), c.print.limitPrints, { v -> update { it.copy(print = it.print.copy(limitPrints = v)) } }, enabled = c.print.enabled)
        if (c.print.limitPrints) {
            NumberField(stringResource(R.string.print_max_event), c.print.maxPrintsPerEvent.toLong(), 0L..100_000L,
                { v -> update { it.copy(print = it.print.copy(maxPrintsPerEvent = v.toInt())) } })
        }
    }
}
