# Layouts and Frame Templates

**For the designer (Rizki).** This file explains how to make frames and layouts that print well on the booth's thermal printer, and how to get them into the app. You can work in any design tool (Figma, Canva, Photoshop, Illustrator) and export a JPG or PNG; no code is needed. The `.boothlayout` format at the end is for when you want full control.

![Layout choice on a tablet](images/tablet-g02-layout.png)

*How guests see the layouts (screenshot with sample data).*

## 1. The canvas

| | 80 mm printer (standard) | 58 mm printer |
|---|---|---|
| Width | **576 px** | 384 px |
| Resolution | **203 dpi** (8 dots per mm) | 203 dpi |
| Height | free; e.g. 1,600–2,400 px (≈ 200–300 mm of paper) | free |
| Colour | Black and white output (dithered) | same |
| Background | White | White |

- Each printed pixel is one printer dot: 576 px = 72 mm of printable width.
- Paper length = height ÷ 8 mm. The built-in 3-photo strip is 1960 px ≈ **245 mm**.
- Keep strips **under 3,000 px** high (the app warns above that, and long strips use more paper and time).
- Other widths are scaled to 576 px when imported (with a warning). Designing at exactly 576 px gives the sharpest result.
- Frame images may be up to 8,000 px; they are scaled down to 576 px wide.

## 2. Photo slots

A **slot** is a box where a photo goes. The number of slots is the number of photos the guest takes (1 to 4 with frame import).

- Photos come from the tablet camera in **4:3** proportions. They are **centre-cropped to fill** the slot.
- Slots close to 4:3 landscape (e.g. **544 × 408 px**) lose the least. Square or tall slots crop more off the sides.
- Leave at least 16 px margin left and right (the built-in strip uses x = 16, width 544).
- Minimum slot size is 32 px; the frame editor snaps to an **8 px grid** (switchable).
- Slot order = photo order: slot 1 is the first photo.

## 3. JPG or PNG frame?

| Frame file | How the app uses it | Use when |
|---|---|---|
| **JPG** | The frame is drawn **under** the photos; photos are placed on top in the slots. | Simple frames: header, footer, background, slots as plain boxes. |
| **PNG without transparency** | Same as JPG (under the photos). | — |
| **PNG with transparent windows** | Photos go **under** the frame; the frame sits **on top**, so it can overlap the photo edges (rounded corners, decorations over the photo). | Decorative frames where art overlaps the photos. |

For a transparent PNG, make the windows **fully transparent** (alpha below 50 %). **Deteksi area transparan** finds the up to 4 largest transparent areas that are at least 1 % of the frame and turns them into slots.

## 4. Black-and-white printing tips

The thermal printer only prints black dots. Greys are made of dot patterns (dithering). Rules from the layout spec:

- **Strong contrast**: black text on white. Avoid light grey text; it may disappear.
- **Avoid large dark or black areas**: they print slowly, use a lot of heat and make the paper curl. Use outlines instead of filled shapes.
- **Text at least 24 px high** (≈ 3 mm). The built-in strip uses 44 px for the title, 26–28 px for small lines.
- **QR codes**: modules at least 4 px, a quiet zone (white border) of 4 modules. The built-in QR is 240 × 240 px.
- **Thin lines**: 2 px or more; 1 px lines can break up.
- **Colours become greys**. Red and green of similar brightness look the same. Check contrast by converting your design to greyscale.
- **Photos**: the printer settings (brightness 10, contrast 1.1, gamma 1.6, Floyd–Steinberg) are tuned for faces. Don't darken the area around the slots.
- Use the editor's **Tampilkan pratinjau thermal** (thermal preview) before saving: it shows the frame with the current printer tuning (grey boxes = photos).

## 5. Text that changes per event

Layouts can print texts that staff fill in per event (Layout & Frame → **Teks di strip**), so one frame works for many events:

| Staff field | Field source (`.boothlayout`) | Placeholder inside a text layer |
|---|---|---|
| Judul di strip (title) / event name | `eventName` | `{event}` |
| Nama pasangan (couple names) | `coupleNames` | `{couple}` |
| Hashtag | `hashtag` | `{hashtag}` |
| Teks tambahan (extra text) | `customText` | `{custom}` |
| Date | `date`, `datetime` | `{date}` |
| Survey answer n | `surveyAnswer` + `answerIndex` 1–10 | — |
| Signature | `signature` | — |
| Session id / file name | `sessionId`, `fileName` | — |

Frame import (section 7) makes the slots only; to add these fields, make a `.boothlayout` (section 6). The built-in "Thermal strip, 3 shots" has all of them: title, couple, hashtag, extra text, date/time and the download QR.

## 6. The `.boothlayout` format

A `.boothlayout` file is a **ZIP** with:

| Entry | Required | Notes |
|---|---|---|
| `layout.json` | yes | The layout document |
| `thumbnail.png` | yes | Preview for the chooser, about 600 px on the long edge, same proportions as the canvas |
| `assets/…` | no | Images and fonts, relative paths only |

Limits: 50 MB, 200 files, no paths outside the folder.

**`layout.json` main keys:**

