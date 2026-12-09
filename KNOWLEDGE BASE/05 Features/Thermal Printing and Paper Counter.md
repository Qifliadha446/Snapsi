# Thermal Printing and Paper Counter

## What it is

Snapsi prints strips on an **80 mm Bluetooth thermal receipt printer** (ESC/POS), 576 dots wide at 203 dpi. 58 mm printers (384 dots) are also supported. A **paper counter** estimates how much of the roll is left.

## How it works

**In plain words.** When a session ends, the package's strips go into a print queue. The app connects to the printer over Bluetooth, turns the strip into black dots, sends it in small pieces and cuts the paper. Problems (no paper, printer off) pause the queue and ask staff for help. The counter adds the length of every strip printed; when the roll is "empty" by the count, staff confirm a new roll.

**Technical details.**
- Device setting: one printer slot (`core/print/PrinterSlot.kt`): address, name, paper width (576 or 384 dots), cutter (on), tuning.
- Link: Bluetooth Classic SPP socket (`printing/BluetoothPrinterLink.kt`), connect timeout 8 s, held open while the event runs. Warm-up connects when the idle screen opens.
- Image pipeline (`core/print/ThermalImage.kt`): scale to the paper width → grey → brightness / contrast / gamma → dithering (Floyd–Steinberg, Atkinson or threshold) → packed 1-bit rows.
- Sending (`core/print/EscPos.kt`): `GS v 0` raster bands of 128 rows, written in chunks of 1024 bytes with 20 ms between chunks and 50 ms after each band; then `ESC d 5` (feed) and `GS V 66 0` (partial cut) if the cutter is on. Paper status is read back (paper out / near end).
- Queue (`printing/PrintQueue.kt`): one worker; records in `share_record` (channel print). Statuses: pending, inProgress, sent, failed, uncertain, cancelled. Retries after 1, 2, 4, 8 s, then every 15 s; **failed** after 10 attempts or 30 minutes. Runs as a foreground service with a "printing" notification (`PrintForegroundService`).
- Paper out from the printer: the queue holds and re-checks every 5 s.
- Limits (`core/print/PrintRules.kt`): copies per session = max(`maxCopiesPerGuest`, package prints) + paid extra copies; optional event limit (`limitPrints`, `maxPrintsPerEvent`). Staff reprints bypass the per-guest limit, not the event limit.
- Paper counter (`core/print/PaperRoll.kt`): 8 dots per mm. Each sent job (and each test print) adds strip length + feed (default 15 mm) to `paperUsedMm`. Strips left = remaining / (last strip length, or 245 mm if unknown, + feed). Low warning under 15 strips. At 0 the next print is held with error `ROLL_EMPTY` for up to 30 minutes until staff choose **Rol baru dipasang**, **Cetak saja** or **Batalkan cetak**.
- Usage records: table `print_usage` (sheets, paperMm). Reports count strips printed from it; reprints are included.

## How to use it

1. Pair the printer in Android Bluetooth (PIN often 0000 or 1234).
2. Tile **Printer** → choose it → **Uji cetak**. The ruler should reach both edges; the grey steps should differ.
3. Set the paper width and the cutter.
4. Tune quality if needed (brightness, contrast, gamma, dithering) and look at **Pratinjau**.
5. Set **Panjang gulungan** to your roll length; tap **Gulungan baru** with every new roll.

## Settings

| Setting | Default | Range |
|---|---|---|
| Paper width | 80 mm (576 dots) | 80 / 58 mm |
| Cut after each print | on | — |
| Brightness | 10 | −50…50 |
| Contrast | 1.1 | 0.5–2.0 |
| Gamma | 1.6 | 1.0–2.2 |
| Dithering | Floyd–Steinberg | Floyd–Steinberg / Atkinson / Threshold |
| Rows per band | 128 | — |
| Chunk size | 1024 bytes | — |
| Pause between chunks | 20 ms | — |
| Pause between bands | 50 ms | — |
| Roll length | 30 m | 1–500 m |
| Feed per strip | 15 mm | 0–100 mm |
| Printing (event) | on | — |
| Print automatically (event) | off | — |
| Max copies per guest (event) | 1 | 1–10 |
| Limit prints / max prints (event) | off / 0 | — |

## Limits and known gaps

- One printer only; no Wi-Fi/IPP photo printers (Stage 2).
- Bluetooth Low Energy printers are not supported (only classic SPP).
- The paper counter is an estimate; it doesn't know the real roll.
- Black and white only.
- Not tested yet with a real printer model; the advanced sending defaults may need tuning per model.

## Troubleshooting

| Symptom | Cause | Fix |
|---|---|---|
| "Printer tidak terhubung — apakah sudah menyala dan dalam jangkauan?" | Printer off, out of range or connected to another phone | Switch it on, bring it close, disconnect other devices, **Coba lagi**. |
| "Bluetooth mati" | Bluetooth off | **Nyalakan Bluetooth**. |
| "Printer belum diatur (atau tidak lagi dipasangkan)" | No printer chosen or unpaired | Pair again, choose it under Printer. |
| "Izinkan akses Bluetooth" | Nearby devices permission missing | Allow it. |
| Prints stop half way or come out garbled | Data sent too fast | Lower the chunk size (e.g. 512) and raise the pauses (e.g. 50 / 100 ms). |
| Too dark / faces black | Tuning | Raise brightness or gamma; try Atkinson. |
| Too narrow, or cut off on the right | Wrong paper width | Set 80 mm or 58 mm to match the printer. |
| "Kertas printer habis" | Paper out | Fit a roll; printing resumes within ~5 s; tap Gulungan baru. |
| "Ganti rol kertas?" while paper is still there | Counter reached 0 | **Cetak saja**, and check the roll length setting. |
| "Printer tidak merespons — periksa hasil cetaknya" | No answer after sending (status uncertain) | Check whether it printed before retrying, to avoid a double print. |
