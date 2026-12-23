---
name: run-tests
description: Workflow to run MoMoney's full verification suite (shared tests, Android build, lint, optional emulator smoke test) and report actual results.
argument-hint: [quick | full | device]
---

# Workflow: run tests and verification

Mode: $ARGUMENTS (default `full`).

| Mode | Steps |
|---|---|
| `quick` | `bash scripts/verify.sh --quick` |
| `full` | `bash scripts/verify.sh` + `./gradlew :androidApp:lintDebug` + `./gradlew :androidApp:testDebugUnitTest` (if `androidApp/src/test` exists) |
| `device` | `full`, plus the emulator smoke test below and `connectedDebugAndroidTest` if `androidApp/src/androidTest` exists |

## Emulator smoke test

Run `adb devices`, then:

1. `./gradlew :androidApp:installDebug`, then launch the app.
2. Go through onboarding (Skip) → demo sign-in → Market (price ticking, chart Ready).
3. Buy $100 → review → confirm → receipt. Check that the Portfolio reconciles.
4. Sell 50%, then check that Activity shows 2 trades.
5. Airplane mode on: the Offline banner shows and trading is disabled; off: back to Live. (Scenario switching via Diagnostics exists only in a `-Pmomoney.demoData=true` build.)
6. Force-stop and relaunch: session, wallet and Activity are unchanged.
7. Run `adb logcat -b crash -d` and confirm it is empty.

## Report format

- **Per command:** the command, PASS/FAIL, counts (tests, failures) and the first relevant error lines on failure.
- **Totals:** as printed by `verify.sh` (Android-host, JVM and `androidApp` unit test results).
- **Skipped:** list every check that was not run and why (e.g. iOS needs macOS; no emulator attached).

Never summarize as "all good" without these numbers.
