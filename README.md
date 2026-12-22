# MoMoney

A paper-trading simulator for BTC/USD. Every account starts with **$10,000 in virtual cash**. No real money is involved.
Built with Kotlin Multiplatform: the domain and data logic live in shared code, the Android UI is native Jetpack Compose, and a small SwiftUI demo runs on iOS.

The full specification is in [MoMoney_Project_Document.md](./MoMoney_Project_Document.md).

## Status: Phase 1, UI/UX on simulated data

- All screens, flows, and states are implemented on Android against **deterministic mock repositories**.
- Market data comes from an on-device simulator and is labelled "Simulated" / "Demo feed" throughout the app.
- Out of scope for this phase: Binance, WebSockets, a backend, real authentication, and persistent storage. Session, preferences, and the wallet are held in memory, so they reset when the process restarts.

## Modules

| Module | Contents |
|---|---|
| `sharedLogic` | Pure Kotlin (commonMain: `bignum`, `kotlinx-coroutines` only). Contains:<br>• domain models<br>• repository contracts<br>• precision-safe `Decimals`<br>• `TradeCalculator`, `PaperTradingEngine`, `PortfolioCalculator`<br>• use cases<br>• mock repositories (`data/mock`)<br>• `demo/PortfolioDemoFacade` for Swift |
| `androidApp` | Jetpack Compose app. Contains:<br>• design system (`core/designsystem`)<br>• type-safe Navigation Compose<br>• MVVM features (`feature/*`)<br>• manual DI (`core/di/AppContainer`) |
| `iosApp` | SwiftUI demo screen that renders a portfolio summary computed by the shared `PortfolioDemoFacade`. Swift does no financial math. |

## Build and run

```bash
./gradlew :sharedLogic:testAndroidHostTest   # shared domain/data tests
./gradlew :androidApp:assembleDebug           # Android APK
./gradlew :androidApp:installDebug            # install on a connected device/emulator
```

iOS: open `iosApp/iosApp.xcodeproj` in Xcode on macOS and run. The build phase calls `:sharedLogic:embedAndSignAppleFrameworkForXcode`.

## Demo controls

Open **Profile → Diagnostics** to:
- switch the simulated feed scenario (Live, Stale, Disconnected, Offline/no cache, Chart error);
- load a sample portfolio.

Use **Profile → Reset account** to return to $10,000 USD and 0 BTC.

## Integration points for the next phase

Swap the constructors in `AppContainer`:

| Current (mock) | Replacement |
|---|---|
| `MockMarketRepository` | Binance REST + WebSocket implementation |
| `MockTradingRepository` | Room-backed implementation that applies `PaperTradingEngine` inside a transaction |
| `MockSessionRepository` / `MockPreferencesRepository` | DataStore-backed implementations |

`DemoTools` should not be wired into production builds.

## Working with AI coding agents

[AGENTS.md](./AGENTS.md) holds the project rules, architecture boundaries and definition of done; `CLAUDE.md` imports it for Claude Code.

| Path | Contents |
|---|---|
| `.claude/skills/` | Focused skills and workflows (`/implement-feature`, `/fix-bug`, `/review-ui`, `/review-architecture`, `/run-tests`, `/complete-milestone`) |
| `docs/agent/` | Current phase and progress, and architecture decisions |
| `scripts/verify.sh` | The verification gate: commonMain purity → shared tests → debug APK |
