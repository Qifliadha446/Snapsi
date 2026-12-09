# Design System

**For the designer and for Rehan (asset replacement).** This is the Snapsi V1 look as it is built in the app: colours, font, type sizes, spacing, components, icons, the app icon and the screen sizes it supports. The last section explains how to replace the logo, fonts and other assets later.

**Single source:** every colour, font, size and shape the app uses comes from one file, `app/src/main/java/com/snapsi/booth/ui/theme/Theme.kt`. Change it there and the whole app follows. The original brand material is in `Design/Logo/Logo.jpeg`, `Design/Font/` and the screen mockups in `SNAPSI UI/`.

## Principles

- **Guest screens: white on red.** Red background, white text and white cards; red text on white cards.
- **Staff screens: calm.** White with red accents, dark ink text.
- **Headings bold and lowercase** in Fredoka ("pilih layout kamu", "mau foto lagi?"); body text regular.
- Spacing in steps of **8 dp**.
- Big touch targets: pill buttons at least **64 dp** high.
- Portrait only for guests.

![Idle](images/phone-g01-idle.png) ![Package](images/phone-g03-package.png) ![Dashboard](images/phone-s01-dashboard.png)

*Phone-size screenshots with sample data.*

## Colours

| Name | Hex | Used for |
|---|---|---|
| brand (Snapsi red) | `#B12512` | Guest background, primary buttons, accents, app icon background, splash |
| brandDark | `#8A1C0D` | Pressed/darker red, decorations |
| brandDeep | `#5E1207` | Text on light red containers |
| blush | `#FCE8E5` | Light red containers (staff) |
| blushStrong | `#F6CFC9` | Stronger light red |
| ink | `#1E1E1E` | Text on white |
| inkMuted | `#5F5A59` | Secondary text |
| line | `#E6DEDC` | Dividers, outlines |
| mist | `#F7F4F3` | Light grey surfaces (staff) |
| paper / white | `#FFFFFF` | Staff background, guest cards, QR background |
| black | `#000000` | Camera background, scrims |
| green | `#2E8B57` | Success, readiness OK |
| greenSoft | `#E6F4EC` | Green containers |

Material 3 roles (one light scheme): primary = brand, onPrimary = white, primaryContainer = blush, secondary = ink, tertiary = green, background/surface = white, surfaceVariant = mist, onSurfaceVariant = inkMuted.

Guest roles (`BoothColors`): guest = red, onGuest = white, guestCard = white, onGuestCard = red. Camera: black background, white slot frame, 55 % black outside the slot, white flash. QR and thermal previews always sit on white.

Contrast: white on `#B12512` passes WCAG AA for normal text (about 6.6:1).

## Font

**Fredoka** in four weights, bundled in `app/src/main/res/font/`: `fredoka_regular.ttf`, `fredoka_medium.ttf`, `fredoka_semibold.ttf`, `fredoka_bold.ttf` (from `Design/Font/static/`). Licence: SIL Open Font License (`Design/Font/OFL.txt`).

## Type scale

Guest styles (`BoothType`), in sp. Tablet = smallest width ≥ 600 dp.

| Style | Tablet | Phone | Weight | Used for |
|---|---|---|---|---|
| countdown | 160 | 110 | bold | Countdown number |
| guestHero | 56 (line 64) | 36 (line 42) | bold | Idle title |
| guestTitle | 44 | 30 | bold | Screen titles ("pilih paket") |
| guestSubtitle | 24 | 18 | regular | Subtitles |
| guestBody | 20 | 16 | regular | Body text |
| guestLabel | 24 | 18 | semibold | Card labels |
| guestPrice | 32 | 24 | bold | Prices |
| pill | 24 | 20 | semibold | Pill buttons |
| footer | 16 | 13 | medium | "snapsi • Every Moment, Everyone." |

Staff screens use the Material 3 type scale set in Fredoka.

## Spacing and sizes

| Token | Value |
|---|---|
| BoothSpace xs / s / m / l / xl / xxl | 8 / 16 / 24 / 32 / 48 / 64 dp |
| Safe margin | 24 dp |

| Size | Phone | Tablet |
|---|---|---|
| Touch target | 64 dp | 72 dp |
| Gutter | 24 dp | 24 dp |
| Content max width | 720 dp | 720 dp |
| Thumbnail | 64 dp | 96 dp |
| Countdown ring | 180 dp | 260 dp |

## Shapes

| Shape | Radius |
|---|---|
| Thumbnail | 8 dp |
| Preview, badge | 12 dp |
| Pill | 50 % (fully round) |
| Card | 24 dp |
| Small card | 16 dp |
| Material shapes (extraSmall…extraLarge) | 8 / 12 / 16 / 24 / 32 dp |

## Components

All in `app/src/main/java/com/snapsi/booth/ui/components/`.

