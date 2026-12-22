# Architecture decisions

_Append-only log. One entry per decision; supersede, never rewrite. These entries override `MoMoney_Project_Document.md` where they differ._

Format: `ADR-NNN · date · title`, then **Decision / Why / Consequences**.

---

### ADR-001 · 2026-12-22 · Shared module is named `sharedLogic`
- **Decision:** Keep the wizard-generated module name `sharedLogic` (the spec says `shared`). The iOS framework is `SharedLogic`.
- **Why:** The Xcode build phase and Gradle wiring already reference it, and renaming adds risk for no benefit.
- **Consequences:** Read `shared/` in the spec as `sharedLogic/`.

### ADR-002 · 2026-12-22 · No Compose Multiplatform; `sharedUI` deleted
- **Decision:** UI is native per platform (Compose on Android, SwiftUI on iOS). The template `sharedUI` module was removed.
- **Why:** Spec Revision 2 explicitly rules out shared UI.
- **Consequences:** Never add `org.jetbrains.compose` plugins or dependencies.

### ADR-003 · 2026-12-22 · Manual constructor DI instead of Hilt
- **Decision:**
  - `AppContainer` is the single composition root, created in `MoMoneyApplication`.
  - ViewModels are created via `appViewModel {}` through the `LocalAppContainer` CompositionLocal.
- **Why:**
  - The graph is small.
  - It avoids KSP and annotation processing on AGP 9.
  - Swapping mock implementations for real ones becomes a one-file change.
- **Consequences:**
  - New dependencies are wired in `AppContainer`.
  - Adopting Hilt later would require a new ADR.

### ADR-004 · 2026-12-22 · Exact decimals with ionspin `bignum` 0.4.0
- **Decision:** All money and quantities use `com.ionspin.kotlin.bignum.decimal.BigDecimal`.
  - BTC is floored to 8 decimals.
  - USD has scale 2.
  - Division uses `Decimals.divide` (precision 40, FLOOR).
- **Why:** KMP-compatible and exact; JVM `BigDecimal` is not allowed in commonMain.
- **Consequences:** bignum *members* `toPlainString()`, `isPositive` and `isNegative` shadow extensions, so project extensions are named:
  - `toCanonicalString()`
  - `isGreaterThanZero`
  - `isLessThanZero`

  Never call `toPlainString()` for display or storage: it emits trailing zeros.

### ADR-005 · 2026-12-22 · Custom Compose Canvas candlestick chart (not Vico)
- **Decision:** `core/designsystem/chart/CandleChart.kt` renders candles, volume, axes, crosshair and pinch/pan.
- **Why:** It gives full control over the live-candle tag, the OHLC crosshair and theming, with no candlestick-compatibility risk. The spec allows a Canvas fallback.
- **Consequences:** Chart features are extended there. Do not add a chart library.

### ADR-006 · 2026-12-22 · UI-first phase on mock repositories
- **Decision:** Phase 1 implements every screen against `data/mock/*` behind the real repository interfaces.
- **Why:** UX can be validated before networking and persistence exist.
- **Consequences:**
  - Real implementations must satisfy the same contracts in `domain/repository`.
  - `DemoTools` (scenario switching, sample portfolio) is debug-only and must be null in production wiring.

### ADR-007 · 2026-12-22 · Toolchain
- **Decision:**
  - Kotlin 2.5.0, AGP 9.3.1 (built-in Kotlin in `androidApp`), Gradle 9.9.3.
  - `com.android.kotlin.multiplatform.library`.
  - compileSdk 37.1, minSdk 26 (raised from 24 for `java.time`).
  - Compose BOM 2026.12.00 and type-safe navigation-compose 2.10.2.
- **Why:** These are the current stable, mutually compatible versions at setup.
- **Consequences:** Ask the user before upgrading AGP, Kotlin or Gradle.

### ADR-008 · 2026-12-22 · Swift interop via a facade of preformatted strings
- **Decision:** `demo/PortfolioDemoFacade` returns simple data classes holding formatted `String`s and `Double` fractions used only for drawing.
- **Why:** It keeps `BigDecimal` and Flow out of the Obj-C/Swift boundary and guarantees no Swift math.
- **Consequences:** New iOS features get a facade method in `sharedLogic/demo` (or `ios/`); they never call domain types directly.

### ADR-009 · 2026-12-22 · Trading rules (Phase 1 engine; the Phase 2 Room repository must keep them)
- **Decision:**
  - Buy quantity is `floor8(usd / price)`, and the debit is `qty × price`.
  - Sell proceeds are `qty × price`.
  - The minimum notional is $1.
  - A quote is fresh if it is at most 5 s old **and** the connection is Live.
  - Duplicate order intents are rejected.
  - P/L uses the average-cost method.
  - No fees or slippage.
- **Why:** Spec §7.
- **Consequences:** Any change to these rules needs a new ADR plus updated tests in `TradeCalculatorTest`.

### ADR-010 · 2026-12-22 · "MoMoney Studio" visual identity replaces Midnight Terminal
- **Decision:**
  - Warm neutral canvas (light `#F3F4F2`, dark `#101110`), white/graphite rounded cards (22dp), bento grouping.
  - Monochrome primary actions: ink pill in light, paper pill in dark. Buy and Sell both use the primary pill on the sheet; on Market, Buy is primary and Sell is tonal.
  - Green/red are split into AA text colors (`positive`/`negative`/`warning`) and graphic-only accents (`positiveAccent` `#55C878`, `negativeAccent` `#E66C65`, …). The bright accents are 1.9–3.1:1 on the canvas, so they are never used for text.
  - Minimal elevation and borders; no gradients, neon or glass effects.
- **Why:** User-requested modernization (calmer, original identity; references were for mood only).
- **Consequences:** Features use tokens only. New semantic colors need both a text-safe and an accent variant when they appear as text and graphics.

### ADR-011 · 2026-12-22 · Bundled Manrope + Inter typography
- **Decision:** Manrope (display, headings, hero figures) and Inter (body, labels, figures), both SIL OFL 1.1, bundled as subset variable fonts in `res/font` (Inter instanced at opsz 14). Tabular figures (`tnum`) on all numeric styles. No downloadable fonts.
- **Why:** Consistent rendering offline and on every device; tabular figures keep ticking prices from jittering.
- **Consequences:** License texts ship in `assets/licenses/` and `THIRD_PARTY_NOTICES.md`, with credit in About. Glyphs outside the subset (Latin-1, punctuation, arrows, −, ≈) fall back to the system font. Re-subset if new scripts or symbols are needed.

### ADR-012 · 2026-12-22 · Motion system and K-line preservation
- **Decision:**
  - Tiers in `theme/Motion.kt`: micro 120 ms, short 200 ms, medium 300 ms, long 420 ms; standard/emphasized/exit easing; press and settle springs.
  - Reusable primitives in `designsystem/motion/` (`pressScale`, `entrance`, `RollingText`, `animatedFraction`).
  - Reduced motion follows the system animator scale (`LocalReducedMotion`); everything snaps or crossfades when it is off.
  - Per-frame values are read in draw/layer phases. Animations never gate trades, navigation or app start (splash timing remains the ViewModel's).
  - The Market and expanded chart remain an OHLCV **candlestick** chart (assessment requirement). Restyling must keep zoom, pan, long-press and tap-scrub, and the `ChartCandle`/`ChartData` API that future Binance REST klines and WebSocket candle updates will feed. Line/area visuals are allowed only as supplementary portfolio/asset trends.
- **Why:** User-requested motion design without compromising correctness, performance or accessibility.
- **Consequences:** New animations reuse these specs and primitives instead of ad-hoc durations.
