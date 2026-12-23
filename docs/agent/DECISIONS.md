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

### ADR-013 · 2026-12-23 · Phase 2 dependencies: Ktor, Room KMP + KSP, DataStore, JVM test host
- **Decision:**
  - Ktor 3.6.3 (OkHttp engine on Android/JVM, Darwin on iOS), kotlinx-serialization-json 1.13.0.
  - Room KMP 2.8.5 with KSP 2.3.16 and `androidx.sqlite:sqlite-bundled` 2.6.2 (same SQLite on every platform); DataStore Preferences 1.3.0.
  - `androidx.room`, `androidx.sqlite` and `androidx.datastore` are multiplatform artifacts and are allowed in commonMain. `scripts/verify.sh` allowlists exactly these three.
  - A `jvm()` target in `sharedLogic` exists **only** as a test host (`jvmTest`) for real Room/DataStore files without an Android Context.
  - `-Xexpect-actual-classes` is enabled for Room's generated `MoMoneyDatabaseConstructor`.
- **Why:** Spec §8–§9 call for Ktor, Room and DataStore. KSP is Room's only supported code generator. Kotlin, AGP and Gradle were not changed.
- **Consequences:** Every new Room target needs its `kspXxx` configuration. sqlite-bundled stays on the 2.6 line that Room 2.8 depends on, even though lint reports 2.7.1.

### ADR-014 · 2026-12-23 · Persistence schema and atomic execution
- **Decision:**
  - Schema v1 (exported in `sharedLogic/schemas/`, checked in): `wallet` (singleton row), `trades` (unique `intentId` and `sequence`), `order_intents` (kept across resets), `portfolio_snapshot` (singleton), `candles` (PK symbol+interval+openTime).
  - Money is stored as canonical decimal TEXT, never REAL.
  - Execution is a single `immediateTransaction`: dedupe the intent, re-read the wallet, compare the account epoch, run `PaperTradingEngine`, then write the wallet, ledger row, intent and snapshot. No network I/O inside the transaction.
  - If the commit outcome is unknown (an exception after the call started), the use case looks the intent up under `NonCancellable` and reports Filled or `STORAGE_FAILURE`. It never retries automatically, including after process death.
  - Reset deletes trades and rewrites the wallet with `epoch + 1` in one transaction. Orders reviewed against an older epoch are rejected with `ACCOUNT_CHANGED`.
  - No destructive migration fallback. Every future schema change ships an explicit migration and a new exported JSON.
- **Why:** Spec §8.4 and §15: no double fills, no partial writes, no lost trades.
- **Consequences:** Account reads use one reader transaction triggered by the invalidation tracker, so the wallet and ledger are always mutually consistent.

### ADR-015 · 2026-12-23 · Exact notionals and dust liquidation
- **Decision:** USD notionals are exact (`btc × price`, not rounded to cents) in the ledger and the wallet, and are rounded only for display. A SELL of the **entire** BTC balance is allowed even below the $1 minimum, so dust can always be cleared.
- **Why:** Rounding notionals to cents leaks or creates value over many trades. Without the dust exception, a user could be left with an unsellable balance.
- **Consequences:** Displayed figures can differ from stored values in the sub-cent digits. Tests assert the exact stored values.

### ADR-016 · 2026-12-23 · BTCUSDT is presented as BTC/USD
- **Decision:** Market data comes from Binance's public `BTCUSDT` market (`data-api.binance.vision` REST, `data-stream.binance.vision` WebSocket). Prices are treated as USD 1:1 and labelled BTC/USD.
- **Why:** The spec specifies a USD wallet. USDT tracks USD closely, and Binance's public data endpoints carry no BTCUSD spot pair.
- **Consequences:** Documented in the README and in About. No API keys and no private or trading endpoints.

### ADR-017 · 2026-12-23 · One combined market stream, foreground only
- **Decision:**
  - One WebSocket per app: a combined stream of `btcusdt@trade` plus `@kline_1m/5m/15m/1h`, owned by `BinanceMarketRepository`.
  - Every connection gets a new generation number, and quotes carry it. Only WS trade quotes from the current generation while Live, positive, and at most 5 s old on the monotonic clock may execute. REST prices never execute.
  - Reconnect with exponential backoff (1 s → 30 s, ×2, ±20% jitter). A 15 s silence watchdog reconnects. After a reconnect, history is reloaded for intervals on screen.
  - The stream closes when the app is backgrounded (`ProcessLifecycleOwner`) or the device is offline (`ConnectivityManager`), and resumes on foreground or reconnect.
  - Candle memory is bounded to 500 per interval, and closed candles are cached in Room.
