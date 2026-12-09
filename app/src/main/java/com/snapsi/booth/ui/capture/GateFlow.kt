package com.snapsi.booth.ui.capture

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.snapsi.booth.R
import com.snapsi.booth.core.event.QuestionType
import com.snapsi.booth.core.survey.SurveyRules
import com.snapsi.booth.data.repo.Event
import com.snapsi.booth.ui.components.rememberGuestCountdown
import com.snapsi.booth.ui.components.resetsOnTouch
import com.snapsi.booth.ui.theme.BoothTheme

private const val GATE_IDLE_MS = 120_000L

/**
 * Consent and survey after the last shot (F10 step 10, F12): disclaimer (agree / decline with confirmation,
 * optional signature), then one survey question per page with previous / next / finish. Left idle for 2 min:
 * an unaccepted disclaimer counts as declined; otherwise the answers so far are kept.
 */
@Composable
fun GateFlow(event: Event, onDone: (Boolean, List<Pair<String, String>>, Bitmap?) -> Unit, onDecline: () -> Unit) {
    val d = event.config.disclaimer
    val questions = remember(event) { SurveyRules.visibleQuestions(event.config.survey) }
    val steps = (if (d.enabled) 1 else 0) + questions.size
    var step by remember { mutableIntStateOf(0) }
    var accepted by remember { mutableStateOf(false) }
    val answers = remember { mutableStateMapOf<String, String>() }
    val strokes = remember { mutableStateListOf<List<Offset>>() }
    var padSize by remember { mutableStateOf(IntSize.Zero) }
    var confirmDecline by remember { mutableStateOf(false) }
    val dims = BoothTheme.dims
    val ink = BoothTheme.colors.signatureInk

    fun signature(): Bitmap? =
        if (!d.signature || strokes.isEmpty() || padSize.width == 0) null else renderSignature(strokes, padSize, ink.toArgb())

    fun finish() = onDone(accepted, questions.map { it.text to answers[it.id].orEmpty() }, signature())

    val idle = rememberGuestCountdown(GATE_IDLE_MS, paused = confirmDecline) {
        if (d.enabled && !accepted) onDecline() else finish()
    }

    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).safeDrawingPadding().resetsOnTouch(idle).padding(dims.gutter),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (steps > 1) LinearProgressIndicator(progress = { (step + 1f) / steps }, modifier = Modifier.fillMaxWidth())
        val isDisclaimer = d.enabled && step == 0
        Column(
            Modifier.weight(1f).widthIn(max = dims.contentMaxWidth).fillMaxWidth().verticalScroll(rememberScrollState()).padding(vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (isDisclaimer) {
                Text(stringResource(R.string.gate_disclaimer_title), style = MaterialTheme.typography.headlineMedium)
                Text(d.text.ifBlank { stringResource(R.string.gate_disclaimer_default) }, style = MaterialTheme.typography.bodyLarge)
                if (d.signature) {
                    Text(stringResource(R.string.gate_sign_here), style = MaterialTheme.typography.titleMedium)
                    SignaturePad(strokes, Modifier.fillMaxWidth().height(200.dp).onSizeChanged { padSize = it })
                    TextButton(onClick = { strokes.clear() }) { Text(stringResource(R.string.gate_sign_clear)) }
                }
            } else {
                val q = questions[step - (if (d.enabled) 1 else 0)]
                Text(stringResource(R.string.gate_question_of, step - (if (d.enabled) 1 else 0) + 1, questions.size), style = MaterialTheme.typography.labelLarge)
                Text(q.text, style = MaterialTheme.typography.headlineSmall)
                when (q.type) {
                    QuestionType.CHOICE -> FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        q.choices.filter { it.isNotBlank() }.forEach { c ->
                            val sel = answers[q.id] == c
                            if (sel) Button(onClick = { answers[q.id] = c }, modifier = Modifier.heightIn(min = dims.touchTarget)) { Text(c, style = MaterialTheme.typography.titleMedium) }
                            else OutlinedButton(onClick = { answers[q.id] = c }, modifier = Modifier.heightIn(min = dims.touchTarget)) { Text(c, style = MaterialTheme.typography.titleMedium) }
                        }
                    }
                    QuestionType.TEXT -> OutlinedTextField(
                        answers[q.id].orEmpty(), { answers[q.id] = it.take(200) },
                        modifier = Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.gate_your_answer)) },
                    )
                }
                if (q.required) Text(stringResource(R.string.gate_required), style = MaterialTheme.typography.bodySmall)
            }
        }
        Row(Modifier.widthIn(max = dims.contentMaxWidth).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (isDisclaimer) {
                OutlinedButton(onClick = { confirmDecline = true }, modifier = Modifier.weight(1f).heightIn(min = dims.touchTarget)) {
                    Text(stringResource(R.string.gate_decline))
                }
                Button(
                    onClick = { accepted = true; if (step + 1 < steps) step++ else finish() },
                    enabled = !d.signature || strokes.isNotEmpty(),
                    modifier = Modifier.weight(1f).heightIn(min = dims.touchTarget),
                ) { Text(stringResource(R.string.gate_agree)) }
            } else {
                val q = questions[step - (if (d.enabled) 1 else 0)]
                val firstQuestion = step == (if (d.enabled) 1 else 0)
                if (!firstQuestion) FilledTonalButton(onClick = { step-- }, modifier = Modifier.weight(1f).heightIn(min = dims.touchTarget)) {
                    Text(stringResource(R.string.gate_previous))
                }
                Button(
                    onClick = { if (step + 1 < steps) step++ else finish() },
                    enabled = SurveyRules.canAdvance(q, answers[q.id]),
                    modifier = Modifier.weight(1f).heightIn(min = dims.touchTarget),
                ) { Text(stringResource(if (step + 1 < steps) R.string.gate_next else R.string.gate_finish)) }
            }
        }
    }

    if (confirmDecline) {
        AlertDialog(
            onDismissRequest = { confirmDecline = false },
            title = { Text(stringResource(R.string.gate_decline_title)) },
            text = { Text(stringResource(R.string.gate_decline_body)) },
            confirmButton = { Button(onClick = { confirmDecline = false; onDecline() }) { Text(stringResource(R.string.gate_decline_confirm)) } },
            dismissButton = { TextButton(onClick = { confirmDecline = false }) { Text(stringResource(R.string.gate_decline_back)) } },
        )
    }
}

