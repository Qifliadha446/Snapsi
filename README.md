<div align="center">

<img src="docs/readme/logo.jpg" alt="Snapsi" width="420" />

### Every Moment, Everyone.

**An offline-first Android photo booth that runs a whole paid event on one tablet.**

QRIS payments · camera capture · Bluetooth thermal printing · photo download over local Wi-Fi.
No internet. No server. No account.

![Version](https://img.shields.io/badge/version-1.0.0-B12512)
![Platform](https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-100%25-7F52FF?logo=kotlin&logoColor=white)
![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?logo=jetpackcompose&logoColor=white)
![Tests](https://img.shields.io/badge/unit%20tests-369%20passing-brightgreen)
![Lint](https://img.shields.io/badge/lint-0%20errors-brightgreen)
![APK](https://img.shields.io/badge/APK-~4.4%20MB-blue)

</div>

---

## 📸 Interface

<table>
  <tr>
    <td align="center"><img src="docs/readme/01-idle.jpg" width="180" /><br/><sub>Idle screen</sub></td>
    <td align="center"><img src="docs/readme/02-layout.jpg" width="180" /><br/><sub>Choose a layout</sub></td>
    <td align="center"><img src="docs/readme/03-package.jpg" width="180" /><br/><sub>Choose a package</sub></td>
    <td align="center"><img src="docs/readme/04-camera.jpg" width="180" /><br/><sub>Tap when ready</sub></td>
    <td align="center"><img src="docs/readme/05-countdown.jpg" width="180" /><br/><sub>Countdown</sub></td>
  </tr>
  <tr>
    <td align="center"><img src="docs/readme/06-printing.jpg" width="180" /><br/><sub>Printing</sub></td>
    <td align="center"><img src="docs/readme/07-download-qr.jpg" width="180" /><br/><sub>Download over Wi-Fi</sub></td>
    <td align="center"><img src="docs/readme/08-play-again.jpg" width="180" /><br/><sub>Play again?</sub></td>
    <td align="center"><img src="docs/readme/09-pause.jpg" width="180" /><br/><sub>Booth paused</sub></td>
    <td align="center"><img src="docs/readme/10-staff-readiness.jpg" width="180" /><br/><sub>Staff readiness check</sub></td>
  </tr>
</table>

<sub>Guest screens are in Indonesian by default; English is built in.</sub>

---

## ✨ What it does

A tablet stands on a stand at an event (wedding, party, school event, bazaar, mall activation). Guests tap the screen and Snapsi walks them through the whole booth:

```mermaid
flowchart LR
    A[Idle screen] --> B[Choose layout]
    B --> C[Choose package]
    C --> D[Pay: QRIS / voucher / free]
    D --> E[Countdown and photos]
    E --> F[Review and filters]
    F --> G[Thermal print]
    G --> H[Download QR]
    H --> I{Play again?}
    I -- same again --> D
    I -- change --> B
    I -- done --> A
```

Everything runs on that one device: the camera, the image compositor, the thermal printer driver, a small web server for photo downloads, payment records, vouchers, reports and backups. The UI is in **Indonesian** (default) and **English**.

### Why offline-first?

- **Venues often have weak or no internet.** Photos are shared over the booth's own Wi-Fi from an on-device web server.
- **Photo printers are expensive.** Snapsi turns colour photos into good-looking black-and-white strips on a cheap 80 mm Bluetooth thermal printer.
- **Payments in Indonesia run on QRIS.** Snapsi uses the operator's existing static QRIS, validates it, and can embed the exact amount. No payment-gateway contract needed to start.
- **Booth staff aren't technical.** Setup wizard, readiness checklist with one-tap fixes, kiosk mode and clear screens.

---

## 🚀 Features

**Guest experience**
- Idle / attract screen: looping video, live camera or slideshow of recent strips
- Layout chooser with real rendered previews, plus 1 to 3 price packages per event
- Payment by static QRIS (staff confirm), vouchers or free mode
- Countdown with voice (Indonesian / English TTS), flash and shutter sound
- Review with filters (Normal, B&W, Sepia, High contrast, Faded film) and retakes
- GIF and boomerang modes (MP4 + animated GIF)
- Automatic strip printing with a paper-roll counter
- Offline download page: Wi-Fi join QR + photo QR, no app install needed
- Optional consent with signature pad and a survey of up to 10 questions

**Staff side**
- PIN-protected dashboard: sessions, revenue, strips printed, paper left
- Readiness check (printer, paper, Wi-Fi, camera, storage, battery) with fix buttons
- Kiosk mode with a hidden staff corner on every guest screen
- 15 settings areas, including printer tuning with a live dithered preview
- End-of-event routine: report, backup, exit kiosk, optional delete
- Audited payment / print records, CSV and multi-page PDF reports, backup zip

**Layouts**
- Built-in thermal strips and a custom `.boothlayout` format
- Frame importer: drop in a PNG and transparent windows are detected as photo slots automatically

---

## 🛠️ Tech stack

| Area | Choice |
|---|---|
| Language / UI | Kotlin, Jetpack Compose, Material 3, single Activity |
| Navigation | Navigation Compose |
| Database | Room (SQLite), schema v3 with migrations |
| Config | Per-event versioned JSON (kotlinx.serialization) |
| Settings | Jetpack DataStore |
| Secrets | Android Keystore AES-GCM |
| Camera | CameraX + Camera2 interop |
| Imaging | Canvas compositor driven by pure geometry code |
| QR | ZXing core |
| HTTP server | Own minimal HTTP/1.1 server on `ServerSocket` |
| Printing | Bluetooth SPP + own ESC/POS encoder, foreground service |
| Video / GIF | MediaCodec + MediaMuxer, own GIF encoder (median-cut + LZW) |
| Async | Kotlin coroutines + Flow |
| DI | Manual `AppContainer` |
| Tests | JUnit 4, Robolectric screenshot tests |
| Performance | Baseline Profile, Macrobenchmark, JankStats (debug) |
| Build | Gradle Kotlin DSL, version catalog, R8 + resource shrinking |

---

## 🧱 Architecture

```
com.snapsi.booth
├── core/       Pure Kotlin business rules (flow, printing, QRIS, vouchers, layouts,
│               ESC/POS, dithering, HTTP routing, CSV, reports). Fully unit-tested.
├── data/       Room database, DAOs, repositories, DataStore, Keystore, file storage
├── camera/     CameraX capture engine and lens catalogue
├── compose/    Compositor, session processor, MP4 / GIF makers, preview cache
├── printing/   Print queue, Bluetooth link, thermal raster, foreground service
├── server/     Offline share server and network info
├── sound/      TTS countdown, shutter, idle music
├── kiosk/      Screen pinning, home-app alias
└── ui/         Compose screens, design system, navigation
```

- All business logic lives in `core/` as pure Kotlin, so it is tested on the JVM in milliseconds.
- The guest flow order is defined in one place, with decisions in a pure rules object.
- Payment sits behind a `PaymentProvider` interface, ready for a gateway later.
- One central design system: no hard-coded colours or sizes in feature code.
- Start-up recovery resumes interrupted sessions, print jobs and resets after a crash.

---

## 🔍 Engineering highlights

<details>
<summary><b>Thermal printing pipeline (own ESC/POS driver)</b></summary>

Render at print width (576 px for 80 mm) → luminance → brightness / contrast / gamma tone curve → Floyd-Steinberg or Atkinson dithering (serpentine) → pack to 1-bit rows → send as ESC/POS `GS v 0` raster bands in small chunks with timed pauses, so cheap printers don't overflow. Paper-out check before every job, a watchdog for half-finished jobs, and a retry queue with back-off that separates "waiting" from "failed".
</details>

<details>
<summary><b>Offline photo download (own HTTP server)</b></summary>

A minimal HTTP/1.1 server (GET / HEAD only) with strict routes and random 128-bit tokens that expire after 24 hours. Guests scan a Wi-Fi join QR, then a photo QR, and download straight from the tablet. Downloads are sequential instead of a zip, which works better on iOS Safari.
</details>

<details>
<summary><b>QRIS payments</b></summary>

Parses and validates the merchant's QRIS (EMVCo TLV): format, national ID, currency IDR, merchant data and the CRC-16/CCITT-FALSE checksum. It can switch the QR from static to dynamic, embed the amount and recompute the CRC. Stored encrypted with the Android Keystore; every change is audited.
</details>

<details>
<summary><b>Layout engine and frame import</b></summary>

Own zipped `.boothlayout` format with photo, image, text, shape, field and QR layers. Tolerant parser with zip-slip protection and size limits. PNG frames are scanned with a 4-connected flood fill on the alpha channel to find photo windows automatically.
</details>

<details>
<summary><b>Screens that never scroll</b></summary>

A custom `FitColumn` layout shrinks flexible parts first, then scales the whole block uniformly, never below a safe minimum so buttons stay at least 48 / 64 dp. Verified with screenshot tests at five screen sizes and three font scales.
</details>

---

## 🔐 Security

- Staff PIN hashed with PBKDF2-HMAC-SHA256 (120,000 iterations, random salt), with exponential lockout
- Wi-Fi password and QRIS payload encrypted with an Android Keystore AES-GCM key
- Unguessable, expiring download tokens and strict routing
- CSV export guarded against spreadsheet formula injection
- Release signing key kept outside the project, never in source

---

## 🧪 Testing

- **369 unit tests**, 0 failures, including a real localhost HTTP round-trip test
- **Robolectric screenshot tests**: 18 screens at phone and tablet sizes and font scales 1.0 / 1.15 / 1.3
- **Android Lint**: 0 errors
- Room migrations checked against exported schemas

```bash
./gradlew testDebugUnitTest
./gradlew lintDebug
```

---

## 🏗️ Build

**Requirements:** Android Studio, Android SDK 37, the JDK bundled with Android Studio.

```bash
./gradlew assembleDebug
```

Release builds read the signing config from a local properties file, an environment variable or a Gradle property. No key is stored in this repository.

---

## 🧭 Roadmap

- **Stage 2 (local):** Wi-Fi photo printers (IPP + mDNS), video capture, per-event themes, Cast slideshow
- **Stage 3 (backend):** dynamic QRIS through a payment gateway, online sharing (email, WhatsApp, albums), accounts, cloud sync
- **Stage 4:** web dashboard, desktop print relay, LAN gallery tablet

### Known limitations

- Not yet tested on the real booth tablet and printer (emulator and automated tests so far)
- Static QRIS needs staff to confirm each payment
- One Bluetooth thermal printer; offline QR sharing only

---

## 📚 Documentation

- `docs/`: plan, progress log, 149 recorded design decisions, release process, test checklist and results
- `KNOWLEDGE BASE/`: a 30-file bilingual handbook for owners, staff, designers and developers (plus a combined PDF)

---

## 📄 Licence

© 2026 Muhammad Qifli Adha. All rights reserved.

<div align="center">

Built by **Qifli Adha** · [LinkedIn](https://www.linkedin.com/in/qifli-adha)

</div>
