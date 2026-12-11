package com.snapsi.booth.ui.setup

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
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

/** Too narrow for buttons side by side: [width] below [base] at normal text size (grows with the font scale). */
@Composable
private fun isNarrow(width: Dp, base: Dp): Boolean = width < base * LocalDensity.current.fontScale

/**
 * Bottom bar: Kembali · (Lewati) · (Lanjut / Simpan & cek kesiapan). [onNext] null = no forward button (the step's
 * own "Pakai ini" goes on). Narrow screens put the forward button full width above the others.
 */
@Composable
private fun StepBottomBar(onBack: (() -> Unit)?, onSkip: (() -> Unit)?, nextLabel: String, onNext: (() -> Unit)?) {
    BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = BoothSpace.safe, vertical = BoothSpace.s)) {
        val narrow = isNarrow(maxWidth, 420.dp)
        val back: @Composable () -> Unit = { if (onBack != null) TextButton(onClick = onBack, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.back)) } }
        val skip: @Composable () -> Unit = { if (onSkip != null) TextButton(onClick = onSkip, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.v1_wizard_skip)) } }
        if (narrow && onNext != null) {
            Column(verticalArrangement = Arrangement.spacedBy(BoothSpace.xs)) {
                PillButton(nextLabel, onNext, Modifier.fillMaxWidth(), kind = PillKind.Red, arrow = true)
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) { back(); Box(Modifier.weight(1f)); skip() }
            }
        } else {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(BoothSpace.s), verticalAlignment = Alignment.CenterVertically) {
                back()
                Box(Modifier.weight(1f))
                skip()
                if (onNext != null) PillButton(nextLabel, onNext, kind = PillKind.Red, arrow = true)
            }
        }
    }
}

/**
 * One guide step (screenshot-tested): the CURRENT value with a big "Pakai ini" and "Ubah", or — while [editing] —
 * the existing editor inline. [problem] is the red reason a required step can't go on yet.
 *
 * One action per step: "Pakai ini" confirms AND goes on, so there is no bottom "Lanjut" until the step is
 * [confirmed]; then the card shows "✓ sudah dipakai" + "Ubah" and the bottom bar only "Lanjut" ([onNext]).
 * [onSkip] (optional steps) is shown only while the step isn't confirmed.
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
    confirmed: Boolean = false,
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
                    CurrentValueCard(current, problem, confirmed, onUse, onEdit, preview)
                }
            }
        }
        StepBottomBar(onBack, if (confirmed) null else onSkip, stringResource(R.string.next), if (confirmed) onNext else null)
    }
}

/** "Sekarang": the step's current value, a big "Pakai ini" and "Ubah" (side by side, or stacked full width when narrow). */
@Composable
private fun CurrentValueCard(lines: List<String>, problem: String?, confirmed: Boolean, onUse: () -> Unit, onEdit: () -> Unit, preview: (@Composable ColumnScope.() -> Unit)?) {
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
        if (confirmed) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(BoothSpace.xs)) {
            Icon(Icons.Rounded.Check, null, tint = BoothTheme.colors.success)
            Text(stringResource(R.string.g11_confirmed), style = MaterialTheme.typography.titleMedium, color = BoothTheme.colors.success)
        }
        BoxWithConstraints(Modifier.fillMaxWidth().padding(top = BoothSpace.xs)) {
            val use: @Composable (Modifier) -> Unit = { m -> PillButton(stringResource(R.string.g11_use), onUse, m, kind = PillKind.Red, icon = Icons.Rounded.Check, enabled = problem == null) }
            val change: @Composable (Modifier) -> Unit = { m -> PillButton(stringResource(R.string.g11_change), onEdit, m, kind = PillKind.OutlineRed, icon = Icons.Rounded.Tune) }
            when {
                confirmed -> change(Modifier)
                // Narrow (small phone, large text): stack full width instead of squeezing "Pakai ini".
                isNarrow(maxWidth, 360.dp) -> Column(verticalArrangement = Arrangement.spacedBy(BoothSpace.xs)) {
                    use(Modifier.fillMaxWidth())
                    change(Modifier.fillMaxWidth())
                }
                else -> Row(horizontalArrangement = Arrangement.spacedBy(BoothSpace.s), verticalAlignment = Alignment.CenterVertically) {
                    use(Modifier.weight(1f))
                    change(Modifier)
                }
            }
        }
    }
}

/** One chosen layout for step 2: its name, width/height and how to draw it (thumbnail file, or a bitmap in tests). */
class LayoutPreview(val name: String, val aspect: Float, val image: @Composable (Modifier) -> Unit)

/**
 * Step 2: the chosen layouts as large previews with the name under each — 2 per row on wide screens, a swipeable
 * row on phones. Tall strips are capped in height and centred in their cell.
 */
