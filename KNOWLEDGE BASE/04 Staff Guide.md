# Staff Guide

This guide explains the staff dashboard and **every settings screen**: each option, what it does, its default, a recommended value and when to change it. It ends with the hidden staff corner, the quick menu and the staff jobs during an event.

Labels are given as **Indonesian (English)**, because the app is in Indonesian by default.

> Versi Bahasa Indonesia: [04 Staff Guide (ID)](04%20Staff%20Guide%20%28ID%29.md)

## How to run a booth from scratch (1.1.0)

1. **New event:** Dashboard or Events → **Acara baru**. The guide **Siapkan acara** (Set up event) opens.
2. **Start:** choose **Mulai baru** (Snapsi defaults) or **Salin dari acara sebelumnya** (copies layouts, frame, strip text, packages, payment, idle screen, sound, survey and guest flow; never photos or records).
3. **The guide:** one step per screen, "langkah n dari 10". Each step shows what is set now: **Pakai ini** (Use this) keeps it and goes straight to the next step, **Ubah** (Change) opens the normal editor right there, **Lewati** (Skip) only on optional steps. A step you already confirmed shows "Sudah dipakai" and only **Lanjut** (Next). Required: **Nama**, **Template & frame** (at least 1 layout), **Paket & harga** (choose paid or **Gratis**) and **Pembayaran** when guests pay (a valid QRIS; use **Tes tampilan QR**). Each step is saved at once; leave any time and the dashboard card **Setup acara n/10 → Lanjutkan setup** brings you back to the first unfinished step.
4. **Ringkasan** (Summary): ✓ / "dilewati" / red "belum"; tap a row to go back to it. **Simpan & cek kesiapan** opens Cek kesiapan.
5. **Cek kesiapan:** two groups, **Acara** (this event) and **Perangkat** (this tablet: printer, test print, paper, Wi-Fi, camera, storage, battery). Only required items turn red: a skipped optional item is green ("dilewati"), one you never opened is grey ("atur"). Paper is red only when strips left are at or below the warning level (or the roll is empty); no spare roll only adds a note while paper is low. Tap **perbaiki** on every red row.
6. **mulai booth.** If something required is still red, a dialog lists it: **Lengkapi** (Complete it) takes you there; **Tetap mulai** (Start anyway) asks once more. The optional idle screen and survey never block.
7. **After the event:** Dashboard → **Selesai acara** (export, then close the event).

## Before you start: when is the PIN asked?

- When the booth is **unlocked** (you are on the staff screens, kiosk off), most staff actions run **without** the PIN.
- When the booth is **locked** (kiosk on), every staff action asks for the PIN.
- These always ask for the PIN, even when unlocked: confirming a payment ("Sudah bayar (staf)"), the hidden staff corner, leaving the pause screen, fixing the printer from a guest screen, changing the PIN, changing the merchant QRIS, deleting photos, deleting records, resetting the app, exiting kiosk from the guest side.
- If no PIN is set, nothing is protected. Set one in the wizard or under Kiosk & PIN.

Most settings are **per event** (they belong to the active event and change when you switch events). Printer, Wi-Fi, merchant QRIS, camera, PIN, kiosk and language are **per device** (shared by all events). Each table below says which.

Changes are saved immediately; there is no Save button except for the Wi-Fi form and a few dialogs.

---

## The dashboard

![Dashboard (tablet)](images/tablet-s01-dashboard.png)

*Screenshot with sample data.*

| Part | What it does |
|---|---|
| **Acara aktif** (Active event) | The active event's name and date. **Ganti** (Switch) opens a menu with all events and **Acara baru** (New event). |
| **Sesi hari ini** (Sessions today) | Completed sessions of the active event today. |
| **Pendapatan hari ini** (Revenue today) | The sum of payments marked paid today. Only QRIS payments bring money: voucher and free sessions are recorded at Rp 0. |
| **Strip dicetak hari ini** (Strips printed today) | All strips sent to the printer today, **including staff reprints**. |
| **Sisa kertas** (Paper left) | "≈ n strip" from the paper counter and the spare rolls in stock. Red when paper is low or spare rolls run out. **Tap it** to open **Atur kertas** (see Paper roll below). |
| **Update x.y.z tersedia** banner | Only when a new Snapsi version is available (staff screens only, never guests). **Update** opens Settings → About → Update aplikasi. After an update the dashboard shows "Snapsi sudah diperbarui ke x.y.z" with what's new, once. |
| **mulai booth** (start booth) | Runs the readiness check, then turns on kiosk mode and opens the guest idle screen. |
| **Readiness card** | "Booth siap" or the number of checks that need attention; **Cek** opens the readiness screen. |
| **Setup acara n/10** (1.1.0) | Progress of the **Siapkan acara** guide for the active event. Green when every required step is done; otherwise it names what is still required. **Lanjutkan setup** opens the first unfinished step. |
| **Media acara** (Event media) | All photos, strips and GIFs of the event; share, print or delete a session. |
| **Mulai mode slideshow** | Full-screen slideshow of the latest photos (leave: press and hold the top-right corner + PIN). |
| **Tiles** | Acara, Layout & Frame, Paket & Harga, Pembayaran, Printer, Wi-Fi & Download, Kamera, Alur Tamu, Layar Idle & Suara, Survei & Persetujuan, Galeri & Tampilan, Laporan, Backup, Kiosk & PIN, Tentang. |
| **Selesai acara** (End event) | The end-of-event steps. |

