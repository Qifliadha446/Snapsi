# Troubleshooting and FAQ

Each problem is written as **symptom → cause → fix**. Screen messages are quoted in Indonesian (the default language). To reach the staff screens during an event: tap the top-right corner 3 times quickly → PIN → quick menu.

> Versi Bahasa Indonesia: [09 Troubleshooting and FAQ (ID)](09%20Troubleshooting%20and%20FAQ%20%28ID%29.md)

**First aid for anything:** run the readiness check (dashboard → **Cek**), fix the red rows, and if the problem stays, export diagnostics (Tentang → **Ekspor diagnostik**) and send the zip to support.

## Printer

### Printer not connecting

| Symptom | Cause | Fix |
|---|---|---|
| "Printer tidak terhubung — apakah sudah menyala dan dalam jangkauan?" | Printer off, battery empty, too far, or connected to another phone | Switch the printer on, charge it, put it within 1–2 m, switch off Bluetooth on other phones that paired with it. Then **Coba lagi** (quick menu → Masalah printer). |
| "Bluetooth mati" | Tablet Bluetooth off | Printer screen → **Nyalakan Bluetooth**. |
| "Printer belum diatur (atau tidak lagi dipasangkan)" | No printer chosen, or the pairing was removed | Android Settings → Bluetooth → pair again (PIN 0000 or 1234) → Snapsi Printer → choose it. |
| "Izinkan akses Bluetooth" / "Perangkat di sekitar" | Permission missing | Tap **Izinkan akses Bluetooth**, or Android Settings → Apps → Snapsi → Permissions → Nearby devices. |
| Printer not in the list | Not paired in Android | **Buka pengaturan Bluetooth** and pair it first. |
| Readiness "Printer terhubung" stays red | Printer didn't answer within 10 s | Switch the printer off and on; check again. |

### Garbled or half prints

| Symptom | Cause | Fix |
|---|---|---|
| Print stops half way, or random lines/characters | Data sent faster than the printer can take | Printer → **Pengaturan pengiriman lanjutan**: **Ukuran potongan** 512 (or 256), **Jeda antar potongan** 50 ms, **Jeda antar pita** 100–200 ms. Test print again. |
| Image shifted or cut off on the right | Wrong paper width | Set **80 mm (576 titik)** or **58 mm (384 titik)** to match the printer. |
| Very narrow print | 58 mm set on an 80 mm printer | Set 80 mm. |
| Too dark, faces black | Tuning | Raise **Kecerahan** (e.g. 20) or **Gamma** (1.8); try **Atkinson**. |
| Too light, faded | Tuning, old paper, low battery | Lower brightness, raise contrast; new paper; charge the printer. |
| Paper not cut | No cutter or cutter off | Switch **Potong setiap selesai cetak** on; printers without a cutter: tear by hand. |
| "Printer tidak merespons — periksa hasil cetaknya" | Data sent but no answer (status "Tidak pasti") | Look whether it printed before retrying, to avoid a double print. |

### Paper out

| Symptom | Cause | Fix |
|---|---|---|
| "Kertas printer habis" | The printer reports no paper | Fit a new roll. Printing continues by itself within ~5 s. Then quick menu → **Ganti rol kertas** so the counter starts from zero. |
| Printing screen asks staff "Ganti rol kertas?" | The app's counter reached 0 strips | Fitted a new roll → **Rol baru dipasang**. Still paper on the roll → **Cetak saja** (the counter is an estimate). |
| Counter runs out much too early/late | Wrong roll length or feed | Printer → Gulungan kertas: set **Panjang gulungan** (e.g. 30 m) and **Kertas lebih per strip**. |
| Readiness "Sisa kertas" red | Counter at 0 | **perbaiki** → Rol baru dipasang, or set the roll length. |

## Downloads and Wi-Fi

### QR download page doesn't open

