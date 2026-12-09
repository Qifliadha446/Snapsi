# Layouts and Frame Import

## What it is

A **layout** decides what the printed strip looks like: its size, where each photo goes, the frame artwork, texts, date and the download QR. Guests choose one layout per session. Snapsi ships three built-in thermal layouts; more can be imported as `.boothlayout` files or made from a frame image inside the app.

## How it works

**In plain words.** A layout has numbered **photo slots**. The number of slots is the number of photos the guest takes. After the last photo, the app fills each slot with its photo (cropped to fill), adds the frame, the texts and the QR, and saves the strip. That strip is what prints and what guests download.

**Technical details.**
- Format: our own `.boothlayout` (zip with `layout.json`, `thumbnail.png` and `assets/`), specified in `specs/F09-layout-format.md`, parsed in `core/layout/LayoutParser.kt`, imported by `core/layout/LayoutPackage.kt` (max 50 MB, max 200 files, zip-slip checked).
- Layer types: photo, image, text, shape, field, qr. Field sources: date, datetime, eventName, sessionId, fileName, surveyAnswer, signature, coupleNames, hashtag, customText.
- Photo count = the distinct shot numbers in photo layers; they must run 1…N without gaps.
- Built-ins (`core/layout/BuiltInLayouts.kt`): "Thermal strip, 3 shots" (576×1960 px, default), "Thermal, 1 photo" (576×1040), "Thermal grid, 4 shots" (576×1000). All 203 dpi.
- Installed layouts are stored in `files/layouts/<layoutId>/`. The event keeps an ordered list of layout ids (`layouts.layoutIds`); empty = the built-in 3-shot strip.
- The layout screen shows the most-used layout of the event as **"paling favorit"**.
- Frame import (`core/frame/FrameTemplate.kt`, `ui/frame/FrameEditorScreen.kt`): JPG/PNG up to 8,000 px, scaled to the printer width (576 px for 80 mm). Photo count 1–4 (default 3). Slots snap to an 8 px grid; minimum slot size 32 px. **Deteksi area transparan** finds up to 4 transparent areas (alpha below 128, at least 1 % of the frame). A JPG or an opaque PNG goes **under** the photos; a PNG with transparency goes **on top** of the photos. The result is a normal layout (203 dpi, media 80mm, tags thermal + frame).

## How to use it

1. Tile **Layout & Frame**.
2. Tick the layouts guests may choose; reorder with **Naikkan / Turunkan**.
3. To add: **Impor .boothlayout** (from a USB drive, Downloads or a shared folder) or **Impor gambar bingkai**.
4. In the frame editor: **Pilih JPG / PNG** → set **Nama layout** and **Jumlah foto** → **Deteksi area transparan** or drag the boxes (drag the round corner to resize, or type exact values) → check **Pratinjau thermal** → **Simpan sebagai layout**. The new layout is added to the active event.
5. Fill in **Teks di strip** (title, couple names, hashtag, extra text, date format) and look at **Pratinjau**.

The designer's guide is [06 Layouts and Frame Templates](../06%20Layouts%20and%20Frame%20Templates.md).

## Settings

| Setting | Default | Where |
|---|---|---|
| Layouts for this event | none ticked → built-in 3-shot strip | Layout & Frame |
| Text on the strip (title, couple names, hashtag, extra text) | empty | Layout & Frame → Teks di strip |
| Date format | layout's own | Layout & Frame → Teks di strip |

## Limits and known gaps

- The layout chooser is **always** shown, even with one layout (the help text on the Layouts screen says it is skipped; it isn't).
- Up to 3 cards per page on the chooser; more pages with arrows.
- Frame import supports 1–4 photos.
- Layouts whose width is not 576 (or 384) px are scaled to the printer width, with a warning. Height above 3000 px also warns.
- GIF and boomerang outputs don't use the layout's frame.
- Built-in layouts can't be edited or deleted.

## Troubleshooting

| Symptom | Cause | Fix |
|---|---|---|
| "Impor gagal" with a reason | The file breaks a rule (missing `layout.json`/`thumbnail.png`, shots not 1…N, missing asset, too large) | Fix the file; see the rules in 06. |
| "Gambar ini tidak bisa dibaca (JPG atau PNG hingga 8.000 px)" | Wrong format or too big | Export as JPG/PNG, max 8,000 px. |
| "Tidak ditemukan area transparan yang cukup besar untuk foto" | The PNG has no transparent windows | Draw the slots by hand, or export the PNG with transparent holes. |
| Guest sees "Layout tidak dapat dimuat" | The layout's files are damaged | Event editor → Periksa acara; import again. |
| Photos look cut off | Slot proportions differ from the camera (4:3) | Photos are centre-cropped to fill; make slots closer to 4:3. |
