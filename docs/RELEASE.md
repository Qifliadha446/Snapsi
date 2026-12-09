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
| Released files | `releases/<version>/` (APK, AAB, `SHA256SUMS.txt`, `RELEASE-NOTES.md`) |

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

## Installing on a booth tablet
- First install over a **debug** build is impossible (different signature): uninstall the debug app first —
  this deletes its events, photos and records, so back up / export them before (Settings → About → export event,
  End of event → Backup).
- Release → release updates keep all data (`adb install -r` or open the APK on the tablet; allow "install unknown apps").

## Play Store (later)
Upload the `.aab`. Enrol in Play App Signing and use the SnapsiKeys key as the **upload key**; Google then holds
the app signing key. Keep SnapsiKeys backed up anyway — it is still needed for every upload and for side-loaded APKs.
