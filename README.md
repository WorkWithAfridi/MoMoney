# MoMoney

A paper-trading simulator for BTC/USD. Every account starts with **$10,000 in virtual cash and 0 BTC**. Prices are real (Binance public market data); the money is not.

Built with **Kotlin Multiplatform**: all domain, trading and data logic lives in shared Kotlin. The Android app is native **Jetpack Compose** (the assessed deliverable), and one native **SwiftUI** screen on iOS consumes the same shared logic.

**Download:** [`dist/MoMoney.apk`](dist/MoMoney.apk), version 1.0.0 (versionCode 1), signed release, 6.6 MB, Android 8.0+ (minSdk 26).

| Market | Review | Receipt | Portfolio | Activity |
|---|---|---|---|---|
| ![Market](docs/screenshots/market.png) | ![Trade review](docs/screenshots/trade-review.png) | ![Receipt](docs/screenshots/receipt.png) | ![Portfolio](docs/screenshots/portfolio.png) | ![Activity](docs/screenshots/activity.png) |

| Dark theme | Offline | iOS (SwiftUI demo) |
|---|---|---|
| ![Dark market](docs/screenshots/market-dark.png) | ![Offline](docs/screenshots/offline.png) | ![iOS demo](docs/screenshots/ios-demo.png) |

![Expanded chart, landscape](docs/screenshots/chart-landscape.png)

_Screenshots: the signed release APK on an Android 16 emulator with live Binance data, and the SwiftUI demo on an iPhone 17 simulator (iOS 27)._

## Quick start: build and run locally

### Option A: install the prebuilt APK

1. Copy [`dist/MoMoney.apk`](dist/MoMoney.apk) to an Android 8.0+ phone and open it (allow "Install unknown apps" when asked), or install it over USB:
   ```bash
   adb install dist/MoMoney.apk
   ```
2. Open **MoMoney**, swipe through or skip onboarding, and tap **Continue with Demo Account**. No sign-up is needed; you start with $10,000 and 0 BTC.

The device needs internet access for live prices. Trading works only while the price is live.

### Option B: build from source

**Prerequisites**
- JDK 17 or newer (verified with JDK 21). Android Studio's bundled JDK also works.
- Android SDK with platform **API 37** and recent build tools. Point Gradle to it with `ANDROID_HOME` or a `local.properties` file (`sdk.dir=/path/to/Android/sdk`); Android Studio creates that file for you.
- Internet access on first build, to download Gradle 9.9.3 and dependencies through the wrapper.
- Xcode is **not** needed for Android.

**With Android Studio**
1. `git clone https://github.com/WorkWithAfridi/MoMoney.git`
2. Open the `MoMoney` folder in Android Studio (a version that supports AGP 9.3) and let Gradle sync.
3. Select the **androidApp** run configuration and an emulator or device, then press **Run**.

**From the command line**
```bash
git clone https://github.com/WorkWithAfridi/MoMoney.git
cd MoMoney
./gradlew :androidApp:assembleDebug     # APK → androidApp/build/outputs/apk/debug/androidApp-debug.apk
./gradlew :androidApp:installDebug      # build and install on a running emulator or connected device
bash scripts/verify.sh                  # optional: run all checks and tests (see below)
```

On Windows use `gradlew.bat` instead of `./gradlew`. Debug and release builds share the same application ID but are signed with different keys, so uninstall one before installing the other (`adb uninstall com.workwithafridi.momoney`).

## Features

**Assessment requirements**
- **K-line chart** from Binance REST (`/api/v3/klines`, 200 candles) in four intervals (1m, 5m, 15m, 1h). It has a scrubbing crosshair, a live-price tag, and a full-screen landscape view with pinch-zoom, pan and volume bars.
- **Live price and the active candle** update over one combined Binance WebSocket stream.
- **Starting wallet:** $10,000.00 USD and 0.00000000 BTC.
- **Market buy and sell orders** execute on the device at the **exact latest WebSocket trade price at the moment of confirmation**. The executed price is stored on the trade and shown on the receipt.
- **Balance validation and atomic updates:** each order is a single Room transaction, re-validated against the wallet inside the transaction.
- **Live portfolio valuation:** USD + BTC × the latest price, updated with every tick.
- **Persistence:** wallet, trade ledger, latest valuation and candle cache in Room; session and preferences in DataStore.
- **Network handling:** reconnection with backoff, stale-price protection, offline mode with cached data.

**Also included:** splash, skippable onboarding, one-tap local demo sign-in, review and receipt steps, 25/50/75%/Max shortcuts, USD/BTC entry toggle, realized and unrealized P/L, allocation, Activity filters with full receipts, Settings (theme, default interval, confirmations, haptics), connection diagnostics, reset, sign-out, light/dark/system themes, reduced-motion support, and layouts for small phones, landscape and tablets.

