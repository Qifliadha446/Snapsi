# Snapsi — how to build a release

> ## ⚠ Back up `C:\Users\<user>\SnapsiKeys\` now, and keep two copies
> That folder holds the **release signing key** (`snapsi-release.jks`) and its passwords (`keystore.properties`).
> Every future version of Snapsi must be signed with exactly this key. **If the folder is lost, no update can ever
> be installed over Snapsi 1.0.0** — every booth would have to uninstall the app (losing its events, photos and
> records) and the app could never be updated on the Play Store under the same listing.
> Copy the whole folder to a USB stick kept somewhere safe **and** to an encrypted place (password manager or
> encrypted cloud folder). Never put it in the project folder, in git, in chat or in a document.

## Where things are
| What | Where |
|---|---|
| Keystore (PKCS12, RSA 4096, alias `snapsi`, valid 30 years) | `C:\Users\<user>\SnapsiKeys\snapsi-release.jks` |
| Passwords + alias for the build | `C:\Users\<user>\SnapsiKeys\keystore.properties` |
| Signing setup | `app/build.gradle.kts` (top: reads `keystore.properties`; never contains passwords) |
| R8 rules | `app/proguard-rules.pro` |
| Baseline Profile (shipped in release) | `app/src/release/generated/baselineProfiles/` |
| Released files | `releases/<version>/` (1.0.0: APK, AAB, `SHA256SUMS.txt`, `RELEASE-NOTES.md`); from 1.1.0 `releases/Snapsi-<version>.apk` + `releases/update.json` made by `tools/make-release.ps1` (git-ignored) |

The build looks for `keystore.properties` in this order:
1. Gradle property `snapsi.keystoreProperties` — e.g. `gradlew assembleRelease -Psnapsi.keystoreProperties=D:\keys\keystore.properties`
2. Environment variable `SNAPSI_KEYSTORE_PROPERTIES`
3. `<your user folder>\SnapsiKeys\keystore.properties`

If none exists the release is built **unsigned** (`app-release-unsigned.apk`) — do not ship that.
The properties file has four lines: `storeFile=…`, `storePassword=…`, `keyAlias=snapsi`, `keyPassword=…`.

## Building the next release
1. **Bump the version** in `app/build.gradle.kts` → `defaultConfig`:
   - `versionCode` + 1 every release (1 → 2 → 3 …). Android refuses to update to a lower or equal code.
   - `versionName` e.g. `"1.0.1"` (bug fixes), `"1.1.0"` (new features), `"2.0.0"` (big changes).
2. Set Java: `set JAVA_HOME=C:\Program Files\Android\Android Studio1\jbr` (PowerShell: `$env:JAVA_HOME = ...`).
   (If Android Studio is reinstalled the folder may be `Android Studio\jbr` again — use the one that has `lib\jvm.cfg`.)
3. Optional but recommended after UI changes — refresh the Baseline Profile (emulator or device connected,
   no other Snapsi version installed with a different signature):
   `gradlew :app:generateBaselineProfile`
4. Checks: `gradlew testDebugUnitTest lintDebug` — all tests pass, lint 0 errors.
5. Build: `gradlew assembleRelease bundleRelease`
   - APK: `app\build\outputs\apk\release\app-release.apk`
   - AAB: `app\build\outputs\bundle\release\app-release.aab`
6. Verify the signature:
   `"<SDK>\build-tools\36.0.0\apksigner.bat" verify --print-certs app\build\outputs\apk\release\app-release.apk`
   The certificate SHA-256 digest must be the same as for 1.0.0 (see `releases/1.0.0/RELEASE-NOTES.md`).
7. Copy to `releases/<version>/` as `Snapsi-<version>.apk` / `.aab`, write `SHA256SUMS.txt`
   (`certutil -hashfile <file> SHA256` or `sha256sum`) and `RELEASE-NOTES.md`.
8. Install test on a device that has the previous release: `adb install -r Snapsi-<version>.apk` — it must update
   in place (data kept). Then run the Release section of `docs/TEST-CHECKLIST.md`.

## Publishing an update through GitHub (in-app updater, Snapsi 1.1.0+)

From 1.1.0 the app updates itself from **GitHub Releases** of `Qifliadha446/Snapsi`. It reads
`https://github.com/Qifliadha446/Snapsi/releases/latest/download/update.json` (no GitHub API, no token) and downloads
`https://github.com/Qifliadha446/Snapsi/releases/download/v<versionName>/<apk>`.

