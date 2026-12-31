# Changelog

All notable changes to Chronicle are documented in this file.
Format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/) and [Semantic Versioning](https://semver.org/).

## [1.2.0] - 2026-12-31

### Added
- **Calendar-Grid C logo:** redesigned all 5 switchable launcher icons (`Ember`, `Obsidian`, `Violet`, `Botanical`, `Mono`), Android 13+ monochrome vector, legacy PNGs, `ChronicleLogoMark`, and `docs/assets/app-icon.svg` to cradle a crisp 2×2 calendar day grid (with 1 highlighted accent "today" circle) inside the bold **"C"**.
- **Merged emoji + tag chips with Settings toggle:** combined the separate Mood emoji and Tag rows in the Composer (and Search filters) into a single minimal Tag row displaying a leading emoji in front of each tag (`TagEmojiMapper`). Added **Themes → Show emojis on tags** so users can switch between emoji tags and minimal color dots.
- **Notification permission recovery flow:** added `NotificationHelper` to accurately detect first denial vs. OS popup limit (`POST_NOTIFICATIONS` + `areNotificationsEnabled()`), showing either **Allow notifications** (re-triggers OS popup) or a clear step-by-step **Open settings** guide, auto-refreshing on resume.
- **Defensive error handling** across `ChronicleApp`, `MainActivity`, `ChronicleViewModel`, `ThemesScreen`, `CalendarScreen`, `EntryComposerSheet`, `ComposerHeaderAndFields`, `ComposerMetadataAndDialogs`, and `ReminderScheduler` so picker failures, SAF errors, OEM alarm restrictions, or keystore errors show friendly notices instead of closing the app.

### Fixed
- **App icon switch no longer closes Chronicle mid-session:** picking a new icon now opens a clear confirmation dialog and queues the `<activity-alias>` swap to apply safely in `MainActivity.onStop()` (when leaving the app, skipping configuration changes). Added a `Pending` badge on queued icons (tap again to cancel).
- **Month/year picker year jump:** `MonthYearPickerDialog` now initializes `rememberLazyGridState` directly on the selected/current year row on frame 1 instead of starting in 1950 and jumping afterward.
- **Reminder toggle crash hardening:** wrapped permission/dialog launches, `DatePickerDialog`, `TimePickerDialog`, and `ReminderScheduler` calls in safe `runCatching` guards.

### Note
- Themes navigation tab icon/name intentionally unchanged pending design choice between upcoming Analytics/Insights and consolidated Studio/More layouts.

## [1.1.0] - 2026-12-31

### Added
- Redesigned geometric Chronicle **"C" + moment dot** brand logo across adaptive vectors, Android 13+ monochrome themed icon, and legacy API 24–25 launcher PNGs.
- **5 switchable launcher icons** (`Ember`, `Obsidian`, `Violet`, `Botanical`, `Mono`) powered by `<activity-alias>` entries and an in-app **App icon** picker under **Themes**.
- **Interactive month summary dots & popup** replacing footer currency totals with clickable badges: total entries, green dot + Money In count, red dot + Money Out count, `📸` + Memories count, and `○` + Tasks count. Tapping any badge opens a scrollable dialog listing all matching dates and entries for the visible month; tapping a row jumps to that day and opens the entry.
- **Biometric unlock** (`androidx.biometric:biometric:1.1.0`, fingerprint/face) alongside the 4-digit PIN lock with clean `"Use PIN"` fallback. Note: adds Android `USE_BIOMETRIC` permission (still zero `INTERNET` permission).
- **Optional passphrase-encrypted `.zip` backups** (`CHRNZIP1` envelope: `PBKDF2WithHmacSHA256` 120,000 rounds with API 24–25 SHA-1 fallback + `AES-256-GCM` streaming with explicit `doFinal` auth verification). Backward-compatible with unencrypted `.zip` backups.
- Unit tests (`EncryptedZipEnvelopeTest`) and Compose UI smoke tests for biometric button and interactive month summary popup.

### Fixed
- **Cold-launch theme flash**: mirrored `themeId`, `followSystemTheme`, and `appIconId` to synchronous `SharedPreferences("chronicle_boot_cache")` so `MainActivity.onCreate()` sets the matching window background and seeds `ChronicleViewModel` immediately without flashing `Cozy Paper`.

### Upgrade Note
- Switching launcher entry points from `.MainActivity` to `<activity-alias>` entries (`.LauncherEmber`, etc.) may require launching Chronicle once from your app drawer if an old home-screen shortcut clears on update.

## [1.0.0] - 2026-12-31

### Added
- Offline-first Android calendar journal (`Notes`, `Tasks` with checklists, `Memories` with encrypted photos, `Money` In/Out logs).
- Room v4 SQLite database encrypted at rest with **SQLCipher 4.10.0 (AES-256)** and WAL-safe automatic migration from plaintext builds (`DatabaseKeyManager`).
- Hardware-backed `AndroidKeyStore` AES-256-GCM encryption for Memory photos (`LocalCipher`).
- 4-digit PIN lock (`PBKDF2WithHmacSHA256`, 120,000 rounds, API 24–25 SHA-1 fallback, exponential cooldown `30s`–`5m`, 30s background relock) + `FLAG_SECURE` **Hide screen preview**.
- Offline Room **FTS4** search with escaped wildcard fallback, tag/mood/reminder filters, and bounded week/month ranges.
- SQL-paged Timeline (`100` entries/page) with continuous canvas date rail and SQL `SUM` money totals.
- Full portable `.zip` backup/restore (entries + photos, Zip-Slip & size-bounded), v1/v2 JSON backup/restore, and formula-safe CSV export.
- 7 WCAG AA (`>= 4.5:1`) mood themes with optional **Match system dark mode**, `680–720.dp` wide-screen reading caps, adaptive `NavigationRail` / two-pane Calendar, and day/night launch backgrounds.
- Recurring reminders (`Daily`, `Weekly`, `Monthly`) via `AlarmManager` + `BOOT_COMPLETED` rescheduling.
- `WorkManager` guaranteed daily orphan-attachment cleanup (`OrphanCleanupWorker`).
- Hand-authored ART Baseline Profile (`androidx.profileinstaller:1.4.1`).
- Redacted offline `LocalCrashLog` with API 33+ `EXTRA_IS_SENSITIVE` clipboard copy flag.
- Debug-only `KeystoreDiagnostics` utility (`isInsideSecureHardware` / `securityLevel`).
- Security & release docs: `THREAT_MODEL.md`, `INCIDENT_RESPONSE.md`, `PRIVACY_POLICY.md`, `TERMS_OF_SERVICE.md`, `USER_MANUAL.md`, `CODE_OF_CONDUCT.md`, `docs/PLAY_STORE_CHECKLIST.md`, and `1024×500` Play Store feature graphic.
- CI pipelines: `build-apk.yml` (R8 release APK, `SHA256SUMS.txt`, unit/Robolectric tests, JaCoCo XML/HTML, Android Lint, tag releases), `codeql.yml` (`security-extended`), and `gitleaks.yml` (pinned v3.0.0 / CLI 8.30.1).
- `scripts/audit.sh` local verification helper.

### Known Pre-Launch Notes
- Persistent signing secrets are not yet configured in GitHub Secrets; CI release builds currently use an ephemeral CI keystore (`UNSIGNED-FOR-DISTRIBUTION`).
- Real device verification (SQLCipher migration, TalkBack, predictive back, foldable/tablet, `bmgr backupnow`, Baseline Profile benchmark) and real screenshots are pending.
