# Processing and Filters

## What it is

**Processing** turns the guest's photos into the finished strip (and, for GIF/boomerang, into the animation). **Filters** change the colour look of the result.

## How it works

**In plain words.** After the last photo the guest sees "Sedang membuat foto Anda…". The app places each photo into its slot of the layout, adds the frame, texts, date and QR code, and saves one image: the strip. That strip is printed and offered for download. If the review screen is on and guests may choose a filter, they can switch between Normal, Hitam putih (black and white), Sepia, Kontras tinggi (high contrast) and Film pudar (faded film); the strip is rebuilt with the new filter.

**Technical details.**
- `compose/SessionProcessor.kt` + `compose/Compositor.kt` render the layout's layers in order (`specs/F09-layout-format.md`, normative rendering algorithm). Photos are centre-cropped to fill their slot (or fitted, per layer `fit`).
- The output is a JPEG 95 composite plus a 400 px thumbnail in `files/media/<event>/composites` and `thumbs`.
- Out of memory: the render is retried once at 75 % scale; if it fails again the guest sees "Foto Anda tidak dapat dibuat".
- Field layers are filled from the event (name, date, couple names, hashtag, custom text), the session (id, file name), survey answers and the consent signature.
- The QR layer gets the session's offline download link when the download server is running.
- Filters (`core/filter/PhotoFilter.kt`): NONE, BW, SEPIA, HIGH_CONTRAST, FADED, applied as colour matrices. The event default is `capture.filter`; guests choose only when `capture.guestFilterChoice` is on **and** the review screen is on. A filter change re-renders the composite (`AppContainer.applyFilter`).
- GIF/boomerang frames get the same colour filter (`compose/AnimationMaker.kt`).
- Each shot is registered twice in `media`, as `original` and `single` (the same file, D32).
- Gallery publishing (`compose/GalleryPublisher.kt`) of the strip, the single photos and any animations happens when the guest leaves the review step (after any filter change), into `Pictures/Snapsi/<event name>`, if "Simpan foto ke galeri perangkat" is on.
- For printing, the strip is converted to black and white separately (see [Thermal Printing](Thermal%20Printing%20and%20Paper%20Counter.md)); colour filters therefore change prints only a little.

## How to use it

- Default filter: **Alur Tamu** → **Filter foto (bawaan acara)**.
- Let guests choose: switch on **Layar tinjau / ulang foto** and **Tamu boleh memilih filter**.

## Settings

| Setting | Default |
|---|---|
| Filter foto (bawaan acara) | Normal |
| Tamu boleh memilih filter | off |
| Layar tinjau / ulang foto (needed for guest choice) | off |
| Simpan foto ke galeri perangkat | on |

## Limits and known gaps

- No beauty filter, stickers, AR props or background removal.
- Thermal prints are always dithered black and white, whatever the filter.
- Filters are global for the strip; they can't be set per photo.

## Troubleshooting

| Symptom | Cause | Fix |
|---|---|---|
| "Foto Anda tidak dapat dibuat" | Out of memory or a broken layout | Try again; restart the app; check the layout with Periksa acara. Very large layouts (over 3000 px high) use more memory. |
| Processing takes long | Big layout and 4000 px photos on a slow tablet | Use 576 px-wide thermal layouts. |
| Texts on the strip are empty | Fields not filled in | Layout & Frame → Teks di strip. |