On a tablet a rail on the left has **Beranda** (Home), **Acara** (Events), **Kesiapan** (Readiness), **Pengaturan** (Settings) and **Laporan** (Report).

A tile opens the matching settings screen. Inside Settings you can move to any other screen with the tab list (side list on a tablet, scrolling tabs on a phone). The tab list has 15 entries: Acara, Layar diam, Suara, Kamera, Layout, Paket & Harga, Alur Tamu, Printer, Berbagi & Wi-Fi, Pembayaran, Catatan, Survei & persetujuan, Tampilan, Kunci & kios, Tentang.

Note: the **Layar Idle & Suara** tile opens the idle screen settings. The sound settings are on their own tab, **Suara**, next to it in the tab list.

---

## Events (tile "Acara")

The event list. Tap a card to make it the active event. Icons on each card: **pencil** (Ubah / Edit), **copy** (Duplikat acara / Duplicate) and **delete**.

- **Duplicate** copies the settings, the links to the event's layouts and images, and its own files (idle video and image, music, voice), not photos or records. The copy is called "<name> (salinan)" and opens the **Siapkan acara** guide so every step is checked once more (1.1.0).
- **Acara baru** (New event) creates "Snapsi x" and opens the guide; the name is step 1 (1.1.0).
- **Delete** asks "Hapus "<name>"?". Tick **Hapus juga foto dan catatannya** (Also delete its photos and records) to remove those too. Records can't be deleted while a payment is still open.

### Event editor (pencil icon, or the "Acara" tab in Settings) — per event

| Option | Default | What it does / when to change |
|---|---|---|
| **Nama acara** (Event name) | as typed | Shown on the dashboard, in reports, and as the gallery folder name. |
| **Tanggal acara** (Event date) | not set | Shown on the dashboard. Pick with the date picker; **Hapus** clears it. |
| **Teks khusus di strip** (Custom strip text) | empty | Printed where a layout has the `{custom}` field (the built-in strip has one). |
| **Mulai acara** (Start event) | — | Makes this the active event and starts the booth. |
| **Periksa acara** → **Periksa sekarang** (Check now) | — | Re-checks every image and layout file of the event. Use after copying an event or when the start-up says images are missing. |
| **Gambar latar** (Backdrop image) | none | A background picture for the idle screen. **Tampilkan latar** (show) and **Penuhi layar** (fill the screen: on = crop to fill, off = fit the whole image; default on). |

The editor also contains the sections **Alur tamu**, **Mode pemotretan**, **Mulai tanpa sentuh**, **Waktu pemotretan**, **Berbagi** and **Cetak**. They are explained below (Guest flow, Capture modes, Hands-free start, Capture timing, Sharing, Printing).

---

## Idle screen (tile "Layar Idle & Suara", tab "Layar diam") — per event

| Option | Default | Recommended | What it does / when to change |
|---|---|---|---|
| **Layar idle** mode: Video / Gambar / Latar kamera langsung / Slideshow strip terbaru / Logo | Video | Video with an event clip, or slideshow once photos exist | What guests see while waiting. Video without a file shows the snapsi logo. **Gambar** (Image, 1.1.0) shows one JPG/PNG full screen: **Pilih gambar**, then **Penuhi layar** (fill, may crop) or **Tampilkan utuh** (fit). The image is copied into the event, so it goes along with export and backup. Live camera shows the camera picture. Slideshow shows recent photos. Logo shows only the snapsi logo. |
| **Detik per foto** (Seconds per photo), slideshow only | 60 s | 5–10 s | How long each photo stays in the idle slideshow. The field accepts 3–600 s, but the app stores at least **15 s**. |
| **Judul di layar idle** (Title, optional) | empty | Event name | Large text on the idle screen. |
| **Subjudul** (Subtitle, optional) | empty | Date or hashtag | Smaller text under the title. |
| **Tampilkan "sentuh layar untuk mulai"** | on | on | The pill that tells guests to tap. |
| **Tombol galeri di layar idle** (Gallery button) | off | off for busy events | Lets guests browse earlier photos and scan their QR again. Anyone can see everyone's photos. |
| **Gambar latar** (Backdrop) | none | — | Same as in the event editor. Used behind the slideshow when there are no photos. |
| **Video layar diam** → Pilih video MP4 / Ganti video / Hapus video | none | A short MP4 (a few MB) | The idle video, muted and looping. |

Note: the help text under the video section still says the screen "shows only the word Snapsi" without a video. In V1 it shows the snapsi logo.

