# AGENTS.md — MoMoney

MoMoney is a paper-trading simulator for BTC/USD built for the NEXT Ventures Android assessment. Users start with $10,000 in virtual USD and 0 BTC.

- **Stack:** Kotlin Multiplatform shared logic, a native **Jetpack Compose** Android app (the assessed deliverable) and one native **SwiftUI** demo screen.
- **No Compose Multiplatform.**
- **Authoritative spec:** [MoMoney_Project_Document.md](MoMoney_Project_Document.md).
- **Current phase and task list:** [docs/agent/PROGRESS.md](docs/agent/PROGRESS.md). Read it before starting work.
- **Decisions that deviate from the spec:** [docs/agent/DECISIONS.md](docs/agent/DECISIONS.md). These override the spec where they conflict.

## Repository map

| Path | Contents |
|---|---|
| `sharedLogic/src/commonMain/.../momoney/` | Pure Kotlin, organized as follows:<br>• `core/{decimal,format,time}`<br>• `domain/{model,repository,trading,usecase}`<br>• `data/{market,trading,session,preferences}` (Ktor, Room, DataStore)<br>• `core/{network,database,error,platform}`<br>• `data/mock` (fakes for tests and the demo build)<br>• `demo/` (Swift facade) |
| `sharedLogic/src/commonTest/` | Shared tests: `kotlin.test` + `kotlinx-coroutines-test` |
| `sharedLogic/src/{androidMain,iosMain}/` | Platform `actual`s only |
| `androidApp/src/main/kotlin/.../momoney/` | Organized as follows:<br>• `core/designsystem/{theme,component,chart}`<br>• `core/di` (`AppContainer`, `appViewModel`)<br>• `core/navigation` (type-safe routes)<br>• `core/ui` (presentation mappers, formatters)<br>• `feature/<name>/` |
| `iosApp/iosApp/` | `MoMoneyApp.swift`, `DemoView.swift`, `DemoViewModel.swift`. The Xcode project uses synchronized folders, so new files are picked up automatically. |
| `gradle/libs.versions.toml` | The only place where versions are declared |

Package root: `com.workwithafridi.momoney` (the same in every module).

## Architecture rules (hard boundaries)

1. **Dependency direction:** presentation → use cases/domain ← data.
   - Screens and ViewModels depend only on repository **interfaces** (`domain/repository/Repositories.kt`) and use cases.
   - Never depend on implementations, DAOs, DTOs or HTTP clients.
2. **commonMain is platform-pure.**
   - Allowed: Kotlin stdlib, coroutines, bignum, Ktor, kotlinx-serialization, Room KMP (`androidx.room`, `androidx.sqlite`) and DataStore (`androidx.datastore`).
   - Not allowed: `android.*`, `androidx.*` UI/lifecycle, `java.*`/`javax.*`, Hilt or Compose.
3. **UI is native per platform.**
   - Android uses Compose with Material 3.
   - iOS uses SwiftUI.
   - Shared code never contains UI.
4. **One owner per resource.**
   - One `MarketRepository` owns the price feed (one socket per app).
   - One `TradingRepository` owns all wallet mutations.
   - Both are created once in `AppContainer`.
5. **The composition root is `androidApp/core/di/AppContainer.kt`.** Use constructor injection everywhere. ViewModels are obtained through `appViewModel { container, savedState -> … }`.
6. **Financial logic lives only in shared Kotlin**, in `domain/trading` and `core/decimal`. Swift and Compose only format and display.
7. **Simulated data must always be labelled** ("Simulated", "Demo feed"). Never present fake prices as live.

## Reuse before you write

| Need | Use |
|---|---|
| Money math, parsing, rounding | `core/decimal/Decimals` (`floorBtc`, `floorUsd`, `divide`, `parseOrNull`, `toCanonicalString`, `isGreaterThanZero`) |
| Display formatting | `core/format/MoneyFormat` (`usd`, `btc`, `price`, `percent`, `compact`). Uses the "−" sign. |
| Order sizing, validation, estimates | `domain/trading/TradeCalculator` |
| Applying a trade to a wallet | `domain/trading/PaperTradingEngine` (pure) |
| P/L, allocation, valuation | `domain/trading/PortfolioCalculator` |
| Price freshness, 24h stats | `domain/trading/MarketPolicies` |
| Time | `core/time/TimeProvider` (inject it; never call the clock directly) |
| Deterministic sample data | `data/mock/DemoFixtures`, `DemoMarketData` |
| UI components, tokens, chart | `androidApp/core/designsystem/**`. See the `design-system` skill for the catalog. |
| Connection, trend and error presentation | `androidApp/core/ui/MarketPresentation.kt` |
| Dates and times | `androidApp/core/ui/Formatters.kt` (`DateFormats`) |

Search for an existing implementation (`Grep`) before adding a helper, component or model. Extend an existing component rather than duplicating it.

## Coding standards

