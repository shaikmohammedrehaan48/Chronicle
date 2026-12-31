<div align="center">

<img src="docs/assets/banner.jpg" alt="Chronicle — offline-first calendar journal" width="100%" />

<h1>Chronicle</h1>

<p><strong>An offline-first, encrypted Android calendar journal for notes, task checklists, memories, and money logs — anchored to the exact day they happened.</strong></p>

<p>
  <a href="https://github.com/shaikmohammedrehaan48/Chronicle/actions/workflows/build-apk.yml"><img src="https://github.com/shaikmohammedrehaan48/Chronicle/actions/workflows/build-apk.yml/badge.svg" alt="Build Chronicle APK" /></a>
  <a href="https://github.com/shaikmohammedrehaan48/Chronicle/actions/workflows/codeql.yml"><img src="https://github.com/shaikmohammedrehaan48/Chronicle/actions/workflows/codeql.yml/badge.svg" alt="CodeQL SAST" /></a>
  <a href="https://github.com/shaikmohammedrehaan48/Chronicle/actions/workflows/gitleaks.yml"><img src="https://github.com/shaikmohammedrehaan48/Chronicle/actions/workflows/gitleaks.yml/badge.svg" alt="Gitleaks" /></a>
  <a href="LICENSE"><img src="https://img.shields.io/badge/License-MIT-9E482A.svg" alt="License: MIT" /></a>
  <a href="https://github.com/shaikmohammedrehaan48/Chronicle/releases/latest"><img src="https://img.shields.io/github/v/release/shaikmohammedrehaan48/Chronicle?color=3B694B&label=release" alt="Latest release" /></a>
  <img src="https://img.shields.io/badge/Android-API%2024--37-155BC2.svg" alt="Android API 24-37" />
</p>

<p>
  <a href="#features">Features</a> ·
  <a href="#screenshots">Screenshots</a> ·
  <a href="#install">Install</a> ·
  <a href="#data--backups">Backups</a> ·
  <a href="#security--privacy">Security</a> ·
  <a href="USER_MANUAL.md">User Manual</a> ·
  <a href="#development">Development</a> ·
  <a href="#faq">FAQ</a>
</p>

</div>

---

## Offline by Design

Chronicle has **zero `INTERNET` permission**, no accounts, no cloud sync, no ads, and no telemetry SDKs. Everything lives inside your phone's encrypted sandbox unless you explicitly export a backup file.

## Features

