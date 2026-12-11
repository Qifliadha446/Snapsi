package com.snapsi.booth.core.event

import com.snapsi.booth.core.filter.PhotoFilter
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive

/**
 * The per-event configuration document (F03). Stored as JSON in the event row. Every field has a default,
 * so a missing group falls back to defaults; unknown keys are ignored (forward compatible).
 */
@Serializable
data class EventConfig(
    val settingsVersion: Int = CURRENT_VERSION,
    val modes: CaptureModes = CaptureModes(),
    val welcome: WelcomeConfig = WelcomeConfig(),
    val capture: CaptureConfig = CaptureConfig(),
    val layouts: LayoutSelection = LayoutSelection(),
    val sharing: SharingConfig = SharingConfig(),
    val print: PrintConfig = PrintConfig(),
    val payment: PaymentConfig = PaymentConfig(),
    /** Stage 2 (Round A): consent and survey (F12), display filter (F30), hardware triggers (F07). */
    val disclaimer: DisclaimerConfig = DisclaimerConfig(),
    val survey: SurveyConfig = SurveyConfig(),
    val display: DisplayConfig = DisplayConfig(),
    val triggers: TriggerConfig = TriggerConfig(),
    /** Round C: guest flow (packages, optional review, QR and play-again screens) and the idle screen. */
    val flow: GuestFlowConfig = GuestFlowConfig(),
    val idle: IdleConfig = IdleConfig(),
    /** Round D2: texts printed on the strip by layout field/text layers. */
    val texts: StripTexts = StripTexts(),
    /** Round D3: countdown voice, idle music and volume (shutter on/off stays in [CaptureConfig.shutterSound]). */
    val sound: SoundConfig = SoundConfig(),
    /** V1: the event's date (ISO yyyy-MM-dd), set in Acara; null = not set (the strip date stays "today"). */
    val date: String? = null,
    /** 1.1.0 "Siapkan acara": optional venue, shown to staff only. */
    val location: String = "",
    /** 1.1.0 "Siapkan acara": which guide steps staff confirmed or skipped (see core/setup/EventSetup). */
    val setup: SetupState = SetupState(),
) {
    companion object {
        const val CURRENT_VERSION = 1

        val json = Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
            coerceInputValues = true
            explicitNulls = false
        }

        /** Our defaults for a new event (D10): photo + offline QR on, usable without edits; 1.1.0: guided setup tracked. */
        fun newEventDefaults(): EventConfig = EventConfig(setup = SetupState(tracked = true))

        fun encode(config: EventConfig): String = json.encodeToString(serializer(), config)

        /**
         * Decodes a stored document. Unknown (newer) or broken versions fall back to defaults (D14);
         * the returned flag tells the caller to log it.
         */
        fun decode(text: String?): Pair<EventConfig, Boolean> {
            if (text.isNullOrBlank()) return EventConfig() to true
            return try {
                val obj = json.parseToJsonElement(text) as JsonObject
                val version = obj["settingsVersion"]?.jsonPrimitive?.intOrNull ?: 0
                if (version > CURRENT_VERSION || version < 1) return EventConfig() to true
                json.decodeFromJsonElement(serializer(), obj).sanitised() to false
            } catch (e: Exception) {
                EventConfig() to true
            }
        }
    }

    /** Clamps values into their allowed ranges. */
    fun sanitised(): EventConfig = copy(
        capture = capture.copy(
            firstDelaySec = capture.firstDelaySec.coerceIn(0, 30),
            betweenDelaySec = capture.betweenDelaySec.coerceIn(0, 30),
            displaySec = capture.displaySec.coerceIn(0, 10),
        ),
        welcome = welcome.copy(idleSlideshowSec = welcome.idleSlideshowSec.coerceIn(15, 3600)),
        sharing = sharing.copy(
            retakesPerSession = sharing.retakesPerSession.coerceIn(0, 5),
            timeoutSec = sharing.timeoutSec.coerceIn(5, 600),
            offlineLinkHours = sharing.offlineLinkHours.coerceIn(1, 24 * 14),
        ),
        print = print.copy(
            maxPrintsPerEvent = print.maxPrintsPerEvent.coerceAtLeast(0),
            maxCopiesPerGuest = print.maxCopiesPerGuest.coerceIn(1, 10),
        ),
        payment = payment.copy(
            pricePerSession = payment.pricePerSession.coerceAtLeast(PaymentConfig.MIN_PRICE),
            pricePerExtraCopy = payment.pricePerExtraCopy.coerceAtLeast(0),
            timeoutSec = payment.timeoutSec.coerceIn(60, 900),
            quickConfirmSec = payment.quickConfirmSec.coerceIn(0, 120),
        ),
        layouts = layouts.copy(selectedIndex = layouts.selectedIndex.coerceAtLeast(0)),
        location = location.take(80),
        survey = survey.copy(questions = survey.questions.take(SurveyConfig.MAX_QUESTIONS).map { q ->
            q.copy(choices = q.choices.ifEmpty { listOf("") })
        }),
        display = display.copy(
            lastHours = display.lastHours.takeIf { it in DisplayConfig.HOUR_OPTIONS } ?: 0,
            slideSec = display.slideSec.coerceIn(2, 60),
        ).let { if (it.anySelected) it else it.copy(prints = true) },
        flow = flow.sanitised(),
        sound = sound.sanitised(),
        triggers = triggers.copy(motionSensitivity = triggers.motionSensitivity.coerceIn(0f, 1f), cooldownSec = triggers.cooldownSec.coerceIn(1, 60)),
    )

    val enabledModes: List<CaptureMode>
        get() = buildList {
            if (modes.photo) add(CaptureMode.PHOTO)
            // GIF/boomerang stay hidden unless staff turned on the extra modes (Round C).
            if (modes.gif && flow.animationModes) add(CaptureMode.GIF)
            if (modes.boomerang && flow.animationModes) add(CaptureMode.BOOMERANG)
            if (modes.video) add(CaptureMode.VIDEO)
        }
}

