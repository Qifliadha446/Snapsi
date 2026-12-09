# Events

## What it is

An **event** is one job: a wedding, a party, a market day. Every guest session belongs to an event. The event holds its own settings: layouts, packages and prices, payment mode, idle screen, sounds, guest-flow options, survey and consent, texts on the strip. Exactly one event is **active** at a time; the booth always runs the active event.

## How it works

**In plain words.** You create an event, set it up once, and make it active. Everything guests do is recorded under that event, so reports, backups and photo deletion work per event. When the event is over you close it; the photos and records stay on the tablet until you delete them.

**Technical details.**
- Table `event` (Room, `data/db/Entities.kt`). The per-event configuration is stored as JSON (`EventConfig`, `core/event/EventConfig.kt`, `settingsVersion = 1`). Every read and every update passes through `EventConfig.sanitised()`, which clamps values to their allowed ranges.
- If the JSON can't be read, the defaults are used ("fell back") and the start-up reports it.
- The active event id is a device setting (`activeEventId` in DataStore `device_settings`).
- Images (backdrop, frame images) are stored once in `files/assets/` by their SHA-256 hash and linked to events in `event_asset`.
- The wizard creates the first event, "Acara pertama" (My first event), when there is none.
- `closeEvent()` (end-of-event "Tutup acara") clears the active event, stops the download server and disconnects the printer.

## How to use it

| Task | Where |
|---|---|
| Create | Dashboard → **Ganti** → **Acara baru**, or tile **Acara** → "+" / **Buat acara pertama** |
| Make active | Tile **Acara** → tap the event card, or Dashboard → **Ganti** |
| Edit | Tile **Acara** → pencil icon; or Settings → tab **Acara** (edits the active event) |
| Duplicate | Tile **Acara** → copy icon. Copies the settings and image links; not photos or records. Name "<name> (salinan)". |
| Delete | Tile **Acara** → delete icon. Optional: **Hapus juga foto dan catatannya**. Blocked while a payment is open. |
| Check files | Event editor → **Periksa acara** → **Periksa sekarang** |
| Move to another tablet | Tentang → **Ekspor acara** / **Impor .boothevent** (see [Backup and Reset](Backup%20and%20Reset.md)) |
| End | Dashboard → **Selesai acara** → **Tutup acara** |

## Settings

| Setting | Default | Notes |
|---|---|---|
| Nama acara | "Acara pertama" from the wizard, or as typed | Also the gallery folder name `Pictures/Snapsi/<name>`. |
| Tanggal acara | not set | ISO date. Shown on the dashboard. |
| Teks khusus di strip | empty | The `{custom}` text field. |
| Gambar latar | none | Show (off by default), fill the screen (on). |

All other per-event settings are listed in the [Staff Guide](../04%20Staff%20Guide.md).

## Limits and known gaps

- One active event per tablet. There is no scheduling or automatic switching by date.
- The event date is informational; reports use the day each session happened.
- A `.boothevent` export contains settings, imported layouts and images, but **not** photos, idle videos, music or voice files.
- No per-event colour/theme settings in V1.

## Troubleshooting

| Symptom | Cause | Fix |
|---|---|---|
| Start-up says "Acara belum lengkap: ada gambar yang hilang" | An image file is missing or damaged | Event editor → Periksa acara; import the image again. |
| "Acara belum lengkap: belum ada mode pemotretan yang aktif" | All capture modes are off | Switch on **Foto** under Mode pemotretan. |
| "Catatan tidak dapat dihapus selama masih ada pembayaran yang terbuka" | A payment is still pending | Confirm or cancel it (quick menu or Catatan), then delete. |
| Settings screens say "Tidak ada acara yang berjalan" | No active event | Choose or create an event. |