- **Kotlin:**
  - Immutable `data class` state, with `@Immutable` for UI state.
  - `sealed interface` for actions, results and states.
  - No `!!` in production code.
  - Explicit types on public APIs.
- **Money:**
  - Use `com.ionspin.kotlin.bignum.decimal.BigDecimal` only. **Never** use `Float`/`Double` except `toDisplayDouble()` for drawing.
  - BTC has scale 8 and is rounded down. USD has scale 2.
  - Store and serialize amounts as canonical plain strings via `toCanonicalString()`, never `toPlainString()`.
- **Coroutines:**
  - Expose `StateFlow` built with `stateIn(viewModelScope, WhileSubscribed(5_000), initial)`.
  - One-shot events go through a `Channel`.
  - Inject dispatchers and the clock so tests can control them.
- **Compose:**
  - Each feature has `rememberXViewModel()`, a stateful `XScreen` and a stateless `XContent(state, onAction)`.
  - Collect state with `collectAsStateWithLifecycle()`.
  - Use theme tokens through `MoTheme.colors/type/numbers` and `Spacing`/`Radius`. No raw hex colors or ad-hoc dp in features.
  - Touch targets are at least 48dp, and every icon-only control needs a `contentDescription`.
- **Swift:**
  - Use an `ObservableObject` view model that calls Kotlin facades.
  - No arithmetic on money in Swift.
- Comments explain *why*, not *what*. Keep files cohesive and split anything over ~400 lines.

## Workflow

1. Read `docs/agent/PROGRESS.md` and the spec section for the area you are touching.
2. Find existing code to reuse and follow the established pattern.
3. Make a small, focused change with tests for any domain or data logic.
4. Verify by running `scripts/verify.sh` or the commands below.
   - For UI changes, also check on the emulator: run it and take a screenshot.
5. Update `docs/agent/PROGRESS.md`.
   - Add a `docs/agent/DECISIONS.md` entry for any architectural or dependency choice.
6. Report **actual** results.
   - Never claim a build, test or device check you did not run.

## Commands

```bash
./gradlew :sharedLogic:testAndroidHostTest   # shared unit tests (runs commonTest on the JVM host)
./gradlew :sharedLogic:jvmTest                # commonTest + Room/DataStore persistence tests
./gradlew :androidApp:testDebugUnitTest       # ViewModel unit tests
./gradlew :androidApp:assembleDebug           # debug APK → androidApp/build/outputs/apk/debug/
./gradlew :androidApp:installDebug            # install on a running emulator/device
./gradlew :androidApp:lintDebug               # Android lint
./gradlew :androidApp:connectedDebugAndroidTest  # Compose journeys + Room on device (emulator only; uninstalls the app)
./gradlew :androidApp:assembleRelease         # R8-minified release APK, signed if keystore.properties exists
bash scripts/verify.sh                        # purity check + tests + APK build (the standard gate)
```

- **iOS:** requires macOS with Xcode. Open `iosApp/iosApp.xcodeproj`; its build phase runs `:sharedLogic:embedAndSignAppleFrameworkForXcode`, and the framework is named `SharedLogic`. iOS targets cannot be compiled on Windows or Linux hosts.
- **Windows Git Bash:** `export MSYS_NO_PATHCONV=1` before running `adb shell` with `/sdcard` paths.

## Testing requirements

- All domain and trading logic needs `commonTest` coverage:
  - happy path, rejection paths and rounding edges;
  - assertions on decimals via `assertDecimalEquals` (see `TestSupport.kt`).
- Repository behavior is tested with a fake `TimeProvider` (`MutableTime`) and `runTest`.
- Bugs get a regression test before the fix.
- UI changes are verified on an emulator in light and dark themes and on a small screen (360×640dp). Check loading, empty, error, stale and offline states where they apply.

## Definition of done

- [ ] `bash scripts/verify.sh` passes (commonMain purity, shared tests, `assembleDebug`) with no new warnings.
- [ ] New or changed logic has tests, and existing tests still pass.
- [ ] The change reuses existing components and calculators; no duplicate implementations.
- [ ] Architecture rules above are respected, and no new dependency is added outside `libs.versions.toml`.
- [ ] UI work is checked on a device or emulator, accessible, and handles all relevant states.
- [ ] `docs/agent/PROGRESS.md` is updated (plus `DECISIONS.md` if a choice was made).
- [ ] The report states what was and wasn't verified.

## Constraints

- **Respect the current phase gate in `PROGRESS.md`.** Do not start release signing or submission work until the user instructs it.
- **Never commit or print secrets.**
  - Signing material goes in `keystore.properties` or `*.jks`, both gitignored.
  - Do not read signing files unless performing a release.
- **Ask first** before pushing, publishing, changing signing config, or upgrading AGP, Kotlin or Gradle.
- **Assessment priorities:** P0 Android features come before polish, and iOS work must never block the APK.
