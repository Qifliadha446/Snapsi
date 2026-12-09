# Developer Guide

How Snapsi V1 is built: project structure, architecture, data model, build and test commands, how to add a feature, where the payment-gateway interface is, and the clean-room rule.

## The clean-room rule

Snapsi is a **clean-room** implementation. The only behaviour reference is the **`specs/`** folder (`docs/PLAN.md`: "Source of truth: `specs/` (clean-room specs)").

- The specs describe behaviour **in our own words**: no original code, identifiers, UI strings or service addresses (`specs/INDEX.md`).
- Build only from `specs/`, our own decisions (`docs/DECISIONS.md`) and public documentation (Android, ESC/POS, EMVCo QR).
- **Do not** open, decompile or copy any other photo-booth app, its resources, strings, layouts or network endpoints, and do not use the analysis reports the specs were derived from.
- When a spec is unclear, write the question in `docs/QUESTIONS.md` and record the choice made as a decision (`D<n>`) in `docs/DECISIONS.md`.
- New features beyond the specs (e.g. F41 thermal printing, F42 payment) get their own spec in `specs/` first.

## Project structure

```
Snapsi/
├── app/
│   ├── build.gradle.kts            app module (applicationId com.snapsi.booth, versionName 1.0)
│   ├── schemas/                    Room schema JSON (exportSchema), versions 1–3
│   └── src/
│       ├── main/java/com/snapsi/booth/   app code (below)
│       ├── main/res/               strings (values, values-in), font, drawables, mipmaps, xml
│       └── test/java/com/snapsi/booth/   JVM unit tests + DesignCheckTest (Robolectric)
├── gradle/libs.versions.toml       dependency versions
├── specs/                          clean-room behaviour specs (Fnn-*.md, ROADMAP, BACKEND-NEEDS)
├── docs/                           PLAN, PROGRESS, DECISIONS, QUESTIONS, TEST-CHECKLIST, TEST-RESULTS, design-check/
├── Design/                         logo and Fredoka font sources
├── SNAPSI UI/                      screen mockups (JPEG)
└── KNOWLEDGE BASE/                 this documentation
```

### Packages (`com.snapsi.booth`)

| Package | Contents |
|---|---|
| (root) | `SnapsiApp` (creates `AppContainer`), `MainActivity` (splash, default language, Compose host), `AppContainer` (manual DI and app-wide operations), `StartupRoutine`, `BootReceiver` |
| `core/*` | **Pure Kotlin logic, no Android UI**, unit-tested: `anim`, `assets`, `backup`, `bundle`, `capture`, `csv`, `display`, `event` (EventConfig), `filter`, `flow` (GuestFlowRules), `frame`, `http` (server, routing, guest page), `id`, `layout` (format, parser, built-ins, geometry), `money` (Idr), `payment` (PaymentProvider), `pin`, `print` (ESC/POS, thermal image, rules, paper roll), `qr`, `qris`, `readiness`, `records`, `report`, `sound`, `survey`, `trigger`, `voucher` |
| `data/db` | Room database `AppDatabase` (`snapsi.db`, v3), entities, DAOs, migrations 1→2→3 |
| `data/repo` | Repositories: events, sessions, payments, records, backup, `DataManager` (delete, diagnostics, reset), `LockManager` (PIN) |
| `data/settings` | `DeviceSettings` in DataStore `device_settings` |
| `data/secure` | `SecretBox` (Android Keystore AES-GCM) |
| `data/files` | `AppFiles` (folder layout), `AppLog` (rolling log) |
| `camera` | CameraX capture engine |
| `compose` | Compositing (`Compositor`, `SessionProcessor`), animations (`AnimationMaker`, `Mp4Writer`), `GalleryPublisher` |
| `printing` | `PrintQueue`, `BluetoothPrinterLink`, `ThermalRaster`, `TestPage`, `PrintForegroundService` |
| `server` | `OfflineShareService` (download server lifecycle), `NetworkInfo` |
| `sound` | `SoundEngine` (voice, shutter), `IdleMusic` |
| `kiosk` | Kiosk controller (lock, screen pinning) |
| `ui/*` | Compose screens: `start` (splash, wizard), `welcome`, `flow` (layout, package, play again), `payment`, `capture`, `review`, `sharing`, `media`, `slideshow`, `staff` (dashboard, readiness, quick menu, pause, end event), `settings` (15 tabs), `events`, `frame`, `report`, `kiosk`, `pin`, `components`, `theme`, `nav` |

