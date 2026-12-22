# MoMoney — Project Document

**Project:** Live-Data Paper Trading Simulator  
**Assessment:** NEXT Ventures — Mobile App Developer (Android)  
**Developer:** Khondakar Afridi  
**Platform:** Kotlin Multiplatform + native Android (Jetpack Compose) + one native iOS demo (SwiftUI)  
**Revision:** 2 — KMP with native UI; supersedes the earlier Android-only plan.  
**Internal submission target:** December 28, 2026  
**Tagline:** Real markets. Virtual money.

## 1. Project overview

MoMoney is a production-quality paper trading application that allows users to simulate buying and selling Bitcoin using real-time Binance market data and virtual funds. The user begins with $10,000 USD and 0 BTC. All trades, wallet updates and trade history are processed and stored locally. No actual cryptocurrency transactions, backend server, API keys or real financial accounts are required.

The market data uses Binance BTCUSDT, displayed as BTC/USD as requested in the assessment.

**Assessment stack check:** The brief explicitly permits native Android (Kotlin), native iOS (Swift), or Kotlin Multiplatform. Its SwiftUI-only presentation constraint applies to iOS-role applicants using KMP. Our full Android application uses native Jetpack Compose; the additional iOS demonstration uses native SwiftUI. No Compose Multiplatform or shared UI. The APK remains the required assessment artifact; a complete iOS app is not required. The small iOS demo is voluntary and must not delay Android delivery.

## 2. Requirements and feature scope

### Mandatory assessment features (P0)
- Historical BTC candlestick chart fetched through Binance REST API.
- Live Bitcoin price and active candle updates through WebSocket.
- Initial virtual USD and BTC wallets ($10,000 USD / 0 BTC).
- Simulated market buy and sell orders executed entirely on-device using the exact latest valid WebSocket price at confirmation.
- Accurate balance validation and atomic wallet updates.
- Dynamic portfolio valuation: USD cash + BTC holdings × market price.
- Persistent wallet balances, latest portfolio valuation and chronological trade ledger.
- Network failure handling, WebSocket reconnection and stale-price protection.
- Public Git repository, README with build/run instructions and installable APK in root `dist/`.

### Production-quality enhancements (P1)
- Branded native splash screen with local application initialization.
- Skippable onboarding explaining paper trading.
- Local demo sign-in with one-tap access and persistent session; no actual backend authentication.
- Market, Portfolio, Activity and Profile navigation.
- Multiple candle intervals (1m, 5m, 15m, 1h).
- Buy/sell bottom sheets with amount input, estimated proceeds, available balance, percentage shortcuts and Max.
- Trade confirmation and execution receipt.
- Portfolio profit/loss, asset allocation and wallet breakdown.
- Trade history and detailed receipts.
- Cached candlesticks and timestamped offline portfolio display.
- Theme (system/light/dark), default chart interval, haptic feedback and optional confirmation preferences.
- Connection diagnostics, reconnect action, About and simulation disclaimer.
- Atomic account reset with explicit confirmation; sign-out without deleting wallet data.
- Loading, error, empty, offline and disabled states throughout the app.
- Native Android design system, accessibility, responsive layouts and subtle animations.
- One SwiftUI iOS demonstration screen proving actual consumption of the same KMP domain use case (not a full iOS product). Keep it minimal; establish framework interoperability early.

### Optional enhancements (P2, if time permits)
- Expanded chart, pan/zoom, crosshair and OHLC detail.
- Asset detail screen and history filters.
- Actual 24-hour price statistics and portfolio performance history (only if supported by real data).

## 3. Screens and navigation

| Screen / interface | Purpose |
|---|---|
| Splash | Initialize database, preferences and session |
| Onboarding | Explain the virtual trading experience |
| Demo sign-in | Immediate local account access |
| Market | Live price, chart, intervals, balance and trading actions |
| Expanded chart | Detailed chart interaction (optional) |
| Buy BTC | USD spend or BTC quantity, validation and estimates |
| Sell BTC | BTC quantity, validation and estimated USD proceeds |
| Confirmation / receipt | Confirm intent and show exact committed execution |
| Portfolio | Total value, cash, BTC holdings, P/L and allocation |
| Asset detail | BTC holdings and valuation (optional) |
| Activity | Chronological history with buy/sell indicators |
| Trade details | Exact quantity, price, amount and transaction timestamp |
| Profile | Demo account overview and sign-out |
| Settings | Theme, chart interval, confirmations, haptics |
| Connection diagnostics | Stream status, tick age, retries and reconnect |
| Reset account | Confirm destructive reset to initial virtual funds |
| About | App version, source code, data provider and disclaimer |

Android bottom navigation: **Market · Portfolio · Activity · Profile**. Trade entry and confirmations are sheets/dialogs. All Android screens share the same wallet and market repositories.