@Serializable
enum class CaptureMode {
    @SerialName("photo") PHOTO,
    @SerialName("gif") GIF,
    @SerialName("boomerang") BOOMERANG,
    @SerialName("video") VIDEO,
}

@Serializable
data class CaptureModes(
    val photo: Boolean = true,
    val gif: Boolean = false,
    val video: Boolean = false,
    val boomerang: Boolean = false,
    val printableGif: Boolean = false,
)

@Serializable
data class WelcomeConfig(
    val title: String = "",
    val subtitle: String = "",
    val startButtonColor: String = "#6750A4",
    val backgroundColor: String = "#FFFFFF",
    val textColor: String = "#1C1B1F",
    val backdropAssetId: String? = null,
    val backdropEnabled: Boolean = false,
    val fillScreen: Boolean = true,
    val showGalleryButton: Boolean = false,
    val designWidth: Int = 0,
    val designHeight: Int = 0,
    /** Round A: attract layer ("Tap to start") over the welcome screen. */
    val attract: Boolean = true,
    /** Live camera preview behind the design (F06); mirrored for the front camera. */
    val liveCamera: Boolean = true,
    /** Idle slideshow of recent strips (F06 phase 3b design choice, off by default). */
    val idleSlideshow: Boolean = false,
    val idleSlideshowSec: Int = 60,
)

@Serializable
data class CaptureConfig(
    val firstDelaySec: Int = 5,
    val betweenDelaySec: Int = 5,
    val displaySec: Int = 2,
    val generateAnimation: Boolean = false,
    val publishToGallery: Boolean = true,
    /** Round A: white screen flash and the system shutter sound on each shot. */
    val flash: Boolean = true,
    val shutterSound: Boolean = true,
    /** Show the current layout slot as a frame over the live preview. */
    val slotOverlay: Boolean = true,
    /** Colour filter for the photos (per-event default) and whether guests may choose on the review screen. */
    val filter: PhotoFilter = PhotoFilter.NONE,
    val guestFilterChoice: Boolean = false,
    /** Round C: tap before each shot (default) or the classic automatic sequence. */
    val shotTrigger: ShotTrigger = ShotTrigger.TAP,
)

@Serializable
enum class ShotTrigger {
    @SerialName("tap") TAP,
    @SerialName("auto") AUTO,
}

@Serializable
data class LayoutSelection(
    val layoutIds: List<String> = emptyList(),
    val selectedIndex: Int = 0,
)

@Serializable
enum class ButtonPosition {
    @SerialName("bottom") BOTTOM,
    @SerialName("side") SIDE,
}

@Serializable
data class SharingConfig(
    val title: String = "",
    val timeoutSec: Int = 21,
    val buttonPosition: ButtonPosition = ButtonPosition.BOTTOM,
    val offlineQr: Boolean = true,
    val offlineLinkHours: Int = 24,
    val retakeEnabled: Boolean = true,
    val retakeLabel: String = "",
    /** Retakes allowed per (paid) session; default 1 (Round A). */
    val retakesPerSession: Int = 1,
)

@Serializable
data class PrintConfig(
    val enabled: Boolean = true,
    val automatic: Boolean = false,
    val limitPrints: Boolean = false,
    val maxPrintsPerEvent: Int = 0,
    val maxCopiesPerGuest: Int = 1,
)

