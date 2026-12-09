package com.snapsi.booth.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.snapsi.booth.R
import com.snapsi.booth.core.event.EventConfig
import com.snapsi.booth.core.event.QuestionType
import com.snapsi.booth.core.event.SurveyConfig
import com.snapsi.booth.core.event.SurveyQuestion
import com.snapsi.booth.core.id.Ulid
import com.snapsi.booth.core.survey.AnswerRow
import com.snapsi.booth.core.survey.SurveyRules
import com.snapsi.booth.ui.components.Exporter
import com.snapsi.booth.ui.components.FormColumn
import com.snapsi.booth.ui.components.SectionCard
import com.snapsi.booth.ui.components.SwitchRow
import com.snapsi.booth.ui.components.appContainer
import kotlinx.coroutines.launch
import java.io.File

/** Survey & consent tab (F12): disclaimer, question editor (≤ 10), answer count and CSV export. */
@Composable
fun SurveyTab(activeId: String?) {
    if (activeId == null) return
    val container = appContainer()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val event by remember(activeId) { container.events.observe(activeId) }.collectAsState(initial = null)
    val e = event ?: return
    val c = e.config
    val update: ((EventConfig) -> EventConfig) -> Unit = { t -> scope.launch { container.events.updateConfig(activeId, t) } }
    fun setQuestions(f: (List<SurveyQuestion>) -> List<SurveyQuestion>) = update { it.copy(survey = it.survey.copy(questions = f(it.survey.questions))) }
    val answerCount by remember(activeId) { container.db.survey().observeCount(activeId) }.collectAsState(initial = 0)
    // Message as (resource, argument) so it is resolved in composition.
    var message by remember { mutableStateOf<Pair<Int, String>?>(null) }
    val exportTitle = stringResource(R.string.survey_export)
    var lastChoiceWarn by remember { mutableStateOf(false) }

    FormColumn {
        SectionCard(stringResource(R.string.survey_disclaimer_section)) {
            SwitchRow(stringResource(R.string.survey_disclaimer_on), c.disclaimer.enabled, { v -> update { it.copy(disclaimer = it.disclaimer.copy(enabled = v)) } },
                help = stringResource(R.string.survey_disclaimer_help))
            if (c.disclaimer.enabled) {
                var text by remember(e.id) { mutableStateOf(c.disclaimer.text) }
                OutlinedTextField(text, { text = it.take(2000); update { cfg -> cfg.copy(disclaimer = cfg.disclaimer.copy(text = text)) } },
                    label = { Text(stringResource(R.string.survey_disclaimer_text)) }, minLines = 4, modifier = Modifier.fillMaxWidth())
                SwitchRow(stringResource(R.string.survey_signature), c.disclaimer.signature, { v -> update { it.copy(disclaimer = it.disclaimer.copy(signature = v)) } },
                    help = stringResource(R.string.survey_signature_help))
            }
        }
        SectionCard(stringResource(R.string.survey_section)) {
            SwitchRow(stringResource(R.string.survey_on), c.survey.enabled, { v -> update { it.copy(survey = it.survey.copy(enabled = v)) } },
                help = stringResource(R.string.survey_help))
            c.survey.questions.forEachIndexed { qi, q ->
                QuestionEditor(
                    index = qi, q = q, count = c.survey.questions.size,
                    onChange = { nq -> setQuestions { l -> l.map { if (it.id == q.id) nq else it } } },
                    onMove = { dir -> setQuestions { l -> l.toMutableList().apply { val t = qi + dir; if (t in indices) add(t, removeAt(qi)) } } },
                    onDelete = { setQuestions { l -> l.filter { it.id != q.id } } },
                    onLastChoice = { lastChoiceWarn = true },
                )
            }
            if (c.survey.questions.size < SurveyConfig.MAX_QUESTIONS) {
                OutlinedButton(onClick = { setQuestions { it + SurveyQuestion(id = Ulid.next()) } }) {
                    Icon(Icons.Default.Add, null); Text(stringResource(R.string.survey_add_question))
                }
            } else Text(stringResource(R.string.survey_max_questions), style = MaterialTheme.typography.bodySmall)
        }
        SectionCard(stringResource(R.string.survey_answers_section)) {
            Text(stringResource(R.string.survey_answers_count, answerCount))
            Button(onClick = {
                scope.launch {
                    val rows = container.db.survey().forEvent(activeId)
                    if (rows.isEmpty()) { message = R.string.survey_export_empty to ""; return@launch }
                    runCatching {
                        val csv = SurveyRules.csv(rows.map { AnswerRow(it.id, it.at, it.sessionId, it.mediaFileName, it.question, it.answer) })
                        val f = File(container.files.exports, "survey.csv").apply { writeText(csv, Charsets.UTF_8) }
                        Exporter.share(context, f, "text/csv", exportTitle)
                    }.onFailure { message = R.string.survey_export_failed to (it.message ?: "") }
                }
            }) { Text(stringResource(R.string.survey_export)) }
        }
    }
    message?.let { m ->
        AlertDialog(onDismissRequest = { message = null }, text = { Text(stringResource(m.first, m.second)) }, confirmButton = { TextButton(onClick = { message = null }) { Text(stringResource(R.string.ok)) } })
    }
    if (lastChoiceWarn) {
        AlertDialog(
            onDismissRequest = { lastChoiceWarn = false }, text = { Text(stringResource(R.string.survey_last_choice)) },
            confirmButton = { TextButton(onClick = { lastChoiceWarn = false }) { Text(stringResource(R.string.ok)) } },
        )
    }
}

