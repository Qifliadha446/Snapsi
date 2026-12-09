# Snapsi — Stage 1 build plan

Source of truth: `specs/` (clean-room specs). Stage 1 = offline, single device, no backend
(ROADMAP.md, Stage 1 table). Feature numbers (Fnn) refer to `specs/Fnn-*.md`.

## Target
- Booth: Android tablet, portrait. Dev/test phone: Redmi Note 14 5G, Android 16. Responsive for both.
- Printer: 80 mm Bluetooth ESC/POS, 576 dots at 203 dpi (58 mm / 384 dots supported via setting).
- Locale: Indonesia. Money in IDR (whole rupiah, "Rp 25.000"). UI in Indonesian + English.
- Styling: plain Material 3 (a designer restyles later).

## Stack
| Area | Choice |
|---|---|
| Language / UI | Kotlin, Jetpack Compose, Material 3, single Activity (`AppCompatActivity` for per-app language) |
| Navigation | Navigation Compose, string routes |
| Persistence | Room (SQLite) for tables; JSON (kotlinx.serialization) for the per-event config document; DataStore Preferences for device settings |
| Secrets | Android Keystore AES-GCM (`SecretBox`) for the Wi-Fi password and the QRIS payload |
| Camera | CameraX (Preview + ImageCapture, maximise quality, 4:3); Camera2 interop for physical lenses |
| Compositing | Android `Canvas`, driven by pure geometry code (`core.layout`) |
| QR | ZXing core (encode for Wi-Fi/photo QR and layouts; decode QRIS from an image) |
| HTTP server | Own minimal HTTP/1.1 server on `ServerSocket` (GET/HEAD only) |
| Printing | Bluetooth Classic SPP socket, own ESC/POS encoder, foreground service while jobs run |
| DI | Manual (`AppContainer` in `SnapsiApp`) |
| Build | Gradle 9.9.3 wrapper, AGP 9.5.3, Kotlin 2.4.21, KSP 2.3.15, compileSdk 37, targetSdk 36, minSdk 26 |
| Tests | JUnit 4 unit tests for all pure logic in `core/` |

## Package structure (`com.snapsi.booth`)
```
SnapsiApp, MainActivity, AppContainer
core/            pure Kotlin, no Android imports, unit-tested
  id/            Ulid, SessionId
  pin/           PinHasher (PBKDF2), PinAttemptPolicy (lockout)
  money/         Idr formatter
  layout/        BoothLayout model (JSON), LayoutParser + validator, geometry (cover/contain/rotation), shot count
  capture/       Countdown maths, shot-loop state
  print/         Grey/tone, Floyd–Steinberg + Atkinson + threshold dither, bit packing, EscPos encoder,
                 status-byte decoding, back-off schedules, print-limit rules
  qr/            WifiQr payload, QrMatrix (ZXing wrapper)
  qris/          EMV TLV parser, CRC16-CCITT, QRIS validation, amount embedding
  voucher/       Voucher code generator / normaliser / redemption rules / throttle
  http/          request-line parser, router, token rules, HTML page builder
  csv/           CSV writer (BOM, escaping)
  records/       daily payment summary
data/
  db/            Room entities, DAOs, AppDatabase
  settings/      DeviceSettings (DataStore)
  secure/        SecretBox (Keystore)
  files/         AppFiles (folder layout), AppLog (rolling file log)
  repo/          EventRepository, LayoutRepository, AssetRepository, SessionRepository,
                 RecordsRepository, VoucherRepository, BundleExporter/Importer
camera/          CameraCatalog (logical + physical lenses), CaptureEngine
compose/         Compositor (Canvas renderer), BuiltInLayouts, GalleryPublisher
printing/        BluetoothPrinterLink, PrintQueue, PrintForegroundService, TestPage, ThermalRaster
server/          OfflineShareServer, NetworkInfo
ui/
  theme/, nav/, components/ (PinPad, responsive helpers)
  start/         Splash, Setup wizard, Storage-problem, Recovery
  events/        Events list, Event editor
  welcome/       Welcome (guest home) + staff menu
  pin/           PIN prompt / set PIN / recovery
  layout/        Layout chooser
  capture/       Capture screen + view model
  sharing/       Sharing hub, offline QR panel
  payment/       Guest payment (QRIS / voucher), staff confirm
  settings/      Hub + tabs: event, layouts, print setup, sharing & Wi-Fi, payment & vouchers,
                 records & payments, lock PIN, about & data
```