| Symptom | Cause | Fix |
|---|---|---|
| Phone shows "can't reach site" / times out | Phone not on the booth Wi-Fi (on mobile data or another network) | Guest scans the **Wi-Fi QR** first, waits until connected, then scans the photo QR. Switch mobile data off if the phone keeps using it. |
| Works on some phones, not others | Phone leaves the Wi-Fi because it "has no internet" | On the phone, tap "Stay connected" / "Keep Wi-Fi". |
| Never works, even the **QR uji** | Router blocks devices from talking to each other ("AP/client isolation", "guest network") | Turn off isolation, or use a normal (non-guest) network or a phone hotspot. |
| QR screen says "Booth tidak terhubung ke Wi-Fi…" | Tablet not on Wi-Fi | Connect the tablet to the booth Wi-Fi. |
| "Server unduhan tidak dapat dijalankan" | Server failed to start | Restart the app. Check Wi-Fi & Download → status "Berjalan di http://…". |
| Page says the link expired | Link older than the validity | Raise **Tautan unduhan berlaku selama**; old links can't be renewed. |
| Links stopped working after the event | Server stops when the event is closed or the app is in the background for 10 minutes | Expected. Hand over photos from the backup. |

### Guest phone can't join the Wi-Fi

| Symptom | Cause | Fix |
|---|---|---|
| No Wi-Fi QR on the screen | Wi-Fi name not saved | Wi-Fi & Download → fill in the name (and password) → **Simpan**. |
| Phone says wrong password | Password or security type wrong | Check the password and **Keamanan** (WPA/WEP/Terbuka). Check the **Pratinjau QR Wi-Fi**. |
| Phone camera doesn't offer to join | Old phone without Wi-Fi QR support | Guest types the network name and password shown under the QR. |
| Hidden network not found | Hidden SSID | Switch **Jaringan tersembunyi** on. |
| "Nama Wi-Fi tidak dapat dibaca" | Location permission or location off | Type the name, or allow location. |

## Camera

| Symptom | Cause | Fix |
|---|---|---|
| "Perlu akses kamera" | Permission not given | **Izinkan kamera**. If "Akses kamera dimatikan" → **Buka pengaturan aplikasi** → Permissions → Camera → Allow. |
| "Masalah kamera" | Camera busy or failed | **Coba lagi**. Close other camera apps. Restart the tablet. |
| "Foto tidak dapat diambil" | Shot failed twice | **Coba lagi**; restart if it repeats. |
| Wrong camera (back instead of front) | Lens setting | Tile **Kamera** → choose the lens. |
| "Sesi dijeda" | The app was interrupted | **Lanjutkan** (continue), **Mulai lagi** or **Batal**. |
| "Sesi terputus" at start-up | The app stopped during a session | Staff: **Lanjutkan** or **Buang**. |
| Dark photos | Poor light | Add light in front of the guests; keep **Kilatan layar** on. |
| Faces cut off on the strip | Slot shape differs from the camera's 4:3 | Use slots close to 4:3 (see 06). |

## Kiosk and PIN

### Stuck in kiosk

