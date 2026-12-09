# Known Gaps and Roadmap

What V1 does not do yet, what is limited, and what is planned. Sources: the code, `docs/PROGRESS.md` ("V1 known gaps"), `docs/QUESTIONS.md`, `specs/ROADMAP.md` and `specs/BACKEND-NEEDS.md`. Older gap lists in `PROGRESS.md` that were fixed later (backup without layouts, single-page PDF, no survey) are left out.

## 1. Not tested on a device

**The most important gap.** All automated tests pass (268 unit tests, lint 0 errors) and the screens were rendered at four sizes, but **nothing in V1 has been run on a real tablet, printer or Wi-Fi network**. Untested in practice: camera preview and lens choice, idle video, kiosk pinning, Bluetooth printing and print quality, paper-out detection, the download page on guests' phones, Wi-Fi QR joining, text-to-speech voices, shutter sound, idle music, MP4 encoding, PDF look, backup to USB/Drive, start after reboot.

→ Run `docs/TEST-CHECKLIST.md` sections V1A–V1H and record the results in `docs/TEST-RESULTS.xlsx` before the first paid event.

## 2. Current known gaps (V1)

### Payment
- **No automatic payment check.** Static QRIS only; staff confirm every payment (risk of fake success screens).
- The "QRIS gateway (nanti)" option is visible but disabled; only the `PaymentProvider` interface exists (D107).
- No refund flow; records have refund statuses but no screen sets them.
- The merchant QRIS can only be imported from an image or pasted text (no camera scanner).
- "Show the price on the start buttons" has no effect.

### Guest flow and screens
- The layout chooser is always shown, even with one layout (the Layouts help text says it is skipped).
- Step labels ("langkah n dari 3") are not renumbered when the package or payment step is skipped (Q-V1-3).
- "Share button position" has no effect.
- The one-time kiosk note still describes an older exit route ("faint lock icon … Settings → Lock & kiosk"); the V1 way is the hidden corner → quick menu → Keluar kiosk.
- The idle video help text still says the screen shows "Snapsi" without a video; V1 shows the logo.
- The capture "storage full" message refers staff to Settings → About; the Readiness storage row opens the media list instead.
- Default package names ("1 strip", "2 strips", "3 strips") and default survey choices ("Yes", "No") are in English.
- Guests can't change the language.

### Capture and media
- No video mode, slow motion or 360 (F11).
- Animations (GIF/boomerang) have no frame/logo overlay and are never printed.
- Frame editor: rectangular slots only, no rotation, 1–4 photos; texts on frames come from the image.
- No zoom or single-item delete in the staff media preview.

### Printing
- One Bluetooth thermal printer; no Wi-Fi/IPP photo printers, no second printer, no "print to both", no two-per-page.
- The paper counter is an estimate (no sensor).
- Advanced sending defaults are untested on real printer models.

### Sharing
- Offline QR only; no online QR, e-mail, SMS, WhatsApp or albums.
- The Wi-Fi readiness check tests the download server from the tablet itself, not from a guest phone (Q-V1-5). Router client isolation is not detected.
- Links stop when the app is closed/backgrounded for 10 minutes or the event is closed.

### Data and privacy
- **Gallery copies (`Pictures/Snapsi/<event>`) are never deleted by the app** (not by guest delete, photo delete, event delete or reset).
- **`files/eventfiles/` (idle videos, music, voice) is not deleted by the reset or by deleting an event.**
- No automatic clean-up of old photos or records (the spec's 12-month record clean-up is not built).
- `.boothevent` exports have no photos, videos, music or voice files; records are not imported when importing as a copy.
- A backup zip can't be restored into the app.
- About: support, terms and privacy links are placeholders.
- Layout validation messages, asset-import errors and some print errors stored in records are English only.

### Kiosk
- Screen pinning only (user-confirmed), no device-owner kiosk. Auto-start after reboot may be blocked on Android 10+ unless Snapsi is the home app.
- Test mode is on by default in debug builds (the current APK).

### Design
- Logo PNG is cut from `Design/Logo/Logo.jpeg` (slightly soft on big tablets); the tagline is set in Fredoka text (Q-V1-1). There is no "04 Payment" mockup (Q-V1-2).
- No per-event theme settings (F31); colour presets exist in code but are unused. No dark mode.
- No Google Cast slideshow (F34).

### Build
- Compose BOM pinned to 2026.09.00 because the installed SDK platform is 37.0.
- Lint warnings remain (unused strings of replaced screens, plurals and KTX suggestions); 0 errors.

## 3. Roadmap

### Stage 2 — full local booth (no backend)

Already in V1 from Stage 2: GIF/boomerang, motion trigger, survey and disclaimer, session review, media preview and list, local gallery, display settings, local slideshow.

Still to do:

| Feature | Notes |
|---|---|
| Wi-Fi photo printers (IPP, F19/F20) | Printer discovery (mDNS/DNS-SD), 300 dpi rendering, shared queue with the thermal printer |
| IPP add-ons | Two-per-page, print GIF, print to both printers |
| Video capture (F11) | 360 / slow motion, post-processing |
| Theme settings (F31) | Per-event colours and fonts |
| Google Cast slideshow (F34) | Needs Google Play services / Cast SDK |

### Stage 3 — cloud features (needs our own backend)

| Feature | Notes |
|---|---|
| **Dynamic QRIS via a payment gateway, Midtrans first (F42 Mode B)** | The server creates the order and holds the gateway keys; the tablet implements a `PaymentProvider` that polls status. Webhook signature check and status re-read on the server (`specs/BACKEND-NEEDS.md` §12). No staff confirmation needed. |
| **Online sharing** | Upload queue (F22), online QR (F17), e-mail (F14), SMS (F15), WhatsApp (F16), albums (F27), message templates (F33) |
| **Cloud backend** | Accounts (F02), devices and subscriptions/watermark (F35), event config and asset sync across tablets (F05), cloud gallery (F26), cloud share records (F32), diagnostic log upload (F37), remote video caching (F38), analytics and crash reports (F39) |

The endpoints are listed in `specs/BACKEND-NEEDS.md` (conventions, accounts, devices, media upload, public links, albums, messaging, share log, events, survey, diagnostics, security, payments).

### Stage 4 — optional

Web dashboard (F04), desktop print relay and LAN booth discovery (F21), gallery tablet reading a booth over LAN, virtual attendant (F08), QR scanning (F40).

## 4. Ideas list

Ideas collected while writing this knowledge base; none are decided.

- Delete the gallery copies together with the photos (or switch gallery saving off by default).
- Delete `eventfiles/` on reset and on event delete.
- Hide the layout chooser when there is only one layout (or fix the help text).
- Renumber step labels when steps are skipped.
- Update the kiosk note and the idle help text to the V1 behaviour.
- Localise default package names and survey choices.
- Wire up or remove the unused settings (share button position, price on start buttons, colour presets).
- A refund screen (mark needsRefund / refunded with a reason).
- Camera scan of the merchant QRIS.
- Low-paper warning on the idle staff banner before the counter reaches 0.
- Guest-phone download test in the readiness check (scan a test QR).
- Restore an event from a backup zip.
- Automatic clean-up of photos older than N days.
- Release build with Test mode off by default and a signed APK.
