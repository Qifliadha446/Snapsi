package com.snapsi.booth.ui.setup

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.PriorityHigh
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.snapsi.booth.R
import com.snapsi.booth.core.setup.SetupStep
import com.snapsi.booth.core.setup.StepStatus
import com.snapsi.booth.ui.components.PillButton
import com.snapsi.booth.ui.components.PillKind
import com.snapsi.booth.ui.staff.StaffModePill
import com.snapsi.booth.ui.theme.BoothSpace
import com.snapsi.booth.ui.theme.BoothTheme

/** Title of a guide step. */
fun stepTitle(s: SetupStep): Int = when (s) {
    SetupStep.NAME -> R.string.g11_step_name
    SetupStep.LAYOUTS -> R.string.g11_step_layouts
    SetupStep.TEXTS -> R.string.g11_step_texts
    SetupStep.PACKAGES -> R.string.g11_step_packages
    SetupStep.PAYMENT -> R.string.g11_step_payment
    SetupStep.IDLE -> R.string.g11_step_idle
    SetupStep.SOUND -> R.string.g11_step_sound
    SetupStep.SURVEY -> R.string.g11_step_survey
    SetupStep.FLOW -> R.string.g11_step_flow
    SetupStep.SUMMARY -> R.string.g11_step_summary
}

/** One-line help under a step's title. */
fun stepHelp(s: SetupStep): Int = when (s) {
    SetupStep.NAME -> R.string.g11_help_name
    SetupStep.LAYOUTS -> R.string.g11_help_layouts
    SetupStep.TEXTS -> R.string.g11_help_texts
    SetupStep.PACKAGES -> R.string.g11_help_packages
    SetupStep.PAYMENT -> R.string.g11_help_payment
    SetupStep.IDLE -> R.string.g11_help_idle
    SetupStep.SOUND -> R.string.g11_help_sound
    SetupStep.SURVEY -> R.string.g11_help_survey
    SetupStep.FLOW -> R.string.g11_help_flow
    SetupStep.SUMMARY -> R.string.g11_help_summary
}

/** Header of every guide screen: "langkah n dari N", title, required/optional, progress bar. */
@Composable
private fun StepHeader(index: Int, total: Int, title: String, tag: String?) {
    val scheme = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().padding(horizontal = BoothSpace.safe, vertical = BoothSpace.xs)) {
        StaffModePill(stringResource(R.string.g11_step_of, index, total))
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = BoothSpace.xs)) {
            Text(title, style = MaterialTheme.typography.headlineMedium, color = scheme.primary, modifier = Modifier.weight(1f, fill = false))
            tag?.let { Text(it, style = MaterialTheme.typography.labelLarge, color = scheme.onSurfaceVariant, modifier = Modifier.padding(start = BoothSpace.s)) }
        }
    }
    LinearProgressIndicator(progress = { index.toFloat() / total }, modifier = Modifier.fillMaxWidth().padding(horizontal = BoothSpace.safe))
}

/** Bottom bar: Kembali · (Lewati) · Lanjut. */
@Composable
private fun StepBottomBar(onBack: (() -> Unit)?, onSkip: (() -> Unit)?, nextLabel: String, onNext: () -> Unit, nextEnabled: Boolean = true) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = BoothSpace.safe, vertical = BoothSpace.s),
        horizontalArrangement = Arrangement.spacedBy(BoothSpace.s), verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) TextButton(onClick = onBack, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.back)) }
        Box(Modifier.weight(1f))
        if (onSkip != null) TextButton(onClick = onSkip, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.v1_wizard_skip)) }
        PillButton(nextLabel, onNext, kind = PillKind.Red, arrow = true, enabled = nextEnabled)
    }
}

/**
 * One guide step (screenshot-tested): the CURRENT value with a big "Pakai ini" and "Ubah", or — while [editing] —
 * the existing editor inline. [problem] is the red reason a required step can't go on yet.
 */
