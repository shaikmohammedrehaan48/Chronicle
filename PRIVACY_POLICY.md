# Privacy Policy — Chronicle

**Effective date:** December 31, 2026  
**Developer:** Shaik Mohammed Rehaan (`shaikmohammedrehaan48@gmail.com`)

Chronicle is built to be private and offline-first.

## 1. Data We Collect
**None.** Chronicle does not require an account, does not contain ads or analytics SDKs, does not request the `INTERNET` permission, and does not transmit any personal data to the developer or any third party.

## 2. Data Stored Locally on Your Device
All journal entries (notes, tasks, checklists, memories, money logs, mood tags, custom categories, preferences, and attached photos) are stored **exclusively on your device**:
- The local Room SQLite database (`chronicle.db`) is encrypted at rest with **SQLCipher (AES-256)** using a random per-device key protected by **Android Keystore (AES-256-GCM)**.
- Newly attached photos are encrypted at rest with **Android Keystore (AES-256-GCM)** before being written to app-private storage (`filesDir/attachments/`).
- Optional 4-digit PIN locks are stored as salted `PBKDF2WithHmacSHA256` hashes (`120,000` iterations, `PBKDF2WithHmacSHA1` fallback on API 24–25) with exponential cooldowns. Optional biometric unlock (fingerprint/face) is handled strictly by Android's OS `BiometricPrompt` — Chronicle never receives or stores biometric data.
- Cloud Auto Backup and device-to-device transfer are explicitly disabled (`android:allowBackup="false"`, plus exclusions in `backup_rules.xml` and `data_extraction_rules.xml`). Non-sensitive UI choices (theme, system dark mode toggle, app icon ID) are cached locally in `chronicle_boot_cache` to prevent cold-launch visual flash.

## 3. User-Initiated Backups & Exports
When you tap **Export full ZIP backup**, you may optionally encrypt the file with a passphrase (`AES-256-GCM`); Chronicle never stores your passphrase and cannot recover it. Unencrypted ZIP, JSON, and CSV exports are decrypted so you can read them or move them to a new device; you are responsible for keeping exported files safe.

## 4. Offline Crash Diagnostics
If Chronicle crashes, it writes technical diagnostics only (app version, Android API level, device model, timestamp, and stack trace — **no notes, titles, amounts, or photos**) to `filesDir/logs/last_crash.txt` on your device. Nothing is uploaded automatically; you may optionally copy and share it in a bug report.

## 5. Permissions Used
- `POST_NOTIFICATIONS` — only to deliver reminders you schedule.
- `SCHEDULE_EXACT_ALARM` — optional, for on-time reminders when allowed by Android.
- `RECEIVE_BOOT_COMPLETED` — to reschedule your saved reminders after reboot.
- `VIBRATE` — subtle reminder alert vibration.
- `USE_BIOMETRIC` — optional fingerprint/face unlock alongside your PIN (only active if you enable it).

Chronicle uses Android's zero-permission Photo Picker for attaching images and never requests camera, location, contacts, microphone, or broad storage permissions.

## 6. Deleting Your Data
Uninstall Chronicle or clear the app's storage in Android Settings to permanently delete all local data, encryption keys, photos, and logs.

## 7. Changes & Contact
Updates to this policy are published in the repository alongside app releases. Questions: `shaikmohammedrehaan48@gmail.com`.