@Serializable
enum class PaymentMode {
    @SerialName("off") OFF,
    @SerialName("staticQris") STATIC_QRIS,
    @SerialName("dynamicQris") DYNAMIC_QRIS,
}

@Serializable
data class PaymentConfig(
    val mode: PaymentMode = PaymentMode.OFF,
    val pricePerSession: Long = 25_000,
    val pricePerExtraCopy: Long = 0,
    val vouchersEnabled: Boolean = false,
    val timeoutSec: Int = 300,
    val quickConfirmSec: Int = 0,
    val embedAmount: Boolean = false,
    val showPriceOnButtons: Boolean = true,
) {
    companion object {
        const val MIN_PRICE = 1_000L
    }
}

/** Disclaimer / consent step (F12). Declining cancels the session and deletes its photos. */
@Serializable
data class DisclaimerConfig(
    val enabled: Boolean = false,
    val text: String = "",
    /** Ask the guest to sign; the signature fills `signature` field layers (F09-layout-format). */
    val signature: Boolean = false,
)

@Serializable
enum class QuestionType {
    @SerialName("choice") CHOICE,
    @SerialName("text") TEXT,
}

@Serializable
data class SurveyQuestion(
    val id: String,
    val text: String = "",
    val type: QuestionType = QuestionType.CHOICE,
    val choices: List<String> = listOf("Yes", "No"),
    val required: Boolean = false,
)

/** Survey (F12): up to 10 questions (layout answer fields are 1–10). Shown after the last shot. */
@Serializable
data class SurveyConfig(
    val enabled: Boolean = false,
    val questions: List<SurveyQuestion> = emptyList(),
) {
    val active: Boolean get() = enabled && questions.any { it.text.isNotBlank() }

    companion object {
        const val MAX_QUESTIONS = 10
    }
}

/**
 * Display settings (F30): which content guests see in the gallery and slideshows, and how far back.
 * The five content flags of the spec; [lastHours] 0 = no time limit.
 */
@Serializable
data class DisplayConfig(
    val prints: Boolean = true,
    val singles: Boolean = false,
    val gifs: Boolean = true,
    val clips: Boolean = true,
    val videos: Boolean = true,
    val lastHours: Int = 0,
    /** Seconds per slide in the slideshows (F34 local part). */
    val slideSec: Int = 5,
) {
    val anySelected: Boolean get() = prints || singles || gifs || clips || videos
    val allSelected: Boolean get() = prints && singles && gifs && clips && videos

    companion object {
        val HOUR_OPTIONS = listOf(0, 1, 3, 6, 12, 24)
    }
}

/** Hardware triggers (F06 volume keys, F07 motion). */
@Serializable
data class TriggerConfig(
    val volumeKeys: Boolean = true,
    val motion: Boolean = false,
    /** 0 = hard to trigger, 1 = easy; observed default 0.5. */
    val motionSensitivity: Float = 0.5f,
    /** Mode the motion trigger starts; null = first enabled mode (the original used boomerang). */
    val motionMode: CaptureMode? = null,
    val cooldownSec: Int = 5,
)

/** A price package (Round C): what the guest pays and how many strips print automatically. */
@Serializable
data class PricePackage(
    val id: String,
    val name: String = "",
    /** Price in IDR; 0 = free (no payment step). */
    val price: Long = 0,
    /** Strips printed automatically after the session. */
    val prints: Int = 1,
) {
    companion object {
        const val MAX_PRINTS = 10

        val DEFAULTS = listOf(
            PricePackage("p1", "1 strip", 15_000, 1),
            PricePackage("p2", "2 strips", 25_000, 2),
            PricePackage("p3", "3 strips", 35_000, 3),
        )
    }
}

/**
 * Round C guest flow: idle → layout → package → payment → camera → processing/printing → QR → play again.
 * [review] adds the old review/retake screen after processing (off by default).
 */
@Serializable
data class GuestFlowConfig(
    val packages: List<PricePackage> = PricePackage.DEFAULTS,
    val review: Boolean = false,
    /** Seconds the download-QR screen stays before "Play again?". */
    val qrScreenSec: Int = 30,
    /** Seconds the "Play again?" screen waits before going back to idle. */
    val playAgainSec: Int = 60,
    /** Shows GIF/boomerang options (editor switches and chooser cards); hidden by default. */
    val animationModes: Boolean = false,
) {
    fun packageOrDefault(id: String?): PricePackage = packages.firstOrNull { it.id == id } ?: packages.first()

    fun sanitised(): GuestFlowConfig {
        val seen = HashSet<String>()
        val list = packages.take(MAX_PACKAGES).mapIndexed { i, p ->
            val id = p.id.takeIf { it.isNotBlank() && seen.add(it) }
                ?: generateSequence(i + 1) { it + 1 }.map { "p$it" }.first { seen.add(it) }
            p.copy(id = id, name = p.name.take(40), price = p.price.coerceIn(0, 100_000_000), prints = p.prints.coerceIn(0, PricePackage.MAX_PRINTS))
        }.ifEmpty { PricePackage.DEFAULTS.take(1) }
        return copy(packages = list, qrScreenSec = qrScreenSec.coerceIn(10, 600), playAgainSec = playAgainSec.coerceIn(10, 600))
    }

    companion object {
        const val MAX_PACKAGES = 3
    }
}

