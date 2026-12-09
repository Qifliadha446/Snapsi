# Snapsi — device test results

| Tester | Date | APK (build date) | Phone | Tablet | Printer model(s) | Guest phones |
|---|---|---|---|---|---|---|
|  |  |  |  |  |  |  |

## How to fill this in

- Work through the **Priority** section first, then the rest in order. IDs match `docs/TEST-CHECKLIST.md` (section + step number, e.g. `M4.3` = section M4, step 3); the checklist has the full instructions.
- **Result:** write `OK` (it happened as expected), `FAIL` (anything different) or `SKIP` (not tested, say why in Notes).
- **Notes:** for every FAIL say what you saw instead, on which device, and how often it happens (always / sometimes / once). Add the file name of any photo, screenshot or video (e.g. `M4-3_print.jpg`) and keep those files in one folder.
- After a FAIL, export diagnostics (Settings → About → Export diagnostics) and put the zip name in Notes. If the app crashed, also fill in **Crashes / logcat** at the bottom.
- Each test is listed once: the rows in **Priority** are not repeated in their own sections.
- Rows marked ⚠ come from the Stage 1 checklist and were changed by Round A; test the behaviour described after the ⚠.

## Priority

### Thermal printing — pair, test print, full strip

| ID | What to test | Expected result | Result (OK / FAIL / SKIP) | Notes / photo file name |
|---|---|---|---|---|
| M4.1 | Turn the printer on. Android Settings → Bluetooth → pair it (PIN often 0000 or 1234). | — |  |  |
| M4.2 | Snapsi Settings → **Printer**. | if asked, allow "Nearby devices". Paired devices listed, printers first. Select your printer. |  |  |
| M4.3 | **Test print**. | within a few seconds the printer prints "Snapsi test print", event name, a ruler reaching **both edges** (576 dots), 16 grey steps + a smooth gradient, date/time, app version, "Width 576 dots", then feeds and cuts (partial cut, or nothing if no cutter). The status shows "Connected". |  |  |
| M4.5 | Event tab → Printing: printing on, max copies per guest 2. Take photos → on the sharing screen tap **Print** → choose 2. ⚠ Round A: Print is on the review screen, followed by the printing screen. | button "Waiting for printer…" → "Printing…" with a progress bar → strip prints twice (each cut); button then shows "Printed ✓" and, with the allowance used, stays "Printed ✓". The 21 s timeout bar pauses while printing. |  |  |

### QR download on a second phone

| ID | What to test | Expected result | Result (OK / FAIL / SKIP) | Notes / photo file name |
|---|---|---|---|---|
| M5.1 | Settings → **Sharing & Wi-Fi**: tap "Use the current Wi-Fi name" (allow location), choose WPA, enter the password, **Save**. | "Saved" and a Wi-Fi QR preview. |  |  |
| M5.2 | Download server → **Test QR**. Scan it with the second phone on the same Wi-Fi. | a page "Snapsi photo booth" with a purple sample image "Offline download works!". |  |  |
| M5.4 | On the second phone: scan QR 1 (joins the Wi-Fi), then QR 2. | page with the event name, swipeable photos (composite first, then each shot), "1 of 4", thumbnail strip, **Download this photo** and **Download all**. Downloads save to the phone (iPhone: long-press → Save to Photos also works). |  |  |
| M5.6 | Scan the QR printed on the thermal strip (M4). | opens the same page. |  |  |

### Full guest session — start → payment → countdown → review → print → share