## Sounds (tab "Suara") — per event

| Option | Default | Recommended | What it does / when to change |
|---|---|---|---|
| **Suara aktif** (Sounds on) | on | on | Off silences the countdown voice, the shutter and the idle music. |
| **Volume suara dan rana** (Voice and shutter volume) | 80 | 70–90 | Loudness of the voice and the click. |
| **Ucapkan hitung mundur** (Speak the countdown) | on | on | "Siap? Tiga… dua… satu!" before each photo. "Siap?" is only said when the countdown is 4 s or longer. |
| Language of the voice: Bahasa Indonesia / Bahasa Inggris | Indonesian | Indonesian | If the tablet has no Indonesian text-to-speech voice, English is used and a warning appears. |
| **Pakai file rekaman** (Use a recorded file) | text-to-speech | — | An MP3/M4A/WAV of about 4 s; it starts 4 s before the photo. **Pakai text-to-speech** goes back to the built-in voice. |
| **Uji hitung mundur** (Test countdown) | — | — | Plays the countdown. |
| **Suara rana** (Shutter sound) | on | on | The click when a photo is taken. **Uji suara rana** tests it. |
| **Putar musik di layar diam** (Play music on the idle screen) | on | on if you have music | Only plays when a music file is set. |
| **Pilih MP3** / Ganti musik / Hapus musik | none | — | The idle music file. |
| **Volume musik** (Music volume) | 40 | 30–50 | Keep it lower than the voice. |

## Camera (tile "Kamera") — per device

| Option | Default | What it does |
|---|---|---|
| Lens list: Kamera depan / Kamera belakang / Kamera eksternal (with "lensa n" on phones with several lenses) | Front camera | The lens used for photos. Change it when the tablet is mounted facing the other way or you use a USB camera. |

If no camera is found the screen says "Kamera tidak ditemukan."

## Layouts (tile "Layout & Frame") — per event

