# GIF and Boomerang

## What it is

Two animated capture modes besides the photo strip:
- **GIF**: 4 photos one second apart, played as a loop.
- **Boomerang**: a 2-second burst played forward and back.

Guests get a GIF and an MP4 of each. Both modes are **hidden by default**.

## How it works

**In plain words.** When the modes are switched on, the layout chooser shows extra GIF and boomerang cards. The guest pays the GIF/boomerang price (not a package), poses, and gets the animation on the download page.

**Technical details.**
- `core/anim/AnimationPlan.kt`: GIF 4 frames, 1000 ms apart, 500 ms per frame in the GIF. Boomerang: 2000 ms recording at 15 fps, played forward then back. MP4: 15 fps, 3 loops, 720×960. GIF: 360×480.
- Encoding: own GIF encoder (`core/anim/GifEncoder.kt`, LZW) and MP4 through Android MediaCodec/MediaMuxer (`compose/Mp4Writer.kt`).
- Output kinds in `media`: animation (MP4), gif, boomerang, boomerangGif. Files in `files/media/<event>/animations`.
- Visibility: `flow.animationModes` must be on; then `modes.gif` / `modes.boomerang` switch each mode. Both off by default.
- Price: `payment.pricePerSession` (default Rp 25.000, minimum 1.000) when payment is QRIS.
- The colour filter is applied to frames; the layout frame is **not**.
- Animation sessions produce no strip (no composite), so **nothing is printed** for them, even with "Cetak otomatis setelah sesi" on (`confirmSession` needs a composite). After processing the guest goes to the review screen (if on) or straight to the download QR.

## How to use it

1. Tile **Alur Tamu** → **Tampilkan GIF dan boomerang**.
2. Event editor → **Mode pemotretan** → switch on **GIF** and/or **Boomerang**.
3. Tile **Pembayaran** → **Harga GIF / boomerang**.

## Settings

| Setting | Default |
|---|---|
| Show GIF and boomerang | off |
| GIF | off |
| Boomerang | off |
| GIF / boomerang price | Rp 25,000 |

## Limits and known gaps

- No frame/logo overlay on animations.
- No video mode, slow motion or 360.
- Thermal printing of animations is not offered (the config has a `printableGif` flag with no switch).
- Not tested on a real device (MP4 encoding speed depends on the tablet).

## Troubleshooting

| Symptom | Cause | Fix |
|---|---|---|
| No GIF/boomerang cards | Animation modes or the mode switch off | Switch on both settings above. |
| "Foto Anda tidak dapat dibuat" after a GIF | Encoding failed (memory, codec) | Retry; restart the tablet. |
