# Security Policy

## Reporting a Vulnerability

If you discover a security or privacy issue in Chronicle, please report it privately before opening a public issue:

- **GitHub Security Advisories:** use the *Report a vulnerability* button in the repository's **Security** tab.
- **Email:** shaikmohammedrehaan48@gmail.com

Please include steps to reproduce, Android API version, and impact. Reports are acknowledged as soon as possible.

## Security & Privacy Model

- **Offline-first:** Chronicle requests no `INTERNET`, storage, camera, or location permissions.
- **Cloud backup disabled:** `android:allowBackup="false"`, and `chronicle.db`, preferences, PIN DataStore, and `attachments/` are excluded in `backup_rules.xml` and `data_extraction_rules.xml`.
- **PIN lock:** 4-digit PINs are never stored in plaintext. Chronicle stores a 16-byte `SecureRandom` salt + `PBKDF2WithHmacSHA256` (`120,000` iterations, `PBKDF2WithHmacSHA1` fallback on API 24–25) computed off the main thread (`Dispatchers.Default`), compared in constant time (`MessageDigest.isEqual`), with persistent exponential cooldowns (`30s`–`5m` after 5 wrong guesses).
  - *Threat note:* a 4-digit PIN protects against casual access on a locked device, not full offline disk extraction on a rooted device.
- **App-switcher privacy:** enable **Hide screen preview** in *Themes → Privacy & Lock* to set `FLAG_SECURE`.
- **ZIP backups:** extraction enforces Zip-Slip canonical-path checks and strict byte limits per entry (`32 MB` JSON, `20 MB` per photo).
- **CSV exports:** formula characters (`=`, `+`, `-`, `@`) are neutralized before quoting.