## Architecture

```mermaid
flowchart LR
  subgraph Android["androidApp (Jetpack Compose)"]
    UI["Screens<br/>XContent(state, onAction)"] --> VM["ViewModels<br/>StateFlow + UDF"]
    DI["AppContainer<br/>(composition root)"]
  end
  subgraph iOS["iosApp (SwiftUI)"]
    SV["DemoView"] --> SVM["DemoViewModel"]
  end
  subgraph Shared["sharedLogic (Kotlin Multiplatform)"]
    UC["Use cases"] --> DOM["Domain<br/>TradeCalculator · PaperTradingEngine<br/>PortfolioCalculator · MarketPolicies · Decimals"]
    REPO["Repository interfaces"]
    subgraph Data["data"]
      MKT["BinanceMarketRepository<br/>Ktor REST + WebSocket"]
      TRD["RoomTradingRepository<br/>Room KMP"]
      PREF["Session / Preferences<br/>DataStore"]
    end
    FAC["PortfolioDemoFacade"]
  end
  VM --> UC
  VM --> REPO
  DI --> MKT & TRD & PREF
  MKT & TRD & PREF -. implement .-> REPO
  SVM --> FAC --> DOM
  MKT <--> BIN[("Binance public<br/>market data")]
```

- **Clean Architecture + MVVM + unidirectional data flow.** ViewModels depend only on repository interfaces and use cases. Data implementations are created once in `AppContainer`, using manual constructor injection.
- **One owner per resource:** one `MarketRepository` owns the app's single socket; one `TradingRepository` owns every wallet mutation.
- **`commonMain` is platform-pure** (no `android.*`/`java.*`). This is enforced by `scripts/verify.sh`.
- **UI is native per platform.** Swift and Compose only format and display; all financial math is shared Kotlin.

| Module | Contents |
|---|---|
| `sharedLogic` | Domain models, use cases and repository contracts; `Decimals`, `TradeCalculator`, `PaperTradingEngine`, `PortfolioCalculator`, `MarketPolicies`; `data/market` (Ktor REST/WebSocket, parsers, candle merging); `data/trading` (Room entities, DAOs, transactions); `data/session`, `data/preferences` (DataStore); `data/mock` (test and debug-demo fakes); `demo/PortfolioDemoFacade` for Swift |
| `androidApp` | Compose design system (tokens, components, the Canvas candlestick chart, motion), type-safe Navigation Compose, `feature/*` screens and ViewModels, `core/di/AppContainer` |
| `iosApp` | One SwiftUI portfolio screen backed by `PortfolioDemoFacade` |

Architectural decisions are recorded in [docs/agent/DECISIONS.md](docs/agent/DECISIONS.md) (ADR-001 to ADR-024).

### Technology and versions

| | |
|---|---|
| Toolchain | Kotlin 2.5.0, AGP 9.3.1, Gradle 9.9.3, compile/target SDK 37, min SDK 26 |
| Android UI | Jetpack Compose (Material 3), Navigation Compose (type-safe routes), Lifecycle ViewModel |
| Networking | Ktor 3.6.3 (OkHttp engine on Android, Darwin on iOS), kotlinx-serialization 1.13.0 |
| Persistence | Room KMP 2.8.5 (KSP 2.3.16, bundled SQLite 2.6.2), DataStore Preferences 1.3.0 |
| Money | `com.ionspin.kotlin:bignum` (arbitrary-precision `BigDecimal`) |
| Fonts | Manrope and Inter (SIL OFL, credited in About) |

All versions are declared in [`gradle/libs.versions.toml`](gradle/libs.versions.toml).

## Market data and synchronization

- **Source:** Binance public market data only. There are no API keys and no account or trading endpoints. The pair `BTCUSDT` is shown as **BTC/USD**, treating USDT as US dollars (ADR-016).
- **History:** REST `GET https://data-api.binance.vision/api/v3/klines` (200 candles per interval) and `/api/v3/ticker/24hr` for 24h statistics. Retries with backoff, and honors HTTP 429/418.
- **Live:** one WebSocket per app, `wss://data-stream.binance.vision/stream?streams=btcusdt@trade/btcusdt@kline_1m/…5m/…15m/…1h`. Trades drive the price; kline events update the forming candle. REST and WebSocket candles are reconciled by open time, and memory is capped at 500 candles per interval.
- **Connection states:** Connecting, Live, Reconnecting (only after a stream that was delivering data drops), Stale, Offline, Disconnected (backgrounded) and Error.
  - Exponential backoff with jitter (1 s → 30 s).
  - A 15 s silence watchdog.
  - Offline is applied after a 2 s grace period, so a network handover doesn't drop a healthy socket.
  - The stream pauses in the background and resumes in the foreground.

