# Incident Response Playbook — Chronicle

**Scope:** Offline-only Android app (`com.aistudio.chronicle.kqvzmt`), single-maintainer open-source project (MIT).  
Implementation parameters transcribed from SECURITY.md and source on 2026-12-31; re-verify on any security-relevant change.  
**Status labels:** `IMPLEMENTED`, `UNVERIFIED`, `GAP`, `N/A`.  
**Cross-references:** `THREAT_MODEL.md`, `SECURITY.md`, `PRIVACY_POLICY.md`, `TERMS_OF_SERVICE.md`, `docs/PLAY_STORE_CHECKLIST.md`.

> **Governance note:** SLAs below represent **target commitments for a solo maintainer**, not staffed 24/7 on-call coverage.

---

## 1. Severity Matrix

| Severity | Definition | Concrete Chronicle examples |
| :---: | :--- | :--- |
| **S1 — Critical** | Confidentiality breach of encrypted local data, arbitrary file write/delete, or widespread permanent data loss/lockout. | Encrypted DB key exposure (`security/db_key.enc` leak); ZIP/JSON path traversal enabling arbitrary file write/delete; SQLCipher migration deleting/locking out existing user journals; tampered/compromised release signing key. |
| **S2 — High** | Broken core launch or widespread stability failure affecting active rollout users, or PIN lock bypass without physical DB access. | Crash-on-launch regression in staged rollout (e.g., `UnsatisfiedLinkError` for `libsqlcipher.so` or R8 stripping JNI); ANR freeze on Calendar/Timeline; PIN overlay bypassed via back gesture/lifecycle edge case; `BOOT_COMPLETED` crash loop. |
| **S3 — Medium** | Core feature broken for a subset of users or data, with workaround available. | JSON/ZIP/CSV export or import fails on a specific data subset (e.g., legacy v1 backup, non-JPEG photo, emoji/special chars); recurring reminders fail to reschedule on one API level; `FLAG_SECURE` fails to apply on a specific screen. |
| **S4 — Low** | Cosmetic, contrast, copy, layout, or minor non-data-losing defect. | Theme chip contrast/alignment defect; truncation at large `fontScale`; typo in UI string; minor tablet spacing issue; documentation mismatch. |

---

## 2. Triage Cadence, Owner & Target SLA

**Owner role:** Repository Maintainer / Release Owner (`shaikmohammedrehaan48@gmail.com` — flagged `NEEDS_USER` for removal or role address). Backup owner: **none currently** (`GAP` — solo project).

| Severity | Triage cadence | Initial acknowledgement | Status update cadence | Target mitigation / fix |
| :---: | :--- | :--- | :--- | :--- |
| **S1** | Immediate upon sighting (monitor advisories/email daily during active rollouts) | **<= 24 hours** | Every **24 hours** until mitigated | initial acknowledgement <= 24h; rollout halted immediately; mitigation target <= 7 days (best effort, solo maintainer) |
| **S2** | Daily during staged rollout; 2×/week steady state | **<= 48 hours** | Every **48 hours** | Halt rollout; hotfix within **5 days** |
| **S3** | Weekly triage | **<= 5 business days** | On state change | Next scheduled patch release (**<= 30 days**) |
| **S4** | Bi-weekly / milestone triage | **<= 10 business days** | On PR/release | Backlog / next minor release |

*Triage adoption status:* `GAP` (policy defined here; not yet operationalized across an active Play Console release).

---

## 3. Intake Channels & Reporter Requests

| Channel | Use for | Privacy note |
| :--- | :--- | :--- |
| **GitHub Private Security Advisories** (*Security → Report a vulnerability*) | S1/S2 security defects, crypto/key issues, path traversal, PIN bypass. | Preferred for embargoed reports before public disclosure. |
| **Owner Email** (`shaikmohammedrehaan48@gmail.com`) | Security reports if no GitHub account, or private crash/migration assistance. | Same embargo expectations as private advisories. |
| **GitHub Issues** (public) | S2–S4 non-security bugs, crashes, UX/accessibility defects. | Remind users **not** to post private data. |
| **`LocalCrashLog` copy flow** (*Themes → Copy last crash report*) | User-attached offline stack trace (`filesDir/logs/last_crash.txt`, max `65,536` UTF-16 characters (≈64 KB ASCII)). | `UNVERIFIED` on device; **no live crash dashboard** (`GAP`). |

**Request from reporter:**
- App version (`versionName` / `versionCode`) and install source (Play Store vs. GitHub APK).
- Android version (API level), device model, and screen type (phone/tablet/foldable).
- Minimal steps to reproduce, expected vs. actual behavior.
- Copied `LocalCrashLog` output (after reporter reviews it to ensure no personal strings appear in exception messages).

