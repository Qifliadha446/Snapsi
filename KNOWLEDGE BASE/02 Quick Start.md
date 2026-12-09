# Quick Start

This guide takes you from a new tablet to a running booth and back. You do not need any technical knowledge. Follow the steps in order the first time.

The app is in **Indonesian** by default. Button names below are given as they appear on screen in Indonesian, with the English meaning in brackets.

> Versi Bahasa Indonesia: [02 Quick Start (ID)](02%20Quick%20Start%20%28ID%29.md)

## What you need

- An Android tablet (Android 8.0 or newer), on a stand, standing **upright** (portrait).
- An **80 mm Bluetooth thermal printer** with paper, switched on and charged.
- A **Wi-Fi network** (a router or a phone hotspot) that the tablet and the guests' phones can join. Internet is not needed.
- If guests pay: a photo or screenshot of your **QRIS merchant sticker** (for example GoPay Merchant).
- The Snapsi APK file (`app-debug.apk`).

## 1. Install the app

1. Copy `app-debug.apk` to the tablet (USB cable, Google Drive or a USB stick).
2. Open the file on the tablet. If Android asks, allow "Install unknown apps" for the app you opened it with.
3. Tap **Install**, then **Open**.

When you install a newer version over an old one, your events, photos and settings stay.

## 2. Pair the printer (in Android, before the wizard)

1. Switch the printer on.
2. On the tablet open Android **Settings → Bluetooth** and pair the printer. If it asks for a PIN, try **0000** or **1234**.

## 3. The first-run wizard

The first time Snapsi opens you see a red splash screen with the snapsi logo, then the setup wizard. At the top it says "persiapan • langkah n dari 6" (setup • step n of 6). Every step has **Kembali** (Back), **Lewati** (Skip) and **Lanjut** (Next). Anything you skip can be done later from the dashboard.

| Step | What to do |
|---|---|
| 1. Bahasa (Language) | Pick **Bahasa Indonesia** or English. |
| 2. Izin (Permissions) | Tap **Izinkan semua** (Allow all). Camera is needed for photos; "Perangkat di sekitar" (Nearby devices) for the printer; Location only to read the Wi-Fi name; Notifications to show that printing is running. |
| 3. PIN staf (Staff PIN) | Tap **Buat PIN** (Set PIN). Choose 4 to 8 digits and enter it twice. A **recovery code** (8 characters) appears once: **write it down** and keep it safe, then tap **Sudah saya catat** (I wrote it down). |
| 4. Printer | Choose your printer from the paired list, then tap **Uji cetak** (Test print). A test page prints: the ruler should reach both edges and the grey steps should look different from each other. |
| 5. Wi-Fi untuk unduhan (Wi-Fi for downloads) | Tap **Pakai nama Wi-Fi saat ini** (Use the current Wi-Fi name) or type the name, choose the security, type the password, tap **Simpan** (Save). Guests will scan a QR to join this network. |
| 6. Pembayaran QRIS (QRIS payment) | Tap **Impor dari gambar** (Import from image) and pick the photo of your QRIS sticker. Check the merchant name and tap **Simpan**. Skip this step if your events are free. |

Tap **Buka dasbor** (Open dashboard). If there was no event yet, the wizard creates one called **"Acara pertama"** (My first event).

## 4. The staff dashboard

![Staff dashboard on a phone](images/phone-s01-dashboard.png)

*Screenshot with sample data.*

This is your home screen. From top to bottom:

- **Acara aktif** (Active event): the event's name and date. **Ganti** (Switch) opens a menu with your other events and **Acara baru** (New event).
- **Today's numbers**: Sesi hari ini (sessions today), Pendapatan hari ini (revenue today), Strip dicetak hari ini (strips printed today), Sisa kertas (paper left).
- **mulai booth** (start booth): the big red button.
- **Readiness card**: shows "Booth siap" (Booth is ready) or how many checks need attention, with **Cek** (Check).
- **Tiles** for every setting: Acara, Layout & Frame, Paket & Harga, Pembayaran, Printer, Wi-Fi & Download, Kamera, Alur Tamu, Layar Idle & Suara, Survei & Persetujuan, Galeri & Tampilan, Laporan, Backup, Kiosk & PIN, Tentang.
- **Selesai acara** (End event) at the bottom.

On a tablet there is also a menu rail on the left: Beranda (Home), Acara, Kesiapan (Readiness), Pengaturan (Settings), Laporan (Report).

## 5. Set up the event

