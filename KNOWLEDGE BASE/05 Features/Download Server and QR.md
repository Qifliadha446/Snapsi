# Download Server and QR

## What it is

Guests download their photos to their own phone by scanning a QR code. The tablet itself serves the photos over the local Wi-Fi. **No internet is needed.**

## How it works

**In plain words.** The tablet runs a tiny web server. The download screen shows two QR codes: the first joins the guest's phone to the booth's Wi-Fi, the second opens a page with that guest's photos and download buttons. The link works for 24 hours by default and only shows that one session.

**Technical details.**
- Server: `core/http/ShareServer.kt` on a plain `ServerSocket`, started by `server/OfflineShareService.kt` when the idle screen opens (if `sharing.offlineQr` is on).
- Port: 8080, else 8081–8099, else one chosen by Android. The address is the tablet's LAN IP (`server/NetworkInfo.kt`).
- Routes: `/` (welcome), `/health`, `/s/<token>` (the session page), `/s/<token>/f/<n>` (file), `/s/<token>/t/<n>` (thumbnail), `/s/<token>/d/<n>` (download), `/test` and `/test/f` (test page with a sample photo).
- Tokens: random, stored in `share_token`, valid `sharing.offlineLinkHours` (default 24 h, 1–336). An expired or unknown token shows a message page.
- The page lists, in order: strip, GIFs, MP4s, single photos. It has a swipeable carousel, "n dari total", "Download this photo" and "Download all". Labels follow the app language (Indonesian or English).
- Downloads are counted per session (`share_record.downloads`).
- The Wi-Fi QR uses the standard `WIFI:T:…;S:…;P:…;H:…;;` format (`core/qr/WifiQr.kt`) from the device settings (SSID, security WPA/WEP/open, password stored encrypted, hidden flag). It is shown only when the Wi-Fi name (and password if needed) is set.
- The server stops 10 minutes after the app goes to the background, when the event is closed, and on reset.
- The QR on the printed strip (built-in layout) uses the same offline link.

## How to use it

1. Connect the tablet to the booth Wi-Fi (router or hotspot).
2. Tile **Wi-Fi & Download** → fill in the Wi-Fi name (**Pakai nama Wi-Fi saat ini**), security, password → **Simpan**.
3. **QR uji** → scan with a phone on the same Wi-Fi; the sample photo must open.
4. The readiness check "Wi-Fi dan tes unduh" also tests this.

## Settings

| Setting | Default | Scope |
|---|---|---|
| Wi-Fi name, security, password, hidden | empty, WPA, empty, off | device |
| Offline QR download | on | event |
| Download link valid for | 24 h (1–336) | event |
| Sharing screen title | "simpan fotomu" | event |
| Download QR screen time | 30 s (10–600) | event |

## Limits and known gaps

- Phones must be on the **same network** as the tablet. Some phones leave a Wi-Fi without internet automatically or warn "no internet"; guests must stay connected.
- Plain HTTP (no HTTPS) on the local network; links are long random tokens and expire.
- Many guests downloading at once share the tablet's Wi-Fi speed.
- Links stop working when the server stops (app closed for more than 10 minutes, event closed), even if not expired.
- No online sharing (email, WhatsApp, online QR) in V1.
- Client-isolation ("AP isolation") on some routers blocks phone-to-tablet traffic. Not tested.

## Troubleshooting

| Symptom | Cause | Fix |
|---|---|---|
| QR screen says "Booth tidak terhubung ke Wi-Fi…" | Tablet not on Wi-Fi | Connect the tablet to the booth Wi-Fi. |
| "Server unduhan tidak dapat dijalankan" | Port problem | Restart the app; check Wi-Fi & Download → status. |
| Phone can't open the page | Phone on mobile data or another Wi-Fi; router isolation | Scan the Wi-Fi QR first; switch off mobile data; turn off AP/client isolation on the router. |
| Wi-Fi QR missing | Wi-Fi name not saved | Fill in Wi-Fi & Download → Simpan. |
| "Pakai nama Wi-Fi saat ini" fails | Location permission or location off | Allow location or type the name. |
| Link says expired | Older than the link validity | Raise "Tautan unduhan berlaku selama". |