## Architecture

- **Single activity** (`MainActivity`, an `AppCompatActivity` for per-app language) hosting Jetpack Compose with Material 3. Wrappers: `SnapsiTheme` → `StaffGateHost` (PIN prompts) → `KioskHost` → `AppNav`.
- **Navigation Compose** with string routes in `ui/nav/AppNav.kt` (`Routes`): splash, wizard, dashboard, readiness, events, event editor, settings (`settings?tab=`), welcome, layouts, packages, payment, capture, review, printing, sharing, play again, gallery, slideshow, pause, end event, report, backup, media, frame editor, home app, storage problem. `Routes.GUEST` lists the guest routes (hidden staff corner).
- **Manual dependency injection**: `AppContainer` holds the database, settings, repositories, print queue, share server, sound engine, kiosk and lock managers. Screens get it with `appContainer()`.
- **State**: screens observe Room `Flow`s and DataStore with `collectAsState`; no ViewModels for most screens. Event config changes go through `EventRepository.updateConfig { … }`, which sanitises and saves the JSON.
- **Pure core**: rules are in `core/*` as plain functions/objects so they can be unit-tested without Android (e.g. `GuestFlowRules`, `PrintRules`, `PaperRoll`, `Readiness`, `Qris`, `Vouchers`, `LayoutParser`).
- **Start-up** (`StartupRoutine`, `ui/start/SplashScreen.kt`): finishes an interrupted reset, checks storage, clock and event completeness, offers to recover an interrupted session, and routes: wizard (fresh install) → dashboard, or straight to the idle screen when the booth was left locked.
- **Background work**: the print queue (one worker, coroutine, foreground service while jobs run) and the download server (own thread pool on a `ServerSocket`).

## Data model

### Database (`snapsi.db`, Room, version 3)

| Table | Key columns / values |
|---|---|
| `event` | id (ULID), name, configJson, settingsVersion, appVersion, deviceId, createdAt, updatedAt (the event date lives inside the config) |
| `layout` | id, name, folder, width, height, dpi, shotCount, thumbPath, media, builtIn, importedAt, warnings |
| `asset` | id, sha256 (unique), ext, mime, sizeBytes, width, height, originalName, category, importedAt |
| `event_asset` | eventId, assetId, role, sortOrder |
| `session` | id, eventId, layoutId, mode, state (inProgress, completed, cancelled), shotCount, capturedJson, paymentId, retakeCount, packageId, packageName, packagePrice, packagePrints, createdAt, updatedAt |
| `media` | id, sessionId, eventId, album, kind (original, single, printComposite, animation, video, boomerang, gif, boomerangGif), path, thumbPath, fileName, width, height, sizeBytes, galleryUri, shotIndex, captureTime, createdAt, deleted |
| `share_record` | id, eventId, sessionId, mediaIds, channel (print, offlineQr), recipient, copies, status (pending, inProgress, sent, failed, uncertain, cancelled), attempts, nextAttemptAt, lastError, paymentId, downloads, mediaDeleted, progress, queuedAt, createdAt, updatedAt |
| `payment_record` | id, eventId, sessionId, deviceId, mode (free, staticQris, dynamicQris, voucher), amount, item, quantity, status (pending, paid, expired, cancelled, needsRefund, refunded), confirmedBy, voucherCode, gatewayRef, staffRefNote, manualOverride, packageName, packagePrints, createdAt, paidAt, refundedAt, refundReason |
| `record_event` | id, recordId, kind, fromStatus, toStatus, reason, actor, at (audit trail) |
| `print_usage` | id, eventId, sessionId, recordId, sheets, paperMm, at |
| `voucher` | code, eventId, usesTotal, usesLeft, prints, expiresAt, createdAt |
| `share_token` | token, eventId, sessionId, mediaIds, createdAt, expiresAt |
| `survey_answer` | id, eventId, sessionId, mediaFileName, question, answer, at |

Schemas: `app/schemas/com.snapsi.booth.data.db.AppDatabase/{1,2,3}.json`; entity classes in `data/db/Entities.kt`.

### Event configuration (`core/event/EventConfig.kt`)

JSON per event, `settingsVersion = 1`, sanitised on every read/write. Sections and defaults:

