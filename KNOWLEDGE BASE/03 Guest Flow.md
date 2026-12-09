# Guest Flow

This file walks through every screen a guest can see, in order: what is on it, what the guest can tap, how long it waits, and what happens when something goes wrong.

The order is fixed in code (`ui/flow/GuestFlow.kt`, rules in `core/flow/GuestFlowRules.kt`, decision D105). Which optional steps appear is set **per event**.

## Overview

| # | Screen | Shown when | Waits for | Then |
|---|---|---|---|---|
| 1 | Idle | Always | A tap (or volume key / motion) | Layout |
| 2 | Choose layout ("langkah 1 dari 3") | Always | 60 s without touch → idle | Package, payment or camera |
| 3 | Choose package ("langkah 2 dari 3") | 2–3 packages and photo mode | 60 s without touch → idle | Payment or camera |
| 4 | Payment ("langkah 3 dari 3") | Payment = QRIS **and** price > 0 | Payment time limit (default 300 s) → idle | Camera |
| 5 | Camera | Always | Tap per shot (45 s max) or automatic | Consent/survey or processing |
| 6 | Consent / survey | Switched on in Survei & Persetujuan | 2 min without touch | Processing |
| 7 | Processing | Always | — | Review, printing or QR |
| 8 | Review / filter / retake | "Layar tinjau / ulang foto" on (off by default) | 2 × sharing timeout (42 s) | Printing or QR (or idle, see below) |
| 9 | Printing | A print was queued | Done → 2.5 s; problem → 4 × sharing timeout (84 s) | Download QR |
| 10 | Download QR | Always | QR screen time (default 30 s) | Play again |
| 11 | "Mau foto lagi?" | Always | Play-again time (default 60 s) → idle | Payment, layout or idle |

All guest screens are locked to portrait, keep the screen on and hide Android's system bars. Every countdown in the guest flow restarts when the guest touches the screen (the payment time limit is the exception: it does not reset on touch).

