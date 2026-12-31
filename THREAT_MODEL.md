# Threat Model — Chronicle

**Methodology:** STRIDE, scoped proportionately to an offline-only Android app.  
Implementation parameters transcribed from SECURITY.md and source on 2026-12-31; re-verify on any security-relevant change.  
**Status labels:** `IMPLEMENTED`, `UNVERIFIED`, `GAP`, `N/A`.  
**Cross-references:** `SECURITY.md`, `PRIVACY_POLICY.md`, `TERMS_OF_SERVICE.md`, `docs/PLAY_STORE_CHECKLIST.md`, `INCIDENT_RESPONSE.md`.

---

## 1. Scope & Trust Boundaries

Chronicle is a free, MIT-licensed, offline-only Android app with **zero `INTERNET` permission**, no backend server, no accounts, no remote sync, no billing, and no analytics SDKs. The sole trust boundary is **the Android device**.

Trust zones:
- **TZ-1 — User:** physical operator entering PIN, notes, tasks, memories, money logs, and selecting import/export destinations.
- **TZ-2 — Android OS / TEE:** Android Keystore (hardware-backed when available), lockscreen, process sandbox, Storage Access Framework (SAF), system clipboard, Auto Backup / device-transfer subsystem, and Play/installer signature verification.
- **TZ-3 — Chronicle App Process:** Compose UI, ViewModel, repository, `LocalCipher`, `DatabaseKeyManager`, `ZipBackupManager`, `BackupManager`, `ReminderReceiver`, `OrphanCleanupWorker`, and `LocalCrashLog`.
- **TZ-4 — App-Private Storage (`filesDir` / `databases`):** SQLCipher-encrypted `chronicle.db`, wrapped key `security/db_key.enc`, encrypted photos `attachments/*.enc`, DataStore prefs, and `logs/last_crash.txt`.
- **TZ-5 — Untrusted External Files & Outputs:** user-selected SAF export/import files (JSON, ZIP, CSV) stored outside the app sandbox, plus clipboard buffers shared with other apps/IMEs.

---

## 2. Asset Inventory

| Asset | Location | Sensitivity | Primary risk |
| :--- | :--- | :--- | :--- |
| Encrypted journal database (`chronicle.db`) & photos (`attachments/*.enc`) | TZ-4 | High | Plaintext exposure at rest, failed/partial SQLCipher migration, corruption, loss (no cloud sync). |
| SQLCipher passphrase (`security/db_key.enc`) & Android Keystore master key | TZ-2 / TZ-4 | Critical | Key extraction on compromised OS, key loss causing permanent DB lockout. |
| 4-digit PIN hash, salt & lockout state (`datastore/chronicle_security.preferences_pb`) | TZ-4 | High | Offline/online brute force (only 10,000 combinations), bypass of lock overlay. |
| Exported JSON / ZIP / CSV files | TZ-5 | High | Unencrypted copies left in Downloads/cloud drives; maliciously crafted imports. |
| System clipboard contents | TZ-2 / TZ-5 | Medium | Cross-app/IME snooping of copied crash reports or journal text. |
| `LocalCrashLog` (`logs/last_crash.txt`) | TZ-4 | Medium | Accidental PII leakage in exception messages/stack traces when shared by user. |
| Android Auto Backup / device-transfer snapshots | TZ-2 | High | Off-device exfiltration of DB, preferences, PIN hash, or attachments. |
| Signed APK / release artifacts | Build / TZ-2 | High | Tampered binary, ephemeral signing key churn blocking safe in-place updates. |

---

## 3. Data Flow Diagram (Text / ASCII)

```text
+--------+         +------------------------------------------------------------------+
|  User  |         |                     Device Trust Boundary                        |
| (TZ-1) |         |                                                                  |
+---+----+         |  +-------------------------+      +---------------------------+  |
    |              |  | Chronicle App Process   |      | Android Keystore / TEE    |  |
    |--PIN/input-->|  | (TZ-3)                  |<---->| (TZ-2, non-exportable)    |  |
    |--copy/paste->|  |                         | key  +---------------------------+  |
    |              |  |  +-------------------+  |                                     |
    |              |  |  | SQLCipher Room DB |<-+---> [TZ-4: databases/chronicle.db]  |
    |              |  |  | + LocalCipher     |<-----> [TZ-4: security/db_key.enc]     |
    |              |  |  | + AttachmentStore |<-----> [TZ-4: attachments/*.enc]       |
    |              |  |  | + SecurityPrefs   |<-----> [TZ-4: datastore/chronicle_security.preferences_pb] |
    |              |  |  | + LocalCrashLog   |------> [TZ-4: logs/last_crash.txt]     |
    |              |  |  +-------------------+                                        |
    |              |  |                         |                                     |
    |<--SAF save---|<-|  | Backup / Zip /    |--+---> [TZ-5: JSON / ZIP / CSV files]  |
    |---SAF open-->|->|  | CSV Processor     |<-+---  (untrusted on import)           |
    |              |  |  +-------------------+                                        |
    |              |  |                         |---> [TZ-2/TZ-5: System Clipboard]   |
    |              |  +-------------------------+                                     |
    |              |               X  (blocked: allowBackup=false + XML exclusions)   |
    |              |               v                                                  |
    |              |  [TZ-2: Auto Backup / Device Transfer]                           |
    |              +------------------------------------------------------------------+
    |
    (No network arrows: ZERO INTERNET permission, no backend, no telemetry)
```