| Section | Keys (default) |
|---|---|
| `modes` | photo (true), gif, boomerang, video, printableGif (false) |
| `welcome` | title, subtitle (""), attract (true), backdrop (none), fillScreen (true), showGalleryButton (false), liveCamera (legacy), idleSlideshowSec (60; 15–3600) |
| `capture` | firstDelaySec 5, betweenDelaySec 5 (0–30), displaySec 2 (0–10), publishToGallery true, flash true, shutterSound true, slotOverlay true, filter NONE, guestFilterChoice false, shotTrigger TAP |
| `layouts` | layoutIds [], selectedIndex 0 |
| `sharing` | title "", timeoutSec 21 (5–600), buttonPosition BOTTOM (unused), offlineQr true, offlineLinkHours 24 (1–336), retakeEnabled true, retakeLabel "", retakesPerSession 1 (0–5) |
| `print` | enabled true, automatic false, limitPrints false, maxPrintsPerEvent 0, maxCopiesPerGuest 1 (1–10) |
| `payment` | mode OFF, pricePerSession 25,000 (min 1,000), pricePerExtraCopy 0, vouchersEnabled false, timeoutSec 300 (60–900), quickConfirmSec 0 (0–120), embedAmount false, showPriceOnButtons true (unused) |
| `disclaimer` | enabled false, text, signature false |
| `survey` | enabled false, questions (≤ 10) |
| `display` | prints, gifs, clips, videos true; singles false; lastHours 0; slideSec 5 (2–60) |
| `triggers` | volumeKeys true, motion false, motionSensitivity 0.5, motionMode null, cooldownSec 5 |
| `flow` | packages (3 defaults; ≤ 3; prints 0–10; price 0–100,000,000), review false, qrScreenSec 30, playAgainSec 60 (10–600), animationModes false |
| `idle` | mode VIDEO / LIVE_CAMERA / SLIDESHOW, videoFile |
| `texts` | coupleNames, eventTitle, hashtag, customText, dateFormat |
| `sound` | enabled true, volume 80, countdownVoice true, voiceLanguage ID, voiceFile, idleMusic true, musicFile, musicVolume 40 |
| `date` | ISO date or null |

### Device settings (`data/settings/DeviceSettings.kt`, DataStore `device_settings`)

deviceId (kept on reset), deviceName ("Booth-XXXX"), firstRunDone, language, activeEventId, locked, pinHash, recoveryHash, PIN attempt state, cameraId, printer slot (address, name, paperDots 576/384, cutter, tuning), Wi-Fi (ssid, security WPA, sealed password, hidden), qrisSealed, autoStart, resetPending, lastCleanShutdown, lastVersionCode, lastExportAt, kioskTestMode (default `BuildConfig.DEBUG`), kioskNoteShown, paper roll (paperRollM 30, paperFeedMm 15, paperUsedMm, lastStripMm, paperRollStartedAt), lastTestPrintAt.

## Build and test

Requirements: Android Studio (its bundled JDK), Android SDK 37. On Windows with Git Bash:

```bash
export JAVA_HOME="/c/Program Files/Android/Android Studio/jbr"
./gradlew assembleDebug          # APK → app/build/outputs/apk/debug/app-debug.apk
./gradlew testDebugUnitTest      # all unit tests (268 at V1)
./gradlew lintDebug              # lint (0 errors at V1)
./gradlew testDebugUnitTest --tests "*DesignCheckTest*"   # screenshots → docs/design-check/
```

Add `--offline` when all dependencies are cached.

| Item | Value |
|---|---|
| Gradle wrapper | 9.9.3 |
| Android Gradle Plugin | 9.5.3 |
| Kotlin / KSP | 2.4.21 / 2.3.15 |
| SDK | minSdk 26, targetSdk 36, compileSdk 37 |
| Compose BOM | 2026.09.00 |
| Key libraries | CameraX 1.7.0, Navigation 2.10.2, Room 2.8.5, DataStore 1.3.0, kotlinx.serialization 1.13.0, coroutines 1.11.0, ZXing 3.5.4, SplashScreen 1.2.0, AppCompat 1.7.1 |
| Tests | JUnit 4.13.2, Robolectric 4.18.1 |

**Windows note:** Robolectric fails when the user's Maven folder path contains a space ("%20" in the path). `app/build.gradle.kts` passes `maven.repo.local` as the 8.3 short path of `~/.m2` for unit tests to work around it.