**Explicitly do NOT request:**
- User's 4-digit PIN.
- `chronicle.db`, `security/db_key.enc`, or `attachments/` files.
- Personal JSON/ZIP/CSV exports containing real journal entries (ask for a synthetic repro file instead).

---

## 4. Rollback Playbook (Staged Rollout `5% → 20% → 50% → 100%`)

*Status:* **`UNVERIFIED`** — rollout ladder is written in `docs/PLAY_STORE_CHECKLIST.md`, not yet active in Play Console.

**Decision owner:** Repository Maintainer (sole authority to halt, roll back, or promote a rollout stage).

### Measurable Halt Thresholds (evaluate >= 48 hours per stage before promoting)

| Signal | Source | Halt immediately if | Hold / investigate if |
| :--- | :--- | :--- | :--- |
| **User-perceived crash rate** | Play Console → Android Vitals | **>= 1.09%** (Play bad-behavior threshold) or **>= 0.5%** *(playbook-proposed, not yet in PLAY_STORE_CHECKLIST.md)* increase over prior version | **>= 0.5%** *(playbook-proposed, not yet in PLAY_STORE_CHECKLIST.md)* (or crash-free rate drops below **99.5%** *(playbook-proposed, not yet in PLAY_STORE_CHECKLIST.md)*) |
| **User-perceived ANR rate** | Play Console → Android Vitals | **>= 0.47%** (Play bad-behavior threshold) | **>= 0.25%** *(playbook-proposed, not yet in PLAY_STORE_CHECKLIST.md)* |
| **"App not opening" / migration lockout reports** | Email + GitHub Issues + Play Reviews | **>= 2 independent reports** on the same build (or **1 confirmed** data-loss/migration failure) | **1 unconfirmed report** (pause promotion until reproduced) |
| **Confirmed S1 security report** | Private advisory / email | **1 reproducible report** | Any plausible exploit report pending triage |

### Exact Play Console Halt / Rollback Procedure
*(Steps below are `UNVERIFIED` — Play Console tracks are not yet live.)*

1. Open **Google Play Console → Chronicle → Release → Production → Manage rollout**.
2. Click **Halt rollout** immediately when any halt threshold triggers.
3. Record exact build `versionCode`, rollout %, timestamp (UTC), and triggering metric/report URL.
4. **If rollback is required** (Play does **not** downgrade already-updated devices automatically):
   - Keep the broken release halted.
   - Revert offending commit(s) on `main`, bump `versionCode`, run full CI + `CodeQL` + `gitleaks` + manual upgrade/smoke verification, and publish through **Internal testing → 5% staged rollout**.
5. **For GitHub Releases APK distribution:** mark the affected GitHub Release as **pre-release / withdrawn** with a warning banner at the top of release notes.

---

## 5. SQLCipher Migration Recovery Procedure

Every runtime recovery step below is **`UNVERIFIED`** until rehearsed against a pre-populated plaintext `chronicle.db` on physical hardware.

### How a failed or partial migration manifests
- Crash on first launch after upgrade with `IOException("SQLCipher migration failed")`, `SQLiteException: file is not a database` *(expected SQLCipher runtime message, not a Chronicle source string)*, or `UnsatisfiedLinkError` (`libsqlcipher.so`).
- `databases/chronicle.db.plaintext.bak` or `databases/chronicle.db.encrypting.tmp` left behind on disk (atomic swap did not complete).
- Key file `filesDir/security/db_key.enc` unreadable after OS Keystore invalidation or corrupted write.

### Safe recovery paths (data-first)
1. **Before anything else:** tell affected users **do NOT uninstall Chronicle and do NOT tap "Clear storage"** — both permanently delete `chronicle.db`, `.bak`, and `security/db_key.enc`.
2. **Halt rollout** immediately (Section 4) if even **1** verified migration failure occurs.
3. **Classify the failure:**
   - *Case A — `chronicle.db` still plaintext (`SQLite format 3` header) or `.bak` intact:* source data is safe; ship a hotfix correcting migration/packaging and re-run migration cleanly on next launch.
   - *Case B — `UnsatisfiedLinkError` (native lib missing/stripped):* data on disk is untouched; ship a hotfix correcting packaging/ProGuard rules — do **not** run destructive migration fallback.
   - *Case C — Encrypted DB exists, `db_key.enc` lost/corrupted:* keys cannot be recovered by the maintainer; advise user to restore from their last exported JSON/ZIP backup into a fresh install if available.
4. **Hotfix vs. halt:** halt only while root cause is unknown; ship hotfix (`versionCode + 1`) only after reproducing, verifying zero data loss across upgrade from plaintext DBs, and passing CI + `CodeQL`.
5. **User guidance (while awaiting hotfix):** keep Chronicle installed, avoid creating new entries if launch fails repeatedly, and export a **full ZIP backup** once a working build opens.