1. Tap the **Acara** tile and tap the **pencil icon** (Ubah / Edit) on your event. (Tapping the event card itself makes it the active event and returns to the dashboard.) Set the **Nama acara** (event name), the **Tanggal acara** (event date) and, if you like, the **Teks khusus di strip** (custom strip text).
2. **Paket & Harga** (Packages & Prices): check the packages. Defaults: "1 strip" Rp 15.000, "2 strips" Rp 25.000, "3 strips" Rp 35.000. Price 0 means free.
3. **Pembayaran** (Payment): choose **QRIS (dikonfirmasi staf)** (QRIS, staff confirms) if guests pay, or **Gratis** (Free). It is **free by default**.
4. **Layout & Frame**: tick the layouts guests may choose. If you tick none, the built-in 3-photo thermal strip is used. Under **Teks di strip** (Text on the strip) you can add couple names, a hashtag and more.
5. **Layar Idle & Suara** (Idle screen & sound): choose what guests see while waiting (video, live camera or slideshow) and pick a video if you have one.
6. **Alur Tamu** (Guest flow): switch on the review/retake screen if you want it (off by default), set the countdown and whether guests tap for each photo (default) or it runs automatically.

You can leave everything else at its default for the first event. Every option is explained in the [Staff Guide](04%20Staff%20Guide.md).

## 6. Turn off Test mode (important)

This version of the app is a test (debug) build. In such builds **Test mode** is on by default, which means the screen is **not** pinned and guests could leave the app.

Open the **Kiosk & PIN** tile and switch **Mode uji** (Test mode) **off** before a real event.

While you are there, tap **Buka pengaturan sematkan layar** (Open screen pinning settings) and in Android turn on screen pinning and "Ask for PIN before unpinning".

## 7. Readiness check

![Readiness check on a phone](images/phone-s02-readiness.png)

*Screenshot with sample data.*

Tap **Cek** on the readiness card. The app checks seven things. Each row is green (OK) or red with a **perbaiki** (fix) button:

| Row | Green when | "perbaiki" does |
|---|---|---|
| Printer terhubung (Printer connected) | A printer is set up and answers within 10 seconds | Opens the Printer settings |
| Tes cetak hari ini (Test print today) | A test print worked today | Prints a test page now |
| Sisa kertas (Paper left) | The counter shows at least 1 strip left | Asks "Ganti rol kertas?" (Change the paper roll?) |
| Wi-Fi dan tes unduh (Wi-Fi and download test) | The tablet is on Wi-Fi and its own download page opens | Opens Wi-Fi & Download |
| Kamera (Camera) | Camera permission is given and a camera exists | Asks for the permission or opens the app's Android settings |
| Penyimpanan kosong (Free storage) | At least 1 GB free | Opens the event media list so you can delete photos |
| Baterai (Battery) | 30 % or more, or charging | "cek lagi" (check again) |

Tap the round arrow at the top to check everything again.

## 8. Start the booth

Tap **mulai booth**.

- If something is still red, a box lists it. **Tetap mulai** (Start anyway) starts the booth; **Cek dulu** (Check first) opens the readiness screen. The app never blocks you.
- The first time, a note about kiosk mode appears; tap **Aktifkan kios** (Turn on kiosk).
- Android asks to pin the screen: confirm it (only when Test mode is off).
- The guest idle screen appears. The booth is running.

## 9. During the event

- **Payments**: when a guest has paid, check their phone's success screen (or your merchant app), tap **Sudah bayar (staf)** (Paid, staff) on the tablet and enter your PIN.
- **Staff menu**: on any guest screen, tap the **top-right corner** (over the snapsi logo) **3 times quickly**, then enter the PIN. The quick menu lets you confirm payments, fix printer problems, change the paper roll, reprint the last strip, show a pause screen, open the dashboard or exit kiosk.
- **Paper**: when the counter reaches 0 strips, the next print waits and asks staff "Ganti rol kertas?". Tap **Rol baru dipasang** (New roll fitted) after changing the roll, or **Cetak saja** (Print anyway) if there is still paper.
- **Break**: quick menu → **Istirahat sebentar** (Short break). Guests see "istirahat sebentar ya!". Tap the screen and enter the PIN to continue.

More: [04 Staff Guide](04%20Staff%20Guide.md), [09 Troubleshooting](09%20Troubleshooting%20and%20FAQ.md).

## 10. End the event

![End of event on a phone](images/phone-s03-end-event.png)

*Screenshot with sample data.*

1. Open the dashboard (quick menu → **Buka dasbor**).
2. Tap **Selesai acara** (End event). Work through the steps; each gets a tick when done:
    1. **Laporan acara** (Event report): check the numbers; export PDF or CSV.
    2. **Backup**: tap **Simpan ke…** (Save to…) and choose a USB drive, Google Drive or a folder. Wait until "Cadangan tersimpan" (Backup saved).
    3. **Keluar kiosk** (Exit kiosk): stops screen pinning.
    4. **Hapus foto acara** (Delete event photos), optional: only after the backup is saved. Needs the PIN.
3. Tap **Tutup acara** (Close the event). You are back on the dashboard with no active event.

Note: photos are also saved in the tablet's **Gallery** (folder `Pictures/Snapsi/<event name>`) unless you switched that off. "Hapus foto acara" does **not** remove those gallery copies. Delete them in the Gallery app if needed.
