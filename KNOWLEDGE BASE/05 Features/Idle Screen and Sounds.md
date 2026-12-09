# Idle Screen and Sounds

## What it is

The **idle screen** is what the booth shows between guests: it attracts people and starts a session on a tap. **Sounds** are the countdown voice, the shutter click and the idle music.

## How it works

**In plain words.** Choose one of three looks per event: a looping video (default), the live camera picture, or a slideshow of the latest strips. Add a title, a subtitle, a "touch the screen to start" pill and a backdrop picture if you like. While idle, music can play. During the countdown a voice says "Siap? Tiga… dua… satu!".

**Technical details.**
- Route `WELCOME` (`ui/welcome/WelcomeScreen.kt`). `idle.mode`: VIDEO (default), LIVE_CAMERA, SLIDESHOW.
    - VIDEO: the event's MP4 (`eventfiles/<event>/`), muted, looping, filling the screen. No file → the snapsi logo on red.
    - LIVE_CAMERA: CameraX preview.
    - SLIDESHOW: `slideshowItems` = media that pass the Display filter (types + time window), newest first, up to 40; each shown `welcome.idleSlideshowSec` seconds (default 60; stored minimum 15). No items → backdrop image, else the logo.
- Overlays: `welcome.title`, `welcome.subtitle`, `welcome.attract` pill, `welcome.showGalleryButton`, backdrop (`welcome.backdrop`, `fillScreen`).
- Start triggers: tap anywhere; volume keys (`triggers.volumeKeys`, on); motion (`triggers.motion`, off; gyroscope; sensitivity 0.5; cooldown 5 s; `motionMode` = first mode).
- The idle screen also starts the download server and warms up the printer. A red staff banner shows printer problems.
- Sounds (`sound/SoundEngine.kt`): countdown voice from a recorded file (MP3/M4A/WAV, started 4 s before the shot) or Android text-to-speech in Indonesian or English. "Siap?" only when the countdown is 4 s or longer. If no Indonesian TTS voice is installed, English is used and the Sound screen warns. Every sound is best-effort: failures are logged, never shown to guests.
- Idle music (`sound/IdleMusic.kt`): loops the event's MP3 while the idle screen is shown and the app is in front; stops when a guest starts.
- Files are stored per event in `files/eventfiles/<eventId>/`.

## How to use it

- Tile **Layar Idle & Suara** → choose the mode, title, subtitle, pill, gallery button, backdrop and the video (**Pilih video MP4**).
- Tab **Suara** (next to it in the Settings tab list) → sounds, voice, music.

## Settings

| Setting | Default | Limits |
|---|---|---|
| Idle mode | Video | Video / Live camera / Slideshow |
| Seconds per photo (slideshow) | 60 s | field 3–600; stored 15–3600 |
| Title / Subtitle | empty | — |
| "sentuh layar untuk mulai" pill | on | — |
| Gallery button | off | — |
| Backdrop show / fill | off / on | — |
| Sounds on | on | — |
| Voice and shutter volume | 80 | 0–100 |
| Speak the countdown | on | — |
| Voice language | Indonesian | Indonesian / English |
| Recorded voice file | none (TTS) | MP3/M4A/WAV ~4 s |
| Shutter sound | on | — |
| Idle music | on (needs a file) | — |
| Music volume | 40 | 0–100 |
| Volume keys start | on | — |
| Motion start | off | sensitivity 50 % |

## Limits and known gaps

- The help text under the idle video still says "only the word Snapsi" is shown without a video; V1 shows the logo.
- The "liveCamera" flag in older configs is ignored; V1 uses the idle mode.
- Videos and music are not included in a `.boothevent` export (they are in the end-of-event backup).
- Text-to-speech quality depends on the tablet.

## Troubleshooting

| Symptom | Cause | Fix |
|---|---|---|
| Voice speaks English though Indonesian is chosen | No Indonesian TTS voice | Android Settings → Text-to-speech → install Indonesian (Google TTS), or use a recorded file. |
| No sound at all | Sounds off, tablet muted, or volume 0 | Check **Suara aktif** and the tablet volume. |
| Music doesn't play | No MP3 chosen, music off | Pick an MP3 and switch music on. |
| Video shows the logo | No video, or it can't be played | Pick an MP4 (H.264). |
| Slideshow shows the logo | No photos yet, or the Display filter hides them | Take a session; check Galeri & Tampilan types and time window. |
| Sessions start by themselves | Motion start too sensitive, or a remote/volume key pressed | Lower sensitivity or switch motion off. |
