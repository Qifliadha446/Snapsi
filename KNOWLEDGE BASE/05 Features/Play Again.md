# Play Again

## What it is

After the download QR, the guest sees **"mau foto lagi?"** (one more?) with three choices. It turns a happy guest into a second sale without starting from the idle screen.

## How it works

**In plain words.** The screen shows a 60-second ring and three buttons: **sama lagi** (same again) with the package name and price underneath, **ganti layout & paket** (change layout & package) and **selesai** (done). "Same again" goes straight to payment (or the camera if free) with the same layout and package. If nobody taps, the booth returns to the idle screen.

**Technical details.**
- Route `PLAY_AGAIN` (`ui/flow/FlowScreens.kt`), reached from the sharing screen on "selesai" or when the QR timer ends.
- "sama lagi" calls the same step as after the package choice (`GuestFlowRules` "afterPackage"), so a new session and a new payment record are created; payment is never skipped for a paid package.
- Timer: `flow.playAgainSec` (default 60 s, 10–600). Touching the screen restarts it.
- Every play-again session is a normal session in reports.

## How to use it

Tile **Alur Tamu** → **Layar "Main lagi?"** sets the time.

## Settings

| Setting | Default | Limits |
|---|---|---|
| Layar "Main lagi?" | 60 s | 10–600 s |

## Limits and known gaps

- The screen can't be switched off; set a short time (10 s) if you don't want it.
- No discount for a second session.

## Troubleshooting

| Symptom | Cause | Fix |
|---|---|---|
| The next guest sees the previous guest's "play again" | Timer too long | Shorten the time to 20–30 s. |
| "sama lagi" asks to pay again | By design: every session is paid | — |