| Component | What it is |
|---|---|
| `PillButton` | Rounded button, min 64 dp. Kinds: **OnRed** (white on red screens), **OutlineOnRed**, **Red** (red on white), **OutlineRed**, **Neutral**. |
| `GuestScaffold`, `GuestTopBar`, `GuestTitle`, `GuestSubtitle`, `GuestFooter`, `GuestDecor` | Guest screen frame: red background, logo top-right, title, footer, decorations. |
| `GuestCard`, `SelectCard`, `BrandBadge`, `CheckBadge` | White cards with selection state and badges ("paling favorit", "paling laris"). |
| `StepLabel`, `PhotoCountPill` | "langkah 1 dari 3", "foto 1 dari 3". |
| `CountdownCircle`, `CountdownRing` | Countdown number and time ring. |
| `QrCard`, `QrImage` | QR on white with a label. |
| `SnapsiLogo` | The logo image. |
| `SectionCard`, `SwitchRow`, `NumberField`, `FormColumn` | Staff settings forms. |
| `LiveCameraBackground`, `LoopingVideo`, `AnimatedMedia` | Idle and media views. |
| `KioskWindow` | Portrait, screen on, system bars hidden. |

## Icons

- **Material Icons, Rounded style** (`Icons.Rounded.*` from `material-icons-extended`), e.g. dashboard tiles: Event, Dashboard, Sell, Payments, Print, Wifi, CameraAlt, Route, MusicNote, Poll, PhotoLibrary, Assessment, Backup, Lock, Info.
- Own vector drawables in `res/drawable/`: `illus_printer_strip` (printing screen), `illus_pause` (pause screen), `motif_camera` (decoration), `splash_logo`.

## App icon and splash

- Adaptive icon `res/mipmap-anydpi*/ic_launcher.xml`: background colour `ic_launcher_background` = `#B12512`, foreground `drawable/ic_launcher_foreground.xml`, monochrome `drawable/ic_launcher_monochrome.xml` (Android 13 themed icons). Mockup: `SNAPSI UI/App Icon.jpeg`.
- Splash: `Theme.Snapsi.Starting` (red background with `splash_logo`) until the first frame, via the AndroidX SplashScreen library.
- Logo bitmap: `res/drawable-nodpi/snapsi_logo.png`.

## Screen sizes

The app was rendered and checked at four sizes (`docs/design-check/`):

| Folder | Size (dp) | Class |
|---|---|---|
| `phone-360x800` | 360 × 800 | phone |
| `tablet-600x960` | 600 × 960 | tablet |
| `tablet-768x1024` | 768 × 1024 | tablet |
| `tablet-800x1280` | 800 × 1280 | tablet (main target) |

Responsive rules: tablet when the smallest width ≥ 600 dp. On phones some buttons stack under the text (readiness, end of event), the payment QR is 184 dp, and on the payment screen the cancel pill is hidden when vouchers are on (the back arrow cancels). Staff settings use a side list on tablets and scrolling tabs on phones.

## How to replace assets later

| To change | Replace | Notes |
|---|---|---|
| Logo in the app | `app/src/main/res/drawable-nodpi/snapsi_logo.png` | Keep the file name. Transparent PNG, white artwork (it sits on red). Check the idle, top bars and splash. |
| Splash logo | `app/src/main/res/drawable/splash_logo.xml` | A vector; replace with a new vector or a drawable of the same name. Android crops the splash icon to a circle (keep the art inside the centre 2/3). |
| App icon | `drawable/ic_launcher_foreground.xml`, `drawable/ic_launcher_monochrome.xml`, colour `ic_launcher_background` in `values/colors.xml` | Foreground art in the centre 66 × 66 dp of the 108 × 108 dp canvas. Android Studio → New → Image Asset can generate them. |
| Brand colours | `Palette` in `ui/theme/Theme.kt` (+ `values/colors.xml` for icon/splash) | Every screen follows. Re-check contrast. |
| Font | The four files in `res/font/` with the same names | Or change the `FontFamily` in `Theme.kt`. Check text fits on phones (360 dp). |
| Type sizes, spacing, shapes | `BoothType`, `BoothSpace`, `BoothShapes`, `BoothDims` in `Theme.kt` | — |
| Illustrations | `illus_printer_strip.xml`, `illus_pause.xml`, `motif_camera.xml` | Same names. |
| Footer "snapsi • Every Moment, Everyone." and other texts | strings `v1_brand`, `v1_tagline` (and all others) in `res/values/strings*.xml` and `res/values-in/strings*.xml` | Change both languages. |

After a change: build (`./gradlew assembleDebug`) and re-run the screenshot test (`./gradlew testDebugUnitTest --tests "*DesignCheckTest*"`), then look at `docs/design-check/`.

## Known gaps

- No per-event themes: staff can't change colours or fonts per event. A colour-preset list (`EventColorPresets`) and a `ColorChoice` picker exist in code but are not used on any screen.
- No dark mode.
- The app follows the mockups in `SNAPSI UI/`; differences were judged on screenshots only, not on a real tablet.
