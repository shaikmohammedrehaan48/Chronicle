<div align="center">

<img src="docs/assets/banner.jpg" alt="Chronicle — offline-first calendar journal illustration" width="100%" />

<h1>Chronicle</h1>

<p><strong>An offline-first Android calendar journal for notes, task checklists, memories, and money logs — anchored to the exact day they happened.</strong></p>

<p>
  <a href="https://github.com/shaikmohammedrehaan48/Chronicle/actions/workflows/build-apk.yml"><img src="https://github.com/shaikmohammedrehaan48/Chronicle/actions/workflows/build-apk.yml/badge.svg" alt="Build Chronicle APK" /></a>
  <a href="LICENSE"><img src="https://img.shields.io/badge/License-MIT-9E482A.svg" alt="License: MIT" /></a>
  <img src="https://img.shields.io/badge/Platform-Android%207.0%2B%20(API%2024--37)-3B694B.svg" alt="Android API 24-37" />
  <img src="https://img.shields.io/badge/Kotlin-2.4.21-6D28D9.svg" alt="Kotlin 2.4.21" />
  <img src="https://img.shields.io/badge/Jetpack%20Compose-Material%203-155BC2.svg" alt="Jetpack Compose Material 3" />
  <img src="https://img.shields.io/badge/Offline--first-No%20Account%20%7C%20No%20Cloud-2B211C.svg" alt="Offline-first" />
</p>

<p>
  <a href="#-concept">Concept</a> ·
  <a href="#-visuals">Visuals</a> ·
  <a href="#-features">Features</a> ·
  <a href="#-app-flow">Flow</a> ·
  <a href="#-project-structure">Structure</a> ·
  <a href="#-tech-stack--languages">Stack</a> ·
  <a href="#-installation">Install</a> ·
  <a href="#-licenses">Licenses</a>
</p>

</div>

---

## Concept

Most notes apps scatter entries into endless lists. Chronicle anchors every thought to a **calendar date** so you always know *when* and *why* something happened:

- **Note** — quick thoughts, meeting snippets, reflections.
- **Task** — single to-dos or interactive checklists with inline completion toggles.
- **Memory** — bookmarked stories and milestones, optionally paired with a local photo.
- **Money** — simple **In / Out** logs with locale currency formatting and a "who / why" reason.

There are **no accounts, no trackers, and no cloud sync**. Cloud backup is turned off in `AndroidManifest.xml` so entries remain strictly on your device unless you manually export a JSON or CSV backup.

---

## Visuals

### Adaptive & Monochrome Launcher Icon

<p align="center">
  <img src="docs/assets/app-icon.svg" alt="Chronicle adaptive launcher icon and Material You monochrome variants" width="560" />
</p>

### 7 Curated Mood Templates

Every template switches colors, corner geometry, border style, and bundled font pairings together. All palettes are checked for WCAG AA (`>= 4.5:1`) text contrast.

<p align="center">
  <img src="docs/assets/themes-palette.svg" alt="Chronicle 7 curated mood theme palettes" width="100%" />
</p>

### Screen Layout Overview (Schematic)

> *Note: the diagram below is a wireframe schematic matching the Compose layouts in `app/src/main/java/com/example/ui/`. Drop real device captures into [`docs/screenshots/`](docs/screenshots/) once you install your first APK from GitHub Actions.*

<p align="center">
  <img src="docs/assets/screens-overview.svg" alt="Schematic wireframe overview of Calendar, Timeline, Search, Entry Composer, and Themes" width="100%" />
</p>

---

## Features