@Composable
fun SetupStepContent(
    index: Int,
    total: Int,
    title: String,
    help: String,
    required: Boolean,
    current: List<String>,
    problem: String?,
    editing: Boolean,
    onUse: () -> Unit,
    onEdit: () -> Unit,
    onCloseEditor: () -> Unit,
    onBack: (() -> Unit)?,
    onSkip: (() -> Unit)?,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
    preview: (@Composable ColumnScope.() -> Unit)? = null,
    editor: @Composable () -> Unit = {},
) {
    val scheme = MaterialTheme.colorScheme
    Column(modifier.fillMaxSize()) {
        StepHeader(index, total, title, stringResource(if (required) R.string.g11_required else R.string.g11_optional))
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
            if (editing) {
                Column(Modifier.fillMaxSize()) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = BoothSpace.safe, vertical = BoothSpace.xs),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.Edit, null, tint = scheme.primary)
                        Text(stringResource(R.string.g11_editing, title), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f).padding(start = BoothSpace.xs))
                        TextButton(onClick = onCloseEditor) { Text(stringResource(R.string.g11_close_editor)) }
                    }
                    problem?.let { Text(it, color = scheme.primary, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(horizontal = BoothSpace.safe)) }
                    Box(Modifier.weight(1f).fillMaxWidth()) { editor() }
                }
            } else {
                Column(
                    Modifier.widthIn(max = BoothTheme.dims.contentMaxWidth).fillMaxWidth().verticalScroll(rememberScrollState())
                        .padding(horizontal = BoothSpace.safe, vertical = BoothSpace.s),
                    verticalArrangement = Arrangement.spacedBy(BoothSpace.s),
                ) {
                    Text(help, style = MaterialTheme.typography.bodyLarge)
                    CurrentValueCard(current, problem, onUse, onEdit, preview)
                }
            }
        }
        StepBottomBar(onBack, onSkip, stringResource(R.string.next), onNext)
    }
}

/** "Sekarang": the step's current value, a big "Pakai ini" and "Ubah". */
@Composable
private fun CurrentValueCard(lines: List<String>, problem: String?, onUse: () -> Unit, onEdit: () -> Unit, preview: (@Composable ColumnScope.() -> Unit)?) {
    val scheme = MaterialTheme.colorScheme
    Column(
        Modifier.fillMaxWidth().clip(BoothTheme.shapes.card).background(scheme.surface)
            .border(1.dp, if (problem != null) scheme.primary else scheme.outlineVariant, BoothTheme.shapes.card).padding(BoothSpace.m),
        verticalArrangement = Arrangement.spacedBy(BoothSpace.xs),
    ) {
        Text(stringResource(R.string.g11_current), style = MaterialTheme.typography.labelLarge, color = scheme.onSurfaceVariant)
        lines.forEach { Text(it, style = MaterialTheme.typography.titleMedium) }
        preview?.invoke(this)
        problem?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = scheme.primary) }
        Row(
            Modifier.fillMaxWidth().padding(top = BoothSpace.xs),
            horizontalArrangement = Arrangement.spacedBy(BoothSpace.s), verticalAlignment = Alignment.CenterVertically,
        ) {
            PillButton(stringResource(R.string.g11_use), onUse, Modifier.weight(1f), kind = PillKind.Red, icon = Icons.Rounded.Check, enabled = problem == null)
            PillButton(stringResource(R.string.g11_change), onEdit, kind = PillKind.OutlineRed, icon = Icons.Rounded.Tune)
        }
    }
}

/** First screen of a new event: start fresh or copy an earlier event's setup. */
@Composable
fun SetupStartContent(
    eventName: String,
    others: List<Pair<String, String>>,
    onFresh: () -> Unit,
    onCopy: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    var picking by remember { mutableStateOf(false) }
    Column(modifier.fillMaxSize()) {
        Column(Modifier.fillMaxWidth().padding(horizontal = BoothSpace.safe, vertical = BoothSpace.xs)) {
            StaffModePill(stringResource(R.string.g11_setup_title))
            Text(stringResource(R.string.g11_start_title), style = MaterialTheme.typography.headlineMedium, color = scheme.primary, modifier = Modifier.padding(top = BoothSpace.xs))
            Text(eventName, style = MaterialTheme.typography.bodyLarge)
        }
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
            Column(
                Modifier.widthIn(max = BoothTheme.dims.contentMaxWidth).fillMaxWidth().verticalScroll(rememberScrollState())
                    .padding(horizontal = BoothSpace.safe, vertical = BoothSpace.s),
                verticalArrangement = Arrangement.spacedBy(BoothSpace.s),
            ) {
                ChoiceCard(Icons.Rounded.AutoAwesome, stringResource(R.string.g11_start_fresh), stringResource(R.string.g11_start_fresh_sub), onFresh)
                ChoiceCard(
                    Icons.Rounded.ContentCopy, stringResource(R.string.g11_start_copy), stringResource(R.string.g11_start_copy_sub),
                    if (others.isEmpty()) null else ({ picking = !picking }),
                )
                if (others.isEmpty()) Text(stringResource(R.string.g11_start_copy_none), style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
                if (picking) others.forEach { (id, name) ->
                    OutlinedButton(onClick = { onCopy(id) }, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
                        Text(name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                        Icon(Icons.Rounded.ContentCopy, null)
                    }
                }
            }
        }
    }
}

@Composable
private fun ChoiceCard(icon: ImageVector, title: String, sub: String, onClick: (() -> Unit)?) {
    val scheme = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().clip(BoothTheme.shapes.card).background(scheme.surface)
            .border(1.dp, scheme.outlineVariant, BoothTheme.shapes.card)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier).padding(BoothSpace.m),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(BoothSpace.s),
    ) {
        Box(Modifier.size(48.dp).clip(BoothTheme.shapes.round).background(if (onClick != null) scheme.primary else scheme.outlineVariant), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = scheme.onPrimary)
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleLarge, color = if (onClick != null) scheme.onSurface else scheme.onSurfaceVariant)
            Text(sub, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
        }
    }
}