**iOS demo:** one native SwiftUI screen, built in Xcode on macOS, imports the compiled shared Kotlin framework and invokes a shared portfolio/calculation use case. Start with the virtual $10,000 / 0 BTC account and display a deterministic sample calculation (clearly marked demo/sample if not using live data). Do not duplicate financial logic in Swift. A simple native observable view model or action bridges results to the UI; no full Android screen parity, authentication, charts, trading flows, background networking, or iOS submission binary required. Verify it runs on the simulator; Android and iOS each have their own local state, not synced accounts.

## 4. Branding and visual direction

- Product name: MoMoney.
- Style: premium, minimal fintech; original interface, not a Binance replica.
- Proposed dark theme: canvas #0B0F14, surface #151C25, primary/gain #64E6B0, sell/loss #F0707D, text #E6EDF5.
- Original logo and app icon; native typography, readable financial values, 48dp touch targets, consistent spacing.
- Explicit paper-trading labels, visible market connection state, no fabricated live prices.

## 5. Technology stack

| Component | Technology |
|---|---|
| Shared application | Kotlin Multiplatform (commonMain, androidMain, iosMain) |
| Android UI / assessed application | Native Jetpack Compose + Material 3 |
| iOS demo UI | Native SwiftUI (Xcode project importing KMP framework) |
| Architecture | Clean Architecture + MVVM + UDF |
| Shared reactive/concurrent logic | Kotlin Coroutines, Flow, StateFlow |
| Android state and lifecycle | AndroidX ViewModel, lifecycle-aware Compose collection |
| iOS state | Lightweight Swift ObservableObject / Observation adapter as compatible; Kotlin use cases |
| REST / WebSocket | Ktor Client in shared code; OkHttp Android engine, Darwin iOS engine (verify feature compatibility) |
| Serialization | Kotlinx Serialization |
| Local DB | Room KMP / SQLite with supported driver, shared entities/DAOs/database, platform builders |
| Preferences/session | DataStore Preferences (KMP-compatible; platform file factories); Android session UI |
| Dependency injection | Shared constructor injection and small composition factory; Hilt in Android; native Swift composition for iOS demo |
| Navigation | Jetpack Compose Navigation (Android only) |
| Android candlestick chart | Vico (verify candlestick POC; Compose Canvas fallback) |
| Financial calculation | KMP arbitrary-precision decimal library (evaluate ionspin bignum or equivalent; prove rounding/scale); no JVM BigDecimal in commonMain |
| Tests | kotlin.test, Coroutines Test, Ktor MockEngine / WS fixture testing, Android Room/Compose instrumentation, iOS simulator smoke test |
| Build | Gradle Kotlin DSL, Version Catalog, Gradle wrapper, KSP, Xcode |
| CI (recommended) | GitHub Actions Android lint/build/unit tests; optional macOS shared/iOS build |

Use mutually compatible stable versions; verify Gradle/AGP/Kotlin/KSP/Room/Compose/Xcode and selected decimal library during setup. Suggested Android minSdk 26. Choose the current supported Android KMP library plugin and target declarations from official documentation. Prefer shared Ktor rather than mixing Retrofit and Ktor. Hilt, AndroidX ViewModel, UI/navigation and Android context never enter commonMain. Verify Room transaction API with chosen driver/version (e.g. writer connection with immediate transaction for a driver-based shared DB); do not copy Android-only transaction calls into commonMain. If a shared dependency is blocked, preserve shared domain interfaces and use a minimal Android adapter as a documented temporary fallback rather than risking P0.

## 6. Application architecture

Three project components: two Gradle modules (androidApp, shared) and one small Xcode iOS app. Native UIs remain independent. Clean Architecture dependency direction: presentation → domain/use cases; shared data implementations fulfill domain repository contracts; composition root injects them. No platform UI dependencies in shared domain.

| Ownership | Responsibilities |
|---|---|
| shared/commonMain/domain | Pure models, decimal policy, trading engine, portfolio calculations, use cases, validation, repository contracts |
| shared/commonMain/data | Ktor market clients, DTO validation, candle reconciliation, connection/state logic, Room KMP entities/DAOs and transactions, cache, repository implementations, preference logic |
| shared/androidMain | Android engine, database builder/path, preference file path, clock/connectivity adapters as required |
| shared/iosMain | Darwin HTTP engine, compatible database builder/path and clock/preferences adapters as needed for compiling shared framework; demo uses only needed services |
| androidApp | Native Compose screens/view models, lifecycle/foreground owner, Hilt composition, navigation, charts, Material3 theme, app initialization and resources |
| iosApp | Native SwiftUI App and single demo view/view model; framework import and adapter; no duplicate pricing calculations |

Suggested project structure:

