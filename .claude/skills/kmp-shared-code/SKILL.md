---
name: kmp-shared-code
description: Use when adding or changing Kotlin in sharedLogic (commonMain/androidMain/iosMain), adding a shared dependency, writing expect/actual, or exposing shared APIs to Swift. Enforces platform purity and the Swift facade pattern.
---

# Kotlin Multiplatform shared code

## Where code goes (`sharedLogic/src/commonMain/kotlin/com/workwithafridi/momoney/`)

| Package | Put here |
|---|---|
| `core/decimal`, `core/format`, `core/time` | Cross-cutting primitives (decimal policy, formatting, clock) |
| `domain/model` | Immutable models (no serialization or DB annotations) |
| `domain/repository` | Repository **interfaces** only |
| `domain/trading` | Pure, deterministic financial logic |
| `domain/usecase` | Orchestration of repositories and policies |
| `data/mock` | Fakes and fixtures for tests and the opt-in demo build |
| `data/<area>` | `market` (Ktor, DTOs, Room candle cache), `trading` (Room), `session`/`preferences` (DataStore); `core/database` holds the Room database |
| `demo/` | Swift-facing facades |

`androidMain` and `iosMain` hold only `actual`s and platform builders (HTTP engine, DB path, DataStore file). Keep logic out of them.

## Rules

- **commonMain imports:** no `android.*`, `androidx.*` (except Room/DataStore KMP artifacts), `java.*`, `javax.*` or Compose. `scripts/verify.sh` enforces this.
- **Time and IDs:**
  - Use `kotlin.time.Clock` only inside `TimeProvider.System`; inject `TimeProvider` everywhere else.
  - IDs and randomness must be injectable or seeded for tests.
- **Concurrency:** coroutines and Flow only. Use `Mutex` for critical sections; no `synchronized` or `java.util.concurrent`.
- **Opt-ins** (`ExperimentalTime`, `ExperimentalCoroutinesApi`) are applied module-wide in `sharedLogic/build.gradle.kts`, so don't annotate per file.
- **Prefer interfaces + constructor injection over `expect/actual`.** Use `expect/actual` only for true platform primitives.

## Adding a shared dependency

1. Confirm it publishes **all** targets: android, iosArm64 and iosSimulatorArm64.
2. Add the version and library to `gradle/libs.versions.toml`, then add it to the correct source set in `sharedLogic/build.gradle.kts`:
   - `api` only when its types appear in public signatures;
   - `implementation` otherwise.
3. Run `bash scripts/verify.sh` and record an ADR in `docs/agent/DECISIONS.md`.

## Exposing APIs to Swift (see ADR-008)

- Expose a facade class with simple data classes: `String` (preformatted), `Boolean`, `Int`, and `Double` for drawing fractions only.
- **Never** put `BigDecimal`, sealed hierarchies, generics-heavy types or `Flow` in a Swift-facing signature.
- Obj-C export conventions:
  - `companion object { const val X }` becomes `Facade.companion.X`;
  - a `fun f(a: String)` becomes `f(a:)`;
  - `List<T>` becomes `[T]`.
- If live data is needed later, add a callback/`Closeable` bridge in `iosMain` rather than exporting `Flow`.
- iOS compilation needs macOS. On Windows, state that iOS is unverified.
