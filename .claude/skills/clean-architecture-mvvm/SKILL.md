---
name: clean-architecture-mvvm
description: Use when deciding where new logic belongs, adding a use case, repository, ViewModel or DI wiring, or reviewing layering. Defines MoMoney's Clean Architecture + MVVM + UDF boundaries and the AppContainer composition root.
---

# Clean Architecture + MVVM + UDF

## Layers and allowed dependencies

```
androidApp feature (Screen → ViewModel) ──► domain (use cases, models, repository interfaces, trading)
iosApp (View → ViewModel) ──► sharedLogic demo facade ──► domain
data (Ktor/Room/DataStore; mocks for tests and the demo build) ──implements──► domain/repository
androidApp/core/di/AppContainer ──constructs──► data + use cases   (the only place implementations are named)
```

- **ViewModels may depend on** use cases, repository interfaces, `TimeProvider`, `SavedStateHandle` and `MoneyFormat`. They must never depend on `data.*` types, other than `DemoTools` in Diagnostics.
- **Domain** has no knowledge of UI, Android, storage or network.
- **Repositories** expose `StateFlow`/`Flow` for observation and `suspend` functions for commands.

## Decision guide: where does this logic go?

| Logic | Location |
|---|---|
| Arithmetic, validation or rules on money | `domain/trading` (pure function or object) + `commonTest` |
| Combining several repositories or policies | `domain/usecase` |
| Fetching, caching or persisting | `data/*` implementing a `domain/repository` interface |
| Mapping domain to display strings | the ViewModel (`toUi()` extensions near the feature) or `core/ui/MarketPresentation.kt` if shared by more than one feature |
| Visual behavior | Composables in the feature or `core/designsystem` |

## Adding a use case or repository

1. Define or extend the interface in `domain/repository/Repositories.kt`.
2. Implement it in `data/` (production implementation plus a mock if tests or the demo build need one).
3. Wire it once in `AppContainer` and inject it through `appViewModel { c, saved -> … }`.
4. Test the use case with fakes in `commonTest`.

## UDF in ViewModels

- `val state: StateFlow<XUiState>` is derived with `combine(...).map { toUi() }.stateIn(viewModelScope, WhileSubscribed(5_000), XUiState())`.
- `fun onAction(action: XAction)` is the single entry point for intents.
- One-shot effects such as snackbars and navigation go through `Channel<XEvent>` exposed as `receiveAsFlow()`.
- Never mutate shared state from the UI. Commands go through use cases.
- **Long operations:** launch in `viewModelScope`. The repository owns atomicity (`Mutex`, or a DB transaction later).
