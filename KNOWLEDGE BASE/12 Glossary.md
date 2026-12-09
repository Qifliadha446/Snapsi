# Glossary

Terms used in the app and in this knowledge base. Indonesian screen words are in brackets.

| Term | Meaning |
|---|---|
| **Active event** (Acara aktif) | The one event the booth is running now. All sessions and records go to it. |
| **Animation modes** | GIF and boomerang. Hidden unless "Tampilkan GIF dan boomerang" is on. |
| **Asset** | An image file (backdrop, frame) stored once by its SHA-256 hash and linked to events. |
| **Audit trail** | The `record_event` table: every status change of a payment, print or share with time, actor and reason. |
| **Backdrop** (Gambar latar) | A background picture for the idle screen. |
| **Backup** | One zip with all photos, layouts, event files and record CSVs of the active event. |
| **Boomerang** | A 2-second burst played forward and back; delivered as GIF and MP4. |
| **`.boothevent`** | Export file of an event's settings, imported layouts and images (no photos). |
| **`.boothlayout`** | Snapsi's layout file: a ZIP with `layout.json`, `thumbnail.png` and assets. |
| **Built-in layout** (bawaan) | One of the three layouts shipped with the app; the 3-shot thermal strip is the default. |
| **Chunk / band** | Printing terms: the strip is sent in bands of rows (default 128), each split into chunks of bytes (default 1024) with short pauses. |
| **Clean-room** | Building the app only from our own specs (`specs/`), without looking at another app's code or resources. |
| **Composite** | The finished strip image: photos placed into the layout with frame, texts and QR. |
| **Consent / disclaimer** (Pernyataan persetujuan) | Optional screen after the photos where guests agree to your text, optionally with a signature. |
| **Countdown** (Hitung mundur) | Seconds before each photo (default 5). |
| **Dashboard** (Beranda / dasbor) | The staff home screen. |
| **Device settings** | Settings that belong to the tablet, not to an event: printer, Wi-Fi, QRIS, PIN, camera, language, kiosk. |
| **Dithering** | Turning grey tones into patterns of black dots for the thermal printer. Options: Floyd–Steinberg (default), Atkinson, threshold. |
| **Download server** (Server unduhan) | The small web server on the tablet that serves guests' photos over the local Wi-Fi. |
| **ESC/POS** | The command language of receipt printers. |
| **Event** (Acara) | One job (wedding, party). Holds its own settings, sessions and records. |
| **Event files** | Idle video, music and voice files of an event (`files/eventfiles/<event>/`). |
| **Extra print** (Cetak tambahan) | A copy beyond the package and the free copies; can be sold at a set price. |
| **Field** | A layout layer filled in per session: date, event name, couple names, hashtag, survey answer, signature… |
| **Filter** | Colour look: Normal, Hitam putih, Sepia, Kontras tinggi, Film pudar. |
| **Frame import** (Impor gambar bingkai) | Making a layout from a JPG/PNG frame with the slot editor. |
| **Gallery copy** | A copy of a strip/photo/GIF in the tablet's `Pictures/Snapsi/<event>` folder. |
| **GIF mode** | 4 photos one second apart, played as a loop; delivered as GIF and MP4. |
| **Guest flow** (Alur tamu) | The fixed order of guest screens: idle → layout → package → payment → camera → (consent/survey) → processing → (review) → printing → download QR → play again. |
| **Guest gallery** | Optional screen where guests browse earlier sessions. |
| **Hidden corner** | The top-right area of guest screens; 3 quick taps + PIN open the staff quick menu. |
| **Idle screen** (Layar idle / layar diam) | What the booth shows between guests: video, live camera or slideshow. |
| **Kiosk mode** (Mode kios) | The booth locked to guest screens with Android screen pinning. |
| **Layout** | The design of the printed strip: size, photo slots, frame, texts, QR. |
| **Layer** | One element of a layout: photo, image, text, shape, field or qr. |
| **Media** | Any file of a session: original, single, strip, GIF, MP4. |
| **Offline QR** | Download QR that works over local Wi-Fi without internet. |
| **Package** (Paket) | What a guest buys: name, price and number of strips printed (1–3 packages per event). |
| **Paper counter** | The estimate of paper left on the roll, from the length of everything printed. |
| **Pause screen** (Istirahat sebentar) | Screen shown during a staff break; tap + PIN to resume. |
| **Payment record** | One payment attempt: free, QRIS, voucher; pending, paid, expired, cancelled. |
| **PIN** | The staff code (4–8 digits) that protects staff actions. |
| **Play again** (Mau foto lagi?) | Screen after the download QR offering another session. |
| **Print queue** (Antrean cetak) | The list of prints waiting, printing or failed. |
| **Processing** | Building the strip (and animation) after the last photo. |
| **QRIS** | Indonesia's national QR payment standard; one QR works with all wallets and bank apps. |
| **Quick-confirm window** (Jendela konfirmasi cepat) | Seconds after a PIN-confirmed payment during which more payments can be confirmed without the PIN. |
| **Quick menu** (Menu cepat staf) | Staff menu opened from the hidden corner: confirm payment, printer, paper roll, reprint, pause, dashboard, exit kiosk. |
| **Readiness** (Kesiapan) | The check of printer, test print, paper, Wi-Fi, camera, storage and battery before starting. |
| **Recovery code** (Kode pemulihan) | 8-character code shown once when the PIN is set; resets a forgotten PIN. |
| **Reprint** (Cetak ulang) | A free staff print of the last strip; counted as a strip printed, not as a sale. |
| **Retake** (Foto ulang) | Taking the session's photos again from the review screen (default 1 per session). |
| **Review** (Layar tinjau) | Optional screen showing the strip before printing, with filters and retake. |
| **Roll empty** | The state when the paper counter reaches 0; staff confirm a new roll or print anyway. |
| **Screen pinning** | Android feature that keeps one app on screen until unpinned. |
| **Session** (Sesi) | One guest's turn: from choosing a layout to the end. Has a state: in progress, completed, cancelled. |
| **Share record** | A print or QR share of a session with its status. |
| **Share token** | The random part of a download link; expires after the link validity. |
| **Single photo** (Foto tunggal) | One photo of a session on its own (the same file as the original). |
| **Slideshow mode** | Full-screen loop of recent photos started by staff. |
| **Slot** | A box in a layout where one photo goes. Slot count = number of photos. |
| **SPP** | Bluetooth Serial Port Profile, used to talk to the printer. |
| **Static QRIS** | A fixed merchant QR (sticker). It can't report payments, so staff confirm. |
| **Dynamic QRIS** | A QR made per payment by a gateway, which reports payment automatically (planned, Stage 3). |
| **Strip** | The printed photo strip (the composite). |
| **Survey** (Survei) | Optional questions after the photos (max 10). |
| **Test mode** (Mode uji) | Kiosk locks without pinning, for testing. On by default in debug builds. |
| **Test print** (Uji cetak) | A test page to check the printer; needed once a day for a green readiness row. |
| **Thermal printer** | A printer that prints with heat on special paper; black only. |
| **Tuning** | Printer image settings: brightness, contrast, gamma, dithering. |
| **Voucher** | A code `XXXX-XXXX` that pays for a session or for extra prints. |
| **Wizard** | The first-run setup: language, permissions, PIN, printer, Wi-Fi, QRIS. |
| **Wi-Fi QR** | A QR that joins a phone to the booth's Wi-Fi network. |
