# Progress

_Keep this file short. Update it at the end of every task: move items between lists and record dates (YYYY-MM-DD)._

## Current phase

**Phase 1: UI/UX on simulated data. COMPLETE (2026-12-22).**

**UI modernization ("MoMoney Studio" + motion) COMPLETE (2026-12-22).** See ADR-010…012.

**UI phases confirmed (2026-12-23):** Android gate re-run on macOS, and the SwiftUI demo compiled and verified on an iOS simulator for the first time.

**Phase 2: production data, trading engine and persistence. COMPLETE (2026-12-23).** See ADR-013…018.

**Phase 3: production hardening and release preparation. COMPLETE (2026-12-23).** See ADR-019…024. Release candidate 1.0.0 is at `dist/MoMoney.apk`.

**Next:** awaiting the user's approval to publish: push to `origin`, tag the release, and submit the repository link.

**Gate:** do **not** push, tag, publish a release or submit the assessment until the user explicitly instructs it.

## Completed

- 2026-12-22 — KMP foundation:
  - `sharedLogic` (android + iosArm64 + iosSimulatorArm64) and `androidApp`.
  - Template module `sharedUI` (Compose Multiplatform) removed.
- 2026-12-22 — Shared domain:
  - exact decimals (bignum);
  - `TradeCalculator`, `PaperTradingEngine`, `PortfolioCalculator`, freshness policy, use cases;
  - repository contracts.
- 2026-12-22 — Mock data layer:
  - seeded market simulator with scenarios (Live, Stale, Disconnected, Offline, Chart error);
  - in-memory trading, session and preferences repositories;
  - deterministic fixtures.
- 2026-12-22 — Android UI (all spec screens):
  - splash, onboarding, demo sign-in;
  - Market with chart and intervals, plus the expanded chart;
  - buy and sell sheets (review, processing, receipt, rejection);
  - Portfolio and Asset detail;
  - Activity with filters and trade details;
  - Profile, Settings, Diagnostics, Reset, About, Sign-out;
  - theme: system, light, dark.
- 2026-12-22 — SwiftUI demo screen consuming `PortfolioDemoFacade` (written; **not compiled** — no macOS host).
- 2026-12-22 — Verification:
  - 18 shared tests pass;
  - `assembleDebug` succeeds;
  - manual emulator walkthrough on a Pixel 10 Pro image, plus simulated small-phone and tablet screens.
- 2026-12-22 — Agent environment: AGENTS.md, CLAUDE.md, `.claude/` settings and skills, `scripts/verify.sh`, `docs/agent/`.
- 2026-12-22 — Git baseline:
  - repository initialized on `main` as an organized initial import (Conventional Commits);
  - tag `v0.1.0-ui-baseline`;
  - `scripts/verify.sh` passes on a fresh clone (18 tests, `assembleDebug` OK).

- 2026-12-22 — UI modernization:
  - Studio tokens (warm canvas, white modules, ink pills, AA text vs graphic accents), bundled Manrope + Inter (OFL, credited in About);
  - motion system (tiers, springs, reduced motion) and primitives; theme cross-fade;
  - every screen restyled; K-line candlestick chart kept and restyled (gestures unchanged);
  - responsive fixes for 360×640dp at font scale 1.3, phone landscape and tablet;
  - SwiftUI demo restyled (not compiled);
  - `verify.sh` passes (18 tests, `assembleDebug`, no warnings); emulator checks in light/dark, small, landscape, tablet, reduced motion, stale/offline/disconnected/chart-error.

- 2026-12-22 — Remote `origin` = github.com/WorkWithAfridi/MoMoney; `main` and tag `v0.1.0-ui-baseline` pushed.

- 2026-12-23 — UI phase confirmation (macOS host, Xcode 27.3):
  - `verify.sh` passes (18 tests, 0 failures; `assembleDebug` OK);
  - iOS demo builds with no Swift or Kotlin warnings (`xcodebuild`, iPhone 17 / iOS 27.0 simulator) and runs;
  - checked: Sample and New account scenarios, light and dark, Dynamic Type from extra-small to AX5; figures match the shared fixtures (0.05655915 BTC × $94,250 = $5,330.70; total $10,280.33);
  - fixes: the app no longer forces dark mode (it follows the system, like Android); at accessibility text sizes the wordmark no longer wraps, the P/L badge and the wallet and activity rows stack instead of breaking numbers, and the hero total scales with Dynamic Type.