| ID | What to test | Expected result | Result (OK / FAIL / SKIP) | Notes / photo file name |
|---|---|---|---|---|
| M6.2 | Payment for this event: **QRIS (staff confirms)**, price 25000, payment time limit 120 s. | welcome button shows **Rp 25.000**. |  |  |
| M6.3 | Tap **Take photos**. | payment screen with "Rp 25.000", your QRIS, merchant name, instructions, a countdown, **Cancel**, **Paid (staff)**. |  |  |
| M6.4 | Pay Rp 25.000 with a real wallet app (or skip paying for the test) → **Paid (staff)** → PIN → optionally enter the last 4 of the reference → **Confirm paid**. | continues to layout/capture. |  |  |
| A2.1 | Open the welcome screen. | live camera behind the title with a pulsing **Tap to start**. With one mode enabled, tapping starts the session; with several, the mode buttons appear and after 30 s idle the attract layer returns. |  |  |
| A2.3 | Take a 3-photo session. | whole camera frame with the current slot framed and the rest dimmed, "Photo n of 3", big countdown, white flash and shutter sound on each shot. Editor → Capture switches turn flash, sound and the frame overlay off. |  |  |
| A2.5 | Review screen: **Retake** → confirm. | a new capture starts with the same layout; on the second review Retake is gone (default 1 retake per session). Payment is not asked again. |  |  |
| A2.7 | Review → **Print**. | printing screen with progress %, then "Done" → sharing after ~2 s. |  |  |
| A2.9 | Sharing screen. | photo QR + Wi-Fi QR with short steps and "Back to start in N s"; Done returns to welcome. |  |  |

### GIF / boomerang download

| ID | What to test | Expected result | Result (OK / FAIL / SKIP) | Notes / photo file name |
|---|---|---|---|---|
| A3.1 | Editor → Modes → enable **GIF** and **Boomerang**. | welcome shows three mode buttons with icons. |  |  |
| A3.2 | Start **GIF**. | no layout chooser; countdown, then 4 photos 1 s apart with flash; processing; review shows the looping GIF; QR page offers the GIF and an MP4. Open both on a guest phone. |  |  |
| A3.3 | Start **Boomerang**. | countdown → "Recording…" for 2 s → looping forward/backward clip on review; GIF + MP4 downloadable. Note on which devices the MP4 is missing (encoder fallback). |  |  |

### Kiosk lock and exit via Settings

