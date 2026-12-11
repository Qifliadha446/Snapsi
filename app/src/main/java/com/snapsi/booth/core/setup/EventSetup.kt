package com.snapsi.booth.core.setup

import com.snapsi.booth.core.event.EventConfig
import com.snapsi.booth.core.event.PaymentMode
import com.snapsi.booth.core.event.SetupState

/**
 * 1.1.0 "Siapkan acara" (D162): the per-event guide. Ten steps in this order; [required] is the step's base rule
 * ([EventSetup.isRequired] adds that payment is only required when guests pay).
 */
enum class SetupStep(val key: String, val required: Boolean) {
    NAME("name", true),
    LAYOUTS("layouts", true),
    TEXTS("texts", false),
    PACKAGES("packages", true),
    PAYMENT("payment", true),
    IDLE("idle", false),
    SOUND("sound", false),
    SURVEY("survey", false),
    FLOW("flow", false),
    SUMMARY("summary", false),
    ;

    companion object {
        fun byKey(key: String?): SetupStep? = entries.firstOrNull { it.key == key }
    }
}

/** DONE = confirmed (and its facts are fine); SKIPPED = optional and skipped; TODO = optional, not yet; MISSING = required, not done (red). */
enum class StepStatus { DONE, SKIPPED, TODO, MISSING }

/** Facts outside the event config that the rules need (data layer fills them in). */
data class SetupFacts(
    val name: String,
    /** Layouts of the event that are installed on this device. */
    val layoutCount: Int,
    /** This device has a valid merchant QRIS. */
    val qrisValid: Boolean,
)

object EventSetup {
    /** Step 1 pre-fills the name with this; the bare prefix alone is not a name yet. */
    const val NAME_PREFIX = "Snapsi x "

    val STEPS: List<SetupStep> = SetupStep.entries

    /** Guests pay: static QRIS is on and some session costs money (a package, or GIF/boomerang when shown). */
    fun paid(c: EventConfig): Boolean =
        c.payment.mode == PaymentMode.STATIC_QRIS && (c.flow.packages.any { it.price > 0 } || c.flow.animationModes)

    fun nameValid(name: String): Boolean {
        val n = name.trim()
        return n.isNotEmpty() && !n.equals(NAME_PREFIX.trim(), ignoreCase = true)
    }

    /** Payment is required only when guests pay (then a valid QRIS must exist); every other step keeps its base rule. */
    fun isRequired(step: SetupStep, c: EventConfig): Boolean = if (step == SetupStep.PAYMENT) paid(c) else step.required

    /** The event's own facts for a step (true for steps without facts). */
    fun factsOk(step: SetupStep, c: EventConfig, f: SetupFacts): Boolean = when (step) {
        SetupStep.NAME -> nameValid(f.name)
        SetupStep.LAYOUTS -> f.layoutCount >= 1
        SetupStep.PAYMENT -> !paid(c) || f.qrisValid
        else -> true
    }

    fun status(step: SetupStep, c: EventConfig, f: SetupFacts): StepStatus {
        val ok = factsOk(step, c, f)
        val required = isRequired(step, c)
        // Events made before the guide: done when the facts are fine (old events never turn red on update).
        if (!c.setup.tracked) return if (ok) StepStatus.DONE else StepStatus.MISSING
        return when {
            step.key in c.setup.confirmed && ok -> StepStatus.DONE
            !required && step.key in c.setup.skipped -> StepStatus.SKIPPED
            required -> StepStatus.MISSING
            else -> StepStatus.TODO
        }
    }

    /** The shared colour rule ([com.snapsi.booth.core.readiness.CheckState]): only a required step that isn't done is a problem. */
    fun checkState(step: SetupStep, c: EventConfig, f: SetupFacts): com.snapsi.booth.core.readiness.CheckState = when (status(step, c, f)) {
        StepStatus.DONE -> com.snapsi.booth.core.readiness.CheckState.OK
        StepStatus.SKIPPED -> com.snapsi.booth.core.readiness.CheckState.SKIPPED
        StepStatus.TODO -> com.snapsi.booth.core.readiness.CheckState.OPTIONAL
        StepStatus.MISSING -> com.snapsi.booth.core.readiness.CheckState.PROBLEM
    }

    fun statuses(c: EventConfig, f: SetupFacts): Map<SetupStep, StepStatus> = STEPS.associateWith { status(it, c, f) }

    /** Steps done or skipped, for "Setup acara n/10". */
    fun doneCount(c: EventConfig, f: SetupFacts): Int = STEPS.count { status(it, c, f).let { s -> s == StepStatus.DONE || s == StepStatus.SKIPPED } }

    /** Required steps not done yet, in step order. */
    fun missingRequired(c: EventConfig, f: SetupFacts): List<SetupStep> = STEPS.filter { isRequired(it, c) && status(it, c, f) != StepStatus.DONE }

    /** Dashboard card turns green: every required step is done. */
    fun requiredDone(c: EventConfig, f: SetupFacts): Boolean = missingRequired(c, f).isEmpty()

    /** Reopening resumes here: the first step 1–9 not done or skipped, else the summary. */
    fun resumeStep(c: EventConfig, f: SetupFacts): SetupStep =
        STEPS.firstOrNull { it != SetupStep.SUMMARY && status(it, c, f).let { s -> s == StepStatus.TODO || s == StepStatus.MISSING } } ?: SetupStep.SUMMARY

    /** Can staff go on from [step]? Required steps need their facts. */
    fun canConfirm(step: SetupStep, c: EventConfig, f: SetupFacts): Boolean = factsOk(step, c, f)

    /** "Pakai ini" / "Lanjut": saved right away so leaving mid-way keeps progress. */
    fun confirm(c: EventConfig, step: SetupStep): EventConfig = c.copy(
        setup = SetupState(tracked = true, confirmed = (c.setup.confirmed + step.key).distinct(), skipped = c.setup.skipped - step.key),
    )

    /** "Lewati": only optional steps; a required step is returned unchanged. */
    fun skip(c: EventConfig, step: SetupStep): EventConfig =
        if (isRequired(step, c)) c
        else c.copy(setup = SetupState(tracked = true, confirmed = c.setup.confirmed - step.key, skipped = (c.setup.skipped + step.key).distinct()))

    /**
     * "Salin dari acara sebelumnya" (and Duplikat): the [source] event's layouts, frame, strip text, packages,
     * payment, idle, sound, survey/consent and guest-flow settings; the [target] keeps its date, location and a fresh
     * guide (every step asks again). Records, sessions and photos live in the database, never in the config.
     */
    fun copyFrom(target: EventConfig, source: EventConfig): EventConfig = source.copy(
        settingsVersion = EventConfig.CURRENT_VERSION,
        date = target.date,
        location = target.location,
        setup = SetupState(tracked = true),
    )
}