## Trading rules and precision policy

- **Executable price:** a price may execute only if it is a WebSocket **trade** price from the current connection, the stream is Live, the price is positive, and it is **at most 5 s old** on a monotonic clock. REST prices never execute. Otherwise the order is rejected and Buy/Sell are disabled with an explanation.
- **Fill:** market orders fill immediately and in full at that price. There are no fees and no slippage. The review screen shows an estimate; the receipt shows the actual execution price.
- **Decimals:** every amount is a `BigDecimal`. `Float`/`Double` are used only to draw the chart.
  - BTC has scale 8, **rounded down**; USD has scale 2.
  - Buy: quantity = floor₈(USD ÷ price), cost = the USD entered.
  - Sell: proceeds = floor₂(quantity × price).
  - Amounts are stored as canonical plain strings.
- **Validation:** the amount must be positive, within the balance, and at least $1 notional (a full-balance sell is exempt, so dust can always be cleared; ADR-015). The check is repeated inside the database transaction, so a double-tap or two concurrent orders can't overdraw.
- **P/L:** average-cost basis derived from the ledger.
  - Realized P/L is booked on sells.
  - Unrealized P/L = BTC × price − remaining cost basis.
  - Total P/L = portfolio value − $10,000.
  - Percentages carry the same sign as their amounts (ADR-024).

## Local storage

Room schema v1 (exported to `sharedLogic/schemas/`):

| Table | Purpose |
|---|---|
| `wallet` | USD and BTC balances, revision and account epoch (single row) |
| `trades` | Chronological ledger: side, quantity, execution price, notional, before/after balances, order ID (`MM-000001`…) |
| `order_intents` | Idempotency keys, so a retried confirmation can't execute twice |
| `portfolio_snapshot` | Last valuation checkpoint (price, BTC value, total, timestamp) for offline display |
| `candles` | Closed candles per interval, for the chart while offline |

- Every trade is **one transaction**: dedupe intent → re-read wallet → epoch check → pure `PaperTradingEngine` → write wallet + trade + snapshot. Reset is atomic and bumps the epoch, so an order reviewed before a reset is rejected.
- DataStore holds the session (signed in, onboarding seen) and preferences.
- Signing out keeps the wallet. App data is excluded from cloud backup and device transfer (ADR-022).

## Offline and failure behavior

| Situation | Behavior |
|---|---|
| Cold start without internet | Offline banner; chart from cached candles ("Cached candles"); portfolio valued at the last checkpoint and labelled "As of HH:MM:SS · stale"; trading paused |
| Holding only USD | Value is exact without a price: "Exact" chip instead of "stale" |
| Stream drops while in use | Last price kept with its timestamp; "Reconnecting" with backoff; trading disabled once the price is older than 5 s |
| Connection returns | Back to Live in seconds; history is reloaded for the visible interval |
| App backgrounded | Socket closed; reconnects on return |
| Process killed | Wallet, ledger, session, theme and interval restored on relaunch |

## Tests and other build tasks

Requirements: JDK 17+, Android SDK (API 37). Android builds don't need Xcode.

```bash
bash scripts/verify.sh                           # the gate: commonMain purity, all host tests, debug APK
./gradlew :sharedLogic:testAndroidHostTest       # shared domain/data tests on the Android host
./gradlew :sharedLogic:jvmTest                   # the same plus Room/DataStore persistence tests
./gradlew :androidApp:testDebugUnitTest          # ViewModel and presentation unit tests
./gradlew :androidApp:connectedDebugAndroidTest  # Compose journeys + Room on device (emulator)
./gradlew :androidApp:lintDebug                  # Android lint
./gradlew :androidApp:installDebug               # install a debug build
./gradlew :androidApp:assembleRelease            # minified release APK
```

`connectedDebugAndroidTest` uninstalls the app when it finishes. If a personal phone is also connected, run it with `ANDROID_SERIAL=<emulator-serial>`.

### Release signing

The release build is signed only when `keystore.properties` exists at the repository root. Both that file and `*.jks` are gitignored; never commit them.

```properties
storeFile=momoney-release.jks
storePassword=…
keyAlias=momoney
keyPassword=…
```

Without the file, `assembleRelease` produces an unsigned APK. Keep a backup of the keystore: updates to an installed app must be signed with the same key. The APK in `dist/` is signed with a certificate whose SHA-256 is `3204f29cec077dbe41b5b24c8951ae17816244ddf2225e1a65895275ca69a71c`.