---

## 4. STRIDE Threat Analysis

| # | Threat | STRIDE | App? | Attack path | Existing mitigation | Status | Residual risk | Verification step |
| :---: | :--- | :--- | :---: | :--- | :--- | :---: | :--- | :--- |
| T1 | **PIN brute force / missing rate limit** | Spoofing / Elevation | Y | Attacker with unlocked phone tries all 10,000 4-digit PINs against lockscreen, or bypasses optional biometric prompt. | Salted `PBKDF2WithHmacSHA256` (`120,000` rounds; API 24–25 SHA-1 fallback), constant-time compare, persistent exponential cooldown (`30s`–`5m` after 5 wrong tries); in-flight verification guard; optional OS `BiometricPrompt` (`BIOMETRIC_STRONG \| BIOMETRIC_WEAK`, non-crypto gate, suppressed during active PIN lockout, `"Use PIN"` fallback). See `SECURITY.md`. | `UNVERIFIED` | Low–Medium: 4-digit entropy is inherently small against patient physical attacker or clock rollback; non-`CryptoObject` biometric is a convenience gate. | Run unit tests in CI and manually test 5+ PIN failures + biometric prompt/fallback across process restart on an API 24–28 and API 34–37 device. |
| T2 | **Keystore key extraction** | Info Disclosure | Y | Attacker attempts to pull AES-256-GCM master key from disk or app process. | Non-exportable `AndroidKeyStore` AES-256-GCM key with randomized IVs (`LocalCipher`), wrapping photos and DB passphrase. | `UNVERIFIED` | Low on locked modern devices; Medium on rooted/compromised OS where runtime hooks can dump decrypted memory. | Verification API call to run (not existing runtime behavior): run debug-only `KeystoreDiagnostics` calling `SecretKeyFactory` / `KeyInfo.isInsideSecureHardware` on an API 34–37 device; verify `.enc` blobs have no JPEG headers on disk. |
| T3 | **SQLCipher key derivation / plaintext migration failure** | Tampering / Info Disclosure / DoS | Y | Weak/hardcoded key exposes DB; partial migration leaves plaintext `chronicle.db` or corrupts data. | Random 256-bit `SecureRandom` Base64 ASCII passphrase wrapped by `LocalCipher`; WAL checkpoint + `sqlcipher_export` + `.bak` atomic swap. | `UNVERIFIED` | Medium until migration is rehearsed on real installs: interrupted swap or corrupted `db_key.enc` can lock out data (no cloud recovery). | Build release APK, install old plaintext build with sample entries, upgrade to SQLCipher build, confirm intact rows + unreadable header in `chronicle.db`, and rehearse kill-mid-migration test. |
| T4 | **Export file leakage** | Info Disclosure | Y | User exports unencrypted JSON/ZIP/CSV via SAF; decrypted files persist in Downloads, cloud drives, or messaging apps. | Optional passphrase-encrypted `.zip` export (`CHRNZIP1`: `PBKDF2WithHmacSHA256`, `120,000` rounds, API 24–25 SHA-1 fallback, streaming `AES-256-GCM` with explicit `doFinal()` verification; unit-tested in `EncryptedZipEnvelopeTest`). Plain `.zip`, JSON, and CSV exports remain unencrypted for portability; disclosed in `PRIVACY_POLICY.md` and `TERMS_OF_SERVICE.md`. | `UNVERIFIED` | Medium when user chooses unencrypted exports; Low with a strong passphrase on encrypted `.zip`. | Rehearse encrypted `.zip` export, wrong-passphrase rejection, and cross-device restore on a physical signed build. |
| T5 | **Path traversal / malicious import file** | Tampering / Info Disclosure / DoS | Y | Crafted ZIP uses `../` (Zip-Slip), oversized archive (zip bomb), JSON references `/data/.../chronicle.db` in `attachmentPath`, or CSV triggers spreadsheet formulas. | Canonical-path check, random UUID output filename, `2,000` entry limit, `32 MB` JSON / `20 MB` photo / `500 MB` total caps, `attachmentPath` confined to `filesDir/attachments/`, `deleteFileQuietly` dir guard, CSV neutralization (`=`, `+`, `-`, `@`, `\t`, `\r`). Unit/Robolectric tests written. | `UNVERIFIED` | Low once verified on hardware; parser bugs in `org.json`/ZIP stream still possible under malformed inputs. | Run all unit/Robolectric tests in CI, then import crafted Zip-Slip, missing-photo, oversized, and tampered-`attachmentPath` archives on a physical signed build. |
| T6 | **Clipboard leakage** | Info Disclosure | Y | Other apps, IMEs, or clipboard history retain copied `LocalCrashLog` or journal text. | Copy action is user-initiated only; `ClipDescription.EXTRA_IS_SENSITIVE` set on API 33+ for crash-report copy (added in Phase 2e). No auto-clear timer. | `UNVERIFIED` | Low–Medium: user-copied text remains in clipboard until overwritten. | Verify masked clipboard preview on an API 33+ device. |
| T7 | **Android Auto Backup / device-transfer exfiltration** | Info Disclosure | Y | Unencrypted or orphaned DB/prefs/keys/photos uploaded to cloud backup or transferred via USB. | `android:allowBackup="false"`, `backup_rules.xml` & `data_extraction_rules.xml` exclude `chronicle.db`, DataStore files, `attachments/`, `security/`, and `logs/`. | `UNVERIFIED` | Low once OS exclusion is tested; residual risk only if OS OEM ignores rules. | Run `adb shell bmgr backupnow com.aistudio.chronicle.kqvzmt` on a test device and verify no Chronicle files are backed up. |
| T8 | **Rooted / emulated device risks** | Spoofing / Info Disclosure / Tampering | Y | Rooted device or emulator dumps RAM, reads unlocked SQLCipher handle, replaces binaries, or tampers with DataStore lockout timestamp. | `AndroidKeyStore` + `SQLCipher` raise cost against offline file copy; PIN cooldown persists in DataStore. No root detection or Play Integrity (no server). | `GAP` | High on actively rooted/compromised device (inherent to local-only apps without remote attestation). | Document accepted risk in `SECURITY.md`; test backup/DB unreadable via `adb` on non-rooted release build. |
| T9 | **`LocalCrashLog` PII leakage** | Info Disclosure | Y | Uncaught exception message or third-party stack trace embeds a note title, money amount, or file path; user shares it publicly on GitHub Issues. | Capped at `65,536` UTF-16 characters (≈64 KB ASCII), excluded from backup, never uploaded automatically, user copies manually; `formatReport()` redacts absolute `filesDir` paths and SQL `VALUES (...)` literals (Phase 2d). | `UNVERIFIED` | Low–Medium: unusual exception wording could still echo unexpected strings. | Run `LocalCrashLogTest` in CI and trigger a synthetic test crash on device to inspect `logs/last_crash.txt`. |
| T10 | **Stale build / APK tampering / signing churn** | Tampering / Repudiation | Y | Attacker distributes modified APK; ephemeral CI keystore causes signature mismatch across releases, normalizing uninstall/reinstall warnings. | Release build uses R8 obfuscation/shrinking (`isMinifyEnabled = true`, `isShrinkResources = true`); GitHub Actions workflow exists. Persistent signing secrets are **not yet configured** (ephemeral CI keystore fallback). | `GAP` | High until persistent signing key and Play App Signing are enabled; users cannot verify consistent release identity across updates. | Configure `RELEASE_KEYSTORE_BASE64` and passwords in GitHub Secrets, enroll Play App Signing (`docs/PLAY_STORE_CHECKLIST.md`), and verify `apksigner verify --print-certs` matches across two releases. |
| T11 | **App-switcher preview / screenshot exposure** | Info Disclosure | Y | Sensitive notes/money logs appear in Android Recents thumbnail or screenshots. | Optional **Hide screen preview** toggle sets `FLAG_SECURE` (defaults to off). | `UNVERIFIED` | Low when enabled; Medium under default-off setting. | Enable toggle on physical device, confirm blank Recents preview and blocked screenshot. |
| T12 | **Secret committed to repo / CI** | Info Disclosure | Y | Developer accidentally commits keystore, password, or future API key. | No keys currently in APK; `.env.example` removed. CodeQL workflow and pinned `gitleaks` CI workflow configured (Phase 2a). | `UNVERIFIED` | Low today (zero secrets used), Medium as repo grows. | Verify green `gitleaks` and `CodeQL` runs on GitHub Actions; enable GitHub Secret Scanning + Push Protection. |