| ID | What to test | Expected result | Result (OK / FAIL / SKIP) | Notes / photo file name |
|---|---|---|---|---|
| A1.1 | Settings → Lock & kiosk → turn **Test mode** off. Welcome → staff menu (top-right, PIN) → **Turn on kiosk mode**. | (first time only) a staff note says exit is in Settings, recommends "Ask for PIN before unpinning" and has **Open screen pinning settings** (opens Android's page or the closest settings page). Then Android asks to pin; after confirming, the app is pinned and system bars are hidden. |  |  |
| A1.3 | While pinned: staff corner → PIN → Settings → Lock & kiosk → **Exit kiosk mode**. | PIN asked again; pinning stops without Android's unpin gesture; you stay on the staff screen; Home/Recents work again. |  |  |
| A1.4 | Same tab → **Lock again**. | pinned again, back on the welcome screen. |  |  |

## Stage 1

### 0. Install

| ID | What to test | Expected result | Result (OK / FAIL / SKIP) | Notes / photo file name |
|---|---|---|---|---|
| 0.1 | Enable *Developer options → USB debugging* on the phone, connect it, and run `adb install -r "C:\Users\<user>\Documents\REA PROJECT\Snapsi\app\build\outputs\apk\debug\app-debug.apk"` (or copy the APK to the phone and open it; allow "install unknown apps"). | "Snapsi" appears in the app drawer with a purple camera icon. |  |  |
| 0.2 | Have ready: a second phone (Android or iPhone) for QR downloads; a Wi-Fi network both phones can join; a photo/screenshot of your GoPay Merchant QRIS sticker; optionally a `.boothlayout` file. | — |  |  |

### M7/M1 — First start, setup wizard, routing (F01, F28)

| ID | What to test | Expected result | Result (OK / FAIL / SKIP) | Notes / photo file name |
|---|---|---|---|---|
| M7/M1.1 | Open Snapsi for the first time. | short splash, then **"Set up your booth"** (wizard) with a progress bar. |  |  |
| M7/M1.2 | Language step: tap **Bahasa Indonesia**. | the screen switches to Indonesian at once. Switch back to English if you prefer and tap **Next**. |  |  |
| M7/M1.3 | Permissions step: tap **Allow all** and accept every prompt. | each row shows a green tick (Camera, Nearby devices, Location, Notifications). |  |  |
| M7/M1.4 | Event step: type "Test Wedding" → **Next**. | — |  |  |
| M7/M1.5 | PIN step: tap **Set PIN**, enter `1234`, **Next**, enter `1234` again, **Next**. | a dialog shows an 8-character recovery code `XXXX-XXXX`. **Write it down.** Tap **I wrote it down**. **Next** becomes enabled. |  |  |
| M7/M1.6 | Printer step: tap **Skip for now**. | the welcome screen of "Test Wedding" with one big **Take photos** button. |  |  |
| M7/M1.7 | Close the app (swipe away) and open it again. | goes straight to the welcome screen (no wizard). |  |  |

### M1 — Events, PIN lock, settings hub (F03, F06, F28, F29)

| ID | What to test | Expected result | Result (OK / FAIL / SKIP) | Notes / photo file name |
|---|---|---|---|---|
| M1.1 | Welcome screen → tap the menu icon (top right) → **Settings**. ⚠ Round A: tabs now also include Survey & consent and Display; "Lock PIN" is now "Lock & kiosk". | settings with tabs Event, Camera, Layouts, Printer, Sharing & Wi-Fi, Payment, Records, Lock PIN, About. |  |  |
| M1.2 | Event tab: change the title to "Selamat datang", subtitle "Ayo foto!", pick a start-button colour and a dark background colour. Tap ▶ (Start event). | welcome shows the new title, subtitle and colours; text is readable on the dark background. |  |  |
| M1.3 | Menu → **Lock booth**. ⚠ Round A: the menu item is now "Turn on kiosk mode" (see A1.1). | Android asks to pin the screen; accept. The system bars hide; the top-right icon becomes a faint lock. |  |  |
| M1.4 | Tap the lock icon → enter a wrong PIN `0000` four times. | "Wrong PIN" each time; from the 4th try a warning that the pad will be blocked. |  |  |
| M1.5 | Enter a wrong PIN a 5th time. | "Too many wrong tries. Try again in 30 s" with a countdown; the keypad is disabled until it ends. |  |  |
| M1.6 | After the block, enter `1234`. ⚠ Round A: the menu item is now "Exit kiosk mode" and there is no "Leave pinning" question (see A1.3). | the staff menu opens. Choose **Unlock booth** → you're asked whether to leave screen pinning → **Leave pinning**. |  |  |
| M1.7 | Restart the app while locked (lock again first, then force-stop from recents). | it reopens locked (lock persists). |  |  |
| M1.8 | Lock icon → **Forgot PIN?** → enter the recovery code from the wizard. | you're asked to set a new PIN, then you get a **new** recovery code. |  |  |
| M1.9 | Menu → **New event** → "Second event" → editor opens. Back. Menu → switch to "Second event", then back to "Test Wedding". | the welcome title follows the active event. |  |  |
| M1.10 | Settings → About → **Events** → on "Second event" tap ⧉ (duplicate), then 🗑 (delete) on the copy with "Also delete its photos and records" ticked. | list sorted by last update, newest first; the copy disappears. |  |  |
| M1.11 | Press a **volume key** on the welcome screen. ⚠ Round A: needs Editor → Hands-free start → volume keys on (default on). | a session starts as if **Take photos** was tapped. |  |  |

### M2 — Camera capture (F10)

| ID | What to test | Expected result | Result (OK / FAIL / SKIP) | Notes / photo file name |
|---|---|---|---|---|
| M2.1 | Settings → **Camera** tab. | lenses listed (front camera, back camera, and on the Redmi each back lens with mm). Front is selected by default. |  |  |
| M2.2 | Welcome → **Take photos**. | (with the default layout and one layout ticked, the chooser is skipped) full-screen mirrored front preview; "Photo 1 of 3", big countdown 5…1 with a ring filling smoothly; three empty thumbnail boxes at the bottom. |  |  |
| M2.3 | Let it run. ⚠ Round A: after processing comes the review screen, then sharing. | a white flash, then the photo shown for ~2 s (not mirrored: text on a shirt reads correctly), thumbnail filled; countdown 5 s for photo 2 and 3; then "Creating your photo…"; then the sharing screen. |  |  |
| M2.4 | Settings → Event → Capture timing: first 3 s, between 2 s, show 0 s. Take photos again. | 3 s then 2 s countdowns; each photo shown ~1 s (0 means 1 s). |  |  |
| M2.5 | During the countdown of photo 2, press Home, wait 5 s, return. | "Session paused — 1 of 3 photos taken" with **Continue / Start again / Cancel**. Continue → resumes at photo 2. Repeat and choose Start again → starts at photo 1. |  |  |
| M2.6 | During a countdown tap ✕ (top left) → **Stop**. | back to welcome; nothing saved. |  |  |
| M2.7 | Android settings → Apps → Snapsi → Permissions → deny Camera. Take photos. | "Camera access needed" → Allow camera prompt. Deny twice ("don't ask again"), then start again → message offers **Open app settings**. |  |  |
| M2.8 | Open the phone Gallery app. | album **Pictures/Snapsi/Test Wedding** with the composites and single shots. |  |  |
| M2.9 | (Optional) Rotate the phone during capture. | guest screens stay portrait. |  |  |

### M3 — Layouts and compositing (F09)

| ID | What to test | Expected result | Result (OK / FAIL / SKIP) | Notes / photo file name |
|---|---|---|---|---|
| M3.1 | Settings → **Layouts**. | three built-ins with thumbnails (Thermal strip 3 shots ✔ ticked, Thermal 1 photo, Thermal grid 4 shots). |  |  |
| M3.2 | Tick all three. Take photos. | chooser "Choose your layout" with paged previews (1 per page on the phone, 2–3 on the tablet), a badge on the selected one; **Next** starts capture with the matching shot count (1, 3 or 4). |  |  |
| M3.3 | Look at the result on the sharing screen. ⚠ Round A: the result is shown first on the review screen. | photos fill their slots without stretching or white bars (centre-cropped); event name at the top; date/time as dd/MM/yyyy HH:mm; a QR code below the photos (only when the phone is on Wi-Fi). |  |  |
| M3.4 | Import a `.boothlayout` (Layouts → Import) from Downloads/USB. | "Layout imported" (with any warnings); it appears ticked. A broken file (e.g. rename a .jpg to .boothlayout) → "Import failed" with a reason. |  |  |
| M3.5 | Untick all layouts and take photos. | the built-in thermal strip is used. |  |  |
| M3.6 | Use ▲▼ to reorder; delete an imported layout with 🗑. | chooser order follows; built-ins have no delete button. |  |  |

### M4 — Bluetooth thermal printing (F41, F20, F13 print button)

In Priority: M4.1, M4.2, M4.3, M4.5.

| ID | What to test | Expected result | Result (OK / FAIL / SKIP) | Notes / photo file name |
|---|---|---|---|---|
| M4.4 | Move the **Brightness**, **Contrast**, **Gamma** sliders and switch **Atkinson**. | the preview below updates; test print again and compare (Atkinson looks lighter). |  |  |
| M4.6 | Turn the printer **off**, take photos, tap Print. | button stays "Waiting for printer…" while the app retries (after 1, 2, 4, 8 s, then every 15 s); a red banner reads "Printer not connected — is it on and in range?". Turn the printer on within ~1.5 minutes → it prints by itself and the banner clears. If it stays off for 10 attempts, the button changes to "Please ask staff" (Retry with PIN). |  |  |
| M4.7 | Remove the paper roll, print. | (if your model reports paper status) banner "Printer out of paper"; the job waits. Put paper back → it prints within ~5 s. (Models without status support just print nothing; note which.) |  |  |
| M4.8 | Turn the printer off **while** a strip is printing. | "Please ask staff". Tapping it asks for the PIN, then shows the problem with **Retry / Cancel print**. Retry after turning it on → prints. |  |  |
| M4.9 | Event tab → Printing: "Print automatically after the session" on. Take photos. | printing starts without tapping Print. |  |  |
| M4.10 | Event tab: "Limit prints for this event" on, maximum 1. Take photos twice. | the second session shows "Print limit reached". |  |  |
| M4.11 | Settings → Printer → Print queue / Records. | waiting or failed prints listed with Retry/Cancel. |  |  |
| M4.12 | Test with a second 80 mm printer model if you have one. If prints stop half way or come out garbled: Advanced → chunk size 512, chunk pause 40 ms, and note the values per model. | — |  |  |

### M5 — Sharing hub, offline QR, Wi-Fi QR (F13, F18)

In Priority: M5.1, M5.2, M5.4, M5.6.

| ID | What to test | Expected result | Result (OK / FAIL / SKIP) | Notes / photo file name |
|---|---|---|---|---|
| M5.3 | Take photos → sharing screen → **Download to your phone**. ⚠ Round A: the QR panel is shown directly (no "Download to your phone" button). | two QR codes: "1. Join the booth Wi-Fi" (plus Wi-Fi name and password as text) and "2. Open your photos". |  |  |
| M5.5 | Do the same with an **iPhone** and an **Android** phone. | — |  |  |
| M5.7 | Leave the sharing screen untouched. | the progress bar runs out after 21 s (about 63 s while the QR panel is open) and the welcome screen returns. Touching the screen restarts the bar. |  |  |
| M5.8 | **Retake** → confirm. ⚠ Round A: Retake is on the review screen (default 1 retake per session). | photos deleted, capture restarts with the same layout (no new payment). |  |  |
| M5.9 | **Delete** → confirm. | back to welcome; the QR link for that session now shows "Not found". |  |  |
| M5.10 | Turn Wi-Fi off on the booth, open the QR panel. | message that the booth isn't on Wi-Fi (no broken QR). |  |  |
| M5.11 | Settings → Event → Sharing: "Download link valid for" 1 h. (Optional: after an hour) the link shows "This link has expired". | — |  |  |

### M6 — Guest payment Mode A and vouchers (F42)

In Priority: M6.2, M6.3, M6.4.

| ID | What to test | Expected result | Result (OK / FAIL / SKIP) | Notes / photo file name |
|---|---|---|---|---|
| M6.1 | Settings → **Payment** → Merchant QRIS → **Import from image** → pick your GoPay Merchant QRIS photo/screenshot. | "Use this QRIS?" with your merchant name and city → **Save** → PIN → the QR shows under "Merchant: …". A non-QRIS QR (e.g. a website QR) → error "Not a QRIS…". |  |  |
| M6.5 | Set quick-confirm window to 60 s. Run two sessions in a row. | the second **Paid** doesn't ask for the PIN. |  |  |
| M6.6 | Start a payment and tap **Cancel**; start another and wait for the time limit; start another and press the Android back button. | each returns to welcome; Records shows them as cancelled / expired / cancelled. |  |  |
| M6.7 | Turn on **Accept vouchers**. Generate 5 codes, 1 use each. Tap **QR sheet (PDF)** and **Export CSV**. | share sheet opens with a PDF of QR codes + codes, and a CSV (opens in Sheets/Excel). |  |  |
| M6.8 | Start a session → **I have a voucher** → type a code (with or without the dash, lowercase is fine). | continues without payment. The same code again → "This code has already been used". Three wrong codes → "Too many tries. Wait … s". |  |  |
| M6.9 | Set price per extra print Rp 10.000, max copies per guest 1. After printing once tap **Print another — Rp 10.000**. | payment screen for Rp 10.000; after **Paid** the extra copy prints. A voucher with "Free prints per code" 2 used here lets the guest print 2 more. |  |  |
| M6.10 | (Optional) **Put the amount in the QR** on; scan with GoPay/OVO/DANA/ShopeePay/a bank app. | the amount is pre-filled. Note which apps reject it. |  |  |
| M6.11 | Payment = Free. Take photos. | no payment screen; Records → Payments shows a "free" record. |  |  |

### M7 — Records, About, data, assets, recovery (F32, F36, F05, F01)

| ID | What to test | Expected result | Result (OK / FAIL / SKIP) | Notes / photo file name |
|---|---|---|---|---|
| M7.1 | Settings → **Records**. | status chips with counts (print + offline QR), records list; tapping one shows its history (pending → in progress → sent, with times). Payments section shows per day: sessions, QRIS count + Rp total, vouchers, free, total; compare the total with the GoPay Merchant app. |  |  |
| M7.2 | **Export CSV**. | share sheet with shares.csv and payments.csv; opening them in a spreadsheet shows correct columns, Rp amounts, times like 2026-12-08T15:04:05+07:00. |  |  |
| M7.3 | Event tab → Welcome screen → **Choose image** (a large photo). | thumbnail shown; welcome uses it as backdrop; "Fill the screen" off → whole image fits. |  |  |
| M7.4 | Event tab → **Check event** → **Check now**. | "Everything is ready." |  |  |
| M7.5 | About: rename the device; copy the device id; check storage per event. | — |  |  |
| M7.6 | About → **Export event** (include records) → save the `.boothevent` (e.g. to Drive/Files). Then **Import .boothevent** with that file. | "Event already exists" → **Import a copy** → a new event "… (import)" with the same settings, layouts and backdrop. |  |  |
| M7.7 | About → **Delete photos** for an event → confirm (PIN). | photos gone from the app; records stay, marked "media deleted". |  |  |
| M7.8 | Start a session; during photo 2 force-stop Snapsi from Android settings; reopen. | "Interrupted session (1 of 3 photos taken)" → **Resume** (PIN) continues at photo 2; or **Discard** deletes it. |  |  |
| M7.9 | About → **Export diagnostics**. | a zip with info.json and logs. |  |  |
| M7.10 | About → **Start after reboot** on; reboot the tablet. | Snapsi opens by itself (may be blocked on newer Android; note the result). |  |  |
| M7.11 | About → **Reset app data** → warning lists what will be lost (and how many records weren't exported) → **Next** → PIN. | the app returns to the setup wizard; events, PIN, printer, Wi-Fi and QRIS are gone. |  |  |

### M8 — Tablet, phone, language, error states

| ID | What to test | Expected result | Result (OK / FAIL / SKIP) | Notes / photo file name |
|---|---|---|---|---|
| M8.1 | Repeat the guest flow (welcome → payment → layout → capture → sharing → print → QR) on the **portrait tablet**. | larger buttons (≥ 64 dp), bigger countdown and QR codes, chooser shows 2–3 layouts per page; Settings content centred with a comfortable width. |  |  |
| M8.2 | Settings → Event → Sharing → Share button position **Side** on the tablet. | preview on the left, buttons in a column on the right. |  |  |
| M8.3 | About → Language → **Bahasa Indonesia**, walk through welcome, payment, capture, sharing, the guest download page (on the guest phone) and settings. | everything is in Indonesian (except printer/technical names and layout validation details). |  |  |
| M8.4 | Turn Bluetooth off while the printer is selected and print. | banner "Bluetooth is off"; turning it on resumes the job. |  |  |
| M8.5 | Fill the storage until less than 50 MB is free (or test on a nearly full device), take photos. | "Not enough storage" with the free space shown. |  |  |
| M8.6 | Phone in landscape on Settings. | staff screens rotate; guest screens stay portrait. |  |  |

## Round A

### Round A — A1 Fixes and kiosk exit

In Priority: A1.1, A1.3, A1.4.

| ID | What to test | Expected result | Result (OK / FAIL / SKIP) | Notes / photo file name |
|---|---|---|---|---|
| A1.2 | While pinned, look at every guest screen (welcome, payment, layouts, capture, review, printing, sharing). | no text or button that hints how to leave. |  |  |
| A1.5 | Turn **Test mode** on → Turn on kiosk mode. | app locks (staff corner dimmed) but Android does not pin. |  |  |
| A1.6 | Settings → Lock & kiosk → **Home app** → try to enable without ticking "I understand". | button disabled. Tick it → enable → press Home → Android offers Snapsi as home app. **Disable** turns it off again. |  |  |
| A1.7 | Check Settings, editor and guest screens for any odd colours/shapes after the theme refactor. | same plain look as before. |  |  |

### Round A — A2 Guest flow

In Priority: A2.1, A2.3, A2.5, A2.7, A2.9.

| ID | What to test | Expected result | Result (OK / FAIL / SKIP) | Notes / photo file name |
|---|---|---|---|---|
| A2.2 | Editor → Welcome → **Idle slideshow** on (60 s). Take two sessions, then leave the welcome screen idle. | after 60 s a crossfading slideshow of recent strips; a tap returns to the welcome screen. |  |  |
| A2.4 | Compare the framed area with the printed/QR strip. | what was inside the frame is what appears in each slot. |  |  |
| A2.6 | Editor → Capture → default filter **Sepia**, guest choice on. Take a session. | the strip is sepia; chips on the review switch it (B&W, High-contrast, Faded film, None) in place. Frame graphics/text keep their colours. The QR download and gallery copy match the chosen filter. The thermal print is still dithered B&W. |  |  |
| A2.8 | Take the paper out (or switch the printer off) and print. | "Paper is out" / "Printer not connected" + **Please call staff**. Staff → PIN → **Retry** or **Cancel job**; guest can tap **Continue to my photos**. |  |  |

### Round A — A3 Stage 2 features

In Priority: A3.1, A3.2, A3.3.

| ID | What to test | Expected result | Result (OK / FAIL / SKIP) | Notes / photo file name |
|---|---|---|---|---|
| A3.4 | Retake on a GIF/boomerang session. | restarts in the same mode. |  |  |
| A3.5 | Settings → **Survey & consent**: disclaimer on with text + signature; survey on with one required multiple-choice question and one free-text question. Take a photo session with a layout that has survey/signature fields. | after the last shot the disclaimer appears (Agree disabled until signed), then the questions one per page (Next disabled on the required one until answered). The strip shows the answers and signature. |  |  |
| A3.6 | Repeat and tap **I don't agree** → **Delete my photos**. | back to welcome; the session is gone (not in event media, nothing printed). |  |  |
| A3.7 | Survey tab → try deleting the last choice of a multiple-choice question. | warning, choice stays. **Export answers (CSV)** → share sheet with survey.csv (opens correctly in Sheets/Excel, Indonesian characters intact). |  |  |
| A3.8 | Staff menu → **Event media**. | everything newest first; chips filter by type; GIF/boomerang tiles show a play icon. Tap → full-screen pager (swipe, animations play, Share, Print on layouts). **Open session** → session review: long-press to select, Select all, Share (several files at once), Delete session (confirm). |  |  |
| A3.9 | Settings → **Display**: turn off all but one type, then try to turn off the last one. | warning "At least one type must stay selected". Set "Last 1 h" and check that older sessions disappear from the gallery and slideshows. |  |  |
| A3.10 | Display → **Gallery button** on. Welcome → **See the photos**. | sessions grid (newest first); a session opens a pager with its QR; 90 s idle returns to welcome. |  |  |
| A3.11 | Editor → **Hands-free start**: volume keys off → press volume. | volume changes, no session. On → volume key starts the first mode (payment still asked when on). |  |  |
| A3.12 | Motion trigger on, sensitivity 50 %, mode Boomerang. Swing/tap the device on the welcome screen. | boomerang starts; not again within 5 s; nothing while the staff menu is open. Try low/high sensitivity. On a device without a gyroscope nothing happens (log line "No gyroscope"). |  |  |
| A3.13 | Staff menu → **Start slideshow mode**. | full-screen loop of filtered media, new sessions appear; long-press top-right corner → PIN → back. |  |  |
| A3.14 | Settings → Display. | note that casting to a TV is not available (known gap). |  |  |

## Crashes / logcat

Fill in one row per crash, freeze or "Snapsi isn't responding".

How to capture the log (phone connected with USB debugging on), right after the crash:

```
adb logcat -d -b crash > crash_<ID>.txt
adb logcat -d > logcat_<ID>.txt
```

Without a computer: reopen Snapsi → Settings → About → Export diagnostics and save the zip.

| # | Date / time | Test ID | Device | What you were doing | What happened | Log / diagnostics file |
|---|---|---|---|---|---|---|
| 1 |  |  |  |  |  |  |
| 2 |  |  |  |  |  |  |
| 3 |  |  |  |  |  |  |
| 4 |  |  |  |  |  |  |
| 5 |  |  |  |  |  |  |
