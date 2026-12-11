# Snapsi Stage 1 — test checklist

Test on the **Redmi Note 14 5G (Android 16)** first, then on the **portrait tablet**. Use the **80 mm Bluetooth ESC/POS printer** for M4.
Tick each step. "Expected" is what must happen; anything else is a bug: note the step number, what you saw, and export diagnostics (Settings → About → Export diagnostics).

## 0. Install

1. Enable *Developer options → USB debugging* on the phone, connect it, and run
   `adb install -r "C:\Users\<user>\Documents\REA PROJECT\Snapsi\app\build\outputs\apk\debug\app-debug.apk"`
   (or copy the APK to the phone and open it; allow "install unknown apps").
   - Expected: "Snapsi" appears in the app drawer with a purple camera icon.
2. Have ready: a second phone (Android or iPhone) for QR downloads; a Wi-Fi network both phones can join; a photo/screenshot of your GoPay Merchant QRIS sticker; optionally a `.boothlayout` file.

## M7/M1 — First start, setup wizard, routing (F01, F28)

1. Open Snapsi for the first time.
   - Expected: short splash, then **"Set up your booth"** (wizard) with a progress bar.
2. Language step: tap **Bahasa Indonesia**.
   - Expected: the screen switches to Indonesian at once. Switch back to English if you prefer and tap **Next**.
3. Permissions step: tap **Allow all** and accept every prompt.
   - Expected: each row shows a green tick (Camera, Nearby devices, Location, Notifications).
4. Event step: type "Test Wedding" → **Next**.
5. PIN step: tap **Set PIN**, enter `1234`, **Next**, enter `1234` again, **Next**.
   - Expected: a dialog shows an 8-character recovery code `XXXX-XXXX`. **Write it down.** Tap **I wrote it down**. **Next** becomes enabled.
6. Printer step: tap **Skip for now**.
   - Expected: the welcome screen of "Test Wedding" with one big **Take photos** button.
7. Close the app (swipe away) and open it again.
   - Expected: goes straight to the welcome screen (no wizard).

## M1 — Events, PIN lock, settings hub (F03, F06, F28, F29)

1. Welcome screen → tap the menu icon (top right) → **Settings**.
   - Expected: settings with tabs Event, Camera, Layouts, Printer, Sharing & Wi-Fi, Payment, Records, Lock PIN, About.
2. Event tab: change the title to "Selamat datang", subtitle "Ayo foto!", pick a start-button colour and a dark background colour. Tap ▶ (Start event).
   - Expected: welcome shows the new title, subtitle and colours; text is readable on the dark background.
3. Menu → **Lock booth**.
   - Expected: Android asks to pin the screen; accept. The system bars hide; the top-right icon becomes a faint lock.
4. Tap the lock icon → enter a wrong PIN `0000` four times.
   - Expected: "Wrong PIN" each time; from the 4th try a warning that the pad will be blocked.
5. Enter a wrong PIN a 5th time.
   - Expected: "Too many wrong tries. Try again in 30 s" with a countdown; the keypad is disabled until it ends.
6. After the block, enter `1234`.
   - Expected: the staff menu opens. Choose **Unlock booth** → you're asked whether to leave screen pinning → **Leave pinning**.
7. Restart the app while locked (lock again first, then force-stop from recents).
   - Expected: it reopens locked (lock persists).
8. Lock icon → **Forgot PIN?** → enter the recovery code from the wizard.
   - Expected: you're asked to set a new PIN, then you get a **new** recovery code.
9. Menu → **New event** → "Second event" → editor opens. Back. Menu → switch to "Second event", then back to "Test Wedding".
   - Expected: the welcome title follows the active event.
10. Settings → About → **Events** → on "Second event" tap ⧉ (duplicate), then 🗑 (delete) on the copy with "Also delete its photos and records" ticked.
    - Expected: list sorted by last update, newest first; the copy disappears.
11. Press a **volume key** on the welcome screen.
    - Expected: a session starts as if **Take photos** was tapped.

## M2 — Camera capture (F10)

1. Settings → **Camera** tab.
   - Expected: lenses listed (front camera, back camera, and on the Redmi each back lens with mm). Front is selected by default.
2. Welcome → **Take photos**.
   - Expected: (with the default layout and one layout ticked, the chooser is skipped) full-screen mirrored front preview; "Photo 1 of 3", big countdown 5…1 with a ring filling smoothly; three empty thumbnail boxes at the bottom.
3. Let it run.
   - Expected: a white flash, then the photo shown for ~2 s (not mirrored: text on a shirt reads correctly), thumbnail filled; countdown 5 s for photo 2 and 3; then "Creating your photo…"; then the sharing screen.
4. Settings → Event → Capture timing: first 3 s, between 2 s, show 0 s. Take photos again.
   - Expected: 3 s then 2 s countdowns; each photo shown ~1 s (0 means 1 s).
5. During the countdown of photo 2, press Home, wait 5 s, return.
   - Expected: "Session paused — 1 of 3 photos taken" with **Continue / Start again / Cancel**. Continue → resumes at photo 2. Repeat and choose Start again → starts at photo 1.
6. During a countdown tap ✕ (top left) → **Stop**.
   - Expected: back to welcome; nothing saved.
7. Android settings → Apps → Snapsi → Permissions → deny Camera. Take photos.
   - Expected: "Camera access needed" → Allow camera prompt. Deny twice ("don't ask again"), then start again → message offers **Open app settings**.
8. Open the phone Gallery app.
   - Expected: album **Pictures/Snapsi/Test Wedding** with the composites and single shots.
9. (Optional) Rotate the phone during capture.
   - Expected: guest screens stay portrait.

## M3 — Layouts and compositing (F09)

1. Settings → **Layouts**.
   - Expected: three built-ins with thumbnails (Thermal strip 3 shots ✔ ticked, Thermal 1 photo, Thermal grid 4 shots).
2. Tick all three. Take photos.
   - Expected: chooser "Choose your layout" with paged previews (1 per page on the phone, 2–3 on the tablet), a badge on the selected one; **Next** starts capture with the matching shot count (1, 3 or 4).
3. Look at the result on the sharing screen.
   - Expected: photos fill their slots without stretching or white bars (centre-cropped); event name at the top; date/time as dd/MM/yyyy HH:mm; a QR code below the photos (only when the phone is on Wi-Fi).
4. Import a `.boothlayout` (Layouts → Import) from Downloads/USB.
   - Expected: "Layout imported" (with any warnings); it appears ticked. A broken file (e.g. rename a .jpg to .boothlayout) → "Import failed" with a reason.
5. Untick all layouts and take photos.
   - Expected: the built-in thermal strip is used.
6. Use ▲▼ to reorder; delete an imported layout with 🗑.
   - Expected: chooser order follows; built-ins have no delete button.

## M4 — Bluetooth thermal printing (F41, F20, F13 print button)

1. Turn the printer on. Android Settings → Bluetooth → pair it (PIN often 0000 or 1234).
2. Snapsi Settings → **Printer**.
   - Expected: if asked, allow "Nearby devices". Paired devices listed, printers first. Select your printer.