*Prohibited:* never add `fallbackToDestructiveMigration()` on production `chronicle.db`.

---

## 6. Data-Loss / Export-Corruption Incident Path

1. **Confirm scope:** affected version(s), entry types (`NOTE`, `TASK`, `MEMORY`, `MONEY`), format (`ZIP`, `JSON`, `CSV`), and whether corruption hits DB, export file, or import path.
2. **Contain:** halt Play rollout and add a warning banner to the affected GitHub Release notes immediately.
3. **Protect existing data:** instruct users to keep Chronicle installed, keep older good backups intact, and pause importing new files until the fix ships.
4. **Preserve compatibility:** maintain v1/v2 JSON backup parsing (`BackupManager`) and ensure damaged archives never modify existing DB rows.
5. **User notification wording:**

```text
Chronicle Notice — [Issue Title] (affected version: [versionName / versionCode])

We halted the rollout of Chronicle [versionName] after identifying an issue
that can cause [describe exact symptom].

What to do now:
- Do NOT uninstall Chronicle or clear app storage, because Chronicle is
  offline-only and uninstalling permanently deletes local data and keys.
- Keep any older backup files (.zip / .json / .csv) intact; do not overwrite them.
- [Workaround if one exists.]

Status: A fix is in progress ([link to GitHub issue / advisory]).
We will update this notice once [fixed versionName] is available.
```

6. **GitHub Security Advisory fields:** Title & S1/S2 rating; affected & patched `versionName`/`versionCode`; concrete offline prerequisites; confidentiality/integrity/data-loss impact; workaround; credits & disclosure timeline.

---

## 7. Post-Incident Review

Complete within **7 days** of closing any S1 or S2 incident. Track follow-ups as individual GitHub Issues labeled `security`, `stability`, or `release-ops` with a milestone.

### Blameless Post-Incident Writeup Template

```markdown
## Post-Incident Review — [YYYY-MM-DD] [Short Title]
- **Severity:** S1 | S2 | S3 | S4
- **Owner:** [maintainer-handle]
- **Affected build(s):** [versionName / versionCode]
- **Duration:** [first report UTC] -> [mitigation verified UTC]
- **Rollout / release action:** [halted at X% / withdrawn / hotfix versionCode]

### Summary
What broke, who was affected, and how users experienced it (no blame).

### Timeline (UTC)
- [HH:MM] First signal received via [channel]
- [HH:MM] Triage confirmed severity & halted rollout / added warning
- [HH:MM] Root cause isolated
- [HH:MM] Fix merged, CI/CodeQL verified, hotfix released

### Root Cause Analysis
- **Direct trigger:** ...
- **Why existing tests/CI missed it:** ...
- **Contributing factors:** ...

### What Went Well / What Didn't
- **Went well:** ...
- **Didn't:** ...

### Action Items (linked to GitHub Issues)
- [ ] #[issue] — [specific code, test, or playbook change] (owner, due date)
```

---

## 8. Known Open Verification Items

- [x] **Green CI run on `v1.1.0`** (`Build Chronicle APK`: R8 `assembleRelease`, 54 unit/Robolectric/UI tests, `lintDebug`, JaCoCo `2785/7184` = `38.8%`) — verified in CI (`52986629536`, `52988044357`).
- [ ] **Persistent release signing & Play App Signing** (`RELEASE_KEYSTORE_BASE64` + passwords in GitHub Secrets) — `GAP`.
- [x] **CodeQL (`security-extended`) workflow execution** — passed in CI (`52986629650`, `52988007848`).
- [x] **`gitleaks` CI secret scan execution** — passed in CI (`52986629593`, `52988006729`).
- [x] **JaCoCo code coverage report** — generated in CI (`38.8%` line coverage on `v1.1.0`).
- [ ] **Baseline Profile compilation & cold-start benchmark** (`profileinstaller:1.4.1` + `baseline-prof.txt`) — `UNVERIFIED`.
- [ ] **Physical-device signed-build export/import, encrypted ZIP round-trip, biometrics, app-icon switching & SQLCipher migration rehearsal** — `UNVERIFIED`.
- [ ] **Physical-device UX & accessibility pass** (TalkBack, `2.0x` font-scale, tablet/foldable/split-screen, API 34–37 predictive back, `FLAG_SECURE`, `LocalCrashLog` copy flow, dark/OLED visual check) — `UNVERIFIED`.
- [ ] **Active Play Console staged rollout & Android Vitals monitoring** — `GAP`.
- [ ] **Live crash dashboard** (none; offline `LocalCrashLog` only) — `GAP` (accepted tradeoff).
- [ ] **Target API deadline compliance:** API 36 is the Google Play requirement (31 Aug 2026); `targetSdk = 37` is optional only if stable at build time — `UNVERIFIED`.