- 2026-12-23 — Phase 2 M2 (real market data), commits `e1cde3d`, `5ca7fae`:
  - Ktor REST (`data-api.binance.vision` klines + 24h ticker) with retry, 429/418 handling; combined WebSocket stream (`data-stream.binance.vision`, trade + 4 kline intervals);
  - connection generations, monotonic freshness (5 s, Live, current generation, WS trade only), backoff with jitter, silence watchdog, offline/background pause, REST/WS candle reconciliation, bounded memory;
  - MockEngine and fake-transport tests.
- 2026-12-23 — Phase 2 M3 (persistence), commits `f14d011`…`92a9b20`:
  - Room KMP schema v1 (exported): wallet, trades, order intents, snapshot, candle cache; atomic execution and reset transactions; epoch guard; uncertain-commit resolution; valuation checkpoints for offline value;
  - DataStore session and preferences; sign-out keeps the wallet;
  - `AppContainer` wires Binance + Room + DataStore; mocks and `DemoTools` only in debug builds with `-Pmomoney.demoData=true`;
  - dust liquidation and exact notionals (ADR-015).
- 2026-12-23 — Phase 2 verification:
  - `verify.sh` passes: 57 Android-host + 69 JVM shared tests (incl. Room/DataStore), 6 ViewModel tests, `assembleDebug`, no compiler warnings; lint 0 errors;
  - `connectedDebugAndroidTest`: 3/3 on the emulator (Room on device, duplicate concurrency, app smoke test);
  - emulator (Pixel 9 image, Android 16) with real Binance data: buy $2,500 and sell 50% filled at live prices; wallet, ledger, session, theme and default interval survived force-stop; airplane-mode relaunch showed offline banner, paused trading, cached candles and checkpoint valuation; recovery to Live within 5 s; sign-out kept the wallet; reset persisted; background/foreground resumed the stream;
  - iOS: shared framework compiles for iosArm64 and iosSimulatorArm64; SwiftUI demo builds and runs on the iPhone 17 simulator with unchanged figures.

- 2026-12-23 — Phase 3 (production hardening):
  - fixes: cash-only portfolios valued "Exact" instead of stale; Connecting vs Reconnecting semantics and a 2 s offline grace; percent sign follows the amount (Android and the iOS flat P/L); `!!` removed; dead code and unused resources removed; window-size API instead of `screenHeightDp`; trade-count pluralization; chart labels clear the price tag; sign-in copy;
  - release: version 1.0.0 (code 1), R8 + resource shrinking (6.6 MB), local release keystore (gitignored), no backup or device transfer of app data;
  - tests: injectable `AppContainer` + instrumented `TestGraph`; 6 Compose journey tests; financial-integrity tests (random 80-order session, 12 concurrent sells);
  - README rewritten with screenshots in `docs/screenshots/`;
  - verification: `verify.sh` passes (64 Android-host + 78 JVM shared tests, 7 Android unit tests, 0 compiler warnings); `connectedDebugAndroidTest` 9/9 on the emulator; lint 0 errors (5 upgrade-suggestion warnings); iOS demo builds and runs on the iPhone 17 simulator;
  - signed `dist/MoMoney.apk` clean-installed on the emulator with live Binance data: buy/sell, persistence, offline cold start, recovery, sign-out/in, reset, dark, landscape and small screen; empty crash log.

## Outstanding

1. Publication (needs authorization): push `main`, tag `v1.0.0`, submit the repository link.
2. Optional: ViewModel tests for Market and Portfolio; a physical-device install and cold-start measurement.

## Known issues

- Android journey tests use a fake market feed; the live Binance path is covered by repository tests and manual emulator checks.
- iOS demo: the "Sample data · simulated price" note sits below the fold on the Sample scenario (the segment, "KMP demo" badge and note label it, but the hero card does not).
- iOS was verified on one simulator size (iPhone 17); no iPad or iPhone SE-class check.
- Font subsets cover Latin-1 plus common symbols; other scripts fall back to the system font.
- Animation smoothness was judged visually on the emulator; no frame-timing (macrobenchmark/JankStats) measurements were taken.
- Compact keypad keys are 40dp tall on screens under 680dp (full-width, so the 48dp minimum holds horizontally only).
- Market data is BTCUSDT shown as USD (ADR-016); a USDT de-peg would be reflected 1:1.
- R8 (bundled with AGP 9.3.1) prints 49 "kotlin metadata" warnings because it predates Kotlin 2.5; harmless, removed by an AGP upgrade (needs approval).
- Cold start measured only on the emulator (about 2–3.5 s).
- The release keystore exists only on this machine; losing it prevents signed updates.
