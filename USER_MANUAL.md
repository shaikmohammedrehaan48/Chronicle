# Chronicle — User Manual

Chronicle is a private, offline-first calendar journal for Android. Everything stays encrypted on your device with no account or internet required.

## 1. Screens

- **Calendar:** swipe left/right between months, tap the month header to jump anywhere (`1950–2100`), tap any day to read/add entries, view **On this day** throwbacks from previous years, and tap the monthly summary dots/counts (total entries, green dot = Money In, red dot = Money Out, `📸` = Memories, `○` = Tasks) to pop up all matching dates and jump straight to any entry.
- **Timeline:** browse entries chronologically with a continuous date rail, filter by type (`All`, `Note`, `Task`, `Memory`, `Money`) or active `Alerts`, view total `In / Out` money sums, and tap **Show older entries** to load more pages.
- **Search:** instant offline search over titles, bodies, tags, checklists, and moods, plus expandable date-range (`All Time`, `This Week`, `This Month`), tag, and mood filters.
- **Themes:** switch between 7 mood templates, pick from **5 launcher icons** (`Ember`, `Obsidian`, `Violet`, `Botanical`, `Mono`), toggle **Match system dark mode**, Monday/Sunday week start, subtle haptics, **Hide screen preview** (`FLAG_SECURE`), **4-digit PIN lock**, optional **Unlock with fingerprint / face**, and **Backup & Data**.

## 2. Creating & Editing Entries

Tap **`+`** (or a quick-add tile on an empty day) to open the composer:
- **Note:** title + free-form body.
- **Task:** title + interactive checklist rows (tap circles directly from Calendar/Timeline/Search to check off).
- **Memory:** headline, story, and optional photo attachment.
- **Money:** choose **In** or **Out**, enter amount (up to 12 chars, locale currency symbol), and record who/why in the title/body.
- **Metadata:** tap **Add tag, mood, or reminder** to attach an emoji mood, color-coded tag (or create a custom tag up to 32 chars), and a reminder.

Pressing Back with unsaved edits asks before discarding.

## 3. Attachments

Tap **Attach photo** to pick an image through Android's zero-permission Photo Picker. Images are EXIF-rotated, resized, and **encrypted with AES-256-GCM** before saving inside app-private storage. Unused orphan files are cleaned automatically once per day by `WorkManager`.

## 4. Reminders

Toggle **Reminder notification**, grant notification permission (Android 13+), pick a future date/time, and optionally select `Daily`, `Weekly`, or `Monthly` repeat. Month-end dates clamp safely (e.g., Jan 31 → Feb 28/29). Pending reminders reschedule automatically after reboot.

## 5. PIN, Biometric Lock & Recovery

1. Open **Themes → 4-digit PIN lock** to set and confirm a 4-digit PIN.
2. When a PIN is enabled on a supported device, toggle **Unlock with fingerprint / face** for quick unlock with **Use PIN** fallback.
3. Chronicle auto-relocks after **30 seconds** in the background.
4. After **5 wrong attempts**, an exponential cooldown triggers (`30s → 60s → 120s → 5m`).
5. **No recovery server exists:** if you forget your PIN, you must clear app storage or reinstall (which permanently deletes local encrypted data). Export backups regularly.
6. To turn off or change your PIN, open **4-digit PIN lock** and verify your current PIN first.

## 6. Backup, Restore & Import Formats

- **Export / Restore full ZIP backup (recommended):** includes all entries, tags, checklists, reminders, preferences, **and Memory photos**. When exporting, you may optionally set a **passphrase** (`min 6 chars`, `AES-256-GCM`); Chronicle never stores your passphrase, so if forgotten the backup cannot be recovered. Unencrypted `.zip` backups stay fully compatible. Restoring skips duplicates safely.
- **Export / Restore JSON backup:** metadata only (v1 and v2 schemas supported). Missing/external photo paths are cleared safely on import.
- **Export CSV spreadsheet:** opens in Excel/Google Sheets with formula injection characters neutralized (`=`, `+`, `-`, `@`, `\t`, `\r`).

> Unencrypted `.zip`, JSON, and CSV exports are **decrypted** so you can move them to a new device or open them in spreadsheets. Protect them with a passphrase (`.zip`) or store them safely.

## 7. Troubleshooting

- **Updating an APK fails ("App not installed"):** ephemeral CI builds use different signing keys between runs. Export a **full ZIP backup**, uninstall the old build, install the new APK, then restore your ZIP. *(Persistent signing fixes this for future Play/tagged releases.)*
- **Home-screen icon disappeared after updating to `v1.1.0`:** switching to switchable app icons uses `<activity-alias>` entry points — open Chronicle once from your app drawer and pin it again.
- **Reminders arrive late or don't fire:** check Android *App info → Notifications* and disable aggressive battery optimization for Chronicle.
- **App crashed:** reopen Chronicle, go to **Themes → Copy last crash report** (shown only if a crash occurred; technical stack trace only, redacted paths/SQL), and share it in a GitHub Issue.

## 8. FAQ

- **Does Chronicle use the internet?** No — it does not request the `INTERNET` permission.
- **Where are my photos stored?** Encrypted inside Chronicle's private storage; deleting Chronicle deletes them unless exported in a `.zip` backup.
- **Can I hide Chronicle from the Recent Apps switcher?** Yes — enable **Hide screen preview** under *Themes → Privacy & Lock*.
