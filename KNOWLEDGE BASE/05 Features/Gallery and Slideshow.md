# Gallery and Slideshow

## What it is

- **Guest gallery**: guests browse earlier sessions on the booth and scan their QR again. Optional button on the idle screen.
- **Slideshow mode**: a full-screen loop of the latest photos, for a second screen or a quiet moment.
- **Idle slideshow**: the idle mode that shows recent strips (see [Idle Screen and Sounds](Idle%20Screen%20and%20Sounds.md)).
- **Event media** (staff): every photo of the event, with share, print and delete.

## How it works

**In plain words.** The Display settings decide which kinds of pictures guests see (strips, single photos, GIFs, boomerangs, videos) and how far back. The gallery lists sessions, newest first; a session shows its photos and download QR. The slideshow plays the newest items one by one.

**Technical details.**
- Filter: `core/display/DisplayRules.kt` with `display.prints/singles/gifs/clips/videos` and `display.lastHours` (0 = everything; 1, 3, 6, 12, 24). At least one type stays on. Only files that still exist are shown.
- Guest gallery routes `GALLERY` and `GALLERY_SESSION` (`ui/media/GuestGallery.kt`): 90 s without touch → idle. In the session pager, leaving needs a long press + PIN.
- Slideshow route `SLIDESHOW` (`ui/slideshow/`): `display.slideSec` (default 5 s, 2–60). To leave: press and hold the top-right corner and enter the PIN (the hidden 3-tap corner also works there).
- Staff media list (`ui/media/MediaScreens.kt`): filters Semua / Cetakan / Foto / GIF & boomerang; open a session; **Bagikan**, **Cetak** (limited by the event print limit), **Hapus sesi**.

## How to use it

- Tile **Galeri & Tampilan**: choose types, time window, seconds per slide, gallery button; **Mulai mode slideshow**.
- Dashboard → **Media acara** for the staff list.

## Settings

| Setting | Default | Limits |
|---|---|---|
| Print layouts | on | — |
| Single photos | off | — |
| GIFs / Boomerangs / Videos | on | — |
| How far back | Everything | 1, 3, 6, 12, 24 h |
| Seconds per slide | 5 s | 2–60 s |
| Gallery button on the idle screen | off | — |

## Limits and known gaps

- The gallery shows **all** guests' photos to anyone at the booth. Keep it off when privacy matters.
- No casting to a TV (Google Cast) in V1.
- Every shot is stored as both an "original" and a "single photo" (the same file). Single photos are off in the Display settings by default, but they **are** on the guest's download page and are copied to the device gallery when gallery saving is on.

## Troubleshooting

| Symptom | Cause | Fix |
|---|---|---|
| "Minimal satu jenis harus tetap dipilih" | Tried to switch off the last type | Keep one type on. |
| Gallery or slideshow is empty | Time window too short or types off | Set "Semua" and check the types. |
| Can't leave the slideshow | — | Press and hold the top-right corner, enter the PIN. |
