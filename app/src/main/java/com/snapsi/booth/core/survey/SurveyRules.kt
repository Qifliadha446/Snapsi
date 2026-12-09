package com.snapsi.booth.core.survey

import com.snapsi.booth.core.csv.Csv
import com.snapsi.booth.core.event.DisclaimerConfig
import com.snapsi.booth.core.event.QuestionType
import com.snapsi.booth.core.event.SurveyConfig
import com.snapsi.booth.core.event.SurveyQuestion

/** One stored answer row (F12 observed shape). */
data class AnswerRow(val id: Long, val at: Long, val sessionId: String, val mediaFileName: String?, val question: String, val answer: String)

/** Consent / survey gate rules (F10 step 10, F12). */
object SurveyRules {
    /** Gate shows when the survey has a question or the disclaimer is on (F10 step 10). */
    fun gateNeeded(d: DisclaimerConfig, s: SurveyConfig): Boolean = d.enabled || s.active

    /** The questions guests see, in order (blank ones are skipped). */
    fun visibleQuestions(s: SurveyConfig): List<SurveyQuestion> = if (s.enabled) s.questions.filter { it.text.isNotBlank() } else emptyList()

    /** Can the guest move on from this question? Required questions need an answer. */
    fun canAdvance(q: SurveyQuestion, answer: String?): Boolean = !q.required || !answer.isNullOrBlank()

    /**
     * Removing a choice: a multiple-choice question must keep at least one (F12 edge case 1).
     * Returns the new list, or null when the removal is refused (staff see a warning).
     */
    fun removeChoice(q: SurveyQuestion, index: Int): List<String>? {
        if (q.type == QuestionType.CHOICE && q.choices.size <= 1) return null
        if (index !in q.choices.indices) return q.choices
        return q.choices.toMutableList().apply { removeAt(index) }
    }

    /** Answers for layout fields: one per visible question (1-based answerIndex), blank when skipped. */
    fun layoutAnswers(questions: List<SurveyQuestion>, answers: Map<String, String>): List<String> =
        questions.map { answers[it.id].orEmpty() }

    /** CSV export: id, date, file name, question, answer (+ session id for staff), UTF-8 with BOM (D80). */
    fun csv(rows: List<AnswerRow>): String = Csv.write(
        listOf("id", "date", "session", "fileName", "question", "answer"),
        rows.map { listOf(it.id.toString(), Csv.time(it.at), it.sessionId, it.mediaFileName, it.question, it.answer) },
    )
}
