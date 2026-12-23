---
name: build-release
description: Use when verifying builds, preparing the signed release APK in dist/, bumping versions, or checking release readiness for the NEXT Ventures submission. Covers the verification gate, signing without leaking secrets, and the clean-install check.
---

# Build verification and APK release preparation

## Standard gate (run after every change)

```bash
bash scripts/verify.sh          # commonMain purity → shared tests → assembleDebug
bash scripts/verify.sh --quick  # skip APK build (logic-only changes)
./gradlew :androidApp:lintDebug # before milestones/releases
```

Treat new compiler warnings as failures to fix. Report the real pass/fail output.

## Versions

- `versionCode` and `versionName` live in `androidApp/build.gradle.kts`. The current version is `1.0.0` (code 1).
- Bump `versionCode` for every distributed APK.
- All library versions live in `gradle/libs.versions.toml`. **Ask the user** before upgrading AGP, Kotlin or Gradle.

## Release signing (ask the user before creating or changing signing)

1. **Keystore:** the release key is `momoney-release.jks` (PKCS12, alias `momoney`) at the repo root, with credentials in `keystore.properties`. Both are gitignored (`*.jks`, `keystore.properties`) and must never be read, printed or committed. Certificate SHA-256: `3204f29cec077dbe41b5b24c8951ae17816244ddf2225e1a65895275ca69a71c` (verify with `apksigner verify --print-certs`).
2. **Gradle wiring (done):** `androidApp/build.gradle.kts` creates the `release` signing config only if `keystore.properties` exists (keys `storeFile`, `storePassword`, `keyAlias`, `keyPassword`). Without it the release APK is unsigned. Never hard-code passwords.
3. **Never** print, commit or paste keystore contents or passwords into logs or reports.

## Release build checklist

- [ ] **Production wiring:**
  - `AppContainer` uses real repositories (Phase 2+);
  - `demoTools` is `null` in release (gate on `BuildConfig.DEBUG`);
  - no "Simulated" labels on real data.
- [ ] **Minification:** R8 and resource shrinking are on (ADR-023). The 49 "kotlin metadata" R8 warnings come from AGP 9.3.1 predating Kotlin 2.5 and are expected. Smoke-test the minified build on an emulator.
- [ ] **Build** with `./gradlew :androidApp:assembleRelease`.
- [ ] **Copy** the output to `dist/MoMoney.apk` (spec §11). Record its SHA-256 and size in the report.
- [ ] **Clean install** (emulator only — set `ANDROID_SERIAL`; never wipe a user's device): run `adb uninstall com.workwithafridi.momoney` and `adb install dist/MoMoney.apk`, then do a full walkthrough:
  - onboarding → trade → kill and relaunch (persistence) → airplane mode (offline/stale) → reconnect;
  - check that the crash buffer is empty.
- [ ] **README:** build, run and test steps; screenshots; assumptions; known limitations. Make sure no secrets are committed (`git status`, `git diff --cached`).
- [ ] **Docs:** update `docs/agent/PROGRESS.md`.
