# Kiosk and PIN

## What it is

- **Kiosk mode** keeps guests inside the booth: the screen is pinned (Android "screen pinning"), system bars are hidden and staff screens are locked.
- The **staff PIN** protects settings and staff actions. A **recovery code** resets a forgotten PIN.
- The **hidden staff corner** opens the staff quick menu from any guest screen.

## How it works

**In plain words.** "mulai booth" locks the booth and pins the screen. Guests can't leave the app. Staff reach their menu by tapping the top-right corner three times and typing the PIN. "Keluar kiosk" unpins and unlocks.

**Technical details.**
- Kiosk controller (`kiosk/`, `ui/kiosk/KioskUi.kt`): `turnOn` → if no PIN, set one first → the one-time kiosk note (shows a warning when test mode is on, and a button to Android's pinning settings) → `locked = true` and `startLockTask()` unless **test mode** is on.
- Test mode (`kioskTestMode`) defaults to `BuildConfig.DEBUG`: **on in debug builds** (like the current APK), off in release builds.
- Guest screens use `KioskWindow`: portrait, screen kept on, system bars hidden (swipe shows them briefly).
- A booth left locked returns to the idle screen after a restart (the splash routes to WELCOME when locked, otherwise to the dashboard).
- Start after reboot (`autoStart`, off): `BootReceiver` opens the app after boot; newer Android may block this unless Snapsi is the home app.
- Home app option: an activity-alias `HomeAlias` (disabled by default) can be enabled so Snapsi can be chosen as the launcher; the screen explains how to undo it.
- PIN (`core/pin/PinHasher.kt`): 4–8 digits, salted PBKDF2-HMAC-SHA256, 120,000 iterations. Recovery code: 8 characters from `23456789ABCDEFGHJKMNPQRSTUVWXYZ`, hashed the same way, shown once.
- Wrong PIN policy (`core/pin/PinAttemptPolicy.kt`): warning from the 4th wrong try; after 5 wrong tries blocked for 30 s, doubling each time, at most 5 minutes.
- PIN gate (`ui/pin/PinUi.kt`): actions run without a PIN when no PIN is set or the booth is unlocked; "forced" actions always ask (payment confirm, hidden corner, pause, printer fix, change PIN, QRIS change, delete photos/records, reset).
- Hidden corner (`ui/staff/QuickMenu.kt`): 72 dp in the top-right on all guest routes; 3 taps within 1.5 s → PIN → quick menu.

## How to use it

1. Set the PIN in the wizard or tile **Kiosk & PIN** → **Buat PIN**. Write down the recovery code.
2. Switch **Mode uji** off for real events.
3. **Buka pengaturan sematkan layar** → in Android turn on screen pinning and "Ask for PIN before unpinning".
4. Start the booth with **mulai booth**.
5. Exit: quick menu → **Keluar kiosk**, or Kiosk & PIN → **Keluar dari mode kios**.
6. Forgotten PIN: on the PIN pad tap **Lupa PIN?** and enter the recovery code, then set a new PIN.

## Settings

| Setting | Default | Scope |
|---|---|---|
| Staff PIN | not set | device |
| Test mode | on in debug builds, off in release | device |
| Start after reboot | off | device |
| Home app | not offered | device |

## Limits and known gaps

- Screen pinning is user-confirmed, not full device-owner kiosk. Android's unpin gesture (hold Back + Overview) still exists; protect it with "Ask for PIN before unpinning".
- While the screen is pinned Android may refuse to open its own settings; exit kiosk first.
- The one-time kiosk note still tells staff to "tap the faint lock icon in the top corner … Settings → Lock & kiosk → Exit kiosk mode". In V1 the way out is the hidden corner (3 taps) → quick menu → **Keluar kiosk**.
- If both the PIN and the recovery code are lost, the only way is clearing the app's data in Android settings (this deletes everything).
- Not tested on real tablets yet (pinning behaviour differs per manufacturer).

## Troubleshooting

| Symptom | Cause | Fix |
|---|---|---|
| Guests can leave the app | Test mode is on, or pinning was declined | Switch Mode uji off; start the booth again and accept pinning. |
| "Booth terkunci, tetapi layar tidak disematkan" | Same as above | Same. |
| PIN pad blocked for a while | 5 wrong PINs | Wait (30 s, then longer), or use **Lupa PIN?**. |
| Lost PIN and recovery code | — | Android Settings → Apps → Snapsi → Storage → Clear data (back up first if possible). |
| Stuck in the pinned app | — | Hidden corner → PIN → Keluar kiosk; or the Android unpin gesture + device PIN. |