| Option | Default | What it does / when to change |
|---|---|---|
| Tick boxes on each layout | none ticked | Ticked layouts are offered to guests, in the order shown (**Naikkan / Turunkan** to reorder). With nothing ticked, the built-in "Thermal strip, 3 shots" is used. |
| **Impor .boothlayout** | — | Import a layout file from a USB drive, Downloads or a shared folder. See [06 Layouts and Frame Templates](06%20Layouts%20and%20Frame%20Templates.md). |
| **Impor gambar bingkai** (Import frame image) | — | Make a layout from a JPG/PNG frame with the slot editor. |
| **Lihat peringatan** (Show warnings) | — | Shows layout warnings, e.g. a width that is not 576 px. |
| **Bagikan sebagai .boothlayout** | — | Share an imported layout to another tablet. |
| **Hapus** | — | Remove an imported layout (built-ins can't be deleted). |

Each layout shows "n foto · width×height px · dpi". Built-in layouts are marked "bawaan".

The help text says "With one layout the chooser is skipped". **In V1 the layout chooser is always shown**, even with one layout.

### Text on the strip (on the Layouts screen) — per event

| Option | Default | What it does |
|---|---|---|
| **Judul di strip** (Title on the strip) | empty | Printed by text fields that use the event title. |
| **Nama pasangan** (Couple names) | empty | e.g. "Rina & Dimas". |
| **Hashtag** | empty | e.g. "#RinaDimasWedding". |
| **Teks tambahan** (Extra text) | empty | The `{custom}` field. Same value as "Teks khusus di strip" in the event editor. |
| **Format tanggal** (Date format) | Bawaan layout (layout's own) | Choices: dd/MM/yyyy, dd/MM/yyyy HH:mm, d MMMM yyyy, dd.MM.yy, EEEE d MMMM yyyy, or your own pattern. An invalid pattern is not saved. |
| **Pratinjau** (Preview) | — | Shows the strip with your texts. |

Empty fields print nothing.

## Packages & prices (tile "Paket & Harga") — per event

| Option | Default | Limits | What it does |
|---|---|---|---|
| **Nama paket n** (Package name) | "1 strip", "2 strips", "3 strips" | — | Shown on the guest package card. |
| **Harga** (Price) | Rp 15.000 / 25.000 / 35.000 | 0 – 100.000.000 | 0 = free (no payment step). |
| **Jumlah strip dicetak** (Strips printed) | 1 / 2 / 3 | 0 – 10 | How many strips print automatically after the session. |
| **Hapus paket ini** / **Tambah paket** | 3 packages | 1–3 | With one package the package screen is skipped. |
| **Kembalikan paket bawaan** | — | — | Back to the three default packages. |

Recommended: keep 2–3 packages so the "paling laris" badge helps guests decide. Prices only show to guests when Payment is set to QRIS.

## Guest flow (tile "Alur Tamu") — per event

This screen has two sections: **Alur tamu** and **Waktu pemotretan**.

### Alur tamu (Guest flow)

| Option | Default | Limits | Recommended | What it does / when to change |
|---|---|---|---|---|
| **Layar tinjau / ulang foto** (Review / retake screen) | off | — | off for busy events, on for weddings | On: guests see the strip first, can pick a filter and retake. Off: printing starts right after processing. |
| **Layar QR unduhan** (Download QR screen) | 30 s | 10–600 s | 30–45 s | How long the download QR stays. |
| **Layar "Main lagi?"** (Play again screen) | 60 s | 10–600 s | 30–60 s | How long "mau foto lagi?" waits. |
| **Tampilkan GIF dan boomerang** (Show GIF and boomerang) | off | — | off unless you sell them | Adds the GIF and boomerang switches and their layout cards. |

Consent and survey are under **Survei & Persetujuan**.

### Waktu pemotretan (Capture timing)

| Option | Default | Limits | Recommended | What it does / when to change |
|---|---|---|---|---|
| **Pemicu foto** (Shot trigger): Ketuk untuk tiap foto / Otomatis | Tap for each shot | — | Tap | Tap: guests tap before each photo (auto-starts after 45 s). Automatic: no taps. |
| **Hitung mundur sebelum foto pertama** | 5 s | 0–30 s | 5 s | Countdown before photo 1. |
| **Hitung mundur antar foto** | 5 s | 0–30 s | 3–5 s | Countdown before the next photos. |
| **Tampilkan setiap foto selama** (Show each photo for) | 2 s | 0–10 s | 2 s | Shows the photo just taken. |
| **Simpan foto ke galeri perangkat** (Save photos to the gallery) | on | — | **off** if guests' privacy matters | Copies strips, photos and GIFs to `Pictures/Snapsi/<event>`. The app never deletes these copies. |
| **Kilatan layar di setiap foto** (Screen flash) | on | — | on | A white flash lights faces. |
| **Suara rana** (Shutter sound) | on | — | on | Also on the Sound tab. |
| **Tampilkan bingkai foto di pratinjau** (Frame overlay) | on | — | on | Guests see exactly what will print. |
| **Filter foto (bawaan acara)** (Default filter) | Normal | — | Normal | Normal, Hitam putih, Sepia, Kontras tinggi, Film pudar. Thermal prints are always black and white anyway. |
| **Tamu boleh memilih filter** (Guests choose the filter) | off | — | off | Filter chips on the review screen (only when review is on). |

### Capture modes and hands-free start (in the event editor)

| Option | Default | What it does |
|---|---|---|
| **Foto** (Photo) | on | The normal strip mode. |
| **GIF** | off | 4 photos a second apart, played as a loop; guests get a GIF and an MP4. Only visible when "Tampilkan GIF dan boomerang" is on. |
| **Boomerang** | off | A 2-second burst played forward and back; GIF + MP4. Only visible as above. |
| **Tombol volume memulai sesi** (Volume buttons start a session) | on | Works with a Bluetooth remote shutter. Payment is never skipped. |
| **Menggerakkan perangkat memulai sesi** (Motion start) | off | Uses the gyroscope on the idle screen. **Sensitivitas** (default 50 %) and **Mode yang dimulai** (default the first mode). |

At least one capture mode must be on, otherwise the start-up warns "belum ada mode pemotretan yang aktif".

## Printer (tile "Printer") — per device

| Option | Default | Recommended | What it does / when to change |
|---|---|---|---|
| **Preset printer** (1.1.0) | 80 mm standar | Your printer's preset | **80 mm standar** (1024 B / 20 ms / 50 ms), **80 mm pelan (printer murah/lama)** (512 B / 40 ms / 100 ms), **58 mm** (384 dots, no cutter) or **Kustom**. A preset fills paper width, cutter and sending speed only. **Simpan pengaturan sekarang sebagai preset** saves your values under a name (e.g. the printer model), max 5; **Hapus preset** removes one. |
| Paired device list | none | Your 80 mm printer | Pair in Android Bluetooth first (**Buka pengaturan Bluetooth**). The status shows "Terhubung" or "Tidak terhubung (terhubung saat mencetak)". |
| **Uji cetak** (Test print) | — | Before every event | The ruler must reach both edges; the grey steps must look different. Also makes the readiness row "Tes cetak hari ini" green. |
| **Putuskan** (Disconnect) | — | — | Drops the Bluetooth link. |
| Printer connection during an event (1.1.0) | — | — | **mulai booth** connects the printer in the background and keeps the connection until **Selesai acara** or **Putuskan** — also while you open the dashboard or leave kiosk for a moment. If it can't connect, the booth still starts and the dashboard, quick menu and this screen show "Printer tidak tersambung…"; switch the printer on, prints try again by themselves. |
| **Tombol cepat: Dorong kertas / Potong** (1.1.0) | — | — | **Dorong kertas** feeds about 3 cm of paper; **Potong** cuts (only with the cutter on). Both are greyed out while something prints. |
| Paper width: **80 mm (576 titik)** / **58 mm (384 titik)** | 80 mm | Match your printer | Wrong width = cut off or narrow prints. |
| **Potong setiap selesai cetak** (Cut after each print) | on | on | Printers without a cutter ignore it. |
| **Kepekatan cetak** (Print darkness, 1.1.0) | 0 | 0, then adjust | −3…+3. Move to **+** when prints are too pale, to **−** when too dark. It adjusts the brightness for you — use this first; the sliders below are for fine tuning. |
| **Kecerahan** (Brightness) | 10 | 0–20 | −50…50. Raise if prints are too dark. |
| **Kontras** (Contrast) | 1.1 | 1.0–1.3 | 0.5–2.0. |
| **Gamma** | 1.6 | 1.4–1.8 | 1.0–2.2. Higher lightens mid-tones (faces). |
| **Dithering** | Floyd–Steinberg | Floyd–Steinberg for photos | Also Atkinson (lighter, more contrast) and **Ambang** (threshold; text only). |
| **Kembalikan ke bawaan** | — | — | Resets the four quality settings. |
| **Pengaturan pengiriman lanjutan** (Advanced sending) | rows per band 128, chunk 1024, pause between chunks 20 ms, pause between bands 50 ms | defaults | Lower the chunk size or raise the pauses if prints stop half way or come out garbled (or pick the **80 mm pelan** preset). |
| **Kirim pengaturan panas ke printer** (in Advanced, 1.1.0) | off | off | Sends the printer's heat command (ESC 7) following the darkness before every print. **Not all printers support it** — many ignore it. Turn it off if prints look strange. |
| **Pratinjau** | — | — | Shows how the printer will print a sample. |
| **Antrean cetak** (Print queue) | — | — | Waiting/failed prints with **Coba lagi** / **Batal**. |

### Paper roll (on the Printer screen) — per device

| Option | Default | Limits | What it does |
|---|---|---|---|
| **Kertas lebih per strip** (Feed per strip) | 15 mm | 0–100 mm | Paper fed out to the cutter after each strip. |
| **Atur kertas** (Set up paper, 1.1.0) | — | — | Opens the dialog below. Also opens when you tap the **Sisa kertas** card on the dashboard. |
| **Gulungan baru** (New roll) | — | — | Tap when you fit a new roll; the counter starts from zero and **one spare roll is taken from the stock** (never below 0). |

**Atur kertas** dialog (saved together with **Simpan**):

| Field | Default | What it does |
|---|---|---|
| **Sisa strip di rol ini** (Strips left on this roll) | the current estimate | Type what you counted; the counter continues from this number (written to the records). |
| **Stok rol cadangan** (Spare rolls in stock) | 0 | How many full rolls you have with you. **Gulungan baru** takes one. With 1 or 0 spare rolls **and** low paper, the dashboard and readiness screen warn you. |
| **Ukuran rol** (Roll size): **Meter** / **Strip per rol** | Meter, 30 m | Metres = the roll length printed on the box. Strips per roll = how many strips a roll gave you last time (e.g. 120); the estimate then follows that number. |
| **Batas peringatan kertas** (Low-paper warning level) | 15 strips | Below this many strips the dashboard warns. 0 = never warn. |

The screen shows "Kertas: kira-kira sisa n strip (x dari y m terpakai)" (or "(rol berisi n strip)") and "Rol cadangan: n". The count is an **estimate**. Users of 1.0.0 keep their 30 m / 15 mm values.

### Print limits per session (on the Printer screen) — per device (1.1.0)

| Option | Default | What it does |
|---|---|---|
| **Maks cetak tambahan per sesi** (Max extra prints per session) | 3 | Paid or voucher copies beyond the package. When reached, the guest sees "Batas cetak tambahan untuk sesi ini sudah tercapai." 0 = no limit. |
| **Maks cetak ulang staf per sesi** (Max staff reprints per session) | 2 | Free staff prints of one session (quick menu reprint, Media acara → Cetak). When reached: "Batas cetak ulang staf untuk sesi ini sudah tercapai". 0 = no limit. Staff reprints never use up the guest's own copies. |

## Wi-Fi & download (tile "Wi-Fi & Download", tab "Berbagi & Wi-Fi") — per device

| Option | Default | What it does |
|---|---|---|
| **Nama Wi-Fi (SSID)** | empty | The network guests must join. **Pakai nama Wi-Fi saat ini** fills in the tablet's current network (needs the location permission and location on). |
| **Keamanan** (Security) | WPA | WPA, WEP or **Terbuka** (Open). |
| **Kata sandi** (Password) | empty | Stored encrypted on the tablet. |
| **Jaringan tersembunyi** (Hidden network) | off | For hidden SSIDs. |
| **Simpan** | — | Saves the form; **Pratinjau QR Wi-Fi** shows the QR. |
| **Server unduhan** status | — | "Berjalan di http://IP:port" or "Tidak berjalan (mulai bersama acara)". |
| **QR uji** (Test QR) | — | Scan with a phone on the same Wi-Fi; a sample photo should open. |
| **Hentikan server** | — | Stops the download server (it starts again with the booth). |

Without a Wi-Fi name, guests see only the photo QR and must already be on the same network.

### Sharing (in the event editor) — per event

| Option | Default | Limits | What it does |
|---|---|---|---|
| **Judul layar berbagi** (Sharing screen title) | empty → "simpan fotomu" | — | Title on the download QR screen. |
| **Kembali ke awal setelah** (Return to start after) | 21 s | 5–600 s | Used for the review timeout (×2) and the printing-problem timeout (×4). The QR screen itself uses "Layar QR unduhan". |
| **Unduh lewat QR offline** (Offline QR download) | on | — | Off: no QR; the screen says "Terima kasih!". |
| **Tautan unduhan berlaku selama** (Link valid for) | 24 h | 1–336 h | How long guests' download links work. |
| **Izinkan foto ulang** (Allow retake) | on | — | Retake button on the review screen. |
| **Foto ulang per sesi** (Retakes per session) | 1 | 0–5 | — |
| **Teks tombol foto ulang** | empty = "Foto ulang" | — | Own label for the retake button. |
| **Posisi tombol berbagi** (Share button position) | Bawah | — | **Has no effect in V1.** |

### Printing (in the event editor) — per event

| Option | Default | Limits | What it does |
|---|---|---|---|
| **Cetak** (Printing) | on | — | Off: nothing prints, whatever the package says. |
| **Cetak otomatis setelah sesi** (Print automatically) | off | — | Prints 1 strip automatically when the photo session has no package prints (for example a package with 0 strips). Packages already print their own strips. GIF/boomerang sessions never print. |
| **Maksimal salinan per tamu** (Max copies per guest) | 1 | 1–10 | Free copies per session. A guest may always print at least the package's strips; extra copies above that can be sold (see Payment). |
| **Batasi cetakan untuk acara ini** (Limit prints) | off | — | Turns on an event-wide limit. |
| **Maksimal cetakan untuk acara ini** | 0 | — | The event-wide limit (applies to reprints too). |

## Payment (tile "Pembayaran") — per event, except the merchant QRIS

| Option | Default | Limits | Recommended | What it does |
|---|---|---|---|---|
| **Pembayaran**: Gratis / QRIS (dikonfirmasi staf) / QRIS gateway (nanti) | Gratis | — | QRIS for paid events | The gateway option is greyed out in V1. With QRIS a note says staff must confirm every payment. |
| **Harga GIF / boomerang** | Rp 25.000 | 1.000 – 100.000.000 | — | Only shown when GIF/boomerang are switched on. Photo sessions use package prices. |
| **Harga per cetak tambahan** (Price per extra print; 0 = not sold) | 0 | 0 – 100.000.000 | 0 or e.g. Rp 10.000 | Copies above "Maksimal salinan per tamu" can be bought at this price on the review screen. |
| **Batas waktu pembayaran** (Payment time limit) | 300 s | 60–900 s | 180–300 s | After this the payment expires and the booth returns to idle. |
| **Jendela konfirmasi cepat** (Quick-confirm window) | 0 s | 0–120 s | 60 s at busy events | After one PIN-confirmed payment, more can be confirmed without the PIN for this many seconds. 0 = always ask. |
| **Tampilkan harga di tombol mulai** | on | — | — | **Has no effect in V1** (prices show on the package cards whenever payment is QRIS). |
| **Terima voucher** (Accept vouchers) | off | — | on if you sell vouchers | Shows "Saya punya voucher" on the payment screen. |
| **Masukkan nominal ke dalam QR** (Put the amount in the QR) | off | — | Test first | Guests don't type the amount. Some wallet apps reject edited codes: test with GoPay, OVO, DANA, ShopeePay and a bank app first. |

### Merchant QRIS (this device)

**Impor dari gambar** (Import from image) or **Tempel teks QRIS** (Paste QRIS text). The app reads the code, shows "Pakai QRIS ini? Merchant: … Kota: …" and stores it encrypted. Changing it needs the PIN and is logged. If the image has no readable QR: "Tidak ada kode QR pada gambar itu. Coba foto yang lebih tajam dan lurus."

### Vouchers

| Option | Default | What it does |
|---|---|---|
| **Jumlah kode** (Number of codes) | 10 | How many codes to generate. |
| **Pemakaian per kode** (Uses per code) | 1 | How often one code works. |
| **Cetak gratis per kode** (0 = untuk satu sesi) | 0 | 0 = the code pays for a whole session. More than 0 = the code pays for that many extra prints. |
| **Berlaku selama hari** (0 = tanpa batas) | 0 | Expiry in days. |
| **Buat kode** (Generate codes) | — | Codes look like `ABCD-EFGH`. |
| **Ekspor CSV** / **Lembar QR (PDF)** | — | Export the codes, or a printable sheet of QR codes. |

Each code shows its kind, expiry and "sisa n dari m" (n of m left).

## Records (tab "Catatan") — per event

| Part | What it does |
|---|---|
| **Akhir acara** → Laporan acara / Cadangkan acara ini | Opens the report and the backup. |
| **Media acara** → **Buka daftar media** | Browse, share, print and delete photos. |
| **Catatan berbagi dan cetak** | Every print and QR record with its status (Menunggu, Mencetak, Terkirim, Gagal, Tidak pasti, Dibatalkan). Failed prints have **Coba lagi**. |
| **Pembayaran dan ringkasan harian** | Per day: sessions, QRIS count and amount, vouchers, free, total, cancelled/expired, refunds, manual confirmations. Lists open and latest payments. |
| **Ekspor CSV** | `shares.csv` and `payments.csv` through the share sheet. |
| **Hapus semua catatan acara ini** | Deletes the share and payment records (PIN). Blocked while a payment is open. Export first. |

## Survey & consent (tile "Survei & Persetujuan") — per event

| Option | Default | What it does |
|---|---|---|
| **Minta tamu menyetujui** (Ask guests to agree) | off | Shows the consent screen after the last photo. Guests who don't agree have their photos deleted. |
| **Teks pernyataan** (Disclaimer text) | empty → default text | The text guests agree to. |
| **Minta tanda tangan** (Ask for a signature) | off | A finger signature; it can be printed on layouts with a signature field. |
| **Tampilkan survei** (Show the survey) | off | Up to 10 questions after the last photo. |
| Questions: **Pertanyaan**, **Pilihan ganda / Teks bebas**, **Wajib**, choices | new question: Yes/No choices | Reorder with Naikkan/Turunkan. A multiple-choice question needs at least one choice. |
| **Ekspor jawaban (CSV)** | — | All answers of this event. |

## Gallery & display (tile "Galeri & Tampilan") — per event

| Option | Default | What it does |
|---|---|---|
| **Yang dilihat tamu** (What guests see): Layout cetak, Foto tunggal, GIF, Boomerang, Video | all on except single photos | Which kinds appear in the guest gallery and slideshows. At least one stays on. |
| **Rentang waktu** (How far back): Semua / 1, 3, 6, 12, 24 jam terakhir | Semua (everything) | Only show recent items. |
| **n dtk per slide** | 5 s | 2–60 s; for slideshow mode. |
| **Tombol galeri di layar sambutan** | off | Same as the gallery button on the Idle screen. |
| **Mulai mode slideshow** | — | Starts the full-screen slideshow. To leave: press and hold the top-right corner and enter the PIN. |

"Cast ke TV (Google Cast) belum tersedia di versi ini."

## Kiosk & PIN (tile "Kiosk & PIN") — per device

| Option | Default | What it does |
|---|---|---|
| **PIN staf** → Buat PIN / Ganti PIN | not set | 4–8 digits. You get an 8-character recovery code once. Changing the PIN asks the current PIN. |
| **Mode kios** status | — | "Kios aktif", "Booth terkunci, tetapi layar tidak disematkan", or "Kios tidak aktif". |
| **Keluar dari mode kios** | — | Asks the PIN again, stops screen pinning and unlocks. |
| **Kunci lagi** (Lock again) | — | Locks, pins the screen and returns to the idle screen. |
| **Mode uji** (Test mode) | **on in this (debug) build** | Locks without pinning so you can leave the app while testing. **Turn off for real events.** |
| **Buka pengaturan sematkan layar** | — | Opens Android's screen-pinning settings. Turn on pinning and "Ask for PIN before unpinning". |
| **Opsi aplikasi layar utama…** (Home app options) | not offered | Optionally make Snapsi the tablet's home app (with undo instructions). |

## About (tile "Tentang") — per device

| Part | What it does |
|---|---|
| **Nama perangkat** (Device name) | Default "Booth-XXXX". Appears in exports. |
| **ID perangkat** + **Salin** | A unique id kept even after a reset. |
| Version, build date, **Lisensi sumber terbuka** | — |
| **Bahasa** (Language): Sistem / Bahasa Indonesia / English | Default Indonesian. |
| **Mulai setelah perangkat menyala ulang** (Start after reboot) | Default off. Newer Android versions may block this unless Snapsi is the home app. |
| **Penyimpanan** | Free space, layouts and images, and per event: media size, sessions, prints waiting, open payments. **Hapus foto** per event (PIN). |
| **Ekspor acara** | A `.boothevent` file with settings, imported layouts and images (no photos). Option: include share and payment records. |
| **Impor .boothevent** | Import; if the event exists: **Ganti** (Replace) or **Impor salinan** (Import a copy). |
| **Ekspor diagnostik** | A zip with logs and device info (no secrets) for support. |
| **Kosongkan antrean cetak** | Cancels all waiting prints. |
| **Reset data aplikasi** | Deletes everything except the device id (PIN, two confirmations). See [Backup and Reset](05%20Features/Backup%20and%20Reset.md). |
| **Update aplikasi** (App update, 1.1.0) | Current version, **Terakhir dicek** (last checked), status (Sudah versi terbaru / Update x.y.z tersedia + what's new / Mengunduh… / Siap dipasang / a problem), **Cek update** and **Update sekarang**. Switches **Cek update otomatis** and **Download otomatis kalau ada update** (both on). See *Updating Snapsi* below. |

The support line is a placeholder: "Tautan syarat dan kebijakan privasi akan ditambahkan di sini."

---

## Hidden corner and quick menu

During an event the booth is in kiosk mode and shows only guest screens. To reach the staff functions:

1. Tap the **top-right corner** (about 72 dp, over the snapsi logo) **3 times within 1.5 seconds**.
2. Enter the **PIN**.
3. The **Menu cepat staf** (Staff quick menu) opens.

This works on every guest screen: idle, layout, package, payment, camera, review, printing, download QR, play again, gallery and slideshow.

| Item | What it does |
|---|---|
| **Konfirmasi pembayaran** (n menunggu) | Lists waiting payments; **Konfirmasi lunas** marks one as paid and starts the quick-confirm window. The guest's payment screen moves on within about a second. |
| **Masalah printer** | Each open print with **Coba lagi** (Retry) or **Batalkan cetak**. "Tidak ada masalah • n cetakan terbuka" when all is fine. |
| **Ganti rol kertas** (≈ n strips left) | Starts counting a new roll from zero. |
| **Cetak ulang strip terakhir** (Reprint last strip) | Prints the newest strip once more. Free, logged as "reprint". It counts in "strips printed" and in paper used, not in revenue. The event print limit still applies. Messages: "Strip terakhir dikirim ke printer", "Belum ada strip untuk dicetak ulang", "Gagal mengantre cetak ulang…". |
| **Istirahat sebentar** (Short break) | Shows the pause screen. Tap + PIN to go back to the idle screen. |
| **Buka dasbor** (Open dashboard) | Opens the staff screens. Screen pinning stays on; **mulai booth** returns to the guests. |
| **Keluar kiosk** (Exit kiosk) | Stops screen pinning, unlocks and opens the dashboard. |

## Staff jobs during an event

### Confirming a payment

1. The guest scans the QRIS and pays in their app.
2. Check the success screen on their phone **or** your merchant app (amount, merchant name, time).
3. Tap **Sudah bayar (staf)** on the tablet → PIN (skipped inside the quick-confirm window) → optionally type the last 4 characters of the reference → **Konfirmasi lunas**.

Or use the quick menu → **Konfirmasi pembayaran**.

A static QRIS can't be checked automatically. Always check before confirming. Every confirmation is logged with the time and how it was confirmed.

### Reprinting

Quick menu → **Cetak ulang strip terakhir** (the newest strip). For an older strip: dashboard → **Media acara** → open the session → **Cetak**. Each session allows **Maks cetak ulang staf per sesi** staff reprints (default 2, Printer screen).

### Updating Snapsi (1.1.0)

1. Before or after an event (not during one): when the dashboard shows **Update x.y.z tersedia**, tap **Update** (or Settings → About → **Cek update**). The tablet needs internet for this; booth Wi-Fi without internet is fine the rest of the time.
2. Read what's new, tap **Update sekarang**, enter the PIN and confirm.
3. **Only the first time on a tablet:** Snapsi explains that Android must allow it to install updates. Tap **Buka pengaturan**, turn on **Izinkan dari sumber ini** (Allow from this source), press Back. The update continues.
4. Android may ask "Update this app?" → **Update**. Snapsi closes for a moment and opens again (or tap the notification "Snapsi diperbarui ke x.y.z"). Events, photos, layouts, records and settings stay.

The update is refused if a guest session or the booth is running, kiosk mode (screen pinning) is on, the battery is under 30 % without a charger, or prints are still waiting — the app tells you which. It also refuses any file that isn't the genuine Snapsi update (wrong size, checksum or signature). If installing fails, **Coba lagi** tries again without downloading again.

### Pausing

Quick menu → **Istirahat sebentar**. Guests see "istirahat sebentar ya!". Tap → PIN → the idle screen.

### Changing the paper roll

- Planned: quick menu → **Ganti rol kertas**, or Printer → **Gulungan baru** (takes one roll from **Stok rol cadangan**).
- Counted the paper yourself? Dashboard → tap **Sisa kertas** → **Atur kertas** → type **Sisa strip di rol ini**.
- When the counter reaches 0, the next print stops and the printing screen asks staff "Ganti rol kertas?" (after the PIN): **Rol baru dipasang** (new roll fitted, counter reset, print continues), **Cetak saja** (print anyway, the counter is only an estimate) or **Batalkan cetak**.
- If the printer itself reports "Kertas printer habis", fit a new roll; the print continues by itself (the app checks every 5 seconds). Tap Gulungan baru so the counter is right.

### Exiting kiosk

Quick menu → **Keluar kiosk**, or Kiosk & PIN → **Keluar dari mode kios**, or step 3 of **Selesai acara**.

If Android's own unpin gesture is used (hold Back + Overview), Android asks for the device PIN when "Ask for PIN before unpinning" is on.
