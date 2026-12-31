# Changelog

All notable changes to Chronicle are documented in this file.
Format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/) and [Semantic Versioning](https://semver.org/).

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
