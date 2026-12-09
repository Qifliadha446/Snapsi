# Snapsi Knowledge Base

This folder explains **Snapsi V1** (app version 1.0): what it does, how to run a booth with it, how every setting works, and how it is built. Everything here was written from the app's source code and the project documents in `docs/` and `specs/`, and checked against them. Where something could not be confirmed from the code, the text says so.

The app's own screen texts are quoted the way they appear on screen. Indonesian is the default language, so most quotes give the Indonesian text with the English text in brackets, or the other way round.

## Who should read what

| You are… | Start with | Then |
|---|---|---|
| **Owner** (decides prices, events, the business) | [01 What is Snapsi](01%20What%20is%20Snapsi.md) | [11 Known Gaps and Roadmap](11%20Known%20Gaps%20and%20Roadmap.md), [08 Data and Files](08%20Data%20and%20Files.md) (privacy) |
| **Staff** (sets up and runs the booth at events) | [02 Quick Start](02%20Quick%20Start.md) or [02 Quick Start (ID)](02%20Quick%20Start%20%28ID%29.md) | [04 Staff Guide](04%20Staff%20Guide.md) / [04 Staff Guide (ID)](04%20Staff%20Guide%20%28ID%29.md), [09 Troubleshooting](09%20Troubleshooting%20and%20FAQ.md) / [09 (ID)](09%20Troubleshooting%20and%20FAQ%20%28ID%29.md) |
| **Designer** (frames, layouts, look of the app) | [06 Layouts and Frame Templates](06%20Layouts%20and%20Frame%20Templates.md) | [07 Design System](07%20Design%20System.md), [03 Guest Flow](03%20Guest%20Flow.md) |
| **Developer** | [10 Developer Guide](10%20Developer%20Guide.md) | [05 Features](05%20Features/), [08 Data and Files](08%20Data%20and%20Files.md), [11 Known Gaps and Roadmap](11%20Known%20Gaps%20and%20Roadmap.md) |

## Index

| File | What it covers |
|---|---|
| [01 What is Snapsi](01%20What%20is%20Snapsi.md) | What the app does, the booth hardware, the V1 feature list, what is not in V1 |
| [02 Quick Start](02%20Quick%20Start.md) · [ID](02%20Quick%20Start%20%28ID%29.md) | Install, first-run wizard, set up an event, readiness check, start and end the booth |
| [03 Guest Flow](03%20Guest%20Flow.md) | Every guest screen in order, what guests can tap, timeouts, errors, optional steps |
| [04 Staff Guide](04%20Staff%20Guide.md) · [ID](04%20Staff%20Guide%20%28ID%29.md) | Dashboard, every settings screen and option with defaults, hidden corner, quick menu |
| [05 Features/](05%20Features/) | One file per feature, from plain words to technical details |
| [06 Layouts and Frame Templates](06%20Layouts%20and%20Frame%20Templates.md) | Canvas size, JPG vs PNG frames, photo slots, thermal printing tips, `.boothlayout` |
| [07 Design System](07%20Design%20System.md) | Colours, font, type scale, spacing, components, icons, how to replace assets |
| [08 Data and Files](08%20Data%20and%20Files.md) | Where data is stored, what backup and reset do, privacy notes |
| [09 Troubleshooting and FAQ](09%20Troubleshooting%20and%20FAQ.md) · [ID](09%20Troubleshooting%20and%20FAQ%20%28ID%29.md) | Symptom → cause → fix |
| [10 Developer Guide](10%20Developer%20Guide.md) | Code structure, architecture, data model, build and test, adding features |
| [11 Known Gaps and Roadmap](11%20Known%20Gaps%20and%20Roadmap.md) | What is missing or limited, Stage 2/3 plans, ideas |
| [12 Glossary](12%20Glossary.md) | Terms used across the app and these documents |
| `Snapsi Handbook.pdf` | All English files in one PDF with a table of contents |

### Feature files (05 Features)

[Events](05%20Features/Events.md) · [Layouts & frame import](05%20Features/Layouts%20and%20Frame%20Import.md) · [Packages & pricing](05%20Features/Packages%20and%20Pricing.md) · [Payment & vouchers](05%20Features/Payment%20and%20Vouchers.md) · [Camera & capture](05%20Features/Camera%20and%20Capture.md) · [Processing & filters](05%20Features/Processing%20and%20Filters.md) · [Thermal printing & paper counter](05%20Features/Thermal%20Printing%20and%20Paper%20Counter.md) · [Download server & QR](05%20Features/Download%20Server%20and%20QR.md) · [Play again](05%20Features/Play%20Again.md) · [Idle screen & sounds](05%20Features/Idle%20Screen%20and%20Sounds.md) · [Survey & consent](05%20Features/Survey%20and%20Consent.md) · [GIF & boomerang](05%20Features/GIF%20and%20Boomerang.md) · [Gallery & slideshow](05%20Features/Gallery%20and%20Slideshow.md) · [Records & reports](05%20Features/Records%20and%20Reports.md) · [Backup & reset](05%20Features/Backup%20and%20Reset.md) · [Kiosk & PIN](05%20Features/Kiosk%20and%20PIN.md) · [Languages](05%20Features/Languages.md)

## Important before the first real event

- **Nothing in V1 has been tested on a real device yet.** The screenshots in this knowledge base come from an automated rendering test with sample data, not from a tablet. Run the device checklist in `docs/TEST-CHECKLIST.md` (sections "V1") and record results in `docs/TEST-RESULTS.xlsx` before a paid event.
- **The APK is a debug build.** In debug builds the kiosk **Test mode** is on by default, which means the screen is *not* pinned. Turn Test mode off in Kiosk & PIN before a real event (see [Kiosk & PIN](05%20Features/Kiosk%20and%20PIN.md)).
- **Photos also go to the tablet's gallery** (`Pictures/Snapsi/<event name>`) by default, and the app never deletes those copies. Read the privacy notes in [08 Data and Files](08%20Data%20and%20Files.md).

## Sources and how this was checked

- App source: `app/src/main/java/com/snapsi/booth/…`, resources in `app/src/main/res/…`.
- Project documents: `docs/PROGRESS.md`, `docs/DECISIONS.md` (D-numbers), `docs/QUESTIONS.md` (Q-numbers), `docs/PLAN.md`, `docs/TEST-CHECKLIST.md`.
- Behaviour specs: `specs/` (the clean-room reference, see [10 Developer Guide](10%20Developer%20Guide.md)).
- Screenshots: `docs/design-check/` (copied into `images/`).

When the code and a document disagreed, this knowledge base follows the code and points out the difference.
