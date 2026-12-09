# Payment and Vouchers

## What it is

Guests pay before the camera starts. V1 supports three ways: **free**, **static QRIS confirmed by staff**, and **vouchers**. Automatic payment checking through a gateway is planned (Stage 3).

## How it works

**In plain words.** With QRIS, the screen shows your merchant QRIS code and the amount. The guest scans it with any wallet or bank app and pays. A static QRIS can't tell the tablet that money arrived, so **staff check the guest's phone or the merchant app and tap "Sudah bayar (staf)"**. Vouchers are codes you hand out; a guest types the code instead of paying.

**Technical details.**
- Mode `payment.mode`: `OFF` (Gratis), `STATIC_QRIS`, `DYNAMIC_QRIS` (shown as "QRIS gateway (nanti)", disabled).
- The merchant QRIS payload is a device setting, encrypted with an Android Keystore key (`SecretBox`, `qrisSealed`). It is validated (`core/qris/Qris.kt`: EMVCo TLV, CRC, national id `ID.CO.QRIS.WWW`). Changing it needs the PIN and is logged with the old and new merchant name.
- **Put the amount in the QR** (`embedAmount`) writes tag 54 and switches the QR to dynamic with a new CRC. Some wallets reject such codes.
- `PaymentProvider` interface (`core/payment/PaymentProvider.kt`): `start`, `status`, `cancel`, `needsStaffConfirm`, `pollIntervalMs`. V1 uses `StaticQrisProvider`. `AppContainer.paymentProvider(event)` is where a gateway provider would be plugged in.
- Records: table `payment_record`. Modes free, staticQris, dynamicQris, voucher. Statuses pending → paid / expired / cancelled; needsRefund, refunded exist for records. Every change is written to `record_event` (audit).
- A **pending** record is created when the payment screen opens. Timeout (`payment.timeoutSec`, default 300 s) → expired. Back/cancel → cancelled.
- Staff confirm: PIN (always asked, even when unlocked) unless inside the **quick-confirm window** (`quickConfirmSec`, default 0 = always ask), then an optional reference note, then paid with `confirmedBy`.
- The quick menu lists pending payments; the payment screen polls its record every second and moves on when it becomes paid.
- Free packages (price 0) and free mode create a paid record with amount 0 and mode free.
- Vouchers (`core/voucher/Vouchers.kt`, table `voucher`): 8 characters shown as `XXXX-XXXX`, generated with a secure random generator, unique per event. Uses per code, optional expiry in days, kind **session** (prints = 0) or **prints** (pays for that many extra prints). A redeemed voucher creates a paid record with amount 0 and mode voucher. 3 wrong codes within a minute block the field for the rest of that minute.
- Revenue in reports = the sum of **paid** records (QRIS amounts; vouchers and free are 0).

## How to use it

1. Tile **Pembayaran** → **Pembayaran: QRIS (dikonfirmasi staf)**.
2. Under **QRIS merchant (perangkat ini)**: **Impor dari gambar** (photo or screenshot of the sticker) or **Tempel teks QRIS** → check the merchant name and city → **Simpan**.
3. Set **Batas waktu pembayaran** and, for busy events, **Jendela konfirmasi cepat** (e.g. 60 s).
4. Optional: **Terima voucher**, then under **Voucher** set the number, uses, prints and validity → **Buat kode** → **Ekspor CSV** or **Lembar QR (PDF)** to hand them out.
5. During the event confirm each payment (payment screen or quick menu).

## Settings

| Setting | Default | Limits | Scope |
|---|---|---|---|
| Payment mode | Gratis | — | event |
| GIF / boomerang price | Rp 25,000 | ≥ 1,000 | event |
| Price per extra print | 0 (not sold) | 0–100,000,000 | event |
| Payment time limit | 300 s | 60–900 s | event |
| Quick-confirm window | 0 s | 0–120 s | event |
| Show the price on the start buttons | on | — | event (**no effect in V1**) |
| Accept vouchers | off | — | event |
| Put the amount in the QR | off | — | event |
| Merchant QRIS | none | — | device |
| Voucher form: number / uses / prints / days | 10 / 1 / 0 / 0 | — | per batch |

## Limits and known gaps

- **No automatic verification** with a static QRIS. Staff must check every payment. Fraud risk: a fake success screen. Check the amount, merchant name and time, or the merchant app.
- No refund button. Refunds are handled outside the app; records have refund statuses but no screen to set them.
- The gateway option (Midtrans dynamic QRIS) is not built; it needs a server (`specs/BACKEND-NEEDS.md` §12).
- The QRIS can't be scanned with the camera; use an image or pasted text.
- Vouchers live on one tablet; they are not shared between tablets.

## Troubleshooting

| Symptom | Cause | Fix |
|---|---|---|
| Guest sees "QR pembayaran belum diatur" | No merchant QRIS stored | Pembayaran → Impor dari gambar. Meanwhile staff can confirm or use vouchers. |
| "Tidak ada kode QR pada gambar itu" | Blurry or skewed photo | Use a sharp, straight screenshot from the merchant app. |
| Wallet app says the code is invalid | Amount in QR is on and the wallet rejects edited codes | Switch **Masukkan nominal ke dalam QR** off. |
| Payment screen went back to idle | Time limit reached | Raise the time limit; the record is "expired". |
| "Kode ini sudah dipakai" | Voucher uses are used up | Give a new code. |
| "Kode ini tidak bisa dipakai di sini" | A prints-voucher used for a session (or the other way round) | Use the right kind of code. |
| "Kode tidak valid" | Typo, or a code from another event | Check the code and the event. |
| Voucher field blocked | 3 wrong codes within a minute | Wait for the minute to end. |