The **hidden staff corner** (top-right, 72 dp) sits over every guest screen. Three quick taps there open the staff PIN pad; guests see nothing. See [04 Staff Guide](04%20Staff%20Guide.md#hidden-corner-and-quick-menu).

---

## 1. Idle screen

![Idle screen](images/phone-g01-idle.png) ![Idle screen with live camera](images/phone-g01b-idle-live-camera.png)

*Screenshots with sample data.*

**What the guest sees** depends on the event's idle mode (Layar Idle & Suara → Layar idle):

| Mode | Shows | When there is nothing to show |
|---|---|---|
| Video (default) | The event's MP4, muted, looping, filling the screen | The snapsi logo on red |
| Latar kamera langsung (live camera) | The live camera picture | — |
| Slideshow strip terbaru (slideshow) | The latest photos (up to 40), each for the set seconds (default 60 s) | The backdrop image if set, else the logo on red |

On top: the snapsi logo, the optional title and subtitle, the pill **"sentuh layar untuk mulai"** (touch the screen to start) if switched on, and the optional **"Lihat foto"** (See the photos) gallery button. At the bottom: "snapsi • Every Moment, Everyone." Idle music plays if the event has an MP3 and music is on.

**What the guest can do**
- Tap **anywhere** → layout choice.
- Press a volume key or a Bluetooth remote shutter → layout choice (if "Tombol volume memulai sesi" is on; it is on by default).
- Move the tablet → layout choice (only if the motion trigger is switched on; off by default; needs a gyroscope).
- Tap "Lihat foto" → guest gallery (if shown).

**Errors**
- If the event has no layouts/capture modes, the layout screen shows "Belum ada mode pemotretan yang aktif untuk acara ini…" (No capture mode is switched on…).
- If the video can't be played, the logo is shown instead.
- Staff problems (for example the printer) appear as a red bar at the bottom of the idle screen.
- If no event is active, the app goes to the staff dashboard.

## 2. Choose layout

![Layout choice](images/phone-g02-layout.png)

**What the guest sees**: "pilih layout kamu" (choose your layout), "langkah 1 dari 3", up to three layout cards per page with **‹ n/N ›** arrows when there are more, a back button, and **"lanjut"** (next). Each card shows the layout's preview, name and number of photos. The layout guests of this event chose most often gets a **"paling favorit"** (favourite) badge; before the first session there is no badge. GIF and boomerang cards appear here too when those modes are switched on.

**What the guest can do**: tap a card to select it (the last chosen layout is pre-selected), tap **lanjut**, or tap back (→ idle).

**Timeout**: 60 seconds without a touch → idle.

Note: the layout screen is shown even when the event has only one layout (the guest just taps "lanjut").

## 3. Choose package

![Package choice](images/phone-g03-package.png)

Shown only for photo sessions when the event has **2 or 3 packages**. With one package the step is skipped and that package is used.

**What the guest sees**: "pilih paket" (choose a package), "langkah 2 dari 3 • pilih jumlah strip", one card per package with its name, "cetak n lembar foto" (prints n strips) and the price. Prices are shown only when the event's payment is set to QRIS; for a free event the cards show no price. A **"paling laris"** (best seller) badge marks the package chosen most often in this event, once there is one.

**What the guest can do**: tap a card, then **lanjut**; or back (→ layout).

**Timeout**: 60 seconds without a touch → idle.

## 4. Payment

![Payment](images/phone-g04-payment.png)

*The screenshot uses a sample title. The real title is "Bayar untuk memulai sesi foto" (Pay to start your photo session).*

Shown only when the event's payment is **QRIS (dikonfirmasi staf)** and the chosen package costs more than Rp 0. A package priced 0 is free: no payment screen, the session is recorded as free.

**What the guest sees**: the title, "langkah 3 dari 3" with the package (e.g. "2 strips · cetak 2×"), a white card with the QRIS code, the merchant name and the amount, instructions ("Pindai dengan aplikasi QRIS apa pun (GoPay, OVO, DANA, ShopeePay, atau m-banking)…"), and **"Sisa waktu: n dtk"** (time left).

**Buttons**
- **Sudah bayar (staf)** (Paid, staff): for staff only. Asks the staff PIN (unless inside the quick-confirm window), then an optional reference note (last 4 characters of the guest's receipt), then **Konfirmasi lunas** (Confirm paid). → camera.
- **Saya punya voucher** (I have a voucher), when vouchers are on: type the code `XXXX-XXXX` → **Pakai voucher**. Messages: "Kode tidak valid", "Kode ini sudah dipakai", "Kode ini sudah kedaluwarsa", "Kode ini tidak bisa dipakai di sini". After 3 wrong codes within a minute the field is blocked until the minute is over.
- **Batal** (Cancel) and the back arrow: the payment is cancelled and the guest goes **one step back** (package or layout). On phones only the back arrow is shown.

**Timeout**: the payment time limit (default 300 s, 60–900 s). At zero the payment is marked *expired* and the guest returns to idle. The timer pauses while the voucher box or the staff confirmation box is open.

**Errors**: if no merchant QRIS is set up, the card says "QR pembayaran belum diatur. Silakan hubungi staf." Staff can still confirm or a voucher can be used.

Staff can also confirm a waiting payment from the [quick menu](04%20Staff%20Guide.md#hidden-corner-and-quick-menu); the payment screen notices within about a second and moves on.

## 5. Camera

![Camera, tap when ready](images/phone-g05-camera-tap.png) ![Countdown](images/phone-g06-countdown.png)

**What the guest sees**: the live camera picture filling the screen, a red top bar with **"batal"** (cancel) and the logo, a **"foto n dari 3"** (photo n of 3) pill, white corner brackets, and at the bottom a row of thumbnails "foto 1, foto 2, …".

**Tap for each shot** (default): before each photo the screen shows **"tap kalau sudah siap"** (tap when you are ready) and a round shutter button. A tap anywhere, or a volume key, starts the countdown. If nobody taps for **45 seconds**, the countdown starts by itself so a paid session can't get stuck.

**Automatic**: the countdowns run one after another without taps.

**Countdown**: a big number in a red circle. Default 5 s before the first photo and 5 s between photos (0–30 s). After each shot the screen flashes white (if on), a shutter click plays (if on) and the photo is shown for 2 s (0–10 s). A voice can count down: "Siap? Tiga… dua… satu!" (see [Idle Screen and Sounds](05%20Features/Idle%20Screen%20and%20Sounds.md)).

**Frame overlay** (on by default): the whole camera image is shown with the current layout slot framed, so guests see what will print.

**Cancel**: "batal" → "Hentikan sesi ini?" (Stop this session?) → the photos taken so far are deleted and the guest returns to idle.

**Errors**
| Situation | Guest sees | What happens |
|---|---|---|
| Camera permission missing | "Perlu akses kamera" with "Izinkan kamera"; if denied for good: "Akses kamera dimatikan…" with "Buka pengaturan aplikasi" | Staff allow the camera |
| Less than 50 MB free | "Penyimpanan tidak cukup" | Staff free space (see Troubleshooting) |
| Layout can't be loaded | "Layout tidak dapat dimuat" | Staff check the layout |
| Camera won't start | "Masalah kamera" + Coba lagi | Retry; restart the app if it repeats |
| A shot fails | The app retries once by itself, then "Foto tidak dapat diambil" + Coba lagi | Retry |
| App interrupted (call, crash, app switched) | "Sesi dijeda — n dari m foto sudah diambil" with Lanjutkan / Mulai lagi / Batal | Continue where it stopped |

## 6. Consent and survey (optional)

![Consent](images/phone-g06b-consent.png)

Shown after the last photo and before processing, only when switched on in **Survei & Persetujuan** (both off by default).

- **Consent**: "Sebelum lanjut" (Before we continue) with the event's text (or the default "Saya setuju foto saya boleh digunakan oleh penyelenggara acara."), an optional signature pad ("Tanda tangan di sini dengan jari"), and **Saya setuju** / **Saya tidak setuju**. Declining asks "Hapus foto Anda?" — confirming **deletes the photos**; nothing is printed or shared.
- **Survey**: one question per page ("Pertanyaan n dari m"), multiple choice or free text, with Sebelumnya / Berikutnya / Selesai. A required question needs an answer.
- **Timeout**: 2 minutes without a touch. An unanswered consent counts as declined; survey answers given so far are kept.

## 7. Processing

A red screen with a spinner and "Sedang membuat foto Anda…" (Creating your photo…). The app builds the strip from the layout and the photos (and the GIF/MP4 for animation modes). If it fails: "Foto Anda tidak dapat dibuat".

Then:
- review on → review screen;
- otherwise the package's strips are queued for printing and the guest goes to the printing screen, or straight to the download QR when nothing was queued (printing off, no printer set up, package with 0 prints, or GIF/boomerang).

## 8. Review, filter and retake (optional)

![Review](images/phone-g07-review.png)

Shown only when **Layar tinjau / ulang foto** is on (Alur Tamu; off by default).

**What the guest sees**: "gimana hasilnya?" (looking good?), a progress bar for the time left, the strip, optional filter chips (Normal, Hitam putih, Sepia, Kontras tinggi, Film pudar — only when "Tamu boleh memilih filter" is on), and buttons:
- **Cetak n strip saya** (Print my n strips) when the package prints strips; or **Cetak dan lanjut** when automatic printing is on; or a **Cetak** (Print) button when printing is manual.
- **Foto ulang** (Retake), if retakes are left (default 1 per session): asks to confirm, deletes the current photos and returns to the camera with the same layout, package and payment.
- **Lanjut** / **Lewati cetak** (Continue / Skip printing) when there is no package print.

**Timeout**: 2 × the sharing timeout (default 21 s → 42 s). On timeout the package prints are still queued. If something was queued the guest goes to printing; **if nothing was queued, the booth goes straight back to idle** (the QR screen is skipped).

## 9. Printing

![Printing](images/phone-g07b-printing.png) ![Printer problem](images/phone-g07c-printing-call-staff.png)

**What the guest sees**: the printer illustration, "lagi dicetak..." (printing...), "tunggu sebentar ya, fotomu sedang dicetak!", a striped progress bar with the percentage. When done: "Selesai! Ambil cetakan Anda." and after 2.5 s the download QR.

**Problems** (paper out, printer not connected, print failed, paper counter at 0): the screen says what happened and "Silakan panggil staf." (Please call staff).
- **Staf: perbaiki printer** (Staff: fix the printer) → PIN → **Coba lagi** (Retry) or **Batalkan cetak** (Cancel print). At 0 strips on the counter, staff get "Ganti rol kertas?" instead (Rol baru dipasang / Cetak saja / Batalkan cetak).
- **Lanjut ke foto saya** (Continue to my photos): the guest can move on at any time; the print stays in the queue.
- With nobody acting, the screen moves on to the QR after 4 × the sharing timeout (84 s by default).

## 10. Download QR

![Download QR](images/phone-g08-download-qr.png)

**What the guest sees**: "simpan fotomu" (save your photo; staff can set their own title), "scan QR di bawah untuk unduh hasil foto digital", and two cards:
1. **"sambung ke wifi booth"** (join the booth Wi-Fi): a Wi-Fi QR plus the network name and password in text. Only shown when Wi-Fi is set up.
2. **"buka fotomu"** (open your photo): the QR of the session's download page.

Below: "bisa juga dicetak ulang di toko foto", a timer pill **"lanjut dalam n detik"**, a **"selesai"** (done) button and a small **"Hapus"** (Delete) link.

**What the guest can do**
- Scan the codes. The page on the phone shows the strip and photos (and GIF/MP4) with download buttons; links stay valid for 24 hours by default.
- **selesai** → play again.
- **Hapus** → "Hapus foto Anda?" → the session's photos are removed from the booth and the booth returns to idle.

**Timeout**: QR screen time (default 30 s, 10–600 s) → play again.

**When offline QR is off** for the event, the screen shows "Terima kasih!" (Thank you!) and the photo instead of QR codes.

**Errors** (shown in place of the QR): "Booth tidak terhubung ke Wi-Fi, jadi ponsel tidak bisa mengunduh…" or "Server unduhan tidak dapat dijalankan."

## 11. Play again

![Play again](images/phone-g09-play-again.png)

**What the guest sees**: "mau foto lagi?" (one more?), "seru-seruan bareng lagi yuk!", and three buttons with a 60-second ring:
- **sama lagi** (same again): same layout and package → payment (or the camera if free). The package and price are shown under the button.
- **ganti layout & paket** (change layout & package) → layout choice.
- **selesai** (done) → idle.

**Timeout**: the play-again time (default 60 s, 10–600 s) → idle.

## Other guest screens

**Guest gallery** (only if the gallery button is on): sessions newest first; tapping one opens its photos with the download QR. 90 s without a touch → idle. Back returns.

**Slideshow mode** (started by staff): full-screen loop of the latest photos. To leave, staff press and hold the top-right corner and enter the PIN.

**Pause screen** (started by staff from the quick menu):

![Pause](images/phone-g10-pause.png)

"istirahat sebentar ya!" (taking a short break!), "booth akan kembali sebentar lagi". A tap or Back asks the staff PIN and returns to the idle screen.
