# Data and Files

Where Snapsi keeps photos, strips, records and settings on the tablet, what a backup contains, what each delete and the reset remove, and privacy notes for the owner.

Everything stays **on the tablet**. V1 has no server, no account and no cloud. Data leaves the tablet only when staff export or share it, or when a guest downloads their own photos over the booth Wi-Fi.

## Where things are stored

All app-private paths are inside the app's internal storage (`/data/data/com.snapsi.booth/`), which other apps can't read. "files/" means the app's files folder, "cache/" its cache folder.

| What | Where | Notes |
|---|---|---|
| Original photos | `files/media/<eventId>/originals/` | JPEG 90, up to 4000 px. Each also counts as a "single photo". |
| Thumbnails | `files/media/<eventId>/thumbs/` | 400 px |
| Strips (composites) | `files/media/<eventId>/composites/` | JPEG 95 |
| GIFs, MP4s | `files/media/<eventId>/animations/` | |
| Signatures | `files/media/<eventId>/signatures/sig_<session>.png` | Consent signature |
| Images (backdrops, frames) | `files/assets/<sha256>.<ext>` | Stored once, shared by events |
| Imported layouts | `files/layouts/<layoutId>/` | |
| Idle video, music, voice file | `files/eventfiles/<eventId>/` | |
| Logs | `files/logs/` | One file per day, 7 days kept. E-mail addresses and phone numbers are masked. |
| Temporary files, exports | `cache/temp/`, `cache/exports/` | Android may clear the cache. |
| Database | `snapsi.db` (Room, version 3) | Events, sessions, media list, records, vouchers, survey answers |
| Device settings | DataStore `device_settings` | Language, PIN hash, printer, Wi-Fi, paper counter, kiosk |
| **Gallery copies** | **`Pictures/Snapsi/<event name>/`** (shared storage) | Strips, single photos, GIFs and MP4s, when "Simpan foto ke galeri perangkat" is on (default **on**). Visible to any gallery app. |

Secrets: the Wi-Fi password and the merchant QRIS are encrypted with a key in the Android Keystore. The PIN and the recovery code are stored only as salted PBKDF2 hashes.

## Database tables

| Table | Holds |
|---|---|
| `event` | Event name, date, configuration (JSON) |
| `layout`, `asset`, `event_asset` | Installed layouts and images, and which event uses them |
| `session` | One row per guest session: state, mode, layout, package, retakes |
| `media` | Every file of a session (original, single, strip, GIF, MP4…) |
| `share_record` | Prints and QR shares with status and downloads |
| `payment_record` | Payments with status, amount, package, who confirmed |
| `record_event` | Audit trail of every status change |
| `print_usage` | Sheets and paper per print job |
| `voucher`, `share_token`, `survey_answer` | Voucher codes, download links, survey answers |

Details: [10 Developer Guide](10%20Developer%20Guide.md#data-model).

## What the backup contains

The end-of-event backup (`snapsi-backup-<event>-<date>.zip`) has, for the **active event**:

| Folder / file | Content |
|---|---|
| `media/` | Originals, strips, animations, signatures, thumbnails |
| `layouts/` | The event's layouts and frames |
| `eventfiles/` | Idle video, music, voice file |
| `records/` | `sessions.csv`, `media.csv`, `payments.csv`, `shares.csv`, `print_usage.csv`, `vouchers.csv`, `survey.csv` (if any), `report.csv` |
| `event.json` | The event's settings |
| `README.txt` | What is in the zip |

Not in the backup: device settings (PIN, printer, Wi-Fi, QRIS), other events, logs.

The `.boothevent` export is different: settings, imported layouts and images only (records optional), **no photos, videos, music or voice files**.

## What each delete removes

| Action | Removes | Keeps |
|---|---|---|
| Guest taps **Hapus** on the QR screen | The session's files, media rows, download link and survey answers; session marked cancelled; share records marked "media deleted" | Payment record, print usage, **gallery copies** |
| Consent declined | Same as above | Same |
| Staff **Hapus sesi** (media list) | Same as the guest's Hapus (files, media rows, link, survey answers; session cancelled) | Payment record, print usage, **gallery copies** |
| **Hapus foto acara** / Tentang → **Hapus foto** | All media rows, sessions, download links of the event and `files/media/<event>/`; share records marked "media deleted" | Payment records, print usage (so revenue in the report stays), vouchers, survey answers, `eventfiles/`, **gallery copies** |
| Delete event (without "also photos") | The event and its image links | Photos and all records stay in the database and on disk |
| Delete event **with** "Hapus juga foto dan catatannya" | Event, sessions, media, shares, payments, print usage, vouchers, links, survey answers, `files/media/<event>/` | Audit entries (`record_event`), `eventfiles/<event>/`, **gallery copies** |
| **Hapus semua catatan acara ini** | Share and payment records | Photos |
| **Reset data aplikasi** | All tables; `media/`, `assets/`, `layouts/`, cache, logs; all settings (PIN, printer, Wi-Fi, QRIS, language) | Device id, `files/eventfiles/`, **gallery copies** |
| Uninstall, or Android "Clear storage" | Everything inside the app | **Gallery copies** |

The reset screen lists what it deletes: "semua acara, foto, layout, gambar, catatan berbagi dan pembayaran, voucher, PIN, pengaturan printer dan Wi-Fi, serta QR pembayaran". It warns when records have not been exported yet. A reset interrupted halfway (power loss) finishes at the next start.

## Privacy notes for the owner

- **Gallery copies are the biggest privacy risk.** With the default setting every strip and every single photo is also saved in `Pictures/Snapsi/<event>`, where anyone with the tablet can see them and other apps with photo access can read them, and **no Snapsi delete removes them**. For private events switch "Simpan foto ke galeri perangkat" off (Alur Tamu → Waktu pemotretan), or delete the folder in the Gallery app after the backup.
- **Guest gallery and slideshow** show other guests' photos on the booth. Keep the gallery button off unless the host agrees.
- **Download links** are random and expire (24 h by default). They work only on the booth's local network while the app runs. Plain HTTP is used on that local network.
- **Consent**: if you need guests' permission to use photos, switch the consent screen on. Declining deletes the guest's photos (but not gallery copies already made — the gallery copy is made only after the consent step, so declined sessions are not copied).
- **Records** contain no guest names, phone numbers or e-mails. Payment records hold amounts, times, package names and an optional 4-character reference typed by staff. Survey answers hold what guests typed.
- **Logs** mask e-mail addresses and phone numbers; diagnostics exports leave out secrets (PIN hash, Wi-Fi password, QRIS).
- **Android backup is off** (`allowBackup="false"`): Google's device backup does not copy Snapsi data.
- **After the event**: backup → hand over the photos → delete the event photos → delete the gallery folder → check `Pictures/Snapsi` is empty.
- The About screen's terms and privacy policy links are placeholders ("akan ditambahkan di sini"). Write a privacy notice for guests before commercial use.

## Storage needs

| Check | Threshold |
|---|---|
| Readiness "Penyimpanan kosong" | ≥ 1 GB free |
| Start-up warning | < 200 MB free |
| Capture refuses to start | < 50 MB free |

A 3-photo session uses roughly a few MB (originals up to 4000 px plus the strip); this is an estimate, not measured on a device. Check Tentang → Penyimpanan for real numbers.