### iOS demo (macOS + Xcode)

1. Open `iosApp/iosApp.xcodeproj` and choose an iOS Simulator (Apple silicon) or a device.
2. Build and run. The "Compile Kotlin Framework" build phase runs `./gradlew :sharedLogic:embedAndSignAppleFrameworkForXcode` and links `SharedLogic.framework`.

From the command line:

```bash
xcodebuild -project iosApp/iosApp.xcodeproj -scheme iosApp \
  -destination 'platform=iOS Simulator,name=iPhone 17' build
```

The screen shows a portfolio summary computed by shared Kotlin (`PortfolioDemoFacade`) for two fixed scenarios: Sample portfolio and New account. It is intentionally offline and labelled as sample data; Swift does no arithmetic on money.

### Demo build (simulated feed, debug only)

```bash
./gradlew :androidApp:installDebug -Pmomoney.demoData=true
```

This build uses an on-device simulator, labels every price "Simulated" / "Demo feed", and adds scenario controls (Live, Stale, Disconnected, Offline, Chart error) under Profile → Connection diagnostics. Release builds can never enable it.

## Testing results (2026-12-23, release candidate)

| Suite | Result |
|---|---|
| `scripts/verify.sh` (purity, all host tests, `assembleDebug`) | Passed, 0 compiler warnings |
| Shared tests on the Android host (`testAndroidHostTest`) | 64 passed, 0 failed |
| Shared + persistence tests on the JVM (`jvmTest`, real Room/DataStore) | 78 passed, 0 failed |
| Android unit tests (`testDebugUnitTest`) | 7 passed, 0 failed |
| Instrumented tests (`connectedDebugAndroidTest`, Android 16 emulator) | 9 passed, 0 failed |
| Android lint (`lintDebug`) | 0 errors; 5 warnings, all toolchain/dependency upgrade suggestions (kept on purpose) |
| iOS demo (`xcodebuild`, iPhone 17 simulator) | Build succeeded, 0 Swift/Kotlin warnings; figures match the shared fixtures |

What the suites cover:
- **Trading:** sizing, validation, rounding edges, dust, P/L.
- **Financial integrity:** a seeded random session of 80 orders checked against a replayed ledger, plus 12 concurrent full-balance sells that must fill exactly once.
- **Atomicity:** idempotent intents, the reset epoch, uncertain-commit recovery.
- **Market repository:** REST parsing and retries, WebSocket merging, freshness, backoff, offline grace, connection-state transitions (with MockEngine and a fake transport).
- **Compose journeys** (deterministic $50,000 fake feed over real Room and DataStore): onboarding → sign-in → Live market; buy and sell updating wallet, portfolio and activity; invalid amounts blocked; trading paused offline or stale and resumed; preferences persisted; reset.

**Manual release check:** the signed `dist/MoMoney.apk` was installed on a clean emulator (Pixel 9 image, Android 16) with live Binance data. Verified:
- onboarding and sign-in;
- buy $1,500 (0.03180787 BTC at $47,158.14) and sell Max;
- buy $2,500 and sell 50% (0.02644760 BTC);
- force-stop persistence and an offline cold start ("Exact" all-cash valuation, cached chart, trading paused), then recovery to Live;
- sign-out/sign-in keeping the wallet, and a reset that persists;
- dark theme, landscape chart, small screen (360×640 dp);
- empty crash log.

## Assumptions

- BTCUSDT is treated as BTC/USD; a USDT de-peg would pass through 1:1.
- Orders fill instantly and in full at the last trade price, with no fees, spread or slippage.
- The "account" is a local demo session; there is no backend and nothing is synced.
- Funds are virtual. Nothing in the app is financial advice.

## Known limitations

- The release build prints 49 R8 "kotlin metadata" warnings because AGP 9.3.1's bundled R8 predates Kotlin 2.5. The minified app was verified working; upgrading AGP needs approval (ADR-023).
- Cold start on the emulator measured about 2–3.5 s (no physical-device measurement); animation smoothness was judged visually, not with frame metrics.
- On screens shorter than 680 dp the compact keypad keys are 40 dp tall (they are full width, so the 48 dp target holds horizontally only).
- Market data comes from a single exchange; there is no fallback feed.
- iOS was checked on one simulator size; the demo is a single screen by design.
- Bundled font subsets cover Latin-1 and common symbols; other scripts use the system font.

## Working with AI coding agents

[AGENTS.md](AGENTS.md) holds the project rules, architecture boundaries and definition of done; `CLAUDE.md` imports it for Claude Code. Skills and workflows live in `.claude/skills/`, and the phase log and decisions in `docs/agent/`.
