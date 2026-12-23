# Progress

_Keep this file short. Update it at the end of every task: move items between lists and record dates (YYYY-MM-DD)._

## Current phase

**Phase 1: UI/UX on simulated data. COMPLETE (2026-12-22).**

**UI modernization ("MoMoney Studio" + motion) COMPLETE (2026-12-22).** See ADR-010…012.

**UI phases confirmed (2026-12-23):** Android gate re-run on macOS, and the SwiftUI demo compiled and verified on an iOS simulator for the first time.

**Next:** awaiting the user's go-ahead for Phase 2.

**Gate:** do **not** begin Phase 2 (real Binance data, Ktor, Room, DataStore) until the user explicitly instructs it.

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

## Outstanding (in spec priority order)

1. **Phase 2 (M2):**
   - Ktor `BinanceMarketRepository`, REST klines and WS trade+kline, merged by interval and open time;
   - backoff reconnect;
   - MockEngine tests.
2. **Phase 2 (M3):**
   - Room KMP wallet, trade ledger, snapshot and candle cache, with atomic trade and reset transactions;
   - DataStore session and preferences.
3. Swap the `AppContainer` wiring; remove `demoTools` from production builds; offline and cached states with real data.
4. Android tests:
   - ViewModel unit tests;
   - Room instrumentation tests;
   - a Compose UI smoke test.
5. Release:
   - signed APK at `dist/MoMoney.apk`;
   - README screenshots;
   - clean-device install test.

## Known issues

- State is in memory only. Process death or reinstall resets the session and wallet. This is expected until M3.
- A 0.00% P/L can render with a trend color when the cents are nonzero.
- No Android unit or UI tests yet; Android verification so far is manual on the emulator.
- iOS demo: the "Sample data · simulated price" note sits below the fold on the Sample scenario (the segment, "KMP demo" badge and note label it, but the hero card does not).
- iOS demo: a P/L of exactly $0.00 shows the green up-arrow (the facade only exposes `isPnlNegative`); same root cause as the Android 0.00% item above.
- iOS was verified on one simulator size (iPhone 17); no iPad or iPhone SE-class check.
- `Platform.kt` (`expect fun getPlatform`) is unused template code and can be removed.
- Font subsets cover Latin-1 plus common symbols; other scripts fall back to the system font.
- Animation smoothness was judged visually on the emulator; no frame-timing (macrobenchmark/JankStats) measurements were taken.
- Compact keypad keys are 40dp tall on screens under 680dp (full-width, so the 48dp minimum holds horizontally only).
