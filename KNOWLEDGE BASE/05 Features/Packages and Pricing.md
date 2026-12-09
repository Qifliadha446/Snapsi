# Packages and Pricing

## What it is

A **package** is what a guest buys: a name, a price and how many strips print automatically. Each event has 1 to 3 packages. Defaults: "1 strip" Rp 15.000 (1 print), "2 strips" Rp 25.000 (2 prints), "3 strips" Rp 35.000 (3 prints).

## How it works

**In plain words.** After choosing a layout, the guest chooses a package. The price is what they pay; the number of strips is how many prints come out after the photos. A package with price 0 is free: no payment screen.

**Technical details.**
- `flow.packages` in `EventConfig` (`PricePackage`: id, name, price, prints). Sanitised: max 3 packages, prints 0–10, price 0–100,000,000.
- `core/flow/GuestFlowRules.kt` decides whether the package screen shows: photo mode and 2 or more packages. With one package it is used without asking.
- The session stores the package (`session` table: package id, name, price, prints). The payment record stores the package name and prints.
- After processing, `autoPrintCopies` queues `packagePrints` copies if printing is on and a printer is set up.
- "**paling laris**" (best seller) marks the package chosen in the most sessions of this event (any session, finished or not). Only shown with 2 or more packages.
- Prices are shown on the cards only when the payment mode is QRIS.
- GIF/boomerang sessions don't use packages; their price is **Harga GIF / boomerang** (default Rp 25.000) under Pembayaran.
- Extra prints beyond the package and the free copies can be sold at **Harga per cetak tambahan** (default 0 = not sold) from the review screen.

## How to use it

Tile **Paket & Harga**: edit names, prices and strip counts; **Tambah paket** (up to 3), **Hapus paket ini**, **Kembalikan paket bawaan**.

## Settings

| Setting | Default | Limits |
|---|---|---|
| Package name | "1 strip" / "2 strips" / "3 strips" | — |
| Price | 15,000 / 25,000 / 35,000 | 0–100,000,000 (0 = free) |
| Strips printed | 1 / 2 / 3 | 0–10 |
| Number of packages | 3 | 1–3 |
| GIF / boomerang price | 25,000 | min 1,000 (Pembayaran) |
| Price per extra print | 0 | 0–100,000,000 (Pembayaran) |

## Limits and known gaps

- Default package names are in English ("1 strip", "2 strips", "3 strips") even in Indonesian; rename them if you like.
- The setting "Tampilkan harga di tombol mulai" (show price on start buttons) has no effect in V1.
- No discounts, bundles or per-day prices.

## Troubleshooting

| Symptom | Cause | Fix |
|---|---|---|
| Guests never see the package screen | Only one package | Add a second package. |
| No prices on the cards | Payment is Gratis | Set Pembayaran to QRIS. |
| Package prints don't come out | Printing off, no printer set up, or the event print limit reached | Check Printer and the Printing section; the log says "Package prints … not queued". |