---

## 5. Not Applicable Controls

Structural basis: **zero `INTERNET` permission, no backend server, no user accounts, no billing/monetization, and no analytics/telemetry SDKs.**

| Control | Status | Rationale |
| :--- | :---: | :--- |
| Play Integrity / device attestation | `N/A` | No backend exists to generate nonces or verify attestation verdicts; client-only checks are trivially bypassed. |
| Remote authentication / session expiry / RBAC | `N/A` | No accounts, tokens, OTP, OAuth, or server-side roles exist. |
| Server-side billing / entitlement checks | `N/A` | App is free and MIT-licensed with no IAP, subscriptions, or ads. |
| Sync conflict handling / network retry | `N/A` | No network layer or remote data store exists; single-device Room DB is sole source of truth. |
| Remote force-update gate | `N/A` | Cannot poll a remote minimum-version flag without adding `INTERNET` permission, violating the offline design. |
| Analytics consent / event privacy | `N/A` | Zero analytics or crash-reporting SDKs are integrated. |

---

## 6. Proportionate Security Posture

A paid third-party penetration test and full OWASP MASTG dynamic engagement are **deferred** for Chronicle because it is a free, MIT-licensed, offline-only personal app with no network attack surface, no multi-tenant backend, no payment processing, and no user accounts.

