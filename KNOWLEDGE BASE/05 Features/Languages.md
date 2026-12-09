# Languages

## What it is

Snapsi is fully available in **Indonesian (default)** and **English**. The language applies to all screens: guest, staff, the download web page and exports.

## How it works

**In plain words.** The app starts in Indonesian. Staff can switch to English in the wizard (step 1) or in Tentang → Bahasa. "Sistem" follows the tablet's language.

**Technical details.**
- Android per-app language (`AppCompatDelegate.setApplicationLocales`). On the first start, if no app language is set, `MainActivity` sets `in` (Indonesian).
- Resources: English in `res/values/` and Indonesian in `res/values-in/`, each split into `strings.xml`, `strings_round_a.xml`, `strings_cd.xml` and `strings_v1.xml` (936 English strings and 934 Indonesian; the two missing are the untranslatable brand names `app_name` and `idle_brand`, plus 3 plurals each). `res/xml/locales_config.xml` lists `in` and `en`.
- The download web page uses the app's strings and sets `lang="id"` or `"en"`.
- Separate from the screen language: the **countdown voice language** (Suara tab), Indonesian by default; it falls back to English text-to-speech when the tablet lacks an Indonesian voice.
- Texts that staff type (event name, titles, packages, consent, survey) are shown as typed, in any language.
- Some default texts are in one language regardless of the app language: the default package names ("1 strip", "2 strips", "3 strips") and the default survey choices ("Yes"/"No").

## How to use it

- Wizard step 1 **Bahasa**, or Tentang → **Bahasa**: Sistem / Bahasa Indonesia / English.

## Settings

| Setting | Default | Scope |
|---|---|---|
| App language | Indonesian | device |
| Countdown voice language | Indonesian | event |

## Limits and known gaps

- Only two languages. Adding one means translating all four `strings*.xml` files into `res/values-<code>/` and adding the locale to `locales_config.xml` (see [10 Developer Guide](../10%20Developer%20Guide.md)).
- Guests can't switch the language themselves.
- Some guest texts are written in lowercase by design (e.g. "pilih layout kamu").

## Troubleshooting

| Symptom | Cause | Fix |
|---|---|---|
| App in English unexpectedly | Language set to English or "Sistem" on an English tablet | Tentang → Bahasa → Bahasa Indonesia. |
| Voice in English | No Indonesian TTS voice | Install Indonesian TTS or use a recorded file. |