```text
MoMoney/
├── androidApp/
│   ├── build.gradle.kts
│   └── src/main/
│       ├── AndroidManifest.xml
│       ├── kotlin/com/workwithafridi/momoney/
│       │   ├── MainActivity.kt
│       │   ├── MoMoneyApplication.kt
│       │   ├── core/{di,designsystem,navigation}
│       │   └── feature/{splash,onboarding,auth,market,trade,
│       │               portfolio,history,profile,settings,diagnostics}
│       └── res/
├── shared/
│   ├── build.gradle.kts
│   └── src/
│       ├── commonMain/kotlin/com/workwithafridi/momoney/
│       │   ├── core/{common,error,decimal,platform}
│       │   ├── domain/{model,repository,usecase,trading}
│       │   └── data/{market,trading,local,preferences,mapper,repository}
│       ├── commonTest/
│       ├── androidMain/
│       └── iosMain/
├── iosApp/
│   ├── iosApp.xcodeproj/
│   └── iosApp/{MoMoneyApp.swift,DemoView.swift,DemoViewModel.swift}
├── gradle/{wrapper,libs.versions.toml}
├── build.gradle.kts
├── settings.gradle.kts
├── gradle.properties
├── README.md
├── MoMoney_Project_Document.md
└── dist/
```

Configure Android plus iOS ARM64 device and ARM64 simulator targets (Intel simulator optional if needed). Use KMP framework direct Xcode integration (or compatible standard integration) and macOS/Xcode builds for iOS. Build Android independently on CI/Linux or macOS; avoid making Xcode a prerequisite to Android build. Export a small Swift-friendly facade returning simple DTOs/items with formatted decimal strings; keep Kotlin decimal internals behind the bridge. For the demo, a synchronous pure use case is enough; add a cancellable Flow/suspend bridge only if it actually needs live networking.

Compose observes immutable state with lifecycle-aware collection, native SwiftUI updates from its own view model. A single market repository owns the WebSocket per running app, and one trading repository owns wallet mutations. Do not instantiate a socket per ViewModel, trigger order requests from UI, or access DAO/network directly from views.

## 7. Market data and trading rules

- REST: `GET https://data-api.binance.vision/api/v3/klines?symbol=BTCUSDT&interval=1m&limit=200`.
- WebSocket: `wss://data-stream.binance.vision/stream?streams=btcusdt@trade/btcusdt@kline_1m`.
- Trade stream supplies exact latest price; Kline stream updates the candlestick chart.
- Merge REST/WS by candle interval and opening timestamp; prevent duplicate or obsolete updates.
- Reconnect with capped exponential backoff and jitter; refresh candles after reconnection.
- Mark disconnected or stale data honestly. Disable new trades without a fresh WebSocket quote (proposed 5-second freshness threshold). Retain cached history/valuation offline.
- Capture one immutable raw quote at final Execute, independent of UI sampling.
- Buy: BTC = requested USD / execution price, rounded down to 8 decimal places; deduct actual notional.
- Sell: USD proceeds = BTC quantity × execution price.
- Use exact arbitrary-precision KMP decimal arithmetic (not Float/Double or java.math.BigDecimal in commonMain) and canonical plain decimal string storage; round only for deliberate BTC precision and display. No fees or slippage assumed.
- Reject invalid, zero, negative, insufficient, stale and duplicate orders.
- Re-read wallet and commit both balances, ledger entry and snapshot atomically in shared Room KMP using the verified transaction API; unique intent ID, reset epoch and revision guards. No exchange order requests.

## 8. Local storage

| Data | Storage |
|---|---|
| Wallet | Room: USD balance, BTC balance, revision, account epoch |
| Trades | Room: unique order ID, side, quantity, execution price, notional, timestamps, chronology |
| Portfolio snapshot | Room: last market price, valuation, timestamp and wallet revision |
| Candle cache | Room: symbol, interval, open time, OHLCV and close state |
| Session/preferences | DataStore: onboarding, demo session, theme, chart interval, haptics, confirmations |

Wallet initializes once; no reset on ordinary startup or login. Store portfolio checkpoints periodically and immediately on trades; avoid database writes per tick. Reset wallet and history together in one transaction.

## 9. Quality and edge cases

- First launch offline, disconnect during streaming, reconnect, stale tick and invalid/malformed API response.
- Delayed REST results, duplicate candles, obsolete socket callbacks and fast interval switches.
- Invalid/insufficient order amounts, decimal rounding, duplicate clicks, concurrent orders and changing prices.
- Transaction rollback, app force-stop/restart, database failure and reset during pending order.
- Rotation, foreground/background, lifecycle cancellation and excessive update frequency.
- Accessibility, different screen sizes, dark/light themes, clean APK installation.

Verify actual Binance access, chart library compatibility, KMP common decimal semantics and Android + iOS framework build on Day 1. Shared tests cover precision, exact-price execution, stale quotes, portfolio calculation and repository behavior; Android integration tests cover atomic Room transactions, persistence and lifecycle. Verify the iOS demo on a simulator with the shared use case, not duplicated Swift math. Use physical-device testing on Android and document actual results. Do not let iOS demo work block P0 Android completion.

