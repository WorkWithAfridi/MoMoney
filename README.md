# MoMoney

A paper-trading simulator for BTC/USD. Every account starts with **$10,000 in virtual cash**. No real money is involved.
Built with Kotlin Multiplatform: the domain and data logic live in shared code, the Android UI is native Jetpack Compose, and a small SwiftUI demo runs on iOS.

The full specification is in [MoMoney_Project_Document.md](./MoMoney_Project_Document.md).

## Status: Phase 2 complete (real market data, persistent trading)

- **Market data:** Binance public market data for `BTCUSDT`, presented as **BTC/USD** (USDT is treated as US dollars; see ADR-016). No API keys, no private or trading endpoints.
  - REST `https://data-api.binance.vision`: `/api/v3/klines` (200 candles per interval) for chart history and `/api/v3/ticker/24hr` for 24h statistics.
  - WebSocket `wss://data-stream.binance.vision`: one combined stream per app (`btcusdt@trade` + `@kline_1m/5m/15m/1h`).
  - Connection states: Connecting, Live, Reconnecting, Stale, Offline, Disconnected (backgrounded), Error. Exponential backoff with jitter (1 s → 30 s); a 15 s silence watchdog; the stream pauses in the background and resumes in the foreground.
- **Execution:** market orders fill locally at the latest **WebSocket trade** price. A price is executable only when it comes from the current connection, the stream is Live, the price is positive, and it is at most **5 s** old on a monotonic clock. REST prices never execute. No fees or slippage.
- **Persistence (Room KMP, schema v1 exported in `sharedLogic/schemas/`):** wallet, trade ledger, order intents, portfolio snapshot and candle cache. Every trade is one atomic transaction (dedupe intent → re-read wallet → epoch check → pure engine → write wallet + trade + snapshot). Reset is atomic and bumps an account epoch so stale reviewed orders are rejected.
- **Session and preferences (DataStore):** survive restarts; signing out keeps the wallet and history on the device.
- **Offline:** the portfolio stays visible, valued at the last fresh price checkpoint and marked stale; cached candles are labelled "Cached candles"; trading is paused until a live price returns.

## Modules

| Module | Contents |
|---|---|
| `sharedLogic` | Kotlin Multiplatform (Android, iOS, plus a JVM test host). Contains:<br>• domain models, repository contracts, use cases<br>• precision-safe `Decimals`; `TradeCalculator`, `PaperTradingEngine`, `PortfolioCalculator`<br>• `data/market`: Ktor REST + WebSocket, parsers, candle merging, `BinanceMarketRepository`<br>• `data/trading`: Room entities, DAOs, `RoomTradingRepository`<br>• `data/session`, `data/preferences`: DataStore repositories<br>• `data/mock`: simulated repositories for tests and the opt-in demo build<br>• `demo/PortfolioDemoFacade` for Swift |
| `androidApp` | Jetpack Compose app. Contains:<br>• design system (`core/designsystem`), including the Canvas candlestick chart<br>• type-safe Navigation Compose<br>• MVVM features (`feature/*`)<br>• manual DI (`core/di/AppContainer`) |
| `iosApp` | SwiftUI demo screen that renders a portfolio summary computed by the shared `PortfolioDemoFacade`. Swift does no financial math. |

Key versions: Kotlin 2.5.0, AGP 9.3.1, Gradle 9.9.3, Ktor 3.6.3, Room 2.8.5 (KSP 2.3.16, bundled SQLite 2.6.2), DataStore 1.3.0, kotlinx-serialization 1.13.0.

## Build, test and run

```bash
bash scripts/verify.sh                         # purity check, all host tests, debug APK
./gradlew :sharedLogic:testAndroidHostTest     # shared domain/data tests on the Android host
./gradlew :sharedLogic:jvmTest                 # the same plus Room/DataStore persistence tests
./gradlew :androidApp:testDebugUnitTest        # ViewModel tests
./gradlew :androidApp:connectedDebugAndroidTest  # Room on device + app smoke test (emulator required)
./gradlew :androidApp:installDebug             # install on a connected device/emulator
```

iOS: open `iosApp/iosApp.xcodeproj` in Xcode on macOS and run. The build phase calls `:sharedLogic:embedAndSignAppleFrameworkForXcode`.

## Demo build (simulated feed)

For UI demos without network access, a debug build can opt in to the on-device simulator:

```bash
./gradlew :androidApp:installDebug -Pmomoney.demoData=true
```

That build labels every price "Simulated" / "Demo feed", keeps state in memory, and exposes scenario controls in **Profile → Connection diagnostics**. Release builds can never use it.

## Working with AI coding agents

[AGENTS.md](./AGENTS.md) holds the project rules, architecture boundaries and definition of done; `CLAUDE.md` imports it for Claude Code.

| Path | Contents |
|---|---|
| `.claude/skills/` | Focused skills and workflows (`/implement-feature`, `/fix-bug`, `/review-ui`, `/review-architecture`, `/run-tests`, `/complete-milestone`) |
| `docs/agent/` | Current phase and progress, and architecture decisions |
| `scripts/verify.sh` | The verification gate: commonMain purity → shared, persistence and Android unit tests → debug APK |
