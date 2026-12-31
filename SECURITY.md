# Security Policy

## Reporting a Vulnerability

If you discover a security or privacy issue in Chronicle, please report it privately before opening a public issue:

- **GitHub Security Advisories:** use the *Report a vulnerability* button in the repository's **Security** tab.
- **Email:** shaikmohammedrehaan48@gmail.com

Please include steps to reproduce, Android API version, and impact. Reports are acknowledged as soon as possible.

## Security & Privacy Model

- **Offline-first:** Chronicle requests no `INTERNET`, storage, camera, or location permissions (optional `USE_BIOMETRIC` is merged by `androidx.biometric`).
- **Cloud backup disabled:** `android:allowBackup="false"`, `android:usesCleartextTraffic="false"`, and `chronicle.db`, preferences, PIN DataStore, and `attachments/` are excluded in `backup_rules.xml` and `data_extraction_rules.xml`. Non-sensitive UI boot preferences (`themeId`, `followSystemTheme`, `appIconId`) are mirrored in `chronicle_boot_cache` (`SharedPreferences`) solely to prevent a cold-launch theme flash.
- **Encrypted database & photos at rest:**
  - The local Room SQLite database (`chronicle.db`) is encrypted with **SQLCipher 4.10.0 (AES-256)** using a random per-device 256-bit passphrase stored encrypted under **AndroidKeyStore (AES-256-GCM)** (`DatabaseKeyManager`). Existing plaintext databases migrate automatically in place via `sqlcipher_export`.
  - Newly attached Memory photos are encrypted before hitting disk with **AES-256-GCM** using a non-exportable `AndroidKeyStore` key (hardware-backed when available) and random per-file IVs (`LocalCipher`). Legacy unencrypted `.jpg` files remain readable. Portable `.zip` backups decrypt photos on export and re-encrypt them on import under the target device's keystore key.
- **Offline crash diagnostics:** technical stack traces only (no notes, titles, amounts, or photos) written to `filesDir/logs/last_crash.txt` (excluded from backups, never transmitted).
- **PIN & biometric lock:** 4-digit PINs are never stored in plaintext. Chronicle stores a 16-byte `SecureRandom` salt + `PBKDF2WithHmacSHA256` (`120,000` iterations, `PBKDF2WithHmacSHA1` fallback on API 24–25) computed off the main thread (`Dispatchers.Default`), compared in constant time (`MessageDigest.isEqual`), with persistent exponential cooldowns (`30s`–`5m` after 5 wrong guesses). Optional **biometric unlock** (`androidx.biometric:biometric:1.1.0`, `BIOMETRIC_STRONG | BIOMETRIC_WEAK`, stored as `biometric_unlock_enabled` in `chronicle_security`) always falls back to `"Use PIN"` and is cleared when the PIN is disabled.
  - *Threat note:* a 4-digit PIN and non-crypto `BiometricPrompt` gate protect against casual access on a locked device alongside OS/keystore protections.
- **SAST & secret scanning:** GitHub Actions runs **CodeQL (`java-kotlin`, `security-extended`)** and pinned **Gitleaks** on pushes, PRs, and scheduled runs.
- **App-switcher privacy:** enable **Hide screen preview** in *Themes → Privacy & Lock* to set `FLAG_SECURE`.
- **ZIP backups & attachment sanitization:** extraction enforces Zip-Slip canonical-path checks, entry count limits (`2,000`), and byte limits (`32 MB` JSON, `20 MB` per photo, `500 MB` total); imported `attachmentPath` values outside `filesDir/attachments/` are discarded. Exported `.zip` archives can optionally be wrapped in a **`CHRNZIP1`** passphrase-encrypted envelope (`PBKDF2WithHmacSHA256`, `120,000` rounds with API 24–25 SHA-1 fallback, 16-byte salt, 12-byte IV, streaming `AES-256-GCM` with explicit `doFinal()` verification before extracting; max `540 MB`). Passphrases are never stored.
- **CSV exports:** formula characters (`=`, `+`, `-`, `@`, `\t`, `\r`) are neutralized before quoting.
