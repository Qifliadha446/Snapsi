# Backup and Reset

## What it is

- **Backup**: one zip file with everything of the active event: photos, strips, GIFs, signatures, layouts, idle video, music, voice file and all records.
- **Event export/import** (`.boothevent`): the event's setup, to copy it to another tablet.
- **Diagnostics export**: logs for support.
- **Delete photos**: free space after the backup.
- **Reset**: wipe the app back to a fresh install.

## How it works

**In plain words.** After an event, save the backup to a USB drive, Google Drive or a folder; then you may delete the photos from the tablet. To prepare a second tablet, export the event and import it there. Reset deletes everything and starts the wizard again.

**Technical details.**
- Backup (`data/repo/BackupRepository.kt`, `core/backup/BackupZip.kt`). File name `snapsi-backup-<event>-<yyyy-MM-dd>.zip`. Contents:
    - `media/` – originals, composites, animations, signatures, thumbnails of the event;
    - `layouts/<id>/` – the event's layouts;
    - `eventfiles/` – idle video, music, voice file;
    - `records/` – `sessions.csv`, `media.csv`, `print_usage.csv`, `vouchers.csv`, `survey.csv` (if answers exist), `shares.csv`, `payments.csv`, `report.csv`;
    - `event.json` (the settings) and `README.txt`.
    - Photos are stored without recompression. Progress is shown; **Batal** stops it and the partial file is not usable.
    - **Simpan ke…** writes through the Android file picker (USB, Drive, folder). **Bagikan…** makes a copy in the app cache first (needs free space).
- Event export (`core/bundle/EventBundle.kt`): `.boothevent` with the settings, imported layouts and images; optional share and payment records. **No photos, idle video, music or voice files.** Import offers **Ganti** (replace) or **Impor salinan** (copy) when the event exists.
- Diagnostics (`DataManager.exportDiagnostics`): zip with `info.json` (device, app version, settings without secrets) and the logs.
- Delete photos (`DataManager.deleteEventMedia`): deletes the event's media rows, sessions and share tokens, marks share records "foto dihapus" and deletes `files/media/<event>/`. Payment records and print usage stay, so the report's revenue stays.
- Reset (`DataManager.resetAll`): sets a "reset pending" flag (an interrupted reset finishes at the next start), clears **all tables**, deletes `media/`, `assets/`, `layouts/`, the cache and the logs, then clears the settings **except the device id**. The app returns to the splash screen and the wizard.

## How to use it

| Task | Where |
|---|---|
| Backup | Dashboard tile **Backup**, or **Selesai acara** step 2 → **Simpan ke…** |
| Export / import event | Tentang → **Ekspor acara** / **Impor .boothevent** |
| Diagnostics | Tentang → **Ekspor diagnostik** (also offered on the start-up "Masalah penyimpanan" screen) |
| Delete photos | **Selesai acara** step 4, or Tentang → Penyimpanan → **Hapus foto** (PIN) |
| Reset | Tentang → **Reset data aplikasi** → warning (shows unexported records) → PIN → confirm |

## Settings

| Setting | Default |
|---|---|
| Include share and payment records (event export) | off |

## Limits and known gaps

- **Gallery copies stay.** Photos copied to `Pictures/Snapsi/<event>` are not removed by "Hapus foto", "Hapus sesi", a declined consent, the guest's "Hapus" or a reset. Delete them in the Gallery app.
- **Event files stay after a reset.** `resetAll` does not delete `files/eventfiles/` (idle videos, music, voice files). They take space but are not reachable from the app afterwards. Uninstalling the app or clearing its storage removes them.
- No automatic or scheduled backup; no cloud backup.
- A backup can't be restored into the app (it is for keeping and handing over photos, not for import).
- Android's own app backup is off (`allowBackup="false"`).

## Troubleshooting

| Symptom | Cause | Fix |
|---|---|---|
| "Ruang kosong di tablet tidak cukup untuk salinan" | Share needs a temporary copy | Use **Simpan ke…**. |
| "Pencadangan dibatalkan…" | Cancelled or the target was removed | Start again; don't unplug the USB drive. |
| Reset warns about unexported records | Records not exported since last export | Catatan → Ekspor CSV first. |
| Imported event shows "ada gambar yang hilang" | Missing assets in the file | Export again from the source tablet. |
