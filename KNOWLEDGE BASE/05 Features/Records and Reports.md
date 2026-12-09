# Records and Reports

## What it is

Snapsi records every session, payment, print and QR share of an event, with an audit trail. The **event report** sums it up per day: sessions, revenue, strips printed, paper used and vouchers. Everything can be exported as CSV, the report also as PDF.

## How it works

**In plain words.** You don't need to keep a notebook. Each guest session, each payment (paid, expired, cancelled), each print and each download page is stored on the tablet. At the end of the event open the report, choose a day or all days, and export it.

**Technical details.**
- Tables (Room, `data/db/Entities.kt`):
    - `session`: state inProgress / completed / cancelled, mode, layout, package (id, name, price, prints), retake count, times.
    - `payment_record`: mode free / staticQris / dynamicQris / voucher; status pending / paid / expired / cancelled / needsRefund / refunded; amount; item (session or extra print); package name and prints; who confirmed; reference note.
    - `share_record`: channel print or offlineQr; status pending / inProgress / sent / failed / uncertain / cancelled; copies; downloads; progress; "media deleted" flag.
    - `print_usage`: sheets and paper length per print job (also test prints and reprints).
    - `record_event`: the audit trail (every status change with time, actor and reason).
    - `voucher`, `share_token`, `survey_answer`.
- Report (`core/report/EventReport.kt`): completed and cancelled sessions by mode; revenue = sum of **paid** payment amounts, by package and by payment type (QRIS / voucher / free / gateway); refunds listed apart and not in revenue; strips printed = sum of `print_usage` sheets (includes reprints); paper used; vouchers used and distinct codes. Day filter in the tablet's time zone.
- Exports: Records CSV = `shares.csv` + `payments.csv` (UTF-8, opens in spreadsheet apps) through the share sheet; report CSV and a multi-page PDF summary.
- Dashboard "today" numbers come from the same report.

## How to use it

- Dashboard tile **Laporan** (or the rail **Laporan**): choose a day or **Semua hari**, read the numbers, **Ekspor CSV** or **Ekspor ringkasan PDF**.
- Settings → tab **Catatan**: per-record status and retry for failed prints, open payments, daily summary, **Ekspor CSV**, **Hapus semua catatan acara ini**.
- The end-of-event **Backup** includes all record CSVs.

## Settings

None. Records are always kept.

## Limits and known gaps

- Records are per tablet; there is no combined report across several booths.
- Revenue is what staff confirmed. With static QRIS, compare with your merchant app statement.
- No refund screen; statuses needsRefund/refunded can't be set from the app UI.
- Reprints count as strips printed (and paper), not as sales.
- If the tablet clock is wrong, times are wrong; the start-up warns "Jam perangkat tampaknya salah".

## Troubleshooting

| Symptom | Cause | Fix |
|---|---|---|
| Revenue lower than expected | Payments left pending/expired, or vouchers (Rp 0) | Check open payments in Catatan; confirm the paid ones. |
| "Strips printed" higher than sold | Reprints and extra copies | Expected; see print records. |
| Can't delete records | A payment is still open | Confirm or cancel it first. |
| Dates/times wrong | Device clock | Fix the tablet's date and time (automatic time). |