@Composable
fun LayoutPreviews(items: List<LayoutPreview>, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val gap = BoothSpace.s
        val wide = maxWidth >= 480.dp
        val maxH = if (wide) 460.dp else 300.dp
        val cell: @Composable (LayoutPreview) -> Unit = { p ->
            val a = p.aspect.coerceIn(0.2f, 3f)
            // Phones: each cell as wide as its picture (min 160 dp for the name), so "Pakai ini" stays close.
            val cellW = if (wide) (maxWidth - gap) / 2 else (maxH * a).coerceIn(160.dp, maxWidth * 0.72f)
            Column(Modifier.width(cellW), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(BoothSpace.xs)) {
                Box(
                    Modifier.fillMaxWidth().height(min(cellW / a, maxH)).clip(BoothTheme.shapes.cardSmall)
                        .background(MaterialTheme.colorScheme.surfaceVariant).padding(BoothSpace.xs),
                    contentAlignment = Alignment.Center,
                ) { p.image(Modifier.fillMaxSize()) }
                Text(p.name, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center, maxLines = 2)
            }
        }
        if (wide) {
            Column(verticalArrangement = Arrangement.spacedBy(gap)) {
                items.chunked(2).forEach { row -> Row(horizontalArrangement = Arrangement.spacedBy(gap)) { row.forEach { cell(it) } } }
            }
        } else {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(gap)) { items.forEach { cell(it) } }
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

/**
 * Summary row, with the same colours as Cek kesiapan ([com.snapsi.booth.core.readiness.CheckState]): done and
 * skipped are green, an optional step not looked at is neutral grey "opsional", only a required step is red.
 */
@Composable
private fun SummaryRowCard(number: Int, r: SummaryRow, onClick: () -> Unit) {
    val c = BoothTheme.colors
    val scheme = MaterialTheme.colorScheme
    val missing = r.status == StepStatus.MISSING
    val (icon, tint, label) = when (r.status) {
        StepStatus.DONE -> Triple(Icons.Rounded.Check, c.success, stringResource(R.string.g11_status_done))
        StepStatus.SKIPPED -> Triple(Icons.Rounded.FastForward, c.success, stringResource(R.string.g11_status_skipped))
        StepStatus.MISSING -> Triple(Icons.Rounded.PriorityHigh, scheme.primary, stringResource(R.string.g11_status_missing))
        StepStatus.TODO -> Triple(Icons.Rounded.RadioButtonUnchecked, scheme.outline, stringResource(R.string.g11_status_todo))
    }
    val labelColor = when (r.status) {
        StepStatus.MISSING -> scheme.primary
        StepStatus.DONE, StepStatus.SKIPPED -> c.success
        StepStatus.TODO -> scheme.onSurfaceVariant
    }
    BoxWithConstraints(
        Modifier.fillMaxWidth().clip(BoothTheme.shapes.cardSmall).background(if (missing) c.problemSoft else scheme.surface)
            .then(if (missing) Modifier else Modifier.border(1.dp, scheme.outlineVariant, BoothTheme.shapes.cardSmall))
            .clickable(onClick = onClick).padding(BoothSpace.s),
    ) {
        // Narrow: the status goes under the title so the title keeps the width.
        val narrow = isNarrow(maxWidth, 420.dp)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(BoothSpace.s)) {
            Box(Modifier.size(36.dp).clip(BoothTheme.shapes.round).background(tint), contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = scheme.onPrimary, modifier = Modifier.size(20.dp))
            }
            Column(Modifier.weight(1f)) {
                Text("$number. " + stringResource(stepTitle(r.step)), style = MaterialTheme.typography.titleMedium)
                if (r.detail.isNotBlank()) Text(r.detail, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant, maxLines = 2)
                if (narrow) Text(label, style = MaterialTheme.typography.labelLarge, color = labelColor)
            }
            if (!narrow) Text(label, style = MaterialTheme.typography.labelLarge, color = labelColor)
        }
    }
}

/** Dashboard card "Setup acara 7/10" with "Lanjutkan setup"; green when every required step is done. */
@Composable
fun SetupProgressCard(done: Int, total: Int, complete: Boolean, missing: String?, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val c = BoothTheme.colors
    val scheme = MaterialTheme.colorScheme
    BoxWithConstraints(
        modifier.fillMaxWidth().clip(BoothTheme.shapes.cardSmall).background(if (complete) scheme.surface else c.problemSoft)
            .border(1.dp, if (complete) c.success else scheme.primary, BoothTheme.shapes.cardSmall).padding(BoothSpace.s),
    ) {
        // Narrow: "Lanjutkan setup" goes under the text so the text keeps the full width.
        val narrow = isNarrow(maxWidth, 480.dp)
        val button: @Composable () -> Unit = {
            TextButton(onClick = onOpen, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(if (done < total) R.string.g11_card_continue else R.string.g11_setup_open))
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(BoothSpace.s)) {
            Box(Modifier.size(40.dp).clip(BoothTheme.shapes.round).background(if (complete) c.success else scheme.primary), contentAlignment = Alignment.Center) {
                Icon(if (complete) Icons.Rounded.Check else Icons.Rounded.Tune, null, tint = scheme.onPrimary)
            }
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.g11_card_title, done, total), style = MaterialTheme.typography.titleMedium)
                Text(
                    if (complete) stringResource(R.string.g11_card_ok) else stringResource(R.string.g11_card_missing, missing.orEmpty()),
                    style = MaterialTheme.typography.bodyMedium, color = if (complete) scheme.onSurfaceVariant else scheme.primary,
                )
                if (narrow) button()
            }
            if (!narrow) button()
        }
    }
}
