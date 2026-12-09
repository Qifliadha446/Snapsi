# What is Snapsi

Snapsi is an Android photo-booth app. A tablet stands on a stand in portrait orientation. Guests tap the screen, choose a layout and a package, pay with QRIS (or use a voucher, or it is free), take photos, and get a printed photo strip from a small thermal printer. They can also download the photos to their own phone by scanning a QR code; this works over the booth's local Wi-Fi, **without internet**.

Everything runs on the one tablet. There is no account, no server and no cloud in V1.

## The booth setup

| Part | What V1 expects | Notes |
|---|---|---|
| Tablet | Android 8.0 or newer (minSdk 26), used in **portrait** | Guest screens are locked to portrait. A phone also works (the app was also checked at phone size, 360 dp wide). |
| Camera | The tablet's own camera, front camera by default | Any lens the tablet reports can be chosen in Settings → Camera. |
| Printer | **80 mm Bluetooth thermal printer** that speaks ESC/POS | Prints 576 dots wide at 203 dpi. 58 mm printers (384 dots) are supported by a setting. Paired in Android's Bluetooth settings first. |
| Paper | Thermal paper rolls (default assumed 30 m) | The app estimates how many strips are left. |
| Wi-Fi | A Wi-Fi network (router or hotspot) that the tablet **and** guest phones join | Needed only for QR downloads. No internet needed. |
| Payment | A **static QRIS** sticker from the operator's merchant account (e.g. GoPay Merchant) | Guests pay with any QRIS app; **staff confirm** each payment on the tablet. |
| Optional | Bluetooth remote shutter (acts as volume keys) | Can start a session or take a shot. |

## What a guest does (default flow)

1. Idle screen (video, live camera or slideshow) → tap.
2. Choose a layout (step 1 of 3).
3. Choose a package, e.g. "1 strip / 2 strips / 3 strips" (step 2 of 3).
4. Pay: QRIS confirmed by staff, voucher, or free (step 3 of 3).
5. Camera: tap before each photo (or automatic), with a countdown.
6. Optional: consent and survey.
7. Processing, then optional review/filter/retake.
8. The strips print automatically (as many as the package says).
9. Download QR for 30 s.
10. "Mau foto lagi?" for 60 s: same again, change layout & package, or done.

Details: [03 Guest Flow](03%20Guest%20Flow.md).

## V1 feature list

**Running the booth**
- First-run setup wizard: language → permissions → staff PIN + recovery code → printer + test print → Wi-Fi → QRIS → dashboard. Every step can be skipped.
- Staff dashboard: active event, today's sessions, revenue, strips printed, paper left, readiness card, "mulai booth", 15 tiles to all settings, "selesai acara".
- Events: create, duplicate, edit (name, date, custom strip text), delete, switch.
- Readiness check: printer, test print today, paper, Wi-Fi + download test, camera, storage ≥ 1 GB, battery ≥ 30 % or charging. Each red row has a fix button. Starting the booth only warns, never blocks.
- Kiosk mode (Android screen pinning) and staff PIN with recovery code; test mode for trying things out.
- Hidden staff corner (3 quick taps top-right + PIN) on every guest screen → staff quick menu: confirm payment, printer problems, change paper roll, reprint last strip, pause screen, open dashboard, exit kiosk.
- End-of-event steps: report → backup → exit kiosk → optional delete photos.

**Guest experience**
- Idle screen per event: looping video (default; logo when there is no video), live camera background, or slideshow of recent photos; optional title, subtitle, touch hint, gallery button, backdrop image, music.
- Layouts: built-in thermal layouts, `.boothlayout` import, frame import from JPG/PNG with a slot editor.
- 1–3 price packages per event; "paling laris" (best seller) and "paling favorit" (favourite) badges from real data.
- Payment: static QRIS with staff confirm, quick-confirm window, optional amount in the QR, vouchers, free mode. A gateway interface exists for later.
- Camera: tap-for-each-shot or automatic, countdown with optional voice, screen flash, shutter sound, frame overlay.
- Optional consent (with signature) and survey (up to 10 questions).
- Optional review screen with filters (Normal, Black & white, Sepia, High contrast, Faded film) and retakes.
- GIF and boomerang modes (hidden by default).
- Automatic printing of the package's strips; paper-roll counter with "change roll?" prompt at 0.
- Offline QR download page (Wi-Fi QR + photo QR).
- "Play again?" screen.
- Guest gallery and full-screen slideshow mode.
- Custom text on the strip (title, couple names, hashtag, extra text, date format).
- Sounds: countdown voice (Indonesian or English), shutter click, idle music.

**Records and data**
- Share, print and payment records with an audit trail; CSV export.
- Event report with day filter; CSV and multi-page PDF.
- End-of-event backup zip (photos, records, layouts, idle video, music, voice).
- Event export/import (`.boothevent`), diagnostics export, full reset.
- Indonesian (default) and English.

## What is NOT in V1

| Not in V1 | Status / where it is planned |
|---|---|
| Automatic payment check (dynamic QRIS via a gateway such as Midtrans) | Stage 3. Only the interface exists; the option shows as "QRIS gateway (nanti)" and cannot be selected. |
| Online sharing (online QR, email, SMS, WhatsApp, albums), accounts, cloud backup, web dashboard | Stage 3 / 4, needs a backend (`specs/BACKEND-NEEDS.md`). |
| Photo printers over Wi-Fi (IPP), a second printer, "print to both" | Stage 2. V1 has one Bluetooth thermal printer slot. |
| Video mode, 360 / slow-motion clips | Not built. The config has a `video` flag but there is no switch for it. |
| Casting the slideshow to a TV (Google Cast) | Not built (needs Google Play services / Cast SDK). |
| Frames or logos on GIF/boomerang outputs | Not built; animations only get the colour filter. |
| Theme settings per event (colours/fonts chosen by staff) | Not built; the app uses the fixed Snapsi brand look. |
| Full device-owner kiosk | V1 uses user-confirmed screen pinning only. |
| Refund flow | No refund button; corrections are manual. |
| Scanning the merchant QRIS with the camera | Import from an image or pasted text only. |
| Automatic deletion of old photos | Staff delete per event. |

More detail: [11 Known Gaps and Roadmap](11%20Known%20Gaps%20and%20Roadmap.md).