- **Why:** Keeping all intervals on one socket makes interval switches instant and needs no resubscribe protocol. Pausing in the background saves battery and data.
- **Consequences:** After resume, the first trades are needed before trading re-enables (usually under 1 s).

### ADR-018 · 2026-12-23 · Simulated data is debug-only and opt-in
- **Decision:** `BuildConfig.DEMO_DATA` is false by default and always false in release. A debug build opts in with `-Pmomoney.demoData=true`, which wires the mock market, in-memory repositories and `DemoTools`. Production wiring uses Binance, Room and DataStore, and `demoTools` is null.
- **Why:** Spec rule: simulated data must never be presented as live. ADR-006 required `DemoTools` to be absent in production.
- **Consequences:** The "Simulated data" badge, "Demo feed" labels and the About copy derive from the data source, so they stay correct in both modes.

### ADR-019 · 2026-12-23 · Cash-only valuation is exact, not stale
- **Decision:** `Valuation.CashOnly` is used when the wallet holds 0 BTC and there is no fresh price. The UI shows "All cash · exact value" with an "Exact" chip in a neutral tone.
- **Why:** USD needs no market price, so labelling an all-cash portfolio "stale" while offline was misleading.
- **Consequences:** With a fresh price an all-cash portfolio is still `Live`. `Stale` and `Unavailable` now apply only when BTC is held.

### ADR-020 · 2026-12-23 · Connection state semantics and a 2 s offline grace
- **Decision:**
  - `RECONNECTING` means an unexpected drop of a stream that had delivered data. Failed first attempts, cold starts and returning to the foreground read as `CONNECTING`.
  - Going offline is applied after a 2 s debounce, so a brief connectivity blip during a network handover does not tear down a working socket. The first value (cold start offline) applies immediately.
- **Why:** Phase 2 showed "Reconnecting" for normal starts and flickered to Offline on handovers.
- **Consequences:** The offline banner appears up to 2 s after connectivity is lost. Price freshness (5 s) still gates trading in that window, so no stale price can execute.

### ADR-021 · 2026-12-23 · Injectable AppContainer and an instrumented test graph
- **Decision:** `AppContainer` takes its repositories, clock and scope through the constructor; `AppContainer.create()` chooses production or the debug demo wiring. `MoMoneyApplication.container` is `open`. A custom runner (`MoMoneyTestRunner`) installs `TestMoMoneyApplication`, which can swap in a `TestGraph` built on real in-memory Room, real DataStore and real use cases, with a deterministic `FakeMarketRepository` at $50,000.
- **Why:** Journey tests must run the real persistence and trading code without the network, and must not depend on live prices.
- **Consequences:** No DI framework is added. Tests that don't install a graph (`AppSmokeTest`) still exercise production wiring.

### ADR-022 · 2026-12-23 · No backup or device transfer of app data
- **Decision:** `allowBackup="false"`, `fullBackupContent="false"`, and `data_extraction_rules.xml` excluding every domain from cloud backup and device-to-device transfer.
- **Why:** The app promises the wallet stays on the device. Android 12+ ignores `allowBackup` for device-to-device transfer, so explicit rules are needed.
- **Consequences:** Reinstalling or changing phones starts a fresh $10,000 account.

### ADR-023 · 2026-12-23 · Release build: R8 + resource shrinking, version 1.0.0, local signing
- **Decision:**
  - `isMinifyEnabled` and `isShrinkResources` are on for release (APK 28 MB debug → 6.6 MB release). No extra keep rules were needed: the app uses kotlinx-serialization (compile-time), Room (generated code) and no reflection.
  - `versionCode = 1`, `versionName = "1.0.0"`.
  - Release signing reads the gitignored `keystore.properties` (store file, alias, passwords) only if it exists. Without it, `assembleRelease` produces an unsigned APK.
- **Why:** Smaller download and faster start; signing material must never be committed.
- **Consequences:** AGP 9.3.1's bundled R8 predates Kotlin 2.5 and prints 49 "error occurred when parsing kotlin metadata" warnings. They are informational (no rule depends on Kotlin metadata) and the release build was verified end to end on an emulator. They disappear with an AGP upgrade, which needs the user's approval. Losing the `.jks` means updates can't be signed with the same key.

### ADR-024 · 2026-12-23 · Signed percent display follows the amount
- **Decision:** `MoneyFormat.percent(signed = true)` keeps the direction of a non-zero value that rounds to zero ("−0.00%"); exact zero is "0.00%". Next to a USD amount that rounds to $0.00, the percentage shows "0.00%".
- **Why:** "−$0.31  0.00%" read as a contradiction; a red badge with an unsigned zero was confusing.
- **Consequences:** The amount, the percentage, the tone and the arrow always agree.
