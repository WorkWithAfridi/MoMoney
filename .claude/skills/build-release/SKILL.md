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

- `versionCode` and `versionName` live in `androidApp/build.gradle.kts`. The current version is `0.1.0-ui-preview`.
- Bump `versionCode` for every distributed APK.
- All library versions live in `gradle/libs.versions.toml`. **Ask the user** before upgrading AGP, Kotlin or Gradle.

## Release signing (ask the user before creating or changing signing)

1. **Keystore** location is the user's choice; outside the repo is preferred. Credentials go in `keystore.properties` at the root, which is gitignored together with `*.jks` and `*.keystore`.
2. **Gradle wiring:** in `androidApp/build.gradle.kts`, read `keystore.properties` if it exists. Leave release unsigned otherwise. Never hard-code passwords.
3. **Never** print, commit or paste keystore contents or passwords into logs or reports.

## Release build checklist

- [ ] **Production wiring:**
  - `AppContainer` uses real repositories (Phase 2+);
  - `demoTools` is `null` in release (gate on `BuildConfig.DEBUG`);
  - no "Simulated" labels on real data.
- [ ] **Minification:** `isMinifyEnabled = true` with R8 keep rules for kotlinx-serialization, Ktor and Room as needed. Smoke-test the minified build.
- [ ] **Build** with `./gradlew :androidApp:assembleRelease`.
- [ ] **Copy** the output to `dist/MoMoney.apk` (spec §11). Record its SHA-256 and size in the report.
- [ ] **Clean install:** run `adb uninstall com.workwithafridi.momoney` and `adb install dist/MoMoney.apk`, then do a full walkthrough:
  - onboarding → trade → kill and relaunch (persistence) → airplane mode (offline/stale) → reconnect;
  - check that the crash buffer is empty.
- [ ] **README:** build, run and test steps; screenshots; assumptions; known limitations. Make sure no secrets are committed (`git status`, `git diff --cached`).
- [ ] **Docs:** update `docs/agent/PROGRESS.md`.
