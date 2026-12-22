---
name: room-persistence
description: Use when implementing Phase 2 local persistence in sharedLogic (Room KMP wallet/ledger/snapshot/candle cache, atomic trade and reset transactions, DataStore session/preferences). Only after the user has opened Phase 2.
---

# Room KMP + DataStore (Phase 2; check the gate in `docs/agent/PROGRESS.md`)

## Prerequisites (record an ADR; this reverses the "no KSP" benefit noted in ADR-003)

- **Room:**
  - Plugins: `androidx.room` and KSP (the KSP version must match Kotlin 2.5.0).
  - Dependencies: `androidx.room:room-runtime` plus `androidx.sqlite:sqlite-bundled` (`BundledSQLiteDriver`).
  - KSP must be wired per target: `kspAndroid`, `kspIosArm64`, `kspIosSimulatorArm64`.
- **DataStore:** `androidx.datastore:datastore-preferences-core` in commonMain. The file path factory lives in androidMain/iosMain.
- **Before writing code,** check the current official Room KMP docs for the transaction API. Do not copy Android-only APIs (`withTransaction`, `runInTransaction`) into commonMain.

## Schema (spec §8)

| Entity | Fields |
|---|---|
| `WalletEntity` (single row) | `usd: String`, `btc: String` (canonical decimals via `toCanonicalString()`), `revision: Long`, `epoch: Long` |
| `TradeEntity` | `id` (unique = order intent ID), side, qty, price, notional, executedAt, quoteTimestamp, balances after, epoch |
| `PortfolioSnapshotEntity` | price, valuation, timestamp, walletRevision |
| `CandleEntity` | symbol, interval, openTime (composite PK), OHLCV strings, closed |

- Store decimals as **TEXT** canonical strings. Never use REAL.
- Declare the database with `@ConstructedBy(AppDatabaseConstructor::class)` and `expect object AppDatabaseConstructor : RoomDatabaseConstructor<AppDatabase>`.
- **Builders** are platform-specific (`getDatabaseBuilder()` in androidMain/iosMain) and must set:
  - `.setDriver(BundledSQLiteDriver())`;
  - `.setQueryCoroutineContext(Dispatchers.IO)` (use `Dispatchers.IO` from `kotlinx.coroutines.IO` on iOS).
- **DAO rule:** DAO functions are `suspend` or return `Flow`. Blocking DAO calls are not allowed in KMP.

## `RoomTradingRepository` (replaces `MockTradingRepository`, same contract)

Execute every order inside **one write transaction** (e.g. `useWriterConnection { it.immediateTransaction { … } }`; verify against the current docs):

1. Return the existing result if the intent ID already exists (dedup).
2. Re-read the wallet and check that the epoch has not changed (a reset during a pending order means reject).
3. `PaperTradingEngine.apply(wallet, order, quote)`, the same pure engine used today.
4. Write the wallet (with `revision + 1`), insert the trade and upsert the snapshot. All of it commits or none of it does.

Further rules:
- **Reset:** delete trades and snapshots, reinitialize the wallet with `epoch + 1`, in one transaction.
- **Initialization:** create the wallet only if it is absent. Never reset it on startup or sign-in.
- **Snapshots:** write them on trades and periodically (e.g. ≥30s). Never write on every tick.

## DataStore

`DataStoreSessionRepository` and `DataStorePreferencesRepository` implement the existing interfaces:
- onboarding done, signed in, theme, default interval, haptics, confirm trades;
- sign-out clears only the session flag and keeps the wallet.

## Tests

- **commonTest**, using an in-memory DB from the bundled driver where supported:
  - dedup;
  - insufficient funds roll back everything;
  - reset increments the epoch;
  - concurrent orders serialize.
- **Android instrumentation:**
  - persistence across process restart;
  - transaction rollback on an injected failure.