**Current proportionate assurance stack:**
1. This STRIDE threat model (manual review of device-boundary threats).
2. GitHub CodeQL (`java-kotlin`, `security-extended`) — workflow written, verified by CI run.
3. `gitleaks` secret scanning in CI — pinned version workflow (Phase 2a).
4. MobSF static scan against compiled signed `app-release.apk` — `GAP` (not yet run).
5. Manual code audit + unit/Robolectric security tests (`LocalCipherTest`, `DatabaseKeyManagerTest`, `ZipBackupManagerTest`, `SecurityPreferencesTest`, `ChronicleRepositoryTest`, `LocalCrashLogTest`).

**Mandatory triggers requiring a formal pen test and full MASTG dynamic assessment:**
- Adding `android.permission.INTERNET` or any network client.
- Introducing cloud sync, user accounts, or any backend API.
- Adding monetization (IAP, subscriptions, ads, or payment handling).
- Transferring distribution to a commercial/company entity or charging for the app.

---

## 7. Prioritized Remediation List

| Priority | Gap / Risk | Action | Verification step |
| :---: | :--- | :--- | :--- |
| **P0** | T10 — Ephemeral CI signing | Generate offline upload keystore, store `RELEASE_KEYSTORE_BASE64` + passwords in GitHub Secrets, enroll Play App Signing. | Confirm identical signer SHA-256 across two consecutive CI builds via `apksigner verify --print-certs`. |
| **P0** | T3 — Unverified SQLCipher migration | Execute CI build + unit/Robolectric tests + `androidTest`; test plaintext-to-SQLCipher upgrade on real hardware. | Upgrade pre-populated plaintext APK to SQLCipher APK; verify all rows intact and DB header is no longer `SQLite format 3`. |
| **P1** | T5 / T12 — SAST & secret scan evidence | Run `Build Chronicle APK`, `CodeQL`, and `gitleaks` workflows; run MobSF static scan on `app-release.apk`. | Attach green CI run URL, CodeQL SARIF summary, `gitleaks` output, and MobSF report. |
| **P1** | T1 / T5 / T7 / T11 — Runtime controls | Run physical-device checks (PIN cooldown, crafted ZIP/JSON imports, `bmgr backupnow`, `FLAG_SECURE`, export/import round-trip). | Record pass/fail per device (API 24–28 & API 34–37) and update status labels with evidence links. |
| **P2** | T4 — Encrypted SAF `.zip` exports | Implemented `CHRNZIP1` (`PBKDF2` + streaming `AES-256-GCM`) with `EncryptedZipEnvelopeTest`; verify on physical device. | Cross-device restore without `AndroidKeyStore` + wrong-passphrase rejection on device. |
| **P2** | T6 / T9 — Clipboard & crash-log hygiene | `EXTRA_IS_SENSITIVE` on API 33+ clipboard copy + `LocalCrashLog` redaction (Phase 2d/2e). | Verify masked clipboard preview on API 33+ and green `LocalCrashLogTest`. |
| **P2** | Test coverage visibility | JaCoCo XML+HTML report in CI (Phase 2b). | Archive JaCoCo report artifact on every `main` build. |
| **P3** | Target API deadline & UX proof | API 36 is the Google Play requirement (31 Aug 2026); `targetSdk = 37` is optional only if stable at build time. Execute TalkBack, `2.0x` font-scale, tablet/foldable, predictive-back, and Baseline Profile benchmarks. | Complete `docs/PLAY_STORE_CHECKLIST.md` Sections 4–5 and archive outputs. |
