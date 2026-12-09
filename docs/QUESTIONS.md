# Snapsi — Open questions

Things the specs leave open (or the brief didn't cover) where we picked a default and kept going.
Each entry: the question, what we chose, and where. Answer here and we'll adjust.

## Round A

### A1
- **Q-A1-1 TEST-RESULTS.md** — the brief says to fix every FAIL in `docs/TEST-RESULTS.md`, but the file does not exist yet (no device test run recorded). *Chosen:* nothing to fix; rerun once results are written.
- **Q-A1-2 Where "Exit kiosk mode" leads** — "returns to staff screens". *Chosen:* staff stay in Settings (a staff screen) with a confirmation line; system bars come back. "Lock again" goes to the welcome screen.
- **Q-A1-3 Android screen-pinning settings** — Android has no public intent for that page. *Chosen:* try the Settings app's ScreenPinningSettings activity, then Security settings, then Settings.

### A2
- **Q-A2-1 Review timeout** — not specified. *Chosen:* 2 × the sharing timeout (42 s by default), then the session is kept (published, auto-print if on) and the booth returns to welcome.
- **Q-A2-2 Filter scope** — which pixels a filter changes. *Chosen:* photo layers only; frame graphics, text and QR keep their colours. Originals/singles stay unfiltered (they are the "raw" copies).
- **Q-A2-3 Retakes per "paid session"** — free sessions count the same way. *Chosen:* the limit applies to every session; the retake keeps the payment link.
- **Q-A2-4 Attract screen** — on by default for all events (also existing ones); one enabled mode → tap starts the session directly; 30 s idle on the mode buttons returns to the attract layer.
- **Q-A2-5 Printing screen stuck on a staff problem** — *Chosen:* the guest can continue at any time; with nobody acting it moves to the QR screen after 4 × sharing timeout. The print stays queued; the staff banner keeps showing the problem.
- **Q-A2-6 Frame overlay** — F10 leaves open whether the preview overlays the layout. *Chosen:* show the whole camera frame (fit, so letterboxed) with the current slot framed — the only way the frame can match the print exactly. Staff can turn it off (then the preview fills the screen as before).
- **Q-A2-7 Gallery publishing time** — now when the guest leaves the review screen (so a chosen filter is what gets published), instead of right after processing.

### A3
- **Q-A3-1 GIF mode timing** — F10 does not give frame count or spacing. *Chosen:* 4 frames, 1 s apart, 0.5 s each in the output (D96).
- **Q-A3-2 Animation file format** — "short MP4/GIF". *Chosen:* both; the QR page offers the GIF first, then the MP4 (D95).
- **Q-A3-3 Branding on animations** — F09 says GIF/boomerang skip layout selection; nothing says whether a frame/logo is overlaid. *Chosen:* no overlay yet; the event filter is applied. Overlay templates for animations are a later decision.
- **Q-A3-4 Boomerang source** — *Chosen:* preview-resolution frames from ImageAnalysis (≈ 960×720) instead of a video recording, so it needs no audio permission and works on every CameraX device.
- **Q-A3-5 Where the consent/survey step sits** — F10 step 10 puts it after the last shot. *Chosen:* after the last shot, before processing; declining (after a confirmation) deletes the session.
- **Q-A3-6 Survey question types** — F12 lists multiple choice; free text and "required" are additions. Max 10 questions to match `answerIndex` 1–10.
- **Q-A3-7 Disclaimer record** — *Chosen:* the acceptance is stored as an answer row (`[disclaimer] <first 80 chars>` → `accepted`) so it appears in the CSV next to the session's answers.
- **Q-A3-8 Idle during consent** — *Chosen:* 2 minutes; an unaccepted disclaimer counts as declined, a survey keeps the answers so far.
- **Q-A3-9 F23 bulk share** — *Chosen:* staff share selected items through the Android share sheet; guests (kiosk) get the QR instead of a share sheet.
- **Q-A3-10 F24 zoom / delete from preview** — not built. Staff can delete a whole session from session review.
- **Q-A3-11 F25 filters by type** — *Chosen:* All, Prints, Photos (originals + singles), GIFs & boomerangs.
- **Q-A3-12 F30 time window values** — *Chosen:* all, 1, 3, 6, 12, 24 h. "Clips" = boomerangs (360/slow-motion not built).
- **Q-A3-13 F07 threshold, cooldown, modes** — *Chosen:* see D102; any enabled mode can be chosen (default: first enabled). The "started by motion" flag is written to the log only; the session table has no field for it.
- **Q-A3-14 F34 Google Cast** — **gap:** not built. It needs the Google Cast SDK and Play services (new, online dependencies). Slideshow mode on the booth itself is built instead.
- **Q-A3-15 F26 gallery source** — local only. Connection status, LAN booth and cloud album are Stage 3/4.

## Round C

### C1
- **Q-C1-1 Package step with one package** — *Chosen:* skipped (the only package is used). With 2–3 packages the step is always shown, also when payment is off (then prices are hidden and the choice only sets the number of prints).
- **Q-C1-2 Package price 0** — *Chosen:* means free: no payment screen, a `free` payment record with the package name is written.
- **Q-C1-3 GIF/boomerang price and prints** — the brief prices packages in strips. *Chosen:* GIF/boomerang (only when "Show GIF and boomerang" is on) skip the package step, cost the event's "GIF / boomerang price" (the old price per session) and print nothing.
- **Q-C1-4 Cancel on the payment screen** — *Chosen:* goes one step back (package or layout choice); the payment timeout still returns to idle. "Same again" opens payment directly, so its Cancel returns to idle.
- **Q-C1-5 Nobody taps with "Tap for each shot"** — *Chosen:* after 45 s the countdown starts by itself so a paid session can't get stuck; a volume key also counts as a tap.
- **Q-C1-6 Idle timeouts on the choice screens** — not in the brief. *Chosen:* layout and package screens return to idle after 60 s without a touch.
- **Q-C1-7 Old welcome design** (title, colours, backdrop, attract layer, live camera, idle slideshow) — replaced by the idle screen. The settings stay in the event JSON but the editor no longer shows them; the gallery button (Display tab) still appears on the idle screen when on.
- **Q-C1-8 Idle video per event or per device** — *Chosen:* per event (it is usually event branding), stored in the app's files; not included in `.boothevent` exports yet.
- **Q-C1-9 Review screen with a package** — when review is on, the print button reads "Print my N strips" and printing starts when the guest continues (or the review times out).
- **Q-C1-10 Print limit vs. package** — the per-guest copy limit never blocks the package's prints (allowance = max(limit, package prints) + paid extras); the per-event limit still applies.
- **Q-C1-11 Payment gateway** — interface only (`PaymentProvider`); "Midtrans" is not selectable. Needs server-side keys and a backend for webhooks (see specs/BACKEND-NEEDS.md).

### C2
- **Q-C2-1 PNG without any transparency** — *Chosen:* treated like a JPG (photos drawn on top), saved as frame.jpg.
- **Q-C2-2 Transparency threshold and noise** — *Chosen:* alpha < 128 counts as transparent; regions smaller than 1 % of the frame are ignored; the 4 largest are kept (in reading order). Detection runs automatically when a transparent PNG is opened; the button re-runs it.
- **Q-C2-3 Width mismatch** — *Chosen:* the frame is always scaled to 576 px wide (height in proportion) before the slots are placed, so slot numbers are in print pixels. A warning shows the original and new size. 58 mm printers still get the 576-px layout scaled down by the print pipeline.
- **Q-C2-4 Grid size** — 8 px (1 mm at 203 dpi); snapping can be switched off.
- **Q-C2-5 Text on imported frames** — the frame carries its own text; event text fields (D2) can be added later by editing layout.json.

## Round D

### D1
- **Q-D1-1 Feed per strip** — *Chosen:* 15 mm default (cutter margin + ESC d feed), a setting next to roll length. Test prints count toward the roll but not toward the strip-length estimate.
- **Q-D1-2 Strips-left estimate** — uses the length of the last strip printed (245 mm before anything is printed) + feed. It is an estimate; "New roll" resets it.
- **Q-D1-3 Where staff see it** — Settings → Printer → Paper roll, and a line in the staff menu (red with a warning below 15 strips). Never on guest screens; no automatic blocking when the count reaches 0 (the printer's own paper-out sensor still stops printing).

### D2
- **Q-D2-1 Which layouts show the texts** — only layers that ask for them. The built-in 3-photo strip got three lines (couple, hashtag, extra text); the single and 4-photo built-ins only use the title (event name, or "Title on the strip" when set) and date. Imported frames carry their own text.
- **Q-D2-2 Date format** — one per event, overrides the layout's own format when set; an invalid pattern is not saved.

### D3
- **Q-D3-1 Defaults** — sounds on, countdown voice on (Indonesian), shutter on, idle music on but silent until an MP3 is picked; voice/shutter 80 %, music 40 %.
- **Q-D3-2 "Siap?" timing** — each word is spoken when the on-screen number appears; "Siap?" only when the countdown is ≥ 4 s (otherwise it would collide with "Tiga"). A recorded file starts at 4 s left (or at the start of a shorter countdown).
- **Q-D3-3 No Indonesian TTS voice** — English words are spoken instead and the Sounds tab says so; a recorded file avoids the problem.
- **Q-D3-4 Shutter** — a synthesised click at the set volume replaces the system shutter sound (the system sound cannot follow a volume setting).
- **Q-D3-5 Sound files per event** — the voice and music files live in the event's file folder (like the idle video) and are not part of `.boothevent` exports.

### D4
- **Q-D4-1 What counts as revenue** — payments with status *paid* only (by package and by payment type). Pending payments are left out; refunded or to-be-refunded ones are listed separately. Revenue is booked on the day it was paid.
- **Q-D4-2 "Day"** — the tablet's local calendar day; the report offers "All days" plus every day with activity.
- **Q-D4-3 PDF** — one A4 page drawn by the app (no PDF library); long package lists are cut at the page end. *(V1: changed — the report continues on extra pages, D131.)*

### D5
- **Q-D5-1 What is in the backup** — the event's whole media folder (camera originals, strips/composites, GIF/boomerang, signatures, thumbnails) and every record as CSV plus the event settings. Staff files (idle video, music, voice) and layouts are not included (they can be large and are not guest data). *(V1: changed — the event's layouts and its idle video, music and voice files are included, D130.)*
- **Q-D5-2 Deleted media** — files already deleted from the tablet cannot be backed up; media.csv still lists their rows with `deleted = true`.
- **Q-D5-3 Cancel** — stops at once; a partly written file stays where it was being saved (the file picker gives no way to remove it) and must be deleted by hand. *(V1: changed — the partial file is deleted, D130.)*

## V1 (final combined workflow, Snapsi design)
- **Q-V1-1 Logo file** — the brief names `design/logo/snapsi-logo.png`, but only `Design/Logo/Logo.jpeg` exists. The app logo (`res/drawable-nodpi/snapsi_logo.png`) is cut from that JPEG as a white wordmark on transparent. Its tagline reads "Every Momment, Everyone." (misspelt and blurred), so it was left out and the footer "Every Moment, Everyone." is set in Fredoka. A clean vector or PNG export of the logo would sharpen it on large tablets.
- **Q-V1-2 Mockup "04 Payment"** — not in `SNAPSI UI/`; the payment screen follows the same card style (QRIS card, step 3 of 3). Only "S8 Readiness" exists among the staff mockups; the other staff screens follow it (white, red accents).
- **Q-V1-3 Steps "langkah n dari 3"** — layout = 1, package = 2, payment = 3. When the package or payment step is skipped (one package, free event) the labels are not renumbered.
- **Q-V1-4 Hidden corner** — top-right (over the logo; the back and "batal" buttons are top-left), 3 taps in 1.5 s, always followed by the PIN. It is the only staff entry on the guest screens, so staff need to know where it is.
- **Q-V1-5 Readiness "Wi-Fi + download test"** — tests the booth's own download server from the tablet; it cannot prove that a guest phone can reach it (client isolation on some routers). The Round A tip about guest Wi-Fi still applies.
- **Q-V1-6 Reprint** — counts as paper used but not as a sale and not as a guest print; it appears in the print records with actor `staff-reprint`.
- **Q-V1-7 Paper override** — "print anyway" at 0 strips stays on until the next "new roll" (the counter is an estimate; staff know the roll better).
- **Q-V1-8 Dashboard after "open dashboard" in the quick menu** — the staff gate unlocks but screen pinning stays on, so staff can return with "mulai booth" without re-pinning; "exit kiosk" is a separate step.
- **Q-V1-9 Delete event photos** — uses the existing "delete event media" (PIN + confirmation): photo files, session and media rows and download links of the event go; payment and print records, the event and its settings stay, so the report still adds up.
- **Q-V1-10 Splash** — Android 12+ shows the logo inside the system splash circle (the platform crops it); older versions show the same logo on red.

## Phone polish + release round
- **Q-P-1 Splash on Android 8–11** — the AndroidX splash library has no branding image, so older Android shows only the square mark on red (no "snapsi." wordmark). Android 12+ shows both. OK, or should the old versions get a mark + wordmark combined icon?
- **Q-P-2 Smallest scale on guest screens** — when a guest screen doesn't fit (small phone at the largest font size) it scales down to at most 75 % on phones / 89 % on tablets. Below that the bottom would be cut; none of the checked sizes (360×800 at 1.15, 393×873 at 1.3, 600×960) reach that limit.
- **Q-P-3 Consent text** — the disclaimer page still scrolls when staff paste a long text (it can't be shrunk to any length). Keep, or limit the text length in the editor?
- **Q-P-4 Mixed layout shapes on phones** — the carousel's page width follows the narrowest layout (strips), so a wide layout (2×2 grid) is shown smaller next to strips. Fine for the usual one-shape events.
- **Q-P-5 Benchmark numbers** — measured on the Pixel Tablet emulator (API 37, software GPU), so they show the relative effect of the Baseline Profile, not real-device speed. Re-run `connectedBenchmarkReleaseAndroidTest` on the tablet and the Redmi for real numbers (docs/PERFORMANCE.md).
- **Q-P-6 Play Store** — the AAB is signed with the upload key in SnapsiKeys. When the app goes to Play, opt in to Play App Signing with this key as the upload key; the application id stays `com.snapsi.booth`.
- **Q-P-7 Before/after code numbers** — the project has no git history, so the "before" numbers are the same code without a Baseline Profile, not the pre-round code.
