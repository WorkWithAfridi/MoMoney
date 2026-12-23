# Progress

_Keep this file short. Update it at the end of every task: move items between lists and record dates (YYYY-MM-DD)._

## Current phase

**Phase 1: UI/UX on simulated data. COMPLETE (2026-12-22).**

**UI modernization ("MoMoney Studio" + motion) COMPLETE (2026-12-22).** See ADR-010…012.

**UI phases confirmed (2026-12-23):** Android gate re-run on macOS, and the SwiftUI demo compiled and verified on an iOS simulator for the first time.

**Phase 2: production data, trading engine and persistence. COMPLETE (2026-12-23).** See ADR-013…018.

**Next:** awaiting the user's go-ahead for the release phase (signed APK, README screenshots, clean-device install).

**Gate:** do **not** begin release signing, version bumps for submission, or the final assessment submission until the user explicitly instructs it.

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

## Outstanding (in spec priority order)

1. Release (needs authorization):
   - signed APK at `dist/MoMoney.apk` and a version bump;
   - README screenshots;
   - clean-device install test.
2. More Android tests: Compose UI tests beyond the launch smoke test; ViewModel tests for Market and Portfolio.

## Known issues

- A 0.00% P/L can render with a trend color when the cents are nonzero.
- Android UI tests cover app launch only; screen flows are verified manually on the emulator.
- iOS demo: the "Sample data · simulated price" note sits below the fold on the Sample scenario (the segment, "KMP demo" badge and note label it, but the hero card does not).
- iOS demo: a P/L of exactly $0.00 shows the green up-arrow (the facade only exposes `isPnlNegative`); same root cause as the Android 0.00% item above.
- iOS was verified on one simulator size (iPhone 17); no iPad or iPhone SE-class check.
- Font subsets cover Latin-1 plus common symbols; other scripts fall back to the system font.
- Animation smoothness was judged visually on the emulator; no frame-timing (macrobenchmark/JankStats) measurements were taken.
- Compact keypad keys are 40dp tall on screens under 680dp (full-width, so the 48dp minimum holds horizontally only).
- Market data is BTCUSDT shown as USD (ADR-016); a USDT de-peg would be reflected 1:1.
- An all-cash portfolio shows "stale" while offline even though its value is exact.
- Right after a network handover the stream can show "Reconnecting" once before returning to Live (observed on the emulator; self-recovers within seconds).
- `versionName` is still `0.1.0-ui-preview`; bumping it is part of the release phase.