**Tests** (`app/src/test/java/com/snapsi/booth/`): `core/*Test.kt` cover pure logic (capture math, layouts, payments/QRIS/vouchers, printing, records, guest flow, backup, frames, sharing, V1 workflow and gaps). `design/DesignCheckTest.kt` renders 18 screens at 4 sizes with sample data.

**Device testing:** `docs/TEST-CHECKLIST.md` (manual steps) and `docs/TEST-RESULTS.xlsx`. The V1 device checklist has **not been run yet**.

## How to add a feature

1. **Spec first.** Check `specs/ROADMAP.md`; write or update `specs/Fnn-*.md` in your own words. Note open questions in `docs/QUESTIONS.md`.
2. **Decide.** Record non-obvious choices as `D<n>` in `docs/DECISIONS.md`.
3. **Config.** Per-event setting → add a field with a default to the right section of `EventConfig` and clamp it in `sanitised()` (old JSON keeps working because missing keys use defaults). Device setting → add a key to `DeviceSettings`.
4. **Data.** New table/column → entity + DAO in `data/db`, bump the database version, add a `Migration` in `AppDatabase`, commit the new schema JSON in `app/schemas/`.
5. **Logic in `core/`** as pure functions, with unit tests.
6. **UI.** Screen in `ui/<area>/`, route in `ui/nav/AppNav.kt` (add guest routes to `Routes.GUEST` so the hidden corner works), settings in a `ui/settings/*Tab.kt` and a `SettingsTab` entry / dashboard tile if needed. Use `BoothTheme`/`PillButton`/`SectionCard`; never hard-code colours.
7. **Strings** in both `res/values/` and `res/values-in/` (files `strings.xml`, `strings_round_a.xml`, `strings_cd.xml`, `strings_v1.xml`; new V1 strings use the `v1_` prefix in `strings_v1.xml`).
8. **Records.** Anything that costs money or paper writes a record and an audit entry.
9. **Check.** `testDebugUnitTest`, `lintDebug`, `DesignCheckTest`; add the feature to `docs/TEST-CHECKLIST.md`; update `docs/PROGRESS.md` and this knowledge base.

## Payment gateway interface

`app/src/main/java/com/snapsi/booth/core/payment/PaymentProvider.kt`:

```kotlin
interface PaymentProvider {
    val id: String                       // stored as the payment record's mode, e.g. "staticQris", "midtrans"
    val needsStaffConfirm: Boolean       // true for static QRIS (staff confirm), false for a gateway
    val pollIntervalMs: Long get() = 0L  // how often the payment screen polls status(); 0 = never
    suspend fun start(request: PaymentRequest): PaymentDisplay     // Qr(payload, merchantName) or NotConfigured
    suspend fun status(orderId: String): ProviderStatus = ProviderStatus.PENDING  // PENDING, PAID, FAILED, EXPIRED
    suspend fun cancel(orderId: String) {}
}
data class PaymentRequest(val orderId: String, val amount: Long, val description: String)
```

- V1 implementation: `StaticQrisProvider` (same file). `orderId` = the payment record id.
- Selection: `AppContainer.paymentProvider(event)` returns the provider; this is where a gateway provider is plugged in (e.g. when `payment.mode == DYNAMIC_QRIS`).
- Marking paid from a gateway: `PaymentRepository.markPaidByGateway(id, gatewayRef)` (sets `confirmedBy = "gateway"`).
- The settings chip "QRIS gateway (nanti)" exists but is disabled in `ui/settings/PaymentTab.kt`.
- Server side (gateway keys never on the tablet, webhook signature check, re-reading status): `specs/BACKEND-NEEDS.md` §12 and `specs/F42-guest-payment.md` (Mode B).

## Conventions

- Money: whole rupiah as `Long`; format with `core/money/Idr` ("Rp 25.000").
- Ids: ULID (`core/id/Ulid`); session ids `core/id/SessionId`.
- Logging: `AppLog.i/w/e(tag, msg)`; no personal data.
- Guest screens: `KioskWindow()`, idle timeouts with `rememberGuestCountdown` and `Modifier.resetsOnTouch`.
- Staff actions: wrap in `LocalStaffGate.current.request { … }` (`force = true` for sensitive actions).
