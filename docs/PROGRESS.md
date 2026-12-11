# Snapsi — Progress

Read this first when resuming. Then PLAN.md (structure) and DECISIONS.md (choices, D-numbers).

## How to build
- Set `JAVA_HOME=C:\Program Files\Android\Android Studio1\jbr` (bundled JBR 25; since 9 Dec 2026 the old `Android Studio\jbr` folder is incomplete — no `lib\jvm.cfg` — after a partial Studio update), then `gradlew assembleDebug` and `gradlew testDebugUnitTest`. After switching JDKs run `gradlew --stop` once.
- Release: see docs/RELEASE.md (signing key outside the project in `C:\Users\<user>\SnapsiKeys\`).
- SDK: `C:\Users\<user>\Documents\ANDROID STUDIO` (platform android-37.0, build-tools 36.0.0) — in `local.properties`.
- Gradle 9.9.3, AGP 9.5.3, Kotlin 2.4.21, KSP 2.3.15, Room 2.8.5, Compose BOM 2026.09.00 (newer BOMs need compileSdk 37.1).
- `testDebugUnitTest` includes the V1 screenshot test (`design/DesignCheckTest`, Robolectric): it rewrites `docs/design-check/`. Robolectric and the Compose test libraries were downloaded once online; afterwards `--offline` works.
- Lint: `gradlew lintDebug` (V1: 0 errors).

## Milestones
| # | Status |
|---|---|
| Step 0 | Done — toolchain, Gradle wrapper, PLAN.md, DECISIONS.md |
| M1 | Done — skeleton, nav, events list/editor, PIN lock, settings hub |
| M2 | Done — camera catalog, capture screen, shot loop, retry, interruption resume |
| M3 | Done — layout format parser/validator, import, built-ins, chooser, compositor |
| M4 | Done — thermal pipeline, ESC/POS, Bluetooth link, print queue + service, printer tab, print button |
| M5 | Done — sharing hub, offline HTTP server with tokens, photo + Wi-Fi QR, Wi-Fi settings, test QR |
| M6 | Done — QRIS Mode A, staff confirm, free records, vouchers, paid extra prints |
| M7 | Done — records + summary + CSV, About/data management, start-up routing + wizard + recovery, assets + event bundles |
| M8 | Done — Indonesian strings, portrait guest screens, localized labels, lint clean, hardening; TEST-CHECKLIST.md |

## M1 — done
- `core/`: Ulid, SessionId, Tokens, PinHasher (PBKDF2), PinAttemptPolicy, Idr, EventConfig (versioned JSON, defaults, fallback), PrinterSlot, WifiQr.
- `data/`: Room schema for **all** Stage 1 tables (version 1), DeviceSettings (DataStore), SecretBox (Keystore AES-GCM), AppFiles, AppLog (rolling file log), EventRepository, LockManager.
- UI: theme with tablet/phone dims, AppNav, Splash (minimal routing), Events list (empty state, create, duplicate, delete with media option), Event editor (general, modes, timings, welcome, sharing, print), Welcome screen (mode buttons with price, staff menu: lock/unlock + screen pinning, settings, new/switch/close event, volume-key trigger), PIN dialog (lockout, recovery code), Set-PIN dialog (confirm + one-time recovery code), Settings hub (8 tabs; Event and Lock PIN working, others placeholders).
- Tests: `M1CoreTest.kt` — 21 tests (PIN hashing, attempt policy, ids, IDR, config decode/fallback/clamp).

## M2 — done
- `core/capture/CaptureMath.kt`: ShotPlan (5/5/2 s, 0 → 1 s), Countdown (100 ms ticks, seconds rounded up, progress), ImageSizing (sample size, 4,000 px cap, centre square, rotation).
- `camera/`: CameraCatalog (logical + physical lenses, equivalent focal length, hides extra front cameras, default front), CaptureEngine (CameraX Preview + ImageCapture maximise quality, highest 4:3, physical lens via Camera2 interop; decode → rotate upright → never mirror → JPEG 90 + 400×400 thumb).
- `data/repo/SessionRepository`: session rows with the captured list saved after every shot (survives process death), complete (original + single rows share one file, D32), discard (retake/delete; records marked media deleted).
- `compose/GalleryPublisher`: Pictures/Snapsi/<event> (pending insert on 10+, legacy copy on 8–9).
- UI: CaptureScreen + CaptureViewModel (permission flow incl. permanently denied → app settings, 50 MiB storage block, countdown overlay with progress ring, review pause, one retry then error, interrupted → resume/restart/cancel, stop with confirm, processing). Settings → Camera tab (new, D15 amended).
- Temporary result screen at `sharing/{id}` (replaced in M5). LAYOUTS route jumps straight to capture until M3.
- Tests: `CaptureMathTest.kt` — 10 tests. Total 31.

## M3 — done
- `core/layout/`: BoothLayout model, LayoutParser (tolerant: unknown keys/types and bad colours → warnings; hard errors per spec incl. contiguous shots, duplicate ids, missing assets, unsafe paths, newer version), LayoutGeometry (cover crop with focus, contain, stable z order, scale to printer width), LayoutPackage (zip-slip, 50 MB / 200 entries, layout.json + thumbnail.png required), FieldText (date/datetime/eventName/sessionId/fileName; survey/signature → placeholder), BuiltInLayouts (thermal 3-shot strip = default, thermal single, thermal 2×2 grid). `core/qr/QrMatrix` (ZXing encoder + quiet zone).
- `compose/Compositor`: renders all layer types (photo cover/contain/focus/corner radius/border, image fits, text with alignment + auto-shrink + custom font, shape, field, QR), rotation about centre, opacity, shadow; `SessionProcessor`: composite JPEG 95 + 400 px thumb, 75 % OOM retry, media rows, gallery publish.
- `data/repo/LayoutRepository`: built-in install (thumbnail rendered with placeholder shots), `.boothlayout` import via the system picker, load + validate, per-event list.
- UI: LayoutChooserScreen (paged, 1–3 per page by width, badge, auto-advance with one layout, selected index saved), Settings → Layouts tab (tick/untick, reorder, import, delete imported, warnings).
- Tests: `LayoutTest.kt` — 24 tests. Total 55.

## M4 — done
- `core/print/`: ThermalImage (luminance + transparency→white, brightness/contrast/gamma, Floyd–Steinberg / Atkinson serpentine, threshold, MSB-left packing to 72-byte rows), EscPos (ESC @, ESC 3 0, GS v 0 bands of 128 rows, 1,024-byte chunks with 20 ms / 50 ms pauses, ESC d 5, GS V 66 0, DLE EOT 4 decode, time budget), RetryPolicy (1/2/4/8/15 s; give up after 10 attempts or 30 min from queuedAt), PrintLimits, PrintButtonRules (F13 table).
- `printing/`: ThermalRaster (scale any layout to 576/384 wide), BluetoothPrinterLink (SPP, secure then insecure socket, 8 s timeout, paper status with 500 ms wait, watchdog → uncertain), PrintQueue (single worker, FIFO, paper-out hold + 5 s poll, error table → record status + staff banner, retry/cancel/clear, automatic print, warm-up, test print), PrintForegroundService (connectedDevice), TestPage (ruler, 16-step + smooth grey ramp, date, version).
- `data/repo/RecordsRepository`: print records written before work, audit rows on every status change, print_usage on sent, reserved sheets count for limits.
- UI: Settings → Printer tab (permission, enable BT, paired list printers first, open BT settings, status, test print, paper width, cutter, tuning sliders + live dithered preview, advanced chunk/delay settings, queue with Retry/Cancel). `ui/sharing/PrintButton` (all F13 states, copies picker, staff PIN for problem retry/cancel) — placed on the sharing hub in M5.
- Tests: `PrintTest.kt` — 18 tests. Total 73.

## M5 — done
- `core/http/`: HttpRouting (request-line parse, strict routes `/`, `/health`, `/s/<token>`, `/s/<token>/{f,t,d}/<n>`, `/test`, `/test/f`; everything else 404), GuestPage (escaped HTML carousel, n of total, thumbnails, per-item download, download all, iPhone hint), ShareServer (GET/HEAD only, 8080→8081–8099→OS port, 410 for expired tokens, attachment downloads with random numeric names, download counter). `core/qr/WifiQr` tested for escaping.
- `server/`: NetworkInfo (Wi-Fi/hotspot IPv4, SSID with location permission), OfflineShareService (per-session token reused while valid, media resolved by session so the QR printed on the strip and the one on screen are the same link, lifetime: start on welcome, stop on close/reset or 10 min in background, sample image for the test QR).
- UI: full SharingScreen (title, composite preview with placeholder, offline QR panel with Wi-Fi QR + photo QR + name/password text, print button, retake + delete with confirm, Done, 21 s timeout bar at ~60 fps, reset on any touch, paused during dialogs and while printing, bottom/side button position). Settings → Sharing & Wi-Fi tab (SSID with "use current Wi-Fi", security, encrypted password, hidden, QR preview, server status, test QR, stop).
- Bug found by tests and fixed: 400/405 responses were never flushed.
- Tests: `ShareTest.kt` — 19 tests incl. a real localhost server round-trip. Total 92.

## M6 — done
- `core/qris/Qris`: EMV TLV parser, CRC-16/CCITT-FALSE, QRIS validation (format indicator, national id ID.CO.QRIS.WWW in a 26–51 template, IDR, ID, merchant name, CRC), amount embedding (01=12, tag 54, CRC recomputed, tag order kept).
- `core/voucher/Vouchers`: 31-char alphabet, unique generation, XXXX-XXXX display, normalise, redemption verdicts (session vs prints codes, expiry, uses, other event), `VoucherThrottle` (3 wrong tries per minute). `core/csv/Csv` (BOM, CRLF, quoting, formula-injection guard, ISO time with offset).
- `data/repo/PaymentRepository`: pending → paid/cancelled/expired with audit rows (finished records never edited), free records per session, voucher redemption in one transaction, session linking (retake keeps the payment), paid extra copies; vouchers generate/delete with audit.
- UI: PaymentScreen (price in large type, QRIS with merchant name, optional amount embedding, instructions, countdown → expired, Cancel / system back → cancelled, voucher dialog with throttle, staff "Paid" behind PIN or quick-confirm window, optional ref note). Extra-print payment from the sharing hub enqueues the paid copy; prints vouchers raise the guest's allowance. Settings → Payment tab (mode, prices, timeout, quick-confirm, show price, vouchers on/off, embed amount with warning; merchant QRIS import from image or pasted text, validated, confirmed, PIN-guarded, logged; voucher generation, CSV export and A4 PDF QR sheet via the share sheet). FileProvider for exports.
- Tests: `PaymentTest.kt` — 13 tests. Total 105.

## M7 — done
- `core/`: DailySummary (per local day: sessions, extra prints, count + IDR by mode, cancelled/expired, refunds, overrides), AssetRules (content sniffing jpg/png/webp/ttf/otf, category limits, 8,000 px cap, 4,096 px downscale, SHA-256 while copying), BundleManifest (`.boothevent` event.json, validation).
- `data/repo/`: AssetRepository (content-addressed store, dedupe by hash, per-event roles, quick/full integrity check, GC after 24 h + temp > 1 h), EventBundleIO (export event + imported layouts + assets + optional records; import validates everything in a temp folder first, then commits in one transaction; replace or import a copy), DataManager (storage per event, delete event media keeping records, diagnostics zip, unexported count, ordered reset with resume flag). `StartupRoutine` (F01: finish interrupted reset, DB open check → storage-problem screen, what's-new once, pending payments → expired, clock and storage banners, active-event validation → "incomplete" banner, in-progress session recovery, background GC, routing table incl. first-run wizard). `BootReceiver` (optional auto-start).
- UI: Settings → Records (status filter chips with counts, item history, retry/cancel, payments daily summary, open payments, latest payments, CSV export shares.csv + payments.csv, delete all records with PIN; blocked while a payment is open), Settings → About (device name/id/model, version + build time, licences, language switch, auto-start, storage, export/import event, delete photos, diagnostics, clear print queue, two-step PIN-guarded reset with unexported warning), Splash (what's new, recovery dialog with PIN), Setup wizard (language → permissions → event → PIN → printer), storage-problem screen, event editor: welcome backdrop image (fill/fit) and "Check event".
- Tests: `RecordsAndAssetsTest.kt` — 7 tests. Total 112.

## M8 — done
- `res/values-in/strings.xml`: all 440 strings in Indonesian (key sets verified identical). Language switch in the wizard and Settings → About (AppCompat per-app locales; Android 13+ also lists it in system settings).
- Guest screens (welcome, chooser, capture, sharing, payment) lock to portrait; staff screens may rotate. Camera labels and printer error reasons in queues/records are localized.
- Android lint: 0 errors (fixed: physical-lens API guarded for API 28+, typeface style flags, configuration-aware resources in Compose, a literal BOM character in Csv.kt). 34 warnings remain (newer library versions, KTX suggestions, plural candidates, allowBackup on Android 12+).
- Hardening: start-up runs off the main thread; the print foreground service only starts when the Bluetooth permission is granted (avoids an Android 14+ start-foreground crash).
- `docs/TEST-CHECKLIST.md`: step-by-step phone/tablet/printer test plan per milestone with expected results.

## Totals
- Unit tests: **112**, all passing (`gradlew testDebugUnitTest`): M1CoreTest, CaptureMathTest, LayoutTest, PrintTest, ShareTest (incl. a real localhost HTTP round trip), PaymentTest, RecordsAndAssetsTest.
- Debug APK: `app\build\outputs\apk\debug\app-debug.apk`.
- **Not yet run on a device:** no phone or emulator was connected in the build session. Everything on-device (camera, Bluetooth printing, QR downloads, payments) is unverified until TEST-CHECKLIST.md is worked through.

## Known gaps
**Stage 1 items simplified or not built**
- Welcome screen is a simple design (title, subtitle, colours, backdrop image, mode buttons). F06's layered canvas design, title-backdrop position, live camera background, design-size mismatch warning, recent-shots strip and optional idle slideshow are not built.
- Survey/disclaimer gate (F12) is skipped (Stage 2); `surveyAnswer` / `signature` layout fields print their placeholder.
- QRIS import is from an image or pasted text; there is no live camera scanner.
- `.boothevent` export contains settings, imported layouts, images and (optionally) records, **not photos**. Records are not imported when importing as a copy.
- One printer slot only (no secondary printer); no "print to both". IPP printing is Stage 2.
- Screen pinning only (user-confirmed); no device-owner kiosk. Auto-start after reboot may be blocked by Android 10+ unless Snapsi is the home app.
- Layout validation messages, asset-import errors and some print errors stored in records are English only (staff-facing).
- No thermal preview of imported layouts in the Layouts tab (the Printer tab previews the test page).
- Legal/support links in About are placeholders.
- No automatic 12-month record clean-up; no refunds flow (Mode A payments are confirmed or not; corrections are manual).
- The "downloads" counter counts file downloads, not page views.

**Environment**
- Compose BOM pinned to 2026.09.00 because the installed SDK platform is 37.0 (newer Compose needs 37.1). Installing platform 37.1 later allows the upgrade.
- targetSdk 36 (Android 16); lint suggests 37.

## Round A (fixes + guest flow + Stage 2) — done
Brief: no visual design work; all colours/fonts/shapes come from `ui/theme/Theme.kt` (Material scheme/typography/shapes + `BoothTheme` tokens).
Order: A1 → A2 → A3 → A4. After each part: assembleDebug + unit tests + this file.

| Part | Status |
|---|---|
| A1 Fixes + kiosk exit | Done |
| A2 Guest flow (attract, capture overlay, review, printing, sharing, filters) | Done |
| A3 Stage 2 (GIF/boomerang, survey/disclaimer, media review, gallery, triggers, slideshow) | Done |
| A4 Finish (lint, docs, checklist) | Done |

### A1 — done
- No `docs/TEST-RESULTS.md` exists, so there were no recorded FAILs to fix.
- Central theme: `ui/theme/Theme.kt` holds the palette, Material colour schemes, typography (one `BaseFont`), Material shapes, `BoothTheme.colors/shapes/type/dims` tokens and the event colour presets. Hard-coded colours/shapes removed from editor, PIN pad, payment QR and printer preview (capture/sharing/welcome are rebuilt in A2 on the tokens).
- Kiosk: `kiosk/Kiosk.kt` (pinning start/stop, pinned check, open Android screen-pinning settings with fallbacks, home-app alias on/off, home chooser). `ui/kiosk/KioskUi.kt` `KioskHost` + `LocalKiosk` (turnOn = set PIN if missing → one-time staff note with "Open screen pinning settings" → lock + pin unless test mode; exit = PIN again → stop pinning → unlock). Settings tab renamed **Lock & kiosk**: status, Exit kiosk mode / Lock again (returns to welcome), Test mode switch (default ON in debug builds via `BuildConfig.DEBUG`), Android pinning settings button, Home app options. `HomeAppScreen` (route `homeApp`): what it does + how to undo + "I understand" tick before enabling; disabled-by-default `HomeAlias` activity-alias in the manifest. Welcome staff menu: Turn on kiosk mode / Exit kiosk mode use the same actions (PIN already checked to open the menu).
- Device settings: `kioskTestMode`, `kioskNoteShown`.

### A2 — done
- Flow is now: welcome (attract layer → modes) → payment (if on) → layout (photo only) → capture → **review** → **printing** (when a print is queued) → **sharing** (QR) → back to welcome.
- Welcome: live camera background (`ui/components/LiveCamera.kt`, Preview-only binding, released per use case), attract layer with pulsing "Tap to start" (one mode → starts directly), back to attract after 30 s idle on the buttons, optional idle slideshow of recent strips (default off, 60 s; `ui/slideshow/SlideshowView.kt`). Mode buttons have per-mode icons; mode flows through payment (`payment?…&mode=`) and capture (`capture?…&mode=&retake=`).
- Capture: whole camera frame shown (fit) with the current layout slot framed and the outside dimmed (`core/capture/SlotFrame.kt`; matches the compositor's cover crop + focus), "Photo n of m" badge, big themed countdown, screen flash + system shutter sound per shot (event options), then → review. `CaptureEngine` now unbinds only its own use cases and can bind ImageAnalysis frames (for A3).
- Review (`ui/review/ReviewScreen.kt`): strip preview, optional guest filter chips (re-renders the composite in place), Print (existing PrintButton incl. copies/paid extra/limits) or "Print and continue" when automatic printing is on, Retake limited by `sharing.retakesPerSession` (default 1; counted in the new `session.retakeCount`), Continue/Skip printing. Leaving runs `confirmSession` (gallery publish + automatic print, idempotent). Timeout = 2 × sharing timeout → welcome.
- Printing (`ui/review/PrintingScreen.kt`): waiting / printing with % / done (→ sharing after 2.5 s) / paper out / not connected / failed → "Please call staff" + staff PIN → Retry / Cancel job. Guest can continue to the QR at any time; a staff-needed screen moves on after 4 × sharing timeout. Phase rules in `core/print/PrintRules.kt` (`PrintPhaseRules`).
- Sharing: QR panel shown directly with one-line steps, "Back to start in N s" + progress bar (3 × timeout with QR, D68), Done, Delete my photos. Without offline QR: photo + "Thank you!".
- Filters: `core/filter/PhotoFilter.kt` (None, B&W, Sepia, High-contrast, Faded film as 4×5 colour matrices; concat/apply helpers). Applied to photo layers only (frame graphics keep colours). Event default + optional guest choice. Thermal path unchanged (always dithered B&W).
- DB v2 with `MIGRATION_1_2`: `session.retakeCount` (default 0) and the `survey_answer` table (used in A3). Schema `app/schemas/.../2.json` checked against the migration SQL.
- Editor: flash, shutter sound, frame overlay, default filter, guest filter choice, attract, live camera, idle slideshow + delay, retakes per session.
- Theme: all guest screens use `BoothTheme` tokens; grep finds no hard-coded colours/shapes/font sizes outside `ui/theme`.
- Tests: `RoundAGuestFlowTest.kt` — 17 tests (filter maths, slot geometry, print phases, retakes, config defaults/clamps, 1-based survey field). Total **129**.

### A3 — done
- **GIF and boomerang (F10):** mode switches enabled in the event editor (Modes); buttons appear on the welcome screen per event. `CaptureViewModel` binds ImageAnalysis frames in these modes: GIF = 4 frames 1 s apart; boomerang = 2 s at 15 fps written straight to temp JPEGs ("Recording…" ring). `compose/AnimationMaker.kt` makes MP4 (`compose/Mp4Writer.kt`, MediaCodec + MediaMuxer) + GIF (`core/anim/GifEncoder.kt`, own median-cut palette + LZW) + thumbnail, with the event filter; new media kinds `gif` / `boomerangGif` next to `animation` / `boomerang` (mp4). Review/sharing/QR page/gallery publish handle them (`OfflineShareService` serves GIF first, then MP4).
- **Consent and survey (F12):** event config `disclaimer` (text, signature) and `survey` (≤ 10 questions, choice/text, required). `ui/capture/GateFlow.kt` runs after the last shot (agree/decline with confirmation, signature pad, one question per page, 2 min idle). Answers → `survey_answer` (+ media file name), signature → `media/<event>/signatures/sig_<session>.png`, both feed layout fields. Settings → **Survey & consent** tab: editor (move/delete questions; last choice can't be removed), answer count, CSV export.
- **Staff media (F23–F25):** `ui/media/MediaScreens.kt` — event media list (newest first, type chips), session review (long-press select, select all, share via share sheet, delete session), full-screen preview pager (play animations, share, staff print for layouts). Open from the staff menu (**Event media**) or Settings → Records.
- **Guest gallery (F26 local) + display (F30):** event config `display` (5 type flags, last-N-hours, seconds per slide). Settings → **Display** tab (one type must stay on). Optional **See the photos** button on the welcome screen → `ui/media/GuestGallery.kt` sessions grid → session pager + offline QR; 90 s idle. Idle slideshow uses the same filter.
- **Triggers (F06/F07):** event editor **Hands-free start**: volume keys on/off; motion trigger with sensitivity and mode (`core/trigger/MotionDetector.kt`, gyroscope on the welcome screen only).
- **Slideshow mode (F34 local part):** route `slideshow` from the staff menu or Display tab; exit = long-press top-right corner + PIN. **Google Cast not built** (gap, Q-A3-14).
- Other: `CaptureEngine.release()` shuts down the analysis thread; discarding a session also deletes its signature; FileProvider exposes `files/media/` for staff sharing.
- Tests: `RoundAStage2Test.kt` — 20 tests (GIF LZW round trip with a test decoder, animated GIF structure, palette, animation timing, crop, YUV, motion detector, display rules, survey rules, CSV, config defaults/caps). Total **149**.

### A4 — done
- `gradlew assembleDebug` ✔, `testDebugUnitTest` 149/149 ✔, `gradlew lint` **0 errors** (44 warnings, 6 hints — style suggestions: KTX helpers, plurals, dependency versions).
- DECISIONS D90–D104 (+ D15/D23 amended), QUESTIONS Q-A1…Q-A3, TEST-CHECKLIST "Round A" sections A1–A3.
- APK: `app/build/outputs/apk/debug/app-debug.apk`.

### Known gaps after Round A
- Google Cast slideshow (F34) — needs the Cast SDK / Play services.
- Video mode (F11), 360/slow-motion clips, theme settings (F31), LAN/cloud gallery sources.
- Animations have no frame/logo overlay; zoom and single-item delete in the preview are not built.
- MP4 encoding depends on the device's H.264 encoder (falls back to GIF only); not yet tried on the test devices.
- Nothing in Round A has been tested on a device yet — see TEST-CHECKLIST "Round A".

## Round C + D (new guest flow, frame import, booth operations) — done
Brief: no visual design work (keep `ui/theme/Theme.kt`). Unclear points → sensible default, a setting where possible, an entry in QUESTIONS.md.
After each part: `gradlew assembleDebug` + `testDebugUnitTest` + update this table.

| Part | Status |
|---|---|
| C1 New guest flow (idle video → layout → package → payment → camera → print → QR → play again) | Done |
| C2 Frame template import (JPG/PNG, slot editor, transparency detection) | Done |
| D1 Paper-roll counter | Done |
| D2 Custom strip text | Done |
| D3 Sounds (countdown voice, shutter, idle music) | Done |
| D4 Event report (CSV + PDF) | Done |
| D5 End-of-event backup zip | Done |
| Finish (lint 0 errors, DECISIONS/QUESTIONS, TEST-CHECKLIST + TEST-RESULTS.xlsx rows) | Done |

### C1 — done
- Config: `EventConfig.flow` (`GuestFlowConfig`: 1–3 `PricePackage`s, defaults 1/2/3 strips at Rp 15.000/25.000/35.000; `review` off; `qrScreenSec` 30; `playAgainSec` 60; `animationModes` off), `EventConfig.idle.videoFile`, `CaptureConfig.shotTrigger` (TAP default / AUTO). GIF/boomerang only count as enabled modes when `animationModes` is on.
- `core/flow/GuestFlowRules` (package step, price, payment needed, auto-print copies, copy allowance) and `core/payment/PaymentProvider` (+ `StaticQrisProvider`; gateway hook = `pollIntervalMs`/`status`, `PaymentRepository.markPaidByGateway`). `AppContainer.paymentProvider(event)` is the plug-in point.
- DB v3 (`MIGRATION_2_3`, schema 3.json checked): `session.packageId/packageName/packagePrice/packagePrints`, `payment_record.packageName/packagePrints`, `print_usage.paperMm`. payments.csv has `package`, `package_prints`.
- Screens: idle (`ui/welcome/WelcomeScreen.kt`, `LoopingVideo` TextureView+MediaPlayer centre-crop, else "Snapsi"; tap/volume/motion → layouts), layout chooser always shown (+ GIF/boomerang cards, Back → idle, 60 s idle), `ui/flow/FlowScreens.kt` (PackageScreen, PlayAgainScreen), `ui/flow/GuestFlow.kt` (step order), payment uses package price + provider, capture "Tap when ready (photo n of m)" (`CaptureState.WaitingForTap`, 45 s auto-start, volume key = tap), Done → review (if on) else `confirmSession` → printing → QR (30 s, print-shop text) → Play again (60 s).
- Settings: **Idle screen** tab (pick MP4 → `files/eventfiles/<event>/`, checked with MediaMetadataRetriever; `data/repo/EventFileStore`), Payment tab **Price packages**, editor **Guest flow** section + shot trigger; old welcome-design section removed from the editor.
- Tests: `RoundCFlowTest.kt` — 8 tests. Total **157**.

### C2 — done
- `core/frame/FrameTemplate.kt`: `SlotBox`, `FrameMath` (scale to 576, slot scaling by edges, snap, default strip/grid slots, reading order), `TransparencyDetector` (4-connected alpha < 128 regions ≥ 1 % of the image, largest 4, reading order), `FrameLayoutBuilder` (normal layout.json: frame image layer + photo layers; JPG/opaque PNG → frame z 0 under photos; transparent PNG → frame z 2 on top).
- `LayoutRepository.saveFrame` (folder with layout.json + frame.png/jpg + rendered thumbnail, parsed before saving) and `exportPackage` (zip → `.boothlayout`, share button on imported layouts).
- `ui/frame/FrameEditorScreen.kt` (route `frameEditor`, from Settings → Layouts → **Import frame image**): pick JPG/PNG (≤ 8,000 px), width ≠ 576 → warning + scaled to fit, photo count chips 1–4 (default 3), drag to move / corner to resize, snap-to-grid (8 px), numeric x/y/w/h, **Detect transparent areas** (also run automatically for transparent PNGs), dithered thermal preview with the current printer tuning, Save → added to the active event's layouts.
- Tests: `RoundCFrameTest.kt` — 8 tests. Total **165**.

### D1 — done
- `core/print/PaperRoll.kt` (8 dots/mm, strip mm, print mm = (strip + feed) × copies, strips left from the last strip length or 245 mm, low below 15).
- Device settings: `paperRollM` (30), `paperFeedMm` (15), `paperUsedMm`, `lastStripMm`, `paperRollStartedAt`; `addPaperUsed`, `newPaperRoll`. PrintQueue adds each sent job (and test prints) and writes `print_usage.paperMm`.
- UI (staff only): Settings → Printer → **Paper roll** (status, bar, roll length, feed, New roll with confirm + audit row); staff menu line "Paper: about N strips left" (red with a warning below 15) → opens the Printer tab. Guests never see it.
- Tests: `RoundDTest.kt` — 2 tests. Total **167**.

### D2 — done
- `EventConfig.texts: StripTexts` (title on strip, couple names, hashtag, extra text, date format) + `CompositeContext.withTexts()`; used by SessionProcessor for every render.
- New field sources `coupleNames`, `hashtag` (adds "#", strips spaces), `customText`; the event date format overrides date/datetime fields; text layers expand `{couple} {hashtag} {custom} {event} {date}`.
- Built-in 3-photo strip gained couple / hashtag / extra-text lines at the bottom (blank = nothing printed).
- UI: Settings → Layouts → **Text on the strip** (fields, date format chips + own pattern with validation, live preview of any of the event's layouts).
- Tests: 5 more in `RoundDTest.kt`. Total **172**.

### D3 — done
- `EventConfig.sound: SoundConfig` (master switch, voice/shutter volume 80 %, countdown voice on, language ID/EN, recorded voice file, idle music on + MP3 file, music volume 40 %). Shutter on/off stays `capture.shutterSound`.
- `core/sound/CountdownVoice.kt` (cue per on-screen second: 4 "Siap?", 3/2/1; recorded file starts at 4 s left; squared volume gain) + `ShutterClick` (synthesised 120 ms click, no asset).
- `sound/SoundEngine.kt` (`container.sounds`): TTS (Indonesian, falls back to English when no Indonesian voice), recorded file via MediaPlayer, shutter via static AudioTrack at the set volume. CaptureViewModel calls it each countdown second and on the shutter (replaces MediaActionSound).
- `sound/IdleMusic.kt` `LoopingMusic` — idle screen music, paused with the app, stops when the guest leaves.
- UI: Settings → **Sounds** tab (all switches, volume sliders, file pick/remove, test countdown/shutter/music). Manifest `<queries>` for TTS_SERVICE.
- Tests: 3 more in `RoundDTest.kt`. Total **175**.

### D4 — done
- `core/report/EventReport.kt`: pure `EventReports.build` (all days or one local day): completed/cancelled sessions and by mode, revenue (paid only) by package and payment type (QRIS / voucher / free / gateway), refunds apart, strips printed, paper used, vouchers used + distinct codes; `days()`; `csv()` (one row per figure).
- `data/repo/ReportRepository.kt` (`container.reports`) + `PrintUsageDao.forEvent` (query only, no schema change).
- `ui/report/EventReportScreen.kt` (route `report`): day chips, sections, **Export CSV** / **Export PDF summary** (share sheet). `ReportPdf` draws a one-page A4 with Android PdfDocument.
- Entry points: staff menu "Event report"; Settings → Records → End of event.
- Tests: 3 more in `RoundDTest.kt`. Total **178**.

### D5 — done
- `core/backup/BackupZip.kt` (pure JVM): entries from a folder or text, stable sorted names, de-duplication, photos stored uncompressed / text deflated, progress callback, cancel, safe file name.
- `data/repo/BackupRepository.kt` (`container.backups`): the event's media folder (originals, composites, animations, signatures, thumbs) + records/sessions, media, print_usage, vouchers, survey, shares, payments, report CSVs + event.json + README.
- `ui/report/BackupScreen.kt` (route `backup`): summary (photos, files, size), **Save to…** (file picker: USB, Drive, Files) or **Share…** (copy in cache → share sheet, free-space check), progress bar with MB done/total, cancel, final zip size. Entry points: staff menu, Settings → Records → End of event.
- Tests: `RoundDBackupTest.kt` — 5 tests. Total **183**.

### Finish — done
- `gradlew assembleDebug` OK; **183** unit tests pass; `gradlew lintDebug` **0 errors** (64 warnings, mostly plural suggestions).
- DECISIONS D105–D116; QUESTIONS Round C (C1, C2) and Round D (D1–D5); TEST-CHECKLIST "Round C" / "Round D" sections; TEST-RESULTS.xlsx rows C1.1–D5.5 (118–163, 12 priority), dropdown/conditional format/filter extended to row 163, Summary rows Round C and Round D, Round A rows replaced by Round C marked in column F.
- APK: `app/build/outputs/apk/debug/app-debug.apk`.

### Known gaps after Round C + D
- No payment gateway yet: only the `PaymentProvider` interface + static QRIS (Midtrans later).
- Not tested on a device yet: idle video scaling, tap-to-shoot, TTS voices, AudioTrack shutter, idle music, PDF look, backup to USB/Drive.
- Countdown voice depends on the tablet's TTS; many tablets have no Indonesian voice (English is used, or a recorded file).
- Paper counter is an estimate (no sensor); it does not stop printing at 0.
- Frame editor: rectangular slots only, no rotation; text on imported frames comes from the image itself.
- Backup excludes staff files (idle video, music, voice) and layouts; a cancelled "Save to…" leaves a partial file.
- PDF report is a single page; very long package lists are cut.
- The welcome-screen design options from Round A (live camera background, idle slideshow) are no longer reachable in the guest flow.

Plan notes: DB v3 (`MIGRATION_2_3`) adds package columns to `session` and `payment_record` and `paperMm` to `print_usage` in one step. New strings live in `res/values*/strings_cd.xml`.

## Where to resume
Round A is complete. Next: run the TEST-CHECKLIST "Round A" sections on the phone, tablet and printer, record results in `docs/TEST-RESULTS.md`, then fix FAILs; answer the open items in `docs/QUESTIONS.md`.

## Stage 1 resume notes (historical)
All milestones are done. Next steps:
1. Work through `docs/TEST-CHECKLIST.md` on the Redmi phone, the tablet and the printer(s); file bugs with diagnostics exports.
2. Fix what testing finds; certify at least two 80 mm printer models (note their chunk settings).
3. Then Stage 2 (ROADMAP.md): GIF/boomerang/video, survey + disclaimer, gallery, display/theme settings, IPP printing.

## Snapsi V1 (final combined workflow + Snapsi design) — done (device tests pending)

Brief: keep every feature; Part 1 (Round C + D) is done. After each part: assembleDebug + unit tests + update this file.
Design references: `SNAPSI UI/*.jpeg` (guest 01–10, App Icon) and `SNAPSI UI/staff/S8 Readiness.jpeg`; logo `Design/Logo/Logo.jpeg` (only a JPEG exists, no PNG); font `Design/Font/static/Fredoka-*.ttf`.

| Part | Status |
|---|---|
| 2A Setup wizard (language → permissions → PIN + recovery → printer + test print → Wi-Fi → QRIS → dashboard; all skippable) | Done — `WizardScreen`: 6 steps, Back / Lewati / Lanjut on each; embeds PrinterTab (pair + test print), SharingTab, QrisSection; finishing creates "Acara pertama" if there is no event and opens the dashboard. |
| 2B Staff dashboard + events (create/duplicate/edit with date + strip text) + readiness screen + "mulai booth" | Done — `ui/staff/DashboardScreen` (event + switch, today's sessions/revenue/strips + paper left, mulai booth, readiness card, 15 tiles, media/slideshow links, selesai acara); `ReadinessScreen` + `core/readiness/Readiness` + `data/repo/ReadinessChecker` (7 checks, fix buttons); `rememberStartBooth` warns then kiosk on → idle; event date (`EventConfig.date`, date picker) + custom strip text in the event editor; start-up and "open event" land on the dashboard (locked booth → idle). New settings tabs `packages` and `flow`. |
| 2C Guest loop check + idle modes (video / live camera / slideshow) | Done — `IdleConfig.mode` (VIDEO default, LIVE_CAMERA, SLIDESHOW); Idle tab has the mode chips + Round A options (title, subtitle, touch hint, gallery button, backdrop, slide seconds). Payment screen also follows a staff confirmation made from the quick menu. |
| 2D Staff quick menu from any guest screen (payments, printer retry/cancel, new roll, reprint last strip, pause screen, dashboard, exit kiosk) | Done — `HiddenStaffCorner` (top-right, 3 taps in 1.5 s → PIN) over every guest route (`Routes.GUEST`); `StaffQuickMenu`; `reprintLastStrip()` (1 copy, free, actor staff-reprint + audit row); `PauseScreen` (tap + PIN → idle). |
| 2E End of event (report → backup → exit kiosk → optional delete photos) | Done — `EndEventScreen` (steps tick when done; delete photos behind PIN via `DataManager.deleteEventMedia`; "Tutup acara" closes the event → dashboard). |
| 2F Gap fixes (backup extras + partial-file delete, empty-roll prompt, multi-page PDF) | Done — backup adds `layouts/<id>/` + `eventfiles/` (idle video, music, voice) and deletes the partial zip on cancel/failure (Save to… via DocumentsContract, Share… via file delete); PrintQueue holds a print with `ROLL_EMPTY` at 0 strips → staff "Ganti rol kertas?" (new roll / print anyway / cancel) on the printing screen; PDF report continues on extra pages with page numbers (`PageFlow`). 188 tests pass. |
| 3 Snapsi design (theme, Fredoka, logo, components, guest screens, staff screens, icons, app icon, splash, responsive) | Done — brand theme (red #B12512 / white / ink #1E1E1E, Fredoka in res/font, type scale, `BoothSpace` multiples of 8, 24 dp safe margins, 64 dp pills, card radii), `ui/components/Brand.kt` (logo, footer, step label, badges, photo-count pill, countdown circle + 60 s ring, QR card, select cards), logo PNG cut from Logo.jpeg (Q-V1-1), vector illustrations (printer strip, pause, camera motif), adaptive + monochrome icon, splash (core-splashscreen), red PIN pad, staff scaffold (nav rail on tablets, side list in settings on tablets, tabs on phones), readiness like S8. Guest screens: idle, layout, package, payment, camera tap/countdown, consent/survey + review + guest gallery (via `GuestTheme`), printing, download QR, play again, pause. Indonesian default language (D136). Phone fixes after the screenshots (D138). |
| 4 Finish (screenshot tests → docs/design-check, docs, TEST-CHECKLIST V1, xlsx rows, versionName 1.0, lint) | Done — `DesignCheckTest` renders 18 screens × 4 sizes (360×800, 600×960, 768×1024, 800×1280 dp) into `docs/design-check/`; `V1WorkflowTest` (readiness, event date, idle mode); 268 unit tests pass (incl. 72 renders); lint 0 errors (115 warnings, mostly unused strings of replaced screens); DECISIONS D117–D138; QUESTIONS Q-V1-1…10 (+ Round D answers V1 changed); TEST-CHECKLIST "V1" sections V1A–V1H; TEST-RESULTS.xlsx rows 164–205 (26 priority) + Summary row V1 + V1 notes on D4.1/D4.4/D5.1/D5.3/D5.5; versionName 1.0. APK: `app/build/outputs/apk/debug/app-debug.apk`. |

### V1 known gaps
- Not yet tested on a device: everything in TEST-CHECKLIST "V1" (V1A–V1H) — the screenshots come from Robolectric, not a real phone/tablet, so camera preview, idle video, kiosk pinning, printer and Wi-Fi checks need the device run.
- Logo: only `Design/Logo/Logo.jpeg` exists; the app's PNG is cut from it (slightly soft on big tablets) and its glitched tagline is replaced by Fredoka text (Q-V1-1). No "04 Payment" mockup (Q-V1-2).
- Step labels are not renumbered when the package or payment step is skipped (Q-V1-3).
- The Wi-Fi readiness check tests the download server from the tablet itself, not from a guest phone (Q-V1-5).
- Payment gateway: interface only (D107); QRIS stays staff-confirmed.
- Lint warnings (0 errors): unused strings of the replaced Round A–D screens, plurals candidates, KTX suggestions — left as they are.
- `docs/TEST-RESULTS.md` (old markdown copy) stops at Round A; the xlsx is the current results file.

## Phone polish + Release 1.0.0 round — DONE (2026-12-09)
Brief: phone polish (tablet portrait stays primary), splash fix, layout-selection redesign, smoothness, first signed release. No behaviour or design-direction changes.

| Part | Status |
|---|---|
| 1 Splash (square mark + v31 branding wordmark) | Done (D139) |
| 2 Phone layouts (FitColumn no-scroll scaling, large text, insets/immersive, QR stacking, dashboard 2 tiles/row, layout chooser redesign + previews, screenshots 393×873 @1.0/1.3) | Done (D140–D144), screenshots reviewed |
| 3 Smoothness (derived countdowns, QR/preview off main + prewarm, transitions, spring press, JankStats, Baseline Profile + Macrobenchmark module) | Code done (D145–D147). **Follow-up:** Baseline Profile generation + Macrobenchmark numbers (docs/PERFORMANCE.md) skipped this round — setup kept (`:baselineprofile` module, `gradlew :app:generateBaselineProfile`, `:baselineprofile:connectedBenchmarkReleaseAndroidTest`) |
| 4 Release 1.0.0 (keystore in SnapsiKeys, R8, signing, APK + AAB in releases/1.0.0) | Done: signed APK + AAB in `releases/1.0.0/` (+ SHA256SUMS.txt, RELEASE-NOTES.md); apksigner v2 OK, cert SHA-256 `ac4bb83b…45d1e32e`; installed + launched on Pixel Tablet emulator, no crash. Shipped **without** generated Baseline Profile |
| 5 Finish (all builds, tests, lint, docs, xlsx) | TEST-CHECKLIST P1–P3/R1 + xlsx rows 206–225 + DECISIONS D139–D149 + QUESTIONS Q-P-1…7 + docs/RELEASE.md done; `assembleDebug assembleRelease bundleRelease testDebugUnitTest` BUILD SUCCESSFUL, 369 unit tests 0 failures. Lint not re-run this round (follow-up) |

### Follow-ups from this round
- Generate the Baseline Profile (`gradlew :app:generateBaselineProfile` on a booted emulator/device) and rebuild the release; then run the Macrobenchmark and write docs/PERFORMANCE.md (no-profile vs profile, emulator numbers are indicative).
- Run `gradlew lintDebug` (target: 0 errors).
- Smoke-test the release APK on the real booth tablet and printer.
- Keystore: `C:\Users\<user>\SnapsiKeys\` — back it up (see docs/RELEASE.md).

## Snapsi 1.1.0 — in-app updater + paper/printer settings — code done (device tests pending)
Branch `feature/1.1-updater-printer`. Decisions D150–D161. versionCode 2, versionName 1.1.0.

| Part | Status |
|---|---|
| A In-app updater (`update/`: `UpdateRules` pure + tested, `UpdateManager`, `UpdateInstallReceiver`, `UpdatedReceiver`) | Done — GitHub `update.json` feed, 6-hour automatic checks (silent without internet), auto download to `cacheDir/updates`, size/SHA-256/package/version/signing-certificate checks, PackageInstaller session, install rules (guest session, booth, kiosk, battery, prints), staff PIN, one-time "Install unknown apps" step, after-update cleanup + audit + notification + dashboard snackbar. UI: Settings → About "Update aplikasi", dashboard banner. R8 keeps `UpdateInfo`/`PrinterPreset`. |
| B Paper and printer | Done — "Atur kertas" dialog (dashboard paper card + Printer → Paper roll): strips left, spare rolls, metres or strips per roll, warning level; presets (3 built-in + 5 own); "Kepekatan cetak" slider + optional ESC 7 heat; printer link opened at "mulai booth" and held until the event ends (auto-reconnect removed, D158); quick "Dorong kertas" / "Potong"; per-session limits for extra prints and staff reprints; readiness soft warning (spare rolls). |
| C Release tooling and docs | Done — `tools/make-release.ps1`, docs/RELEASE.md (publishing updates), TEST-CHECKLIST "Snapsi 1.1.0" (U1, U2), staff guides EN + ID. |
| Checks | `testDebugUnitTest` 394 tests, 0 failures (25 new in `core/V11Test`); `assembleDebug` OK; R8 (`minifyReleaseWithR8`) OK; lint see below. |

### Follow-ups
- Run TEST-CHECKLIST U1/U2 on the booth Tab with the real printer, especially 1.1.0 → 1.1.1 and the wrong-signature refusal.
- The repository must be public before the app can see `update.json` (private repo = 404 → "Info update tidak ditemukan").
- Note which printers accept ESC 7 heat settings, and save each printer's working values as a preset.

## Snapsi 1.1.0 — "Siapkan acara" guided event setup — code done (device tests pending)
Branch `feature/1.1-updater-printer`. Decisions D162–D167. TEST-CHECKLIST U3.

| Part | Status |
|---|---|
| Guide (`core/setup/EventSetup` pure + tested, `ui/setup/SetupScreen` + stateless `SetupContent`) | Done — 10 steps, Pakai ini / Ubah (existing editors inline) / Lewati, saved per step, resume at the first unfinished step. Opens on Acara baru, Duplikat, the dashboard card "Setup acara n/10", Settings → Acara and red rows in Cek kesiapan. Start fresh or copy from an earlier event (`data/repo/EventCopy`, no records). |
| Cek kesiapan + mulai booth | Done — groups Acara / Perangkat, perbaiki → guide step; paper needs strips above the warning level and a spare roll; start dialog with Lengkapi (default) / Tetap mulai + second confirmation; optional items never block. |
| Idle image mode | Done — "Gambar" (JPG/PNG, fill or fit) copied into the event's files; travels with export and backup. Also "Logo". |
| Checks | `testDebugUnitTest` 440 tests, 0 failures (14 new in `core/SetupGuideTest`, 1 in `data/EventCopyTest`; design check 200 shots incl. s05 guide steps 1, 2, 4, summary and the grouped s02 readiness); `assembleDebug` OK. |

### Follow-ups
- Run TEST-CHECKLIST U3 on the booth tablet (frame import from inside the guide, QR test, idle image on the real screen).
- Build note: a VS Code Java (25.0.5.1, no `jlink`) is now auto-detected by Gradle and breaks the build; run Gradle with `--no-daemon -Dorg.gradle.java.installations.auto-detect=false -Dorg.gradle.java.installations.paths=<Android Studio jbr>` or stop the VS Code Gradle daemon.

### Review fixes (design check)
- Narrow phones / large text: guide buttons stack full width, setup card and summary labels move under the text (D169).
- One colour rule and one shared count for the summary, Cek kesiapan, the dashboard readiness card and the mulai booth dialog; only required items are red (D168).
- "Pakai ini" confirms and goes on; "Lanjut" only on confirmed steps (D169). Step 2 shows large layout previews with names.
- Paper: red only at or below the warning level; spare rolls only a soft warning (D165 replaced).
- Checks: `testDebugUnitTest` 0 failures (design check incl. new s05e confirmed step), `assembleDebug` OK.