@Composable
private fun SignaturePad(strokes: MutableList<List<Offset>>, modifier: Modifier) {
    var current by remember { mutableStateOf<List<Offset>>(emptyList()) }
    val ink = BoothTheme.colors.signatureInk
    Box(modifier.border(2.dp, MaterialTheme.colorScheme.outline, BoothTheme.shapes.thumb).background(BoothTheme.colors.qrBackground, BoothTheme.shapes.thumb)) {
        Canvas(
            Modifier.fillMaxSize().pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { current = listOf(it) },
                    onDrag = { change, _ -> current = current + change.position },
                    onDragEnd = { if (current.size > 1) strokes.add(current); current = emptyList() },
                    onDragCancel = { current = emptyList() },
                )
            },
        ) {
            (strokes + listOf(current)).forEach { s ->
                for (i in 1 until s.size) drawLine(ink, s[i - 1], s[i], strokeWidth = 4.dp.toPx(), cap = StrokeCap.Round)
            }
        }
        if (strokes.isEmpty() && current.isEmpty()) {
            Text(stringResource(R.string.gate_sign_hint), Modifier.align(Alignment.Center), textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Signature strokes on a transparent bitmap (drawn contain-fit into `signature` layers). */
private fun renderSignature(strokes: List<List<Offset>>, size: IntSize, color: Int): Bitmap {
    val bmp = Bitmap.createBitmap(size.width, size.height, Bitmap.Config.ARGB_8888)
    val c = android.graphics.Canvas(bmp)
    val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        style = android.graphics.Paint.Style.STROKE
        strokeWidth = size.height / 40f
        strokeCap = android.graphics.Paint.Cap.ROUND
        strokeJoin = android.graphics.Paint.Join.ROUND
    }
    strokes.forEach { s ->
        val path = android.graphics.Path()
        s.forEachIndexed { i, o -> if (i == 0) path.moveTo(o.x, o.y) else path.lineTo(o.x, o.y) }
        c.drawPath(path, p)
    }
    return bmp
}