/** One summary row as shown. */
data class SummaryRow(val step: SetupStep, val status: StepStatus, val detail: String)

/** Step 10 "Ringkasan": every step with ✓ / "dilewati" / red "belum", tap to jump back; "Simpan & cek kesiapan". */
@Composable
fun SetupSummaryContent(
    rows: List<SummaryRow>,
    done: Int,
    total: Int,
    onJump: (SetupStep) -> Unit,
    onSave: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxSize()) {
        StepHeader(total, total, stringResource(R.string.g11_step_summary), stringResource(R.string.g11_progress, done, total))
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
            Column(
                Modifier.widthIn(max = BoothTheme.dims.contentMaxWidth).fillMaxWidth().verticalScroll(rememberScrollState())
                    .padding(horizontal = BoothSpace.safe, vertical = BoothSpace.s),
                verticalArrangement = Arrangement.spacedBy(BoothSpace.xs),
            ) {
                Text(stringResource(R.string.g11_help_summary), style = MaterialTheme.typography.bodyLarge)
                rows.forEachIndexed { i, r -> SummaryRowCard(i + 1, r) { onJump(r.step) } }
            }
        }
        StepBottomBar(onBack, null, stringResource(R.string.g11_save_check), onSave)
    }
}

@Composable
private fun SummaryRowCard(number: Int, r: SummaryRow, onClick: () -> Unit) {
    val c = BoothTheme.colors
    val scheme = MaterialTheme.colorScheme
    val missing = r.status == StepStatus.MISSING
    val (icon, tint, label) = when (r.status) {
        StepStatus.DONE -> Triple(Icons.Rounded.Check, c.success, stringResource(R.string.g11_status_done))
        StepStatus.SKIPPED -> Triple(Icons.Rounded.FastForward, scheme.outline, stringResource(R.string.g11_status_skipped))
        StepStatus.MISSING -> Triple(Icons.Rounded.PriorityHigh, scheme.primary, stringResource(R.string.g11_status_missing))
        StepStatus.TODO -> Triple(Icons.Rounded.RadioButtonUnchecked, scheme.outline, stringResource(R.string.g11_status_todo))
    }
    Row(
        Modifier.fillMaxWidth().clip(BoothTheme.shapes.cardSmall).background(if (missing) c.problemSoft else scheme.surface)
            .then(if (missing) Modifier else Modifier.border(1.dp, scheme.outlineVariant, BoothTheme.shapes.cardSmall))
            .clickable(onClick = onClick).padding(BoothSpace.s),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(BoothSpace.s),
    ) {
        Box(Modifier.size(36.dp).clip(BoothTheme.shapes.round).background(tint), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = scheme.onPrimary, modifier = Modifier.size(20.dp))
        }
        Column(Modifier.weight(1f)) {
            Text("$number. " + stringResource(stepTitle(r.step)), style = MaterialTheme.typography.titleMedium)
            if (r.detail.isNotBlank()) Text(r.detail, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant, maxLines = 2)
        }
        Text(label, style = MaterialTheme.typography.labelLarge, color = if (missing) scheme.primary else scheme.onSurfaceVariant)
    }
}

/** Dashboard card "Setup acara 7/10" with "Lanjutkan setup"; green when every required step is done. */
@Composable
fun SetupProgressCard(done: Int, total: Int, complete: Boolean, missing: String?, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val c = BoothTheme.colors
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier.fillMaxWidth().clip(BoothTheme.shapes.cardSmall).background(if (complete) scheme.surface else c.problemSoft)
            .border(1.dp, if (complete) c.success else scheme.primary, BoothTheme.shapes.cardSmall).padding(BoothSpace.s),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(BoothSpace.s),
    ) {
        Box(Modifier.size(40.dp).clip(BoothTheme.shapes.round).background(if (complete) c.success else scheme.primary), contentAlignment = Alignment.Center) {
            Icon(if (complete) Icons.Rounded.Check else Icons.Rounded.Tune, null, tint = scheme.onPrimary)
        }
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.g11_card_title, done, total), style = MaterialTheme.typography.titleMedium)
            Text(
                if (complete) stringResource(R.string.g11_card_ok) else stringResource(R.string.g11_card_missing, missing.orEmpty()),
                style = MaterialTheme.typography.bodyMedium, color = if (complete) scheme.onSurfaceVariant else scheme.primary,
            )
        }
        TextButton(onClick = onOpen, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(stringResource(if (done < total) R.string.g11_card_continue else R.string.g11_setup_open))
        }
    }
}
