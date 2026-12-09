# Camera and Capture

## What it is

The camera screen takes the photos for the chosen layout: one photo per photo slot, each with a countdown.

## How it works

**In plain words.** The guest sees themselves on screen. Before each photo they tap (or it runs automatically), a countdown runs, the screen flashes and the photo is taken. After the last photo the app builds the strip.

**Technical details.**
- CameraX (`camera/CaptureEngine.kt`): Preview + ImageCapture in maximise-quality mode, the highest 4:3 resolution. The lens comes from the device setting `cameraId` (default: the front camera). Each physical lens is listed where the device exposes it.
- Stills are saved upright and **unmirrored** as JPEG 90, long edge at most 4000 px, plus a 400 px thumbnail, in `files/media/<event>/originals` and `thumbs`.
- Countdown ticks every 100 ms. Delays: `capture.firstDelaySec` (5 s), `capture.betweenDelaySec` (5 s), `capture.displaySec` (2 s).
- `capture.shotTrigger`: TAP (default) or AUTO. In TAP mode a 45-second wait auto-starts the countdown.
- A volume key acts as the tap (also from a Bluetooth remote shutter).
- Storage rule: capture needs at least **50 MB** free.
- A failed shot is retried once automatically; then the guest sees an error with **Coba lagi**.
- Interruption (app left, crash): the session is kept; the guest sees "Sesi dijeda — n dari m foto sudah diambil" with **Lanjutkan / Mulai lagi / Batal**. After a crash the splash screen offers staff **Lanjutkan / Buang** ("Sesi terputus").
- Frame overlay (`capture.slotOverlay`): the whole camera image with the current slot framed, using the slot's proportions (`core/capture/SlotFrame.kt`).
- After the last shot: optional consent/survey gate, then processing.

## How to use it

- Choose the lens: tile **Kamera**.
- Timings and trigger: tile **Alur Tamu** → **Waktu pemotretan**.
- Flash, shutter sound, overlay, default filter: same section.
- Volume-key start / motion start: event editor → **Mulai tanpa sentuh**.

## Settings

| Setting | Default | Limits |
|---|---|---|
| Lens | Front camera | device setting |
| Shot trigger | Tap for each shot | Tap / Automatic |
| Countdown before the first photo | 5 s | 0–30 s |
| Countdown between photos | 5 s | 0–30 s |
| Show each photo for | 2 s | 0–10 s |
| Screen flash | on | — |
| Shutter sound | on | — |
| Frame overlay | on | — |
| Save photos to the gallery | on | — |
| Volume buttons start a session | on | — |
| Motion start | off (sensitivity 50 %, cooldown 5 s) | — |

## Limits and known gaps

- No video mode in V1.
- No DSLR or external flash support; a USB camera works only if Android lists it as a camera.
- Behaviour on real tablets (lens list, flash brightness, speed) is not yet tested.

## Troubleshooting

| Symptom | Cause | Fix |
|---|---|---|
| "Perlu akses kamera" | Permission not given | Tap **Izinkan kamera**; if blocked, **Buka pengaturan aplikasi** → Permissions → Camera. |
| "Masalah kamera" | Another app holds the camera, or the camera failed | **Coba lagi**; close other camera apps; restart the tablet. |
| Wrong camera | Lens setting | Tile Kamera → choose the lens. |
| "Penyimpanan tidak cukup" | Less than 50 MB free | Delete old event photos (Tentang → Penyimpanan → Hapus foto) after a backup. |
| The live picture looks mirrored but the strip is not | Saved photos are never mirrored (by design). Whether the front-camera preview is mirrored depends on CameraX's default, not checked on a device. | — |