3. **Test print**.
   - Expected: within a few seconds the printer prints "Snapsi test print", event name, a ruler reaching **both edges** (576 dots), 16 grey steps + a smooth gradient, date/time, app version, "Width 576 dots", then feeds and cuts (partial cut, or nothing if no cutter). The status shows "Connected".
4. Move the **Brightness**, **Contrast**, **Gamma** sliders and switch **Atkinson**.
   - Expected: the preview below updates; test print again and compare (Atkinson looks lighter).
5. Event tab → Printing: printing on, max copies per guest 2. Take photos → on the sharing screen tap **Print** → choose 2.
   - Expected: button "Waiting for printer…" → "Printing…" with a progress bar → strip prints twice (each cut); button then shows "Printed ✓" and, with the allowance used, stays "Printed ✓". The 21 s timeout bar pauses while printing.
6. Turn the printer **off**, take photos, tap Print.
   - Expected: button stays "Waiting for printer…" while the app retries (after 1, 2, 4, 8 s, then every 15 s); a red banner reads "Printer not connected — is it on and in range?". Turn the printer on within ~1.5 minutes → it prints by itself and the banner clears. If it stays off for 10 attempts, the button changes to "Please ask staff" (Retry with PIN).
7. Remove the paper roll, print.
   - Expected (if your model reports paper status): banner "Printer out of paper"; the job waits. Put paper back → it prints within ~5 s. (Models without status support just print nothing; note which.)
8. Turn the printer off **while** a strip is printing.
   - Expected: "Please ask staff". Tapping it asks for the PIN, then shows the problem with **Retry / Cancel print**. Retry after turning it on → prints.
9. Event tab → Printing: "Print automatically after the session" on. Take photos.
   - Expected: printing starts without tapping Print.
10. Event tab: "Limit prints for this event" on, maximum 1. Take photos twice.
    - Expected: the second session shows "Print limit reached".
11. Settings → Printer → Print queue / Records.
    - Expected: waiting or failed prints listed with Retry/Cancel.
12. Test with a second 80 mm printer model if you have one. If prints stop half way or come out garbled: Advanced → chunk size 512, chunk pause 40 ms, and note the values per model.

## M5 — Sharing hub, offline QR, Wi-Fi QR (F13, F18)

1. Settings → **Sharing & Wi-Fi**: tap "Use the current Wi-Fi name" (allow location), choose WPA, enter the password, **Save**.
   - Expected: "Saved" and a Wi-Fi QR preview.
2. Download server → **Test QR**. Scan it with the second phone on the same Wi-Fi.
   - Expected: a page "Snapsi photo booth" with a purple sample image "Offline download works!".
3. Take photos → sharing screen → **Download to your phone**.
   - Expected: two QR codes: "1. Join the booth Wi-Fi" (plus Wi-Fi name and password as text) and "2. Open your photos".
4. On the second phone: scan QR 1 (joins the Wi-Fi), then QR 2.
   - Expected: page with the event name, swipeable photos (composite first, then each shot), "1 of 4", thumbnail strip, **Download this photo** and **Download all**. Downloads save to the phone (iPhone: long-press → Save to Photos also works).
5. Do the same with an **iPhone** and an **Android** phone.
6. Scan the QR printed on the thermal strip (M4).
   - Expected: opens the same page.
7. Leave the sharing screen untouched.
   - Expected: the progress bar runs out after 21 s (about 63 s while the QR panel is open) and the welcome screen returns. Touching the screen restarts the bar.
8. **Retake** → confirm.
   - Expected: photos deleted, capture restarts with the same layout (no new payment).
9. **Delete** → confirm.
   - Expected: back to welcome; the QR link for that session now shows "Not found".
10. Turn Wi-Fi off on the booth, open the QR panel.
    - Expected: message that the booth isn't on Wi-Fi (no broken QR).
11. Settings → Event → Sharing: "Download link valid for" 1 h. (Optional: after an hour) the link shows "This link has expired".

## M6 — Guest payment Mode A and vouchers (F42)

1. Settings → **Payment** → Merchant QRIS → **Import from image** → pick your GoPay Merchant QRIS photo/screenshot.
   - Expected: "Use this QRIS?" with your merchant name and city → **Save** → PIN → the QR shows under "Merchant: …". A non-QRIS QR (e.g. a website QR) → error "Not a QRIS…".
2. Payment for this event: **QRIS (staff confirms)**, price 25000, payment time limit 120 s.
   - Expected: welcome button shows **Rp 25.000**.
3. Tap **Take photos**.
   - Expected: payment screen with "Rp 25.000", your QRIS, merchant name, instructions, a countdown, **Cancel**, **Paid (staff)**.
4. Pay Rp 25.000 with a real wallet app (or skip paying for the test) → **Paid (staff)** → PIN → optionally enter the last 4 of the reference → **Confirm paid**.
   - Expected: continues to layout/capture.
5. Set quick-confirm window to 60 s. Run two sessions in a row.
   - Expected: the second **Paid** doesn't ask for the PIN.
6. Start a payment and tap **Cancel**; start another and wait for the time limit; start another and press the Android back button.
   - Expected: each returns to welcome; Records shows them as cancelled / expired / cancelled.
7. Turn on **Accept vouchers**. Generate 5 codes, 1 use each. Tap **QR sheet (PDF)** and **Export CSV**.
   - Expected: share sheet opens with a PDF of QR codes + codes, and a CSV (opens in Sheets/Excel).
8. Start a session → **I have a voucher** → type a code (with or without the dash, lowercase is fine).
   - Expected: continues without payment. The same code again → "This code has already been used". Three wrong codes → "Too many tries. Wait … s".
9. Set price per extra print Rp 10.000, max copies per guest 1. After printing once tap **Print another — Rp 10.000**.
   - Expected: payment screen for Rp 10.000; after **Paid** the extra copy prints. A voucher with "Free prints per code" 2 used here lets the guest print 2 more.
10. (Optional) **Put the amount in the QR** on; scan with GoPay/OVO/DANA/ShopeePay/a bank app.
    - Expected: the amount is pre-filled. Note which apps reject it.
11. Payment = Free. Take photos.
    - Expected: no payment screen; Records → Payments shows a "free" record.

## M7 — Records, About, data, assets, recovery (F32, F36, F05, F01)

1. Settings → **Records**.
   - Expected: status chips with counts (print + offline QR), records list; tapping one shows its history (pending → in progress → sent, with times). Payments section shows per day: sessions, QRIS count + Rp total, vouchers, free, total; compare the total with the GoPay Merchant app.
2. **Export CSV**.
   - Expected: share sheet with shares.csv and payments.csv; opening them in a spreadsheet shows correct columns, Rp amounts, times like 2026-12-08T15:04:05+07:00.
3. Event tab → Welcome screen → **Choose image** (a large photo).
   - Expected: thumbnail shown; welcome uses it as backdrop; "Fill the screen" off → whole image fits.
4. Event tab → **Check event** → **Check now**.
   - Expected: "Everything is ready."