| Key | Required | Notes |
|---|---|---|
| `format` | yes | `"boothlayout"` |
| `formatVersion` | yes | `1` |
| `id` | yes | A UUID; keep it the same across edits |
| `name` | yes | Shown to guests |
| `canvas` | yes | `width`, `height` (px), `dpi` (72–1200, default 300: **set 203**), `background` (default white) |
| `print.media` | no | `"80mm"` or `"58mm"` for thermal |
| `tags` | no | Add `"thermal"` |
| `layers` | yes | At least one |

**Layer types** (common keys: `id`, `type`, `x`, `y`, `w`, `h`, `rotation`, `z` (lower drawn first), `opacity`, `visible`, `shadow`):

| Type | What it is | Main keys |
|---|---|---|
| `photo` | A slot | `shot` (1…N), `fit` (`cover` default / `contain`), `focus` {x, y}, `cornerRadius`, `border` |
| `image` | A fixed graphic | `src` (e.g. `assets/frame.png`), `fit` (`stretch` default / `contain` / `cover`) |
| `text` | Fixed text | `text`, `font` {family, src, size, weight, italic}, `color`, `align`, `valign`, `autoShrink` (min 8 px) |
| `shape` | Rectangle or ellipse | `shape`, `fill`, `stroke`, `cornerRadius` |
| `field` | Text filled in per session | the text keys + `source` (see section 5), `answerIndex`, `format` (date pattern), `placeholder` |
| `qr` | QR code | `content` (`offlineLink` default / `custom` / `shareLink` – later stage), `value`, `errorCorrection` (M), `quietZone` |

**Rejected on import:** missing canvas size, no layers, duplicate layer ids, a photo layer without `shot`, shot numbers that are not 1…N without gaps, a referenced asset missing, unsafe paths.
**Accepted with a warning:** unknown layer types or keys, invalid colours, layers outside the canvas, fonts that can't load, width not 576/384, height above 3000 px.

Example (the built-in strip, shortened):

```json
{
  "format": "boothlayout",
  "formatVersion": 1,
  "id": "0c7e3a9d-58b1-4f62-a1d4-93e2b6c8f701",
  "name": "Thermal strip, 3 shots",
  "canvas": { "width": 576, "height": 1960, "dpi": 203, "background": "#FFFFFF" },
  "print": { "media": "80mm" },
  "tags": ["thermal", "strip"],
  "layers": [
    { "id": "title", "type": "field", "x": 16, "y": 16, "w": 544, "h": 72, "z": 1,
      "source": "eventName", "font": { "family": "sans-serif", "size": 44, "weight": 700 }, "color": "#000000" },
    { "id": "s1", "type": "photo", "x": 16, "y": 104, "w": 544, "h": 408, "z": 1, "shot": 1 },
    { "id": "s2", "type": "photo", "x": 16, "y": 528, "w": 544, "h": 408, "z": 1, "shot": 2 },
    { "id": "s3", "type": "photo", "x": 16, "y": 952, "w": 544, "h": 408, "z": 1, "shot": 3 },
    { "id": "qr", "type": "qr", "x": 168, "y": 1412, "w": 240, "h": 240, "z": 1,
      "content": "offlineLink", "errorCorrection": "M", "quietZone": 4 }
  ]
}
```

Full reference: `specs/F09-layout-format.md`. The built-in layouts in code: `app/src/main/java/com/snapsi/booth/core/layout/BuiltInLayouts.kt`.

## 7. Step by step: import a frame image (no code)

1. Design the frame at **576 px wide**, white background, with the photo areas left empty (JPG) or transparent (PNG).
2. Copy the file to the tablet (USB, Google Drive, Downloads).
3. Dashboard → **Layout & Frame** → **Impor gambar bingkai**.
4. **Pilih JPG / PNG** and choose the file. The app shows the type ("JPG: foto digambar di atas bingkai", "PNG dengan transparansi: foto berada di bawah bingkai") and warns if it scaled the width.
5. Type the **Nama layout** (shown to guests) and set **Jumlah foto** (1–4).
6. For a transparent PNG tap **Deteksi area transparan**. Otherwise drag each box ("Foto 1", "Foto 2", …) into place; drag the round corner to resize, or type exact pixel values. **Tempel ke grid** snaps to 8 px.
7. Tap **Tampilkan pratinjau thermal** and check contrast and text.
8. **Simpan sebagai layout**. The layout is added and ticked for the active event.
9. Make a test session and a test print. Check the photos' crop and the paper length.
10. To reuse it on another tablet: Layout & Frame → **Bagikan sebagai .boothlayout**, then **Impor .boothlayout** there.

## 8. Step by step: import a `.boothlayout`

1. Make the ZIP with `layout.json`, `thumbnail.png` and `assets/`; rename it to `name.boothlayout`.
2. Copy it to the tablet.
3. **Layout & Frame** → **Impor .boothlayout** → choose the file.
4. "Layout diimpor" or "Impor gagal" with the reason. **Lihat peringatan** lists warnings.
5. Tick it for the event and test print.

## Checklist before handing over a frame

- [ ] 576 px wide, 203 dpi, white background
- [ ] Slots close to 4:3, 16 px side margins
- [ ] No large black areas; text ≥ 24 px; lines ≥ 2 px
- [ ] Looks good in greyscale and in the thermal preview
- [ ] Space for the QR (≥ 240 px) if guests should scan it from the strip
- [ ] Test print on the real printer
