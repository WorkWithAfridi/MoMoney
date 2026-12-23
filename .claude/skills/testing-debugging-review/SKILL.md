---
name: testing-debugging-review
description: Use when writing tests, diagnosing a failure or crash, or reviewing code in MoMoney. Covers the test stack, fakes, debugging on the emulator, and the review checklist.
---

# Testing, debugging and code review

## Test stack and locations

| Kind | Location | Run |
|---|---|---|
| Shared unit tests (domain, data, mock repositories) | `sharedLogic/src/commonTest/kotlin/com/workwithafridi/momoney/` | `./gradlew :sharedLogic:testAndroidHostTest` |
| Room/DataStore persistence tests | `sharedLogic/src/jvmTest/` (JVM test host, real SQLite files) | `./gradlew :sharedLogic:jvmTest` |
| Android ViewModel unit tests | `androidApp/src/test/` (`TradeViewModelTest`: `Dispatchers.setMain`, virtual time drives the freshness clock) | `./gradlew :androidApp:testDebugUnitTest` |
| Compose journeys / Room instrumentation | `androidApp/src/androidTest/` (`UserJourneyTest`, `AppSmokeTest`, `RoomTradingRepositoryDeviceTest`) | `./gradlew :androidApp:connectedDebugAndroidTest` (emulator; set `ANDROID_SERIAL` if a phone is also attached — the task uninstalls the app) |

**Helpers** in `TestSupport.kt`:
- `dec("1.23")` builds a decimal;
- `assertDecimalEquals` compares decimals;
- `MutableTime` is a controllable `TimeProvider`.

**Fixtures:** `DemoFixtures` (`freshAccount`, `populatedAccount`, `sampleQuote`, `REFERENCE_TIME_MILLIS`).

## Writing tests

- **Coroutines:**
  - Use `runTest` with `StandardTestDispatcher`.
  - Advance virtual time (`advanceTimeBy`, `advanceUntilIdle`) instead of real delays.
  - Start the mock market with `autoStart = false`, then use `tick()` for determinism.
- **One behavior per test,** named for that behavior (`buyFloorsQuantityToEightDecimals`).
- **Cover** the rejection paths and edge values, not just the happy path.
- **Never** weaken an assertion to make a test pass. Fix the code or justify the expectation change in the report.

## Debugging

1. **Reproduce first.**
   - Logic bug: a failing `commonTest`.
   - UI bug: an emulator screenshot plus a UI dump.
2. **Check the logs:**
   - Crashes: `adb logcat -b crash -d`.
   - App logs: `adb logcat --pid=$(adb shell pidof com.workwithafridi.momoney)`.
3. **Gradle failures:** rerun with `--stacktrace`. For dependency conflicts, use `./gradlew :androidApp:dependencies --configuration debugRuntimeClasspath`.
4. **Known traps:**
   - The bignum `toPlainString()` member shadows the extension (ADR-004).
   - Git Bash rewrites `/sdcard` paths; use `MSYS_NO_PATHCONV=1`.
   - Reinstalling resets in-memory state.
5. **Fix the root cause,** add a regression test, and re-verify the original repro.

## Code review checklist

- [ ] **Layering:** no `data.*` imports in features, and no platform imports in commonMain (see `clean-architecture-mvvm`).
- [ ] **Money:** no Float or Double, `Decimals.divide` for division, correct floor/scale, `toCanonicalString()` (see `trading-correctness`).
- [ ] **Reuse:** no duplicated component, formatter or calculator (see `design-system`).
- [ ] **State:**
  - immutable UI state;
  - `stateIn` with `WhileSubscribed(5_000)`;
  - `collectAsStateWithLifecycle`;
  - `SavedStateHandle` for user input.
- [ ] **Concurrency:** no unscoped `GlobalScope`, cancellation respected, atomic sections guarded.
- [ ] **UI:**
  - all states handled;
  - tokens only;
  - accessibility (48dp, descriptions);
  - fits 360×640dp;
  - light and dark themes.
- [ ] **Honesty:** simulated or stale data is labelled; nothing is fabricated as live.
- [ ] **Tests and verification:** tests added for the logic, `scripts/verify.sh` passes, and the report only claims what was run.

Report findings in order of severity, each with `file:line` and a concrete failure scenario.

## Android journey tests

- `MoMoneyTestRunner` starts `TestMoMoneyApplication`. A test calls `TestGraph.install(context)` before launching `MainActivity` and `TestGraph.uninstall()` after; the graph uses in-memory Room, a temp DataStore file, the real use cases and `FakeMarketRepository` (fixed $50,000, `setState(...)` for offline/stale).
- Drive screens through `JourneyRobot`. It matches on the **merged** semantics tree; rolling amounts are content descriptions (use `shows`/`waitForText`), keypad keys are content descriptions ("Decimal point", "Delete").
- On a timeout the robot logs the semantics tree under logcat tag `JOURNEY`.