- **4 anchored entry types:** Notes, Tasks (single or checklist), Memories (with local encrypted photos), and Money logs (**In / Out** with locale currency).
- **Calendar view:** fixed 42-slot (`6×7`) swipeable month pager, entry-type glyphs, active reminder ring, **On this day** throwback section, interactive monthly summary dots & popups (total entries, green dot + Money In count, red dot + Money Out count, `📸` + Memories count, `○` + Tasks count — tap any badge to list matching dates and jump straight to entries), Monday/Sunday toggle, and two-pane tablet layout (`>= 700.dp`).
- **Timeline view:** continuous vertical date rail, SQL-paged feed (`100` entries per page + `Show older entries`), type/alert filter chips, and full SQL money totals.
- **Instant offline search:** Room v4 **FTS4** prefix matching with escaped wildcard fallback (`%`, `_`, `\`), category/mood/reminder filters, and bounded week/month ranges.
- **Reminders:** `AlarmManager` exact-alarm scheduling with `setAndAllowWhileIdle` fallback, `BOOT_COMPLETED` rescheduling, and `Once` / `Daily` / `Weekly` / `Monthly` recurrence.
- **7 mood themes & 5 app icons:** WCAG AA (`>= 4.5:1`) contrast across light and dark palettes (`Gen Z Pop`, `Office Minimal`, `Cozy Paper`, `Midnight Focus`, `Soft Sage`, `Retro Synth`, `Sky Minimal`), optional **Match system dark mode**, zero-flash cold-launch theme cache, redesigned geometric **"C" + moment dot** monogram logo, and 5 switchable launcher icons (`Ember`, `Obsidian`, `Violet`, `Botanical`, `Mono`).
- **Accessible & responsive:** `48.dp` touch targets, TalkBack roles/merged semantics, `fontScale`-safe heights, `680–720.dp` wide-screen reading width caps, `NavigationRail` at `>= 600.dp`, and day/night cold-launch backgrounds.
- **Portable backups:** full `.zip` (entries + embedded photos, **optional passphrase encryption** via `AES-256-GCM`), schema v1/v2 JSON, and formula-safe CSV exports.

## App Icons

<p align="center">
  <img src="docs/assets/app-icon.svg" alt="Chronicle 5 switchable launcher icons: Ember, Obsidian, Violet, Botanical, Mono" width="100%" />
</p>

## Screenshots

> **TODO:** replace each SVG placeholder below with a real device capture from `adb exec-out screencap -p`. None of these images are claimed to be real phone screenshots.

| Lock | Today | Timeline |
| :---: | :---: | :---: |
| <img src="docs/img/lock.svg" alt="TODO: replace with real lock screen screenshot" width="220" /><br/><sub>TODO: replace with real screenshot</sub> | <img src="docs/img/today.svg" alt="TODO: replace with real today screen screenshot" width="220" /><br/><sub>TODO: replace with real screenshot</sub> | <img src="docs/img/timeline.svg" alt="TODO: replace with real timeline screen screenshot" width="220" /><br/><sub>TODO: replace with real screenshot</sub> |

| Calendar | Money | Settings |
| :---: | :---: | :---: |
| <img src="docs/img/calendar.svg" alt="TODO: replace with real calendar screen screenshot" width="220" /><br/><sub>TODO: replace with real screenshot</sub> | <img src="docs/img/money.svg" alt="TODO: replace with real money log screenshot" width="220" /><br/><sub>TODO: replace with real screenshot</sub> | <img src="docs/img/settings.svg" alt="TODO: replace with real settings screen screenshot" width="220" /><br/><sub>TODO: replace with real screenshot</sub> |

## Security & Privacy

- **Encrypted DB & photos at rest:** `chronicle.db` uses **SQLCipher 4.10.0 (AES-256)** with a random per-device passphrase wrapped by **Android Keystore (AES-256-GCM)**; attached photos are encrypted in memory before disk write as `attachments/*.enc`.
- **PIN & biometric lock:** salted `PBKDF2WithHmacSHA256` (`120,000` rounds, API 24–25 SHA-1 fallback), constant-time compare, exponential cooldown (`30s`–`5m` after 5 wrong guesses), 30-second background relock, and optional fingerprint/face unlock (`androidx.biometric:biometric:1.1.0`) with `"Use PIN"` fallback.
- **App-switcher privacy:** optional **Hide screen preview** toggle (`FLAG_SECURE`).
- **Cloud backup disabled:** `android:allowBackup="false"`, `android:usesCleartextTraffic="false"`, and full exclusions in `backup_rules.xml` & `data_extraction_rules.xml`.
- **Safe exports/imports:** Zip-Slip canonical-path checks, entry/byte budgets (`2,000` entries, `32 MB` JSON, `20 MB` photo, `500 MB` total), attachment path confinement, CSV formula neutralization, and redacted offline `LocalCrashLog` copied with `EXTRA_IS_SENSITIVE` on API 33+.
- **Full docs:** [SECURITY.md](SECURITY.md) · [THREAT_MODEL.md](THREAT_MODEL.md) · [INCIDENT_RESPONSE.md](INCIDENT_RESPONSE.md) · [PRIVACY_POLICY.md](PRIVACY_POLICY.md) · [TERMS_OF_SERVICE.md](TERMS_OF_SERVICE.md)

## Install

- **Google Play:** *Coming soon (checklist at [docs/PLAY_STORE_CHECKLIST.md](docs/PLAY_STORE_CHECKLIST.md)).*
- **GitHub Releases APK (no computer or commands needed):** open [Releases](https://github.com/shaikmohammedrehaan48/Chronicle/releases/latest), download `chronicle-*.apk` and verify against `SHA256SUMS.txt` if desired, then tap the APK on your Android phone to install.
  > *Note:* until persistent signing secrets are added to GitHub Secrets, CI release APKs are signed with an ephemeral CI key (**uninstall the prior build before installing a newer ephemeral build**).
- **Build from source** (requires JDK 21 + Android SDK `platforms;android-37.0` & `build-tools;37.0.0`):
  ```bash
  git clone https://github.com/shaikmohammedrehaan48/Chronicle.git
  cd Chronicle
  echo "sdk.dir=$HOME/Android/Sdk" > local.properties
  bash gradlew testDebugUnitTest assembleDebug
  ```

## Data & Backups

| Format | What is included | Encrypted inside file? |
| :--- | :--- | :---: |
| **Full ZIP backup** | Entries, tags, checklists, reminders, prefs **+ photos** | Optional (`CHRNZIP1`: `PBKDF2WithHmacSHA256` + `AES-256-GCM`; plain `.zip` still supported) |
| **JSON backup (v1/v2)** | Entries, tags, checklists, reminders, prefs (no image bytes) | No |
| **CSV spreadsheet** | Flat table for Excel/Sheets (formulas neutralized) | No |

- **Migration note:** Upgrading from older plaintext `chronicle.db` builds runs an automatic WAL checkpoint + `sqlcipher_export` + `.bak` atomic swap. Never uninstall or clear storage if a migration issue occurs — see [INCIDENT_RESPONSE.md](INCIDENT_RESPONSE.md).

## Permissions

| Permission | Why |
| :--- | :--- |
| `POST_NOTIFICATIONS` | Deliver reminders you schedule (Android 13+ runtime prompt). |
| `SCHEDULE_EXACT_ALARM` | Optional exact-time alarms (falls back cleanly when revoked). |
| `RECEIVE_BOOT_COMPLETED` | Reschedule pending reminders after device reboot. |
| `VIBRATE` | Subtle vibration on reminder notifications. |
| `USE_BIOMETRIC` | Optional fingerprint/face unlock alongside your 4-digit PIN (merged by `androidx.biometric`). |

**Explicitly absent:** `INTERNET`, `CAMERA`, `RECORD_AUDIO`, `ACCESS_*_LOCATION`, `READ_CONTACTS`, `READ_MEDIA_IMAGES`, and broad storage permissions (photos use Android's zero-permission Photo Picker).

## Privacy

Chronicle collects and transmits **zero data** — no accounts, no analytics, no crash SDKs. Read the full [PRIVACY_POLICY.md](PRIVACY_POLICY.md).

## Development

```bash
# Run lint, unit/Robolectric tests, and JaCoCo coverage summary
bash scripts/audit.sh

# Build release APK
bash gradlew assembleRelease
```

See [USER_MANUAL.md](USER_MANUAL.md) for end-user usage and [CONTRIBUTING.md](CONTRIBUTING.md) for architecture, accessibility, and font-upgrade guides.

## Roadmap

- Configure persistent upload keystore + Google Play launch
- Capture real device screenshots & verify `v1.1.0` controls (icon switching, biometrics, encrypted `.zip` round-trip, SQLCipher migration) on hardware
- Variable Google Fonts TTF upgrade (native Medium/SemiBold/Bold weights)
- Macrobenchmark-generated Baseline Profile

## FAQ

- **Can I recover a forgotten PIN?** No — there is no account or reset server. Reinstalling/clearing storage wipes local encrypted data.
- **Why no cloud sync?** Offline-only privacy is the core guarantee (zero `INTERNET` permission). Move between devices using **Export full ZIP backup**.
- **Does Chronicle run on older phones?** Targets API 24 (Android 7.0) through API 37 (Android 17 preview/stable; Play requires API 36 by 31 Aug 2026).

## Support & Contributing

- Bugs & feature requests: [GitHub Issues](https://github.com/shaikmohammedrehaan48/Chronicle/issues)
- Security issues: **GitHub Private Security Advisories** (*Security → Report a vulnerability*) — see [SECURITY.md](SECURITY.md)
- Contributing & code of conduct: [CONTRIBUTING.md](CONTRIBUTING.md) · [CODE_OF_CONDUCT.md](CODE_OF_CONDUCT.md) · [CHANGELOG.md](CHANGELOG.md)

## License

Chronicle source code is licensed under the [MIT License](LICENSE). Copyright © 2026 Shaik Mohammed Rehaan.

## Credits

Built with Kotlin, Jetpack Compose, Material 3, Room, SQLCipher (`net.zetetic:sqlcipher-android`), WorkManager, DataStore, `androidx.biometric`, and `androidx.profileinstaller`. Bundled SIL OFL 1.1 fonts (Fredoka, Inter, JetBrains Mono, Lora, Plus Jakarta Sans, Space Grotesk) are credited in [NOTICE](NOTICE).