@Composable
private fun QuestionEditor(
    index: Int, q: SurveyQuestion, count: Int,
    onChange: (SurveyQuestion) -> Unit, onMove: (Int) -> Unit, onDelete: () -> Unit, onLastChoice: () -> Unit,
) {
    var text by remember(q.id) { mutableStateOf(q.text) }
    SectionCard(stringResource(R.string.survey_question_n, index + 1)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(text, { text = it.take(200); onChange(q.copy(text = text)) }, label = { Text(stringResource(R.string.survey_question_text)) }, modifier = Modifier.weight(1f))
            IconButton(onClick = { onMove(-1) }, enabled = index > 0) { Icon(Icons.Default.ArrowUpward, stringResource(R.string.move_up)) }
            IconButton(onClick = { onMove(1) }, enabled = index < count - 1) { Icon(Icons.Default.ArrowDownward, stringResource(R.string.move_down)) }
            IconButton(onClick = onDelete) { Icon(Icons.Default.Delete, stringResource(R.string.delete)) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(q.type == QuestionType.CHOICE, { onChange(q.copy(type = QuestionType.CHOICE)) }, label = { Text(stringResource(R.string.survey_type_choice)) })
            FilterChip(q.type == QuestionType.TEXT, { onChange(q.copy(type = QuestionType.TEXT)) }, label = { Text(stringResource(R.string.survey_type_text)) })
            FilterChip(q.required, { onChange(q.copy(required = !q.required)) }, label = { Text(stringResource(R.string.survey_required)) })
        }
        if (q.type == QuestionType.CHOICE) {
            q.choices.forEachIndexed { ci, choice ->
                var ct by remember(q.id, ci) { mutableStateOf(choice) }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(ct, { ct = it.take(60); onChange(q.copy(choices = q.choices.toMutableList().also { l -> l[ci] = ct })) },
                        label = { Text(stringResource(R.string.survey_choice_n, ci + 1)) }, singleLine = true, modifier = Modifier.weight(1f))
                    IconButton(onClick = { SurveyRules.removeChoice(q, ci)?.let { onChange(q.copy(choices = it)) } ?: onLastChoice() }) {
                        Icon(Icons.Default.Close, stringResource(R.string.delete))
                    }
                }
            }
            if (q.choices.size < 8) TextButton(onClick = { onChange(q.copy(choices = q.choices + "")) }) { Text(stringResource(R.string.survey_add_choice)) }
        }
    }
}