| Symptom | Cause | Fix |
|---|---|---|
| Can't leave the guest screens | Kiosk is on (as intended) | Top-right corner 3× quickly → PIN → **Keluar kiosk**. |
| The corner doesn't react | Taps too slow or not in the corner | 3 taps within 1.5 seconds on the top-right corner (over the snapsi logo). |
| Screen is still pinned after the app closed | Android pinning | Hold **Back + Overview** (or follow Android's unpin hint) and enter the tablet's PIN. |
| Slideshow can't be left | — | Press and hold the top-right corner → PIN. |
| Pause screen | — | Tap → PIN. |

### Guests can leave the app

| Cause | Fix |
|---|---|
| **Mode uji** (Test mode) is on — the default in this debug build | Kiosk & PIN → switch Mode uji off; start the booth again. |
| Pinning was declined | Start the booth again and confirm pinning. |
| Android unpin gesture without PIN | Android Settings → Security → App pinning → "Ask for PIN before unpinning". |

### Forgotten PIN

1. On the PIN pad tap **Lupa PIN?**.
2. Enter the **recovery code** (8 characters, shown once when the PIN was made).
3. Set a new PIN; you get a new recovery code.

Both lost: the only way is Android Settings → Apps → Snapsi → Storage → **Clear storage**. This deletes **all** events, photos and records (gallery copies stay). Back up first if you can still reach the staff screens.

Too many wrong PINs: after 5 wrong tries the PIN pad is blocked for 30 s, then longer each time (max 5 minutes). Wait.

## Sound

### Indonesian voice missing

| Symptom | Cause | Fix |
|---|---|---|
| Countdown is spoken in English; the Suara screen says "Tablet ini tidak punya suara text-to-speech Bahasa Indonesia" | No Indonesian TTS voice installed | Android Settings → System → Languages → Text-to-speech → Google Speech Services → install **Indonesian**. Or Suara → **Pakai file rekaman** with a recorded "Siap? Tiga, dua, satu!" (about 4 s). |
| No voice at all | Voice or sounds off, tablet muted | Suara → **Suara aktif** and **Ucapkan hitung mundur** on; raise the tablet volume. **Uji hitung mundur**. |
| "Siap?" not spoken | Countdown shorter than 4 s | Expected; set 4 s or more. |
| No idle music | No MP3 set, or music off | Suara → **Pilih MP3** and switch music on. |

## Storage full

| Symptom | Cause | Fix |
|---|---|---|
| Start-up: "Penyimpanan hampir penuh (kurang dari 200 MB tersisa)" | Little space left | Back up finished events, then delete their photos. |
| Guest sees "Penyimpanan tidak cukup" | Less than 50 MB free | Staff: Tentang → Penyimpanan → **Hapus foto** of old events (after a backup). |
| Readiness "Penyimpanan kosong" red | Less than 1 GB free | **perbaiki** opens the media list; delete old sessions or events. |
| Space doesn't come back after deleting | Gallery copies in `Pictures/Snapsi` and idle videos stay | Delete the `Pictures/Snapsi/<event>` folders in the Gallery app; remove unused idle videos. |
| "Masalah penyimpanan — Snapsi tidak dapat membuka datanya" | Database can't be opened | **Ekspor diagnostik** for support, **Coba lagi**, or **Reset data aplikasi** (PIN; deletes everything). |

## Payments

| Symptom | Cause | Fix |
|---|---|---|
| Guest paid but the booth still waits | Static QRIS can't be checked automatically | Check the guest's success screen/merchant app → **Sudah bayar (staf)** or quick menu → **Konfirmasi pembayaran**. |
| "QR pembayaran belum diatur" | No merchant QRIS | Pembayaran → **Impor dari gambar**. |
| Wallet app rejects the QR | Amount in QR not accepted | Switch **Masukkan nominal ke dalam QR** off. |
| Payment screen returned to idle | Time limit reached (default 5 min) | Raise **Batas waktu pembayaran**. |
| Confirming each payment with the PIN is slow | — | Set **Jendela konfirmasi cepat** to 60 s. |

## Other

| Symptom | Cause | Fix |
|---|---|---|
| "Jam perangkat tampaknya salah" | Tablet date/time wrong | Android Settings → Date & time → automatic. |
| "Acara belum lengkap: ada gambar yang hilang" | Image file missing | Event editor → **Periksa acara**; import the image again. |
| "layout tidak dapat dimuat" | Damaged layout | Import the layout again. |
| "Diperbarui ke …" after an update | New version installed | Do a test print. |
| Settings say "Tidak ada acara yang berjalan" | No active event | Choose or create an event. |
| App doesn't start after a reboot | Auto-start off or blocked | Tentang → **Mulai setelah perangkat menyala ulang**; newer Android may require Snapsi as the home app. |

## FAQ

**Does the booth need internet?** No. Everything works offline. Guests need to join the booth's Wi-Fi for downloads; that Wi-Fi doesn't need internet.

**Can the tablet check QRIS payments by itself?** Not in V1. A static QRIS can't report payments; staff confirm. Automatic checking (dynamic QRIS through a gateway such as Midtrans) is planned for Stage 3.

**Are reprints counted as sales?** No. Staff reprints are free and logged; they count in "strips printed" and paper used, not in revenue.

**How long do download links work?** 24 hours by default (1–336 h), and only while the booth app runs on the same network.

**Can I use two printers or a photo printer?** Not in V1. One Bluetooth thermal printer. Wi-Fi photo printers are planned for Stage 2.

**Where are the photos after the event?** On the tablet (in the app and, by default, in the Gallery under `Pictures/Snapsi/<event>`) and in the backup zip you saved.

**Does deleting photos in Snapsi delete them from the Gallery?** No. Delete the `Pictures/Snapsi/<event>` folder in the Gallery app yourself.

**Can guests choose English?** No; staff choose the app language for the whole booth.

**Can a session start without paying by pressing the volume key?** No. The volume key starts the flow; payment is never skipped.

**What if the tablet restarts during an event?** If the booth was locked it returns to the idle screen; an interrupted session can be resumed or discarded by staff.