/** Idle screen (Round C): a staff-chosen looping video, else the word "Snapsi". The file lives in the event's files folder. */
@Serializable
data class IdleConfig(
    /** File name inside `files/eventfiles/<eventId>/`, or null. */
    val videoFile: String? = null,
    /** V1: what the idle screen shows (video by default; the snapsi logo when there is no video). */
    val mode: IdleMode = IdleMode.VIDEO,
    /** 1.1.0 [IdleMode.IMAGE]: JPG/PNG inside `files/eventfiles/<eventId>/`, or null. */
    val imageFile: String? = null,
    /** 1.1.0: fill the screen (crop) or fit the whole image. */
    val imageFill: Boolean = true,
)

/** V1 idle screen options per event. LIVE_CAMERA and SLIDESHOW bring back the Round A welcome options; 1.1.0 adds IMAGE and LOGO. */
@Serializable
enum class IdleMode {
    @SerialName("video") VIDEO,
    @SerialName("image") IMAGE,
    @SerialName("liveCamera") LIVE_CAMERA,
    @SerialName("slideshow") SLIDESHOW,
    @SerialName("logo") LOGO,
}

/**
 * 1.1.0 "Siapkan acara" progress, kept in the event's config JSON. [tracked] is false for events made before the
 * guide existed: their steps count as done when the event's facts are fine, so old events never turn red.
 */
@Serializable
data class SetupState(
    val tracked: Boolean = false,
    /** Step keys staff confirmed ("Pakai ini" / "Lanjut"). */
    val confirmed: List<String> = emptyList(),
    /** Optional step keys staff skipped ("Lewati"). */
    val skipped: List<String> = emptyList(),
)

/**
 * Per-event strip texts (Round D2), used by layout field layers (`coupleNames`, `hashtag`, `customText`,
 * `eventName`, `date`/`datetime`) and by `{couple}`, `{hashtag}`, `{custom}`, `{event}`, `{date}` in text layers.
 */
@Serializable
data class StripTexts(
    val coupleNames: String = "",
    /** Replaces the event name on the strip when set. */
    val eventTitle: String = "",
    val hashtag: String = "",
    val customText: String = "",
    /** Date format for date fields; blank = the layout's own format. */
    val dateFormat: String = "",
) {
    companion object {
        /** Offered in the editor; staff can also type their own pattern. */
        val DATE_FORMATS = listOf("", "dd/MM/yyyy", "dd/MM/yyyy HH:mm", "d MMMM yyyy", "dd.MM.yy", "EEEE, d MMMM yyyy")
    }
}

/** The strip texts applied to a compositing context; the event title, when set, replaces the event name. */
fun com.snapsi.booth.core.layout.CompositeContext.withTexts(t: StripTexts): com.snapsi.booth.core.layout.CompositeContext = copy(
    eventName = t.eventTitle.trim().ifBlank { eventName },
    coupleNames = t.coupleNames,
    hashtag = t.hashtag,
    customText = t.customText,
    dateFormat = t.dateFormat.trim().ifBlank { null },
)

@Serializable
enum class VoiceLanguage {
    @SerialName("id") ID,
    @SerialName("en") EN,
}

/** Sounds (Round D3). Everything can be switched off; [enabled] silences all of it. */
@Serializable
data class SoundConfig(
    val enabled: Boolean = true,
    /** Voice and shutter volume, 0–100 %. */
    val volume: Int = 80,
    val countdownVoice: Boolean = true,
    val voiceLanguage: VoiceLanguage = VoiceLanguage.ID,
    /** Recorded countdown file (event file store); null = Android text-to-speech. */
    val voiceFile: String? = null,
    val idleMusic: Boolean = true,
    /** MP3 played on the idle screen (event file store); null = no music. */
    val musicFile: String? = null,
    val musicVolume: Int = 40,
) {
    fun sanitised(): SoundConfig = copy(volume = volume.coerceIn(0, 100), musicVolume = musicVolume.coerceIn(0, 100))
}