## 10. Milestones

| Day | Date | Deliverable |
|---|---|---|
| 1 | Dec 22 | KMP shared + native Android setup, dependency validation, minimal native SwiftUI framework integration and Binance/decimal/chart POCs |
| 2 | Dec 23 | Shared Ktor market repository, candle synchronization and connection states |
| 3 | Dec 24 | Shared trading engine, Room KMP wallet/ledger and precision/transaction tests |
| 4 | Dec 25 | Functional Market, Trade, Portfolio and Activity UI |
| 5 | Dec 26 | Android splash, onboarding, demo session, profile/settings, caching, polish; finish small SwiftUI shared-logic demo if P0 stable |
| 6 | Dec 27 | Failure recovery, testing, documentation and APK candidate |
| 7 | Dec 28 | Verify final build, public repo, APK and submit portal link |

Clarification window is approximately Dec 24; portal deadline approximately Dec 29, subject to exact closing time. Confirm stale-price policy, fees/slippage, expected chart intervals and APK signing requirement. Prioritize P0 over all enhancements.

## 11. Final deliverables

- [ ] Fully working native Jetpack Compose Android application backed by the shared KMP logic.
- [ ] Compilable shared KMP framework and one native SwiftUI demonstration screen (additional deliverable, not assessed APK scope).
- [ ] All mandatory assessment features and core edge cases verified.
- [ ] Public GitHub repository with clean source and meaningful commits.
- [ ] README.md: overview, features, screenshots, architecture, dependencies, independent Android build/run/test steps, macOS/Xcode iOS demo steps, demo access and assumptions.
- [ ] Signed installable APK at `dist/MoMoney.apk`, tested on a clean device.
- [ ] Actual testing results, known limitations and no secrets committed.
- [ ] Public repository link submitted via the NEXT Ventures portal.

References: [KMP native UI tutorial](https://kotlinlang.org/docs/multiplatform/multiplatform-upgrade-app.html) · [KMP Xcode direct integration](https://kotlinlang.org/docs/multiplatform/multiplatform-direct-integration.html) · [Ktor engines](https://ktor.io/docs/client-engines.html) · [Room KMP](https://developer.android.com/kotlin/multiplatform/room) · [DataStore KMP](https://developer.android.com/kotlin/multiplatform/datastore) · [KMP arbitrary precision candidate](https://github.com/ionspin/kotlin-multiplatform-bignum) · [Binance Spot REST](https://developers.binance.com/en/docs/catalog/core-trading-spot-trading/api/rest-api/market) · [Public market data](https://developers.binance.com/en/docs/products/spot/faqs/market_data_only) · [WebSocket streams](https://developers.binance.com/en/docs/products/spot/web-socket-streams) · [Android architecture](https://developer.android.com/topic/architecture/recommendations).

## 12. Initialization prompt (for Codex or another coding assistant)

Read this entire project document and inspect the existing repository, Git status, Java/Gradle/Android SDK, Kotlin Multiplatform tooling, and Xcode environment. Treat Revision 2 as authoritative, superseding older Native Android-only documentation.

Initialize MoMoney using **KMP shared business/data logic + native Jetpack Compose Android + one native SwiftUI demo**. Use Clean Architecture, MVVM and UDF. Establish the androidApp and shared Gradle modules plus iosApp Xcode project, version catalog, wrapper, app ID com.workwithafridi.momoney, native themes and navigation root, shared source sets, dependency injection/composition roots, test directories and required resources. No Compose Multiplatform UI. Build the KMP framework for iOS targets and wire the SwiftUI screen to a genuine shared foundation function/use case. Do not duplicate logic in Swift.

Verify compatible stable toolchains and official KMP Gradle plugin, Ktor engines, Room KMP/KSP/SQLite driver, DataStore, exact decimal library and Compose integrations. Do not add unverified or redundant dependencies. Keep commonMain free of Java/Android-only types. Use native Compose on Android and SwiftUI on iOS. Implement only foundational wiring, minimal shared test and a simple demo UI for now; no full feature implementation or pretending sample market data is real. Preserve existing files and meaningful Git configuration.

Run actual Android build/unit tasks, shared target tests/compilation, and iOS simulator build on macOS if available. Resolve errors, document version choices/build commands, report actual results and blockers, and stop at the M0 foundation gate. Prioritize assessed Android deliverables; do not require iOS to build the APK. Then proceed to market-data POC, precision and trading only when requested.

This is the planned project scope, not an implementation report. Branding, optional features, exact SDK/dependency versions, KMP compatibility, live Binance connectivity and default trading assumptions must be validated during development. Do not claim tests or build success until actually verified.
