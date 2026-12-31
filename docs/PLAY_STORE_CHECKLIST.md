# Google Play Store & Release Checklist — Chronicle

Use this checklist when moving from local/CI builds to a public Google Play launch.

## 1. Persistent Release Signing (GitHub Secrets + Play App Signing)
Never lose your upload keystore — Android rejects in-place updates if the signing key changes.

1. Generate a **persistent upload keystore** on your computer (keep a safe offline backup):
   ```bash
   keytool -genkeypair -v \
     -keystore chronicle-upload.jks \
     -storepass "<STRONG_STORE_PASSWORD>" \
     -alias chronicle-upload \
     -keypass "<STRONG_KEY_PASSWORD>" \
     -keyalg RSA -keysize 2048 -validity 10000 \
     -dname "CN=Chronicle,O=Independent,C=IN"
   ```
2. Base64-encode it:
   - **Linux/macOS:** `base64 -w 0 chronicle-upload.jks`
   - **Windows PowerShell:** `[Convert]::ToBase64String([IO.File]::ReadAllBytes("chronicle-upload.jks"))`
3. Add these **Repository Secrets** on GitHub (*Settings → Secrets and variables → Actions*):
   - `RELEASE_KEYSTORE_BASE64`
   - `STORE_PASSWORD`
   - `KEY_PASSWORD`
   - `KEY_ALIAS` (`chronicle-upload`)
4. In **Google Play Console**, enroll in **Play App Signing** (mandatory for new apps) and upload your signed `.aab` (`./gradlew bundleRelease`).

## 2. Data Safety Form (Play Console)
- **Does your app collect or share any of the required user data types?** → **No**
- **Are all user data encrypted in transit?** → N/A (app has no `INTERNET` permission)
- **Do you provide a way for users to request that their data is deleted?** → N/A (no accounts; clearing app storage or uninstalling deletes all local data)
- **Privacy Policy URL:** Host `PRIVACY_POLICY.md` publicly (e.g. GitHub Pages or raw/blob URL on the public repo) and paste it into Play Console.

## 3. Store Listing Copy & Assets
- **Title (<= 30 chars):** `Chronicle: Offline Journal`
- **Short description (<= 80 chars):** `Private offline calendar for notes, checklists, memories, money logs & alerts.`
- **Full description:** Highlight offline-first zero-account privacy, SQLCipher + AndroidKeyStore encryption, 7 mood themes with optional system dark-mode sync, instant FTS4 search, recurring reminders, and portable ZIP/JSON/CSV backups.
- **Feature graphic (`1024×500`):** Generated at [`docs/assets/play-feature-graphic.png`](assets/play-feature-graphic.png).
- **Phone & tablet screenshots:** Capture **real device screenshots** of Calendar, Timeline, Composer, Search, and Themes and place them in `docs/screenshots/` before submission (Play requires at least 2 phone screenshots, `16:9` or `9:16`).

## 4. Quality, Security & Device Matrix Before 100% Rollout
1. Confirm **green CI** on `Build Chronicle APK` (`assembleRelease`, 54 unit/Robolectric/UI tests, `lintDebug`), **`CodeQL SAST`**, and **`Gitleaks Secret Scan`** workflows.
2. Commit Room's generated schema file `app/schemas/com.example.data.local.ChronicleDatabase/4.json`.
3. Once the first `lintDebug` report is clean, flip `abortOnError = true` in `app/build.gradle.kts`.
4. Run instrumented E2E test (`./gradlew connectedDebugAndroidTest`) on at least:
   - One older API device/emulator (API 24–28, checks `PBKDF2WithHmacSHA1` & legacy layout)
   - One modern phone (API 34–37, checks `POST_NOTIFICATIONS`, Photo Picker, SQLCipher 16KB page size, predictive back)
   - One tablet/foldable (`>= 700.dp`, checks two-pane Calendar, `NavigationRail`, and `680.dp` line-length cap)
5. **TalkBack & font-scale pass:** Turn on TalkBack and `1.5×–2.0×` font scaling; confirm day cells, unified `Switch` rows, PIN keypad, and Composer metadata read cleanly.
6. **Staged rollout:** Upload to **Internal testing** → review **Play Pre-Launch Report** → **Closed testing** → **Production staged rollout** (`5% → 20% → 50% → 100%`), watching **Android Vitals** crash rate (`< 1.09%`) and ANR rate (`< 0.47%`).

## 5. Remaining Optional Enhancements
- Replace the 6 static Regular `.ttf` fonts in `app/src/main/res/font/` with Google Fonts **variable `.ttf`** files (`CONTRIBUTING.md` covers exact filenames).
- Record an automated **Macrobenchmark Baseline Profile** on a physical/emulator API 34+ device to replace the hand-authored `app/src/main/baselineProfiles/baseline-prof.txt`.
- Run **MobSF / Semgrep** locally against `app-release.apk` in addition to GitHub's automated **CodeQL SAST** workflow.