5. About: rename the device; copy the device id; check storage per event.
6. About → **Export event** (include records) → save the `.boothevent` (e.g. to Drive/Files). Then **Import .boothevent** with that file.
   - Expected: "Event already exists" → **Import a copy** → a new event "… (import)" with the same settings, layouts and backdrop.
7. About → **Delete photos** for an event → confirm (PIN).
   - Expected: photos gone from the app; records stay, marked "media deleted".
8. Start a session; during photo 2 force-stop Snapsi from Android settings; reopen.
   - Expected: "Interrupted session (1 of 3 photos taken)" → **Resume** (PIN) continues at photo 2; or **Discard** deletes it.
9. About → **Export diagnostics**.
   - Expected: a zip with info.json and logs.
10. About → **Start after reboot** on; reboot the tablet.
    - Expected: Snapsi opens by itself (may be blocked on newer Android; note the result).
11. About → **Reset app data** → warning lists what will be lost (and how many records weren't exported) → **Next** → PIN.
    - Expected: the app returns to the setup wizard; events, PIN, printer, Wi-Fi and QRIS are gone.

## M8 — Tablet, phone, language, error states

1. Repeat the guest flow (welcome → payment → layout → capture → sharing → print → QR) on the **portrait tablet**.
   - Expected: larger buttons (≥ 64 dp), bigger countdown and QR codes, chooser shows 2–3 layouts per page; Settings content centred with a comfortable width.
2. Settings → Event → Sharing → Share button position **Side** on the tablet.
   - Expected: preview on the left, buttons in a column on the right.
3. About → Language → **Bahasa Indonesia**, walk through welcome, payment, capture, sharing, the guest download page (on the guest phone) and settings.
   - Expected: everything is in Indonesian (except printer/technical names and layout validation details).
4. Turn Bluetooth off while the printer is selected and print.
   - Expected: banner "Bluetooth is off"; turning it on resumes the job.
5. Fill the storage until less than 50 MB is free (or test on a nearly full device), take photos.
   - Expected: "Not enough storage" with the free space shown.
6. Phone in landscape on Settings.
   - Expected: staff screens rotate; guest screens stay portrait.

# Round A

Install `app/build/outputs/apk/debug/app-debug.apk`. Debug builds start with kiosk **Test mode** on; turn it off in Settings → Lock & kiosk to test real screen pinning.

## Round A — A1 Fixes and kiosk exit

1. Settings → Lock & kiosk → turn **Test mode** off. Welcome → staff menu (top-right, PIN) → **Turn on kiosk mode**.
   - Expected (first time only): a staff note says exit is in Settings, recommends "Ask for PIN before unpinning" and has **Open screen pinning settings** (opens Android's page or the closest settings page). Then Android asks to pin; after confirming, the app is pinned and system bars are hidden.
2. While pinned, look at every guest screen (welcome, payment, layouts, capture, review, printing, sharing).
   - Expected: no text or button that hints how to leave.
3. While pinned: staff corner → PIN → Settings → Lock & kiosk → **Exit kiosk mode**.
   - Expected: PIN asked again; pinning stops without Android's unpin gesture; you stay on the staff screen; Home/Recents work again.
4. Same tab → **Lock again**.
   - Expected: pinned again, back on the welcome screen.
5. Turn **Test mode** on → Turn on kiosk mode.
   - Expected: app locks (staff corner dimmed) but Android does not pin.
6. Settings → Lock & kiosk → **Home app** → try to enable without ticking "I understand".
   - Expected: button disabled. Tick it → enable → press Home → Android offers Snapsi as home app. **Disable** turns it off again.
7. Check Settings, editor and guest screens for any odd colours/shapes after the theme refactor.
   - Expected: same plain look as before.

## Round A — A2 Guest flow

1. Open the welcome screen.
   - Expected: live camera behind the title with a pulsing **Tap to start**. With one mode enabled, tapping starts the session; with several, the mode buttons appear and after 30 s idle the attract layer returns.
2. Editor → Welcome → **Idle slideshow** on (60 s). Take two sessions, then leave the welcome screen idle.
   - Expected: after 60 s a crossfading slideshow of recent strips; a tap returns to the welcome screen.
3. Take a 3-photo session.
   - Expected: whole camera frame with the current slot framed and the rest dimmed, "Photo n of 3", big countdown, white flash and shutter sound on each shot. Editor → Capture switches turn flash, sound and the frame overlay off.
4. Compare the framed area with the printed/QR strip.
   - Expected: what was inside the frame is what appears in each slot.
5. Review screen: **Retake** → confirm.
   - Expected: a new capture starts with the same layout; on the second review Retake is gone (default 1 retake per session). Payment is not asked again.
6. Editor → Capture → default filter **Sepia**, guest choice on. Take a session.
   - Expected: the strip is sepia; chips on the review switch it (B&W, High-contrast, Faded film, None) in place. Frame graphics/text keep their colours. The QR download and gallery copy match the chosen filter. The thermal print is still dithered B&W.
7. Review → **Print**.
   - Expected: printing screen with progress %, then "Done" → sharing after ~2 s.
8. Take the paper out (or switch the printer off) and print.
   - Expected: "Paper is out" / "Printer not connected" + **Please call staff**. Staff → PIN → **Retry** or **Cancel job**; guest can tap **Continue to my photos**.
9. Sharing screen.
   - Expected: photo QR + Wi-Fi QR with short steps and "Back to start in N s"; Done returns to welcome.

## Round A — A3 Stage 2 features

1. Editor → Modes → enable **GIF** and **Boomerang**.
   - Expected: welcome shows three mode buttons with icons.
2. Start **GIF**.
   - Expected: no layout chooser; countdown, then 4 photos 1 s apart with flash; processing; review shows the looping GIF; QR page offers the GIF and an MP4. Open both on a guest phone.
3. Start **Boomerang**.
   - Expected: countdown → "Recording…" for 2 s → looping forward/backward clip on review; GIF + MP4 downloadable. Note on which devices the MP4 is missing (encoder fallback).
4. Retake on a GIF/boomerang session.
   - Expected: restarts in the same mode.
5. Settings → **Survey & consent**: disclaimer on with text + signature; survey on with one required multiple-choice question and one free-text question. Take a photo session with a layout that has survey/signature fields.
   - Expected: after the last shot the disclaimer appears (Agree disabled until signed), then the questions one per page (Next disabled on the required one until answered). The strip shows the answers and signature.
6. Repeat and tap **I don't agree** → **Delete my photos**.
   - Expected: back to welcome; the session is gone (not in event media, nothing printed).
7. Survey tab → try deleting the last choice of a multiple-choice question.
   - Expected: warning, choice stays. **Export answers (CSV)** → share sheet with survey.csv (opens correctly in Sheets/Excel, Indonesian characters intact).
8. Staff menu → **Event media**.
   - Expected: everything newest first; chips filter by type; GIF/boomerang tiles show a play icon. Tap → full-screen pager (swipe, animations play, Share, Print on layouts). **Open session** → session review: long-press to select, Select all, Share (several files at once), Delete session (confirm).
9. Settings → **Display**: turn off all but one type, then try to turn off the last one.
   - Expected: warning "At least one type must stay selected". Set "Last 1 h" and check that older sessions disappear from the gallery and slideshows.
10. Display → **Gallery button** on. Welcome → **See the photos**.
    - Expected: sessions grid (newest first); a session opens a pager with its QR; 90 s idle returns to welcome.
11. Editor → **Hands-free start**: volume keys off → press volume.
    - Expected: volume changes, no session. On → volume key starts the first mode (payment still asked when on).
12. Motion trigger on, sensitivity 50 %, mode Boomerang. Swing/tap the device on the welcome screen.
    - Expected: boomerang starts; not again within 5 s; nothing while the staff menu is open. Try low/high sensitivity. On a device without a gyroscope nothing happens (log line "No gyroscope").
13. Staff menu → **Start slideshow mode**.
    - Expected: full-screen loop of filtered media, new sessions appear; long-press top-right corner → PIN → back.
14. Settings → Display.
    - Expected: note that casting to a TV is not available (known gap).

# Round C

Install `app/build/outputs/apk/debug/app-debug.apk` over the Round A build (the database upgrades to v3; old events, records and media must still be there).

Round C changes the guest order. Older steps that say "Welcome → Start" now go: idle screen → tap → choose layout → choose package → payment → camera. Round A steps A2.1, A2.2 are replaced by C1.1–C1.3 (mark them SKIP); A2.9 now ends on "Play again?"; GIF/boomerang (A3) need Editor → Guest flow → **Show GIF and boomerang** on first.

## Round C — C1 New guest flow

1. Settings → **Idle screen** with no video.
   - Expected: the idle (welcome) screen shows only the word "Snapsi" on a plain background.
2. Idle screen tab → **Pick an MP4 video** → choose a portrait MP4.
   - Expected: preview plays muted; the idle screen fills the screen with the looping video, no sound. **Remove video** brings back "Snapsi".
3. Tap anywhere on the idle screen; also try a volume key and (motion trigger on) a swing.
   - Expected: each one opens **Choose layout** (always shown, even with one layout).
4. Settings → Payment → Price packages: keep the defaults (1 strip Rp 15.000 / 2 strips Rp 25.000 / 3 strips Rp 35.000). Payment mode Static QRIS. Choose a layout → Next.
   - Expected: **Choose your package** with three cards showing price and "N prints". Back returns to the layout choice.
5. Pick "2 strips".
   - Expected: payment screen shows the package and Rp 25.000; Cancel goes back to the package choice. Staff confirm with PIN → camera.
6. Editor → Capture → Shot trigger **Tap for each shot** (default).
   - Expected: big "Tap when ready (photo 1 of 3)"; the countdown starts only after a tap, for that photo only; a volume key also counts as a tap. Not tapping for 45 s starts it anyway.
7. Shot trigger **Automatic**.
   - Expected: the classic countdown sequence with no waiting.
8. After the last photo (review off, the default).
   - Expected: processing, then printing starts by itself with 2 copies (the package), then the download QR screen.
9. Download QR screen.
   - Expected: photo QR + Wi-Fi QR and the text about saving the photo or printing more at a print shop; after 30 s (editor → Guest flow) it moves on.
10. **Play again?** screen.
    - Expected: Same again → straight to payment with the same layout and package; Change layout & price → layout choice; Done → idle; no tap for 60 s → idle.
11. Packages: set one package to price 0 → choose it.
    - Expected: no payment step; the payments record shows "free".
12. Remove packages until one is left.
    - Expected: the package step is skipped.
13. Editor → Guest flow → **Review / retake screen** on.
    - Expected: review appears before printing with "Print my N strips"; Retake keeps layout and package.
14. Editor → Guest flow → **Show GIF and boomerang** off (default) / on.
    - Expected: off: no GIF/boomerang switches or cards; on: they come back.
15. Settings → Records → Export CSV.
    - Expected: payments.csv has `package` and `package_prints`.

## Round C — C2 Frame template import

1. Settings → Layouts → **Import frame image** → pick a 576-px-wide JPG strip.
   - Expected: no width warning; 3 photo boxes placed in a column; "JPG: photos are drawn on top".
2. Pick a 1080-px-wide image.
   - Expected: red warning with the original size and "scaled to fit: 576 × N px".
3. Photo count chips 1–4.
   - Expected: boxes reset to that number.
4. Drag a box; drag its round corner; turn **Snap to grid** off and on; type x/y/w/h.
   - Expected: the box moves/resizes smoothly, snaps to 8 px when on, never leaves the frame or gets smaller than 32 px; numbers follow.
5. Pick a PNG with transparent windows.
   - Expected: slots are placed on the windows automatically; **Detect transparent areas** re-runs it; a PNG without transparency says no areas found.
6. **Show thermal preview**.
   - Expected: a dithered black-and-white strip with grey boxes in the slots (PNG: frame over the photos).
7. **Save as layout**, then take a session with it.
   - Expected: it appears in Layouts (selected for the event) and in the guest layout choice; photos fill the slots (under the frame for PNG); prints correctly.
8. Layouts → the new layout → share icon.
   - Expected: share sheet with a `.boothlayout`; importing it on another device works.

# Round D

## Round D — D1 Paper-roll counter

1. Settings → Printer → **Paper roll**.
   - Expected: "about 115 strips left (0.0 of 30 m used)", roll length 30 m, feed 15 mm.
2. Print two strips.
   - Expected: the used metres go up by about 0.5 m and the strips-left number drops by 2.
3. Set the roll length to 4 m.
   - Expected: below 15 strips the text turns red with "Paper is running low"; the staff menu shows the same line; guests see nothing.
4. **New roll** → confirm.
   - Expected: back to 0 m used.

## Round D — D2 Text on the strip

1. Settings → Layouts → **Text on the strip**: couple names "Rina & Dimas", hashtag "RinaDimas", extra text "Thank you!".
   - Expected: preview of the built-in 3-photo strip shows the names, "#RinaDimas" and the text at the bottom.
2. Title on the strip "The Wedding".
   - Expected: replaces the event name at the top of every layout.
3. Date format chips; type `d MMMM yyyy`; type `qq`.
   - Expected: preview date changes; an invalid pattern shows a red hint and is not saved.
4. Take a session.
   - Expected: printed strip and QR download show the same texts as the preview.

## Round D — D3 Sounds

1. Settings → **Sounds** → **Test countdown** (Indonesian).
   - Expected: "Siap? Tiga… dua… satu!" then a shutter click. If the tablet has no Indonesian voice: English is spoken and a red note says so.
2. Take a session with a 5 s countdown, then 3 s.
   - Expected: words match the numbers on screen; with 3 s there is no "Siap?".
3. English; volume slider; **Speak the countdown** off; **Sounds on** off.
   - Expected: each change is heard on the next test/session; off = silent.
4. **Use a recorded file** (about 4 s).
   - Expected: it plays 4 s before each photo instead of text-to-speech; **Use text-to-speech** switches back.
5. Shutter switch off / Test shutter.
   - Expected: no click when off.
6. Idle music: **Pick an MP3**, music volume 40 %.
   - Expected: loops on the idle screen, stops when a guest taps, starts again back on idle, pauses when the app goes to the background.

## Round D — D4 Event report

1. Staff menu → **Event report** (also Settings → Records → End of event).
   - Expected: sessions (completed, cancelled, per mode), revenue in Rp by package and by payment type, refunds apart, strips printed, paper used, vouchers used.
2. Day chips.
   - Expected: each day with activity has a chip; figures change per day; "All days" adds them up.
3. Check against Settings → Records.
   - Expected: revenue = sum of paid payments; pending ones are not counted.
4. **Export CSV** and **Export PDF summary**.
   - Expected: share sheet; the CSV opens in Sheets/Excel; the PDF is one readable A4 page.

## Round D — D5 End-of-event backup

1. Staff menu → **Back up this event**.
   - Expected: summary with number of photos/strips, files and size.
2. **Save to…** → choose a USB drive / Google Drive / Downloads.
   - Expected: progress bar with MB done of total; at the end "Backup saved: snapsi-backup-…zip (size)".
3. Open the zip on a computer.
   - Expected: media/originals, media/composites (and animations), records/*.csv, event.json, README.txt; CSVs open correctly.
4. **Share…**.
   - Expected: share sheet with the zip (Drive, Gmail, Files …).
5. Start a backup and press **Cancel** (or Back).
   - Expected: stops quickly with "Backup cancelled".

---

# V1 — final combined workflow and Snapsi design

V1 changes where some older steps start: staff screens open from the **staff dashboard** (tiles), and the old staff menu on the idle screen is replaced by the **hidden corner** (tap the top-right corner, over the logo, 3 times quickly → staff PIN → quick menu). Older steps that say "Staff menu → Event report / Back up this event" now go dashboard → Laporan / Backup (or "selesai acara"). Install the V1 APK over the previous one; all events and settings stay. Steps marked ★ are priority.

## V1 — V1A Setup wizard

1. ★ Clear the app's data (Android Settings → Apps → Snapsi → Storage → Clear data), open Snapsi.
   - Expected: red splash with the snapsi logo, then the wizard in Indonesian: language → permissions → PIN staf + kode pemulihan → printer → Wi-Fi → QRIS. Every step has Kembali / Lewati / Lanjut.
2. ★ Go through every step: pick Bahasa Indonesia, allow permissions, set a PIN and write down the recovery code, pair the printer and press Tes cetak, set Wi-Fi, import a QRIS image.
   - Expected: each step works as in the Settings tabs; the test print comes out; at the end the staff dashboard opens with "Acara pertama".
3. Clear data again and press Lewati on every step.
   - Expected: the dashboard opens; skipped items can be finished later in the dashboard tiles (Printer, Wi-Fi & Download, Pembayaran, Kiosk & PIN).
4. Switch the language to English in the wizard (or Tentang → language).
   - Expected: all V1 screens switch to English; back to Indonesian works.

## V1 — V1B Staff dashboard and events

1. ★ Open the app on an existing install.
   - Expected: the staff dashboard (white, red accents): event name + date, today's sessions, revenue (Rp), strips printed, paper left, big "mulai booth", readiness card, tiles. Tablet: navigation rail on the left; phone: no rail.
2. ★ Event card → Ganti: switch to another event; "Acara baru" creates one.
   - Expected: name, stats and readiness change to the chosen event; a new event opens in the editor.
3. Tile Acara → an event → Duplikat acara; edit name, date (date picker) and Teks strip kustom.
   - Expected: the copy has the same settings; the date shows on the dashboard; the strip text appears on the next strip.
4. Tap every tile: Acara, Layout & Frame, Paket & Harga, Pembayaran, Printer, Wi-Fi & Download, Kamera, Alur Tamu, Layar Idle & Suara, Survei & Persetujuan, Galeri & Tampilan, Laporan, Backup, Kiosk & PIN, Tentang.
   - Expected: each opens the right screen or settings tab; Back returns to the dashboard. Tablet: settings show a list on the left.
5. ★ Take 2 paid sessions, come back to the dashboard.
   - Expected: sessions today +2, revenue + the paid amounts, strips printed + the package prints, paper left lower (updates within about 15 s).

## V1 — V1C Readiness check

1. ★ Dashboard → readiness card → Cek (or rail → Kesiapan).
   - Expected: seven rows (printer, test print today, paper, Wi-Fi + download test, camera, free storage ≥ 1 GB, battery ≥ 30 % or charging), each green or red with "perbaiki".
2. ★ Turn the printer off → Cek ulang; press perbaiki on the printer row.
   - Expected: printer row red; perbaiki opens the Printer tab. Printer on → green again.
3. On a new day (or after clearing data) press perbaiki on "Tes cetak hari ini".
   - Expected: a test strip prints and the row turns green.
4. Turn Wi-Fi off; unplug the charger below 30 %.
   - Expected: Wi-Fi and battery rows red; perbaiki on Wi-Fi opens Wi-Fi & Download.
5. ★ With a red row press "mulai booth".
   - Expected: a warning lists the red checks with "Tetap mulai" and "Cek dulu"; Tetap mulai starts the booth anyway (warns, never blocks).

## V1 — V1D Guest loop

1. ★ Dashboard → mulai booth (test mode off).
   - Expected: screen pinning starts (kiosk), then the idle screen (red, logo or idle video, "sentuh layar untuk mulai", footer "Every Moment, Everyone.").
2. ★ Tap → choose a layout → lanjut.
   - Expected: "pilih layout kamu", "langkah 1 dari 3", three strips per page with ‹ › when there are more; "paling favorit" on the most used layout (after some sessions).
3. ★ Choose a package → lanjut.
   - Expected: "pilih paket", "langkah 2 dari 3", price cards; "paling laris" on the most bought package once there is a leader.
4. ★ Payment: pay with QRIS, staff press "Sudah bayar (staf)" + PIN; also try a voucher and a free event.
   - Expected: "bayar dulu yuk", "langkah 3 dari 3", QRIS card with the amount; each way continues to the camera.
5. ★ Camera with "Tap for each shot".
   - Expected: red top bar with "batal" and the logo, "foto 1 dari 3" pill, "tap kalau sudah siap" + shutter button, then the number in a red circle; thumbnails fill in at the bottom.
6. Camera with "Automatic".
   - Expected: countdowns follow each other without taps.
7. Turn consent/survey on (Survei & Persetujuan) and review on (Alur Tamu); take a session.
   - Expected: consent/survey and the review screen ("gimana hasilnya?", filters, foto ulang) are red with white buttons and behave as before.
8. ★ Let it print.
   - Expected: "lagi dicetak..." with the printer illustration and a striped progress bar; prints = the package's strips.
9. ★ Download QR.
   - Expected: two QR cards (Wi-Fi + download) or one; "lanjut dalam 30 detik" counts down; selesai or the timer goes on.
10. ★ "mau foto lagi?"
   - Expected: 60-second ring; sama lagi → payment with the same layout + package; ganti layout & paket → layout screen; selesai or no tap for 60 s → idle.
11. Layar Idle & Suara → Mode: video / live camera / slideshow (each in turn).
   - Expected: video plays (logo when no video); live camera shows the camera picture behind the start button; slideshow cycles the event's recent strips. Title, subtitle, touch hint and gallery button options work again.

## V1 — V1E During the event (hidden corner, quick menu)

1. ★ On any guest screen tap the top-right corner 3 times quickly.
   - Expected: PIN pad (big white keys on red); right PIN → staff quick menu; wrong PIN → stays on the guest screen.
2. ★ Start a QRIS payment on the tablet, open the quick menu → confirm the payment.
   - Expected: the guest screen moves on to the camera within about a second.
3. Printer off during printing → quick menu → printer problem → Coba lagi / Batalkan.
   - Expected: retry prints when the printer is back; cancel removes the job.
4. ★ Quick menu → Cetak ulang strip terakhir.
   - Expected: one copy of the last strip prints, free; Records show the job with actor "staff-reprint"; paper counter goes down.
5. ★ Quick menu → Istirahat sebentar.
   - Expected: pause screen with the logo and "istirahat sebentar ya!"; tap → PIN → idle screen.
6. Quick menu → Ganti rol kertas; Buka dasbor; Keluar kiosk.
   - Expected: paper counter reset (audit row); dashboard opens (pinning stays); pinning ends.

## V1 — V1F End of event

1. ★ Dashboard → selesai acara.
   - Expected: steps 1 Laporan, 2 Backup, 3 Keluar kiosk, 4 Hapus foto acara (opsional); each opens the right screen and gets a tick when done.
2. Hapus foto acara → PIN → confirm.
   - Expected: the event's photos are gone from the gallery; the report still shows the payments.
3. ★ Tutup acara.
   - Expected: back on the dashboard with no active event (pick or create one before mulai booth).

## V1 — V1G Gap fixes

1. ★ Backup an event that has its own layout/frame, idle video, music and a voice file; open the zip on a computer.
   - Expected: `layouts/<id>/…` and `eventfiles/…` folders are in the zip (plus everything from D5.3); README lists them.
2. ★ Backup → Save to… → cancel half-way (also try a full USB drive).
   - Expected: "Backup cancelled" / an error, and no partial zip is left in the chosen folder.
3. ★ Set the roll so 0 strips are left (print until the counter reaches 0), start the next print.
   - Expected: the guest screen asks for staff; staff (corner + PIN) see "ganti rol kertas?" with Rol baru dipasang / Cetak saja / Batalkan cetak. Rol baru dipasang resets the counter and prints; Cetak saja prints and does not ask again until the next new roll.
4. Report of an event with many packages / days → Export PDF.
   - Expected: the PDF continues on page 2 (event name at the top, page numbers); nothing is cut off.

## V1 — V1H Design and sizes

1. ★ Look at every guest screen on the phone and on the tablet (portrait).
   - Expected: red background, white rounded cards, Fredoka font, bold lowercase headings, pill buttons, 24 dp margins; nothing cut off or overlapping. Compare with docs/design-check/.
2. Launcher icon and splash.
   - Expected: red adaptive icon with the white camera "i"; themed (monochrome) icon on Android 13+ when themed icons are on; red splash with the logo.
3. Staff screens on the phone and the tablet.
   - Expected: white background, red accents; navigation rail on the tablet; readiness and end-of-event buttons under the text on the phone.
4. Camera preview and idle video.
   - Expected: both fill the whole screen without black bars (centre-cropped).

## Phone polish — P1 Splash, phone sizes and large text

1. ★ Cold-start Snapsi on the Redmi Note 14 5G (Android 12+) and on the tablet.
   - Expected: red splash with the white square "i" camera mark fully visible (not cropped to "naps"); on Android 12+ the full "snapsi." wordmark sits at the bottom. Older Android shows the mark only.
2. ★ Go through every guest screen on the Redmi in portrait (idle → layout → package → payment → camera → printing → QR → play again → pause).
   - Expected: nothing cut off or overlapping, no screen scrolls, the status and gesture bars are hidden (swipe shows them briefly), nothing under the camera cutout, every button easy to hit. Compare with docs/design-check/phone-393x873/.
3. Android Settings → Display → Font size: largest (≈ 1.3) and repeat step 2 (also try one step smaller, ≈ 1.15).
   - Expected: headings shrink to stay on two lines; if a screen is still too tall the whole content scales down a little; buttons stay at least finger size; nothing cut off. Compare with docs/design-check/phone-393x873-font130/.
4. ★ Staff screens on the Redmi at normal and largest text: dashboard, readiness, settings tabs, end of event.
   - Expected: dashboard in one column with the tiles 2 per row; staff screens scroll; nothing hidden under the status bar or gesture bar.
5. ★ Download-QR screen on the Redmi with the booth Wi-Fi set.
   - Expected: the two QR cards are stacked (text left, QR right) and big enough to scan from about 40 cm; on the tablet they sit side by side.
6. Play-again screen and payment screen on the Redmi and the tablet.
   - Expected: the 60 s ring and the QRIS code are sized to the screen (smaller on the phone, large on the tablet), nothing overlaps.

## Phone polish — P2 Layout selection

1. ★ Tablet, an event with 3 or more layouts (Settings → Layouts: tick several, also an imported frame).
   - Expected: every card shows the real layout (frame/background, texts, grey photo slots with a camera icon in the right places and shape); 2–3 large cards per row; the selected card grows a little with a white outline and a check; after some sessions the most chosen one has "paling favorit"; name and "3 foto" under each card; "lanjut" at the bottom.
2. ★ Phone, same event.
   - Expected: one large card in the middle with the neighbours peeking at both edges and dots below; swiping selects the card that stops in the middle; tapping a neighbour selects it and slides it in; "lanjut" always visible.
3. Event with only one layout (tablet and phone).
   - Expected: that layout large and centred, already selected.
4. Change the event's strip text or import a new frame, then open the layout step again.
   - Expected: the preview shows the change (previews are re-rendered when a layout or the texts change).
5. Very first opening after creating an event.
   - Expected: cards may show grey placeholder slots for a moment while the previews render — never empty white cards; normally the previews are ready because they render while the idle screen shows.

## Phone polish — P3 Smoothness

1. ★ Run 10 guests in a row on the tablet (and 3 on the Redmi).
   - Expected: every screen change is the same short fade (about 0.3 s); buttons and cards give a small springy press; the layout carousel follows the finger without stutter; the QR codes are there the moment the QR screen opens.
2. Debug build only: `adb logcat -s SnapsiJank` while doing a guest flow.
   - Expected: "JankStats tracking on", then a summary per screen every 10 s with a low janky %; note any screen with many "jank on …" lines.
3. Countdown screens (QR 30 s, play-again 60 s, payment timer) for their whole time.
   - Expected: the numbers tick every second, the screen stays smooth, touches still reset the timers.

## Release 1.0.0 — R1 Install, signing and release behaviour

1. ★ On a test device first uninstall any debug Snapsi (this erases its data and events!), then install `releases/1.0.0/Snapsi-1.0.0.apk`.
   - Expected: installs without "app not installed"; launcher name "Snapsi"; Settings → About shows version 1.0.0.
2. ★ On the computer: `certutil -hashfile Snapsi-1.0.0.apk SHA256` (or `sha256sum`).
   - Expected: the same value as in `releases/1.0.0/SHA256SUMS.txt`.
3. ★ Settings → Lock & kiosk on the release build.
   - Expected: Test mode is OFF by default; "mulai booth" pins the screen (Android asks to pin the first time).
4. ★ Full guest flow with printing, QR download on a guest phone, QRIS payment with staff confirm, voucher.
   - Expected: everything works exactly as in the debug build (the release build is shrunk by R8; any crash here is a release-only bug — export diagnostics).
5. Backup to USB/Drive, report PDF/CSV export, event export/import, frame import on the release build.
   - Expected: all files are written and open; nothing crashes.
6. ★ Back up the folder `C:\Users\<user>\SnapsiKeys\` to two places (e.g. a USB stick and a password manager or encrypted cloud).
   - Expected: both copies exist. Without this folder no update of Snapsi can ever be installed over 1.0.0.

# Snapsi 1.1.0 — in-app updater and paper/printer settings

★ = must pass before publishing. Use the booth **Tab** for the U1 tests: install the signed `Snapsi-1.1.0.apk` first
(over 1.0.0 with `adb install -r`, data kept). To test an update you need a newer build: bump to 1.1.1 / versionCode 3,
run `tools\make-release.ps1`, and publish it as a normal (not draft, not pre-release) GitHub release — or keep the
repo private until you are ready and expect "Info update tidak ditemukan" (U1.3).

## Release 1.1.0 — U1 In-app updater

1. ★ After installing 1.1.0 over 1.0.0: Settings → About.
   - Expected: "Update aplikasi" section shows "Versi sekarang: 1.1.0 (2)"; events, photos, layouts, records, PIN and printer settings from 1.0.0 are all still there; paper counter still uses 30 m / 15 mm.
2. ★ **1.1.0 → 1.1.1 on the Tab** (1.1.1 published on GitHub, tablet online, booth stopped, kiosk off, battery ≥ 30 % or charging). Open the dashboard.
   - Expected: within a minute the banner "Update 1.1.1 tersedia" appears (automatic check + automatic download on). Tap **Update** → About shows "Update 1.1.1 siap dipasang" and the notes in the app language.
   - Tap **Update sekarang** → PIN → confirm. First time: the "Izinkan Snapsi memasang update" explanation → **Buka pengaturan** → turn on *Allow from this source* → Back → install continues by itself.
   - Expected: Android may show its own "Update?" screen (tap Update); Snapsi closes and comes back (or a notification "Snapsi diperbarui ke 1.1.1" opens it). The dashboard shows "Snapsi sudah diperbarui ke 1.1.1" with the notes once. About shows 1.1.1 (3). Records → audit has `app version 1.1.0 → 1.1.1, updated via in-app updater`. All data is still there.
3. ★ **No internet:** booth Wi-Fi without internet (or airplane mode + Wi-Fi to the booth router). Open the dashboard and restart the app.
   - Expected: nothing is shown, nothing hangs. About → **Cek update** → "Tidak ada koneksi internet…". With the repo still private: "Info update tidak ditemukan di GitHub…".
4. ★ **Wrong signature refused:** build a debug APK with versionCode 3 (`gradlew assembleDebug` after bumping), compute its SHA-256 and size, put it in a test release with a matching `update.json` (e.g. on a fork, or temporarily on the real repo as v1.1.1 and delete it afterwards). Cek update → Update sekarang.
   - Expected: "File update ditandatangani dengan kunci yang berbeda… Update ditolak demi keamanan." Nothing is installed.
   - Also: edit `update.json` so `sha256` is wrong → "Checksum SHA-256 file update tidak cocok. Update ditolak."; wrong `size` → "Ukuran file update tidak cocok."
5. ★ **Blocked during kiosk:** start the booth (screen pinned), open the dashboard from the quick menu, About → **Update sekarang** → PIN.
   - Expected: "Belum bisa update sekarang" listing "Mode kios (sematkan layar) masih aktif…" (and "Booth sedang berjalan" while the booth is locked). Also try with battery < 30 % unplugged and with a print in the queue: each gives its own reason.
6. Turn off **Cek update otomatis**, restart the app and open the dashboard.
   - Expected: no automatic check ("Terakhir dicek" doesn't change). **Cek update** still works.
7. Turn off **Download otomatis kalau ada update** with an update published → Cek update.
   - Expected: "Update x tersedia"; **Update sekarang** → PIN → "Mengunduh… n %" → then the install continues.
8. Cancel Android's "Update?" screen during an install.
   - Expected: "Pemasangan dibatalkan." with **Coba lagi**; the APK is kept and Coba lagi offers the install again without downloading.
9. Guest screens (idle, layout, camera, QR, play again) while an update is available.
   - Expected: no update banner or message anywhere on guest screens.

## Release 1.1.0 — U2 Paper and printer settings

1. ★ **Atur kertas from the dashboard:** tap the "Sisa kertas" card.
   - Expected: dialog "Atur kertas". Type **Sisa strip di rol ini** = 40, **Stok rol cadangan** = 2 → Simpan. The card shows ≈ 40 strips and "Rol cadangan: 2"; Records audit has the paper rows. Printer → Paper roll shows the same.
2. ★ **Strips per roll:** Atur kertas → Ukuran rol **Strip per rol** = 120 → Simpan; then type Sisa strip = 120.
   - Expected: estimate "kira-kira sisa 120 strip (rol berisi 120 strip)"; each printed strip lowers it by 1. Switching back to **Meter** shows the 30 m figure again.
3. ★ **Spare rolls:** Stok rol cadangan = 1, Sisa strip = 10 (below the warning level 15).
   - Expected: dashboard paper card red, "Rol cadangan tinggal 1 dan kertas hampir habis…", readiness screen "Perhatian: Rol cadangan menipis…" (not a red check). Quick menu → Ganti rol / Printer → **Gulungan baru** → spare stock becomes 0 (never below 0).
4. **Warning level:** Batas peringatan kertas = 30 with 25 strips left.
   - Expected: low-paper warning shows; set it to 0 → no warning.
5. ★ **Presets:** Printer → Preset printer: tap **80 mm pelan (printer murah/lama)**.
   - Expected: Advanced sending shows chunk 512, pause 40 ms, band pause 100 ms; paper 80 mm; a test print still prints fully. **80 mm standar** → 1024 / 20 / 50. **58 mm** → paper 58 mm, cutter off. Change any value → chip **Kustom**.
6. ★ **Own preset:** set your printer's working values → **Simpan pengaturan sekarang sebagai preset** → name it (e.g. the printer model).
   - Expected: chip with that name; after restarting the app it is still there; a 6th preset is refused ("Sudah ada 5 preset"); **Hapus preset** removes it.
7. **Kepekatan cetak:** test print at −3, 0 and +3.
   - Expected: −3 visibly lighter, +3 visibly darker. Switch **Kirim pengaturan panas ke printer** on → test print: darker or unchanged depending on the printer (many ignore it); nothing garbled. Note the result per printer model.
8. ★ **Printer link held for the event:** with the printer on, tap **mulai booth**.
   - Expected: the guest screen opens at once (no wait for the printer); the printer connects in the background (diagnostics log "Booth start: printer link open"). Open the dashboard via the corner + PIN, exit kiosk, go back: the link stays connected (the first guest print starts without a connect delay). Printer off before mulai booth → the booth still starts, dashboard and quick menu show "Printer tidak tersambung…"; switch the printer on and print: the job reconnects by itself. **Selesai acara** (or **Putuskan**) closes the link.
9. **Quick buttons:** Printer → **Dorong kertas** feeds about 3 cm; **Potong** cuts (disabled when the cutter is off). Both are disabled during a test print or a guest print.
10. ★ **Print limits:** event with paid extra copies. Set **Maks cetak tambahan per sesi** = 1.
    - Expected: a guest can buy/print 1 extra copy; after that the print button shows the limit and "Batas cetak tambahan untuk sesi ini sudah tercapai." Set 0 → no limit again.
11. ★ **Staff reprint limit:** **Maks cetak ulang staf per sesi** = 2. Quick menu → Cetak ulang strip terakhir three times.
    - Expected: the first two print; the third says "Batas cetak ulang staf untuk sesi ini sudah tercapai (maks 2)." The same limit applies to Media acara → print.

## Release 1.1.0 — U3 Siapkan acara (guided event setup)

1. ★ **New event opens the guide:** Dashboard → Acara baru.
   - Expected: no name dialog; "Siapkan acara" opens with **Mulai baru** / **Salin dari acara sebelumnya**. Same from Events → Acara baru. Duplikat opens the guide on the copy (step 1, values of the original kept).
2. ★ **Start fresh, step 1:** Mulai baru → step "langkah 1 dari 10 · Nama acara · wajib".
   - Expected: the editor is already open with "Snapsi x " filled in, a date picker and Lokasi (optional). With only "Snapsi x" the red text shows and **Pakai ini** is disabled. Type "Snapsi x Ayu & Bima" → Selesai → **Pakai ini** → step 2 opens at once (one tap confirms and goes on). There is no bottom **Lanjut** on a step that is not confirmed yet; Kembali stays.
3. ★ **Template & frame:** step 2 with no layout chosen.
   - Expected: red "Pilih minimal 1 layout untuk tamu."; the Layouts editor is inline. Choose 2 layouts → **Selesai** → the card shows "2 layout dipilih" and large previews with the name under each (2 per row on the tablet, swipe sideways on a phone) → **Pakai ini**. **Impor frame** opens the frame editor (slots + Deteksi area transparan); back returns to the guide.
4. **Optional step:** step 3 Teks di strip → **Lewati**.
   - Expected: step 4 opens; Ringkasan shows step 3 green "dilewati". Go back to a confirmed step (Kembali): the card shows "✓ Sudah dipakai untuk acara ini" + **Ubah**, and the bottom bar only **Lanjut** (no Lewati).
5. ★ **Packages, paid or free:** step 4 → chip **Gratis** → Pakai ini.
   - Expected: step 5 Pembayaran is optional ("Gratis — tanpa langkah pembayaran") and can be skipped. Back to step 4 → **Berbayar (QRIS)** → Pakai ini → step 5 is now **wajib**.
6. ★ **QRIS:** step 5 on a tablet with no QRIS.
   - Expected: red text, Pakai ini disabled, editor open. Import the QRIS → Selesai → "QRIS: <merchant> (<city>)" → **Tes tampilan QR** shows the guest payment screen with the QR; back closes it. Vouchers switch + **Buka lembar voucher** opens Settings → Pembayaran.
7. ★ **Idle image:** step 6 → Ubah → mode **Gambar** → Pilih gambar (a JPG) → **Tampilkan utuh**, then **Penuhi layar**.
   - Expected: preview in the card; on mulai booth the image fills the idle screen (or shows whole with bars) under "sentuh layar untuk mulai". A GIF/WebP file is refused. Export the event and import it on another tablet: the image comes along.
8. **Steps 7–9:** Suara, Survei & persetujuan, Alur tamu show the current values (voice, shutter, music; consent, questions; review, retake, GIF/boomerang, QR and play-again seconds, print limits). Ubah opens the usual editors.
9. ★ **Resume:** leave the guide at step 5 (back arrow to the dashboard).
   - Expected: dashboard card "Setup acara 4/10", red, "Masih wajib: Pembayaran" (paid event without QRIS). **Lanjutkan setup** opens step 5 directly. Kill and reopen the app: same.
10. ★ **Ringkasan:** finish all steps.
    - Expected: list with green ✓ selesai / green dilewati / grey "opsional" (optional step never opened) / red "belum" (required only); tap a row → that step. **Simpan & cek kesiapan** opens Cek kesiapan; the dashboard card turns green ("Semua langkah wajib sudah selesai").
11. ★ **Copy from an earlier event:** an event with sessions, prints, payments and vouchers. New event → **Salin dari acara sebelumnya** → pick it.
    - Expected: layouts, frame, strip text, packages, payment mode, idle (incl. video/image), sound, survey and guest flow copied; the guide starts at step 1 with every step to confirm again. Records of the new event: 0 sessions, 0 payments, 0 vouchers, no photos. The old event is unchanged.
12. ★ **Cek kesiapan groups:** open Cek kesiapan.
    - Expected: group **Acara** (Nama acara, Layout, Paket atau gratis, QRIS, Layar idle · opsional, Survei & persetujuan · opsional) and group **Perangkat** (the 7 device checks). Only required items are ever red: an optional item that was skipped is green "dilewati", one never opened is grey with "atur". **perbaiki** / **atur** opens the matching guide step. The line "n dari 13 cek perlu diperbaiki" at the top, the dashboard readiness card and the mulai booth dialog show the same number and the same items.
13. ★ **Paper rule (D165):** Atur kertas → Stok rol cadangan = 0, Sisa strip = 40.
    - Expected: Sisa kertas stays green (spare rolls never turn it red). Sisa strip = 15 (the warning level) → red "Sisa 15 strip — di bawah batas peringatan (15)" on Cek kesiapan and the dashboard card, plus the soft line "Kertas hampir habis dan tidak ada rol cadangan."; perbaiki opens Atur kertas. Spare 1 → the soft line "Rol cadangan menipis (sisa 1)…". Strips 16 → green, no soft line. Strips 0 → red, perbaiki opens the roll-empty dialog.
14. ★ **mulai booth with a required item missing:** paid event without QRIS → mulai booth.
    - Expected: dialog "Belum lengkap" listing QRIS. **Lengkapi** (default) opens step 5. Again → **Tetap mulai** → "Yakin tetap mulai?" → **Batal** stays; **Ya, tetap mulai** starts the booth.
15. **Optional items never block:** required items green, idle/survey not done → mulai booth starts without a dialog.
16. **Events from before 1.1.0:** after updating from 1.0/1.1.0, an existing event with a name and layouts shows "Setup acara 10/10" (green) and no red Acara rows except a missing QRIS on a paid event.