## Data model
**Room tables**
- `event(id, name, createdAt, updatedAt, appVersion, deviceId, settingsVersion, configJson)`
- `layout(id, name, folder, width, height, dpi, shotCount, thumbPath, media, builtIn, importedAt, warnings)`
- `asset(id, sha256, ext, mime, sizeBytes, width, height, originalName, category, importedAt)`
- `event_asset(eventId, assetId, role, order)`
- `session(id, eventId, layoutId, mode, state, shotCount, capturedJson, paymentId, createdAt, updatedAt)`
- `media(id autoinc, sessionId, eventId, album?, kind, path, thumbPath, fileName, width, height, sizeBytes, galleryUri?, flags, captureTime, createdAt, deleted)`
- `share_record(id ULID, eventId, sessionId, mediaIds, channel, recipient?, copies, status, attempts, nextAttemptAt?, lastError?, paymentId?, createdAt, updatedAt, downloads)`
- `payment_record(id ULID, eventId, sessionId?, deviceId, mode, amount, item, quantity, status, confirmedBy, voucherCode?, gatewayRef?, staffRefNote?, manualOverride, createdAt, paidAt?, refundedAt?, refundReason?)`
- `record_event(id, recordId, kind, fromStatus, toStatus, reason, actor, at)` — append-only audit (also QRIS changes)
- `print_usage(id, eventId, sessionId, sheets, at)`
- `voucher(code, eventId, usesTotal, usesLeft, prints, expiresAt?, createdAt)`
- `share_token(token, eventId, sessionId, mediaIds, createdAt, expiresAt)`

**Event config (JSON, versioned)**: modes, welcome, capture timings, camera override, layouts (ids + selected
index), sharing (offline QR, print, title, timeout, button position, retake), print (enabled, auto, limits),
payment (mode, prices, vouchers, timeouts, quick-confirm, embed amount), gallery publishing.

**Device settings (DataStore)**: device id/name, first-run flag, language, active event, lock state, PIN hash/salt,
recovery-code hash, attempt counters, camera id, printer slot + tuning, Wi-Fi (SSID, security, hidden,
encrypted password), encrypted QRIS payload, auto-start, keep-awake, reset-pending, last clean shutdown.

## Milestones
| # | Scope | Specs |
|---|---|---|
| M1 | Skeleton, theme, navigation, splash/routing stub, events list + editor, PIN set/prompt/lock, settings hub | F03, F28, F29, F06 (shell) |
| M2 | Camera catalog + selection, capture screen: permission, storage check, countdown (100 ms), shot loop, review pause, retry, interruption resume, session saving | F10 |
| M3 | `.boothlayout` parser/validator/importer, built-in default layouts, layout chooser, compositor, composite + thumbnail, gallery publishing | F09, F09-layout-format, F05 (layout import) |
| M4 | Thermal pipeline (tone, dither, pack), ESC/POS, Bluetooth link, print queue + foreground service, print setup + tuning + test print, sharing print button states | F41, F20, F32 (print) |
| M5 | Sharing hub (timeout, retake, delete), offline HTTP server with tokens, photo QR + Wi-Fi QR, Wi-Fi settings, test QR | F13, F18 |
| M6 | Payment Mode A (QRIS import/validate, guest screen, staff confirm, quick-confirm, amount embedding option), free records, vouchers (generate, export, redeem, throttle), paid extra copies | F42 |
| M7 | Records screens + audit + daily summary + CSV export, About (device, storage, diagnostics, export/import event, reset), start-up routing + wizard + recovery, asset import + integrity check | F32, F36, F01, F05 |
| M8 | Tablet/phone layouts, Indonesian + English strings, error/empty states, kiosk polish | all |

After every milestone: `gradlew assembleDebug`, unit tests (`gradlew testDebugUnitTest`), update `docs/PROGRESS.md`.