| Area | Highlights |
| --- | --- |
| **Calendar View** | Fixed 42-slot (`6×7`) swipeable month pager with entry-type glyphs, dual-ring active reminder badge, real-data **On this day** throwback section, monthly entry & money summary footer, Monday/Sunday week start toggle, optional subtle haptics, Month/Year picker (`1950–2100`), tablet two-pane layout (`>= 600.dp` `NavigationRail`), and landscape display-cutout insets. |
| **Timeline View** | Reverse-chronological log with a continuous journal **date rail**, true SQL `LIMIT` windowed paging (`100` entries per page + `Show older entries`), filter chips by entry type and active alerts, SQL `SUM` `In / Out` money totals, and one-tap `Open day` jump back to Calendar. |
| **Instant Search** | Offline Room v4 **FTS4** prefix search over titles & bodies (plus escaped SQL wildcard fallback for `%`, `_`, `\`, and symbols), category/checklist/mood filters, bounded `This Week` / `This Month` calendar ranges, and keyboard `Search` action handling. |
| **Entry Composer** | Same-window editor with spring slide transition, delayed IME focus (no mid-transition stutter), pinned validation banner, unsaved-changes discard guard, safe save-before-close error recovery, checklist editor, zero-permission Photo Picker copied to app-private storage (EXIF-rotated + 12 MB byte-sized `LruCache` + stale orphan cleanup), moods, custom color tags, and recurring reminders (`Once`, `Daily`, `Weekly`, `Monthly`). |
| **Reminders** | `AlarmManager` exact-alarm scheduling with battery-friendly fallback, boot-completed rescheduling (`BootCompletedReceiver`), and automatic recurrence advancement preserving month-end days. |
| **Privacy & PIN Lock** | Optional 4-digit PIN hashed with **PBKDF2** (`120,000` iterations on `Dispatchers.Default`, 16-byte random salt, transparent upgrade from legacy SHA-256), persistent exponential brute-force cooldown (`30s`–`5m` after 5 wrong guesses), 30-second background auto-relock, current-PIN verification before turning off, and optional **`FLAG_SECURE` ("Hide screen preview")** toggle to blur recent apps and block screenshots. |
| **Backup & Export** | **Full portable `.zip` backup/restore** (entries + embedded photos, Zip-Slip & size-bounded extraction), schema v1/v2-compatible JSON export & duplicate-safe merge import, plus CSV spreadsheet export with formula-injection neutralization (`=`, `+`, `-`, `@`). |
| **Accessibility** | `48.dp` minimum touch targets, WCAG AA contrast across all 7 themes, merged TalkBack semantics on day cells, named tag color swatches with checkmarks, `Role.Checkbox`/`Role.RadioButton` semantics, `font_scale = 2.0`-safe flexible heights, and 12h/24h system time format. |

---

## App Flow

```mermaid
flowchart TD
    Launch["App Launch (MainActivity)"] --> SecCheck{"PIN Lock Enabled?"}
    SecCheck -- "Yes (locked)" --> PinGate["PinLockScreen (salted SHA-256 verify)"]
    PinGate -- "Valid PIN" --> Shell["Root Shell (NavigationBar / NavigationRail)"]
    SecCheck -- "No" --> Shell

    Shell --> Cal["Calendar (42-slot month pager + day agenda)"]
    Shell --> Tl["Timeline (grouped by date + type/alert filters)"]
    Shell --> Src["Search (offline SQLite + category/mood/range)"]
    Shell --> Thm["Themes (7 palettes, prefs, PIN, JSON/CSV backup)"]

    Cal -- "FAB / Quick Add / Tap Entry" --> Comp["EntryComposerSheet"]
    Tl -- "FAB / Tap Entry" --> Comp
    Src -- "Tap Entry" --> Comp

    Comp -- "Save" --> Repo["EntryRepository"]
    Repo --> Room[("Room SQLite (chronicle.db)")]
    Repo --> Photos["AttachmentStore (filesDir/attachments)"]
    Repo --> Alarms["ReminderScheduler (AlarmManager)"]
    Alarms -- "Trigger / Boot" --> Recv["ReminderReceiver / BootCompletedReceiver"]
```

### Data & Save Lifecycle

```mermaid
sequenceDiagram
    participant U as User
    participant C as EntryComposerSheet
    participant VM as ChronicleViewModel
    participant R as EntryRepository
    participant DB as Room + AlarmManager

    U->>C: Tap Save
    C->>VM: saveComposer()
    VM->>VM: Validate text, amount, future reminder
    alt Valid
        VM->>R: saveEntry(entity, checklist)
        R->>DB: Transactional upsert + schedule/cancel alarm
        DB-->>VM: Success
        VM->>C: Clear draft & close + Snackbar notice
    else Failure
        DB-->>VM: Error
        VM->>C: Keep draft open + pinned error banner
    end
```

---

## Project Structure

```text
Chronicle/
├── .github/workflows/
│   └── build-apk.yml               # CI: unit tests, debug APK artifact, tag releases
├── app/
│   ├── build.gradle.kts            # App module config (API 24-37, Compose, Room, KSP)
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml # Offline config (allowBackup=false), receivers, permissions
│       │   ├── java/com/example/
│       │   │   ├── ChronicleApp.kt # Application container & notification channel setup
│       │   │   ├── MainActivity.kt # Edge-to-edge root shell, adaptive nav, PIN flow, transitions
│       │   │   ├── data/
│       │   │   │   ├── backup/     # BackupManager (JSON v1/v2 & safe CSV)
│       │   │   │   ├── local/      # Room DB (v3 + migrations), DAO, entities, converters
│       │   │   │   ├── media/      # AttachmentStore (Photo Picker copy, EXIF, byte LruCache)
│       │   │   │   ├── model/      # Domain models, EntryType, MoodOption, SearchFilterState
│       │   │   │   ├── preferences/# ThemePreferences & salted SHA-256 SecurityPreferences
│       │   │   │   └── repository/ # EntryRepository
│       │   │   ├── reminder/       # ReminderScheduler, ReminderReceiver, BootCompletedReceiver
│       │   │   ├── ui/
│       │   │   │   ├── ChronicleStateModels.kt
│       │   │   │   ├── ChronicleViewModel.kt
│       │   │   │   ├── components/ # EntryComponents, EntryComposerSheet, PinLockScreen, Picker
│       │   │   │   │   └── composer/ # ComposerHeaderAndFields, ComposerMetadataAndDialogs
│       │   │   │   ├── screens/    # CalendarScreen, CalendarComponents, Timeline, Search, Themes
│       │   │   │   └── theme/      # MoodTheme (7 AA palettes), MoodThemeTokens, Theme.kt
│       │   │   └── util/           # DateUtils (UTC epochDay, recurrence, locale currency/months)
│       │   └── res/
│       │       ├── drawable/       # Vector adaptive icon, monochrome icon, notification icon
│       │       ├── font/           # 6 bundled SIL OFL TTF fonts
│       │       ├── mipmap-*/       # Adaptive & legacy launcher icons
│       │       ├── values/         # strings.xml, colors.xml, themes.xml
│       │       └── xml/            # backup_rules.xml & data_extraction_rules.xml (excluded)
│       └── test/java/com/example/  # Unit, Robolectric, Room migration, backup, PIN tests
├── docs/
│   ├── assets/                     # README banner, icon SVG, themes SVG, wireframe SVG
│   └── screenshots/                # Drop real device captures here
├── gradle/libs.versions.toml       # Dependency version catalog
├── CONTRIBUTING.md
├── LICENSE                         # MIT License
├── NOTICE                          # Font & library attributions
└── README.md
```

---

## Tech Stack & Languages

| Layer | Technology |
| --- | --- |
| **Languages** | Kotlin (`2.4.21`), XML (Android resources & manifests), SQL (Room queries & migrations), YAML (GitHub Actions) |
| **UI** | Jetpack Compose (BOM `2026.06.01`), Material 3, Material Icons Extended |
| **Architecture** | Single-Activity Compose, MVVM + `StateFlow`, narrow per-route state collection |
| **Persistence** | Room `2.7.0` (SQLite, schema v4 with `exportSchema = true`, migrations `1→2`, `2→3`, `3→4` FTS4), DataStore Preferences `1.1.7` |
| **Async** | `kotlinx.coroutines` `1.10.2` |
| **Scheduling** | Android `AlarmManager` + `BroadcastReceiver` (`POST_NOTIFICATIONS`, `SCHEDULE_EXACT_ALARM`, `RECEIVE_BOOT_COMPLETED`) |
| **Build** | Android Gradle Plugin `9.1.1`, Gradle `9.3.1`, KSP `2.3.14`, Java 11 bytecode (JDK 21 toolchain for Robolectric 4.16.1 / API 36 tests) |
| **Testing** | JUnit 4, Robolectric `4.16.1`, Compose UI Test (`ChronicleUiSmokeTest`), `kotlinx-coroutines-test`, Android Lint |

---

## Installation

### Option 1: Download the APK from GitHub Actions *(no Java or Android Studio needed)*

1. Open the **[Actions](https://github.com/shaikmohammedrehaan48/Chronicle/actions/workflows/build-apk.yml)** tab of this repository.
2. Click the latest green **Build Chronicle APK** run.
3. Under **Artifacts**, download **`Chronicle-release-apk`** (R8-optimized, non-debuggable for smooth 60/120Hz performance).
4. Unzip it to get `app-release.apk`, then install it on your phone:
   - **Direct on phone:** transfer the APK and tap it (allow *Install unknown apps* if prompted).
   - **Via USB / `adb`:**
     ```bash
     adb install -r app-release.apk
     adb shell am start -n com.aistudio.chronicle.kqvzmt/com.example.MainActivity
     ```

> **Maintainers:** add `RELEASE_KEYSTORE_BASE64`, `KEY_ALIAS`, `STORE_PASSWORD`, and `KEY_PASSWORD` in repository **Secrets** so every CI release APK updates in place with the same signing key. Without those secrets, CI falls back to an ephemeral key (uninstall the previous build before installing a new one). Pushing a version tag (`git tag v1.0.0 && git push origin v1.0.0`) automatically publishes a GitHub Release with `app-release.apk` attached.

### Option 2: Build locally from CLI *(no Android Studio needed)*

Prerequisites: **JDK 21** and **Android SDK Command-Line Tools** with `platforms;android-37.0`.

```bash
git clone https://github.com/shaikmohammedrehaan48/Chronicle.git
cd Chronicle
echo "sdk.dir=$HOME/Android/Sdk" > local.properties

# Generate a local debug keystore (or remove signingConfig line in app/build.gradle.kts)
keytool -genkeypair -v -keystore debug.keystore -storepass android \
  -alias androiddebugkey -keypass android -keyalg RSA -keysize 2048 \
  -validity 10000 -dname "CN=Android Debug,O=Android,C=US"

bash gradlew testDebugUnitTest installDebug
adb shell am start -n com.aistudio.chronicle.kqvzmt/com.example.MainActivity
```

### Option 3: Android Studio

1. Open the cloned `Chronicle` folder in Android Studio and let Gradle sync.
2. If Gradle reports a missing `debug.keystore`, either run the `keytool` command above or remove `signingConfig = signingConfigs.getByName("debugConfig")` under `buildTypes.debug` in `app/build.gradle.kts`.
3. Select your emulator or USB/Wi-Fi phone and click **Run**.

---

## App Notes & Current Caveats

- **Offline & privacy posture:** `android:allowBackup="false"`, with `chronicle.db`, `chronicle_prefs`, `chronicle_security`, and `attachments/` explicitly excluded in `backup_rules.xml` and `data_extraction_rules.xml`.
- **Photos in backups:** Use **Export full ZIP backup** / **Restore full ZIP backup** to carry Memory photos across devices safely (with Zip-Slip protection). JSON-only backups keep metadata and local attachment references without embedding image bytes.
- **Exact alarm behavior:** Android 12+ allows users to revoke exact alarms in system settings. Chronicle automatically falls back to `setAndAllowWhileIdle` instead of crashing.
- **Bundled fonts:** All 6 `.ttf` files currently bundled under `app/src/main/res/font/` are single-weight Regular (`400`) static fonts (`fredoka.ttf` and `space_grotesk.ttf` are their Light Regular cuts). Replacing them with variable or multi-weight TTFs will unlock native Medium/SemiBold/Bold glyph rendering.
- **Testing status:** Unit & Robolectric tests live in `app/src/test/java/com/example/` and run automatically on every push in GitHub Actions.

---

## Contributing

Contributions, bug reports, and accessibility/font improvements are welcome! See [CONTRIBUTING.md](CONTRIBUTING.md), [SECURITY.md](SECURITY.md), and the GitHub issue/PR templates (plus weekly Dependabot updates).

---

## Licenses

- **Chronicle source code:** [MIT License](LICENSE) — Copyright © 2026 Shaik Mohammed Rehaan.
- **Bundled fonts:** [SIL Open Font License 1.1](NOTICE) — Fredoka, Inter, JetBrains Mono, Lora, Plus Jakarta Sans, and Space Grotesk.
- **Dependencies:** See [NOTICE](NOTICE) for third-party library licenses.