**The repository must be public** — for a private repo GitHub answers 404 and the app says "Info update tidak ditemukan".

### Steps for every update
1. Bump `versionCode` (+1) and `versionName` in `app/build.gradle.kts` (step 1 above). Commit.
2. Run the checks (step 4 above).
3. Write the release notes, a few short lines each, in **`releases/notes-en.txt`** and **`releases/notes-id.txt`**
   (UTF-8). Staff see them in Settings → About and once on the dashboard after the update.
4. Build and prepare the files:
   `powershell -ExecutionPolicy Bypass -File tools\make-release.ps1`
   - runs `gradlew :app:assembleRelease` (signed with the SnapsiKeys key — the script never reads the key),
   - **stops** with "RELEASE STOPPED: The release build is UNSIGNED" when the key was not found, and checks the
     signature with `apksigner verify`,
   - writes `releases/Snapsi-<versionName>.apk` and `releases/update.json` (size, SHA-256, notes, `minVersionCode`),
   - prints the publish command. It does **not** publish.
   Options: `-SkipBuild` (reuse the APK in `app\build\outputs\apk\release`), `-MinVersionCode N` (installed
   versions below N must update by hand; default 1).
5. Install `releases/Snapsi-<versionName>.apk` over the previous release on one test tablet (`adb install -r`) and run
   the 1.1.0 checklist section (U1/U2) in `docs/TEST-CHECKLIST.md`.
6. Publish (needs `gh auth login` once):
   `gh release create v<versionName> releases/Snapsi-<versionName>.apk releases/update.json --title "Snapsi <versionName>" --notes-file releases/notes-en.txt`
   - The tag must be exactly `v` + versionName (the app builds the APK link from it).
   - **Never mark the release as a draft or pre-release.** `releases/latest` only points at the newest *published,
     non-pre-release* release; a draft or pre-release is invisible to the app.
   - Both files must be attached: the APK **and** `update.json`.
7. On a booth: Settings → About → **Cek update** shows "Update x.y.z tersedia" within seconds.

### How the app checks and installs
- Automatic check (switch **Cek update otomatis**, default on): at app start and when the staff dashboard opens, at
  most every 6 hours. No internet (booth Wi-Fi often has none) → silently skipped. **Cek update** shows every problem.
- **Download otomatis kalau ada update** (default on) downloads to the app cache (`cacheDir/updates/`) only; nothing is
  installed until staff tap **Update sekarang** (staff PIN) — the dashboard shows a small "Update x.y.z tersedia" banner.
- Before installing the app checks: file size and SHA-256 equal `update.json`; the file is an APK for
  `com.snapsi.booth`; its versionCode is higher than the installed one; its signing certificate is **the same** as the
  installed app's. Any mismatch → refused with a clear message (a wrong-key APK can never be installed this way).
- Installing is only allowed when no guest session is running, the booth is stopped, kiosk mode / screen pinning is
  off, battery ≥ 30 % or charging, and no prints are waiting. Otherwise the app says why.
- It installs with Android's PackageInstaller session. On Android 12+ the update usually needs no extra tap; otherwise
  Android shows its own "Update this app?" screen.
- **First time on each tablet:** Android asks for **"Install unknown apps"** permission for Snapsi. The app explains it
  and opens the right settings screen; turn on **Allow from this source**, press Back, and the update continues.
- After the update Snapsi deletes the downloaded APK and its own temporary cache files (never events, photos, layouts,
  records, settings or `Pictures/Snapsi`), writes an audit row (`app` / `version`, old → new), posts a notification
  "Snapsi diperbarui ke x.y.z", tries to reopen itself, and shows "Snapsi sudah diperbarui ke x.y.z" with the notes
  once on the dashboard. If Snapsi is the home app, Android brings it back by itself.
- If the install fails, the APK is kept and **Coba lagi** retries.

## Installing on a booth tablet
- First install over a **debug** build is impossible (different signature): uninstall the debug app first —
  this deletes its events, photos and records, so back up / export them before (Settings → About → export event,
  End of event → Backup).
- Release → release updates keep all data (`adb install -r` or open the APK on the tablet; allow "install unknown apps").

## Play Store (later)
Upload the `.aab`. Enrol in Play App Signing and use the SnapsiKeys key as the **upload key**; Google then holds
the app signing key. Keep SnapsiKeys backed up anyway — it is still needed for every upload and for side-loaded APKs.
