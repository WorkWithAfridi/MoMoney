---
name: room-persistence
description: Use when changing MoMoney's local persistence in sharedLogic (Room KMP wallet/ledger/intents/snapshot/candle cache, atomic trade and reset transactions, schema migrations, DataStore session/preferences) or its persistence tests.
---

# Room KMP + DataStore (built in Phase 2; ADR-013, 014)

## Map

| File | Role |
|---|---|
| `core/database/MoMoneyDatabase.kt` | `@Database` v1, `exportSchema = true`, `expect object MoMoneyDatabaseConstructor`, `buildMoMoneyDatabase()` (bundled driver + IO) |
| `src/{android,ios}Main/.../core/database/PlatformStorage.*.kt` | `androidDatabaseBuilder(context)`, `iosDatabaseBuilder()`, DataStore paths |
| `data/trading/local/TradingEntities.kt`, `TradingDaos.kt` | `wallet` (id = 1), `trades` (unique `intentId`, `sequence`), `order_intents` (kept across resets), `portfolio_snapshot` (id = 1) |
| `data/market/local/CandleEntity.kt` | `candles` (PK symbol+interval+openTime) + `CandleDao` |
| `data/trading/mapper/TradingMappers.kt` | Entity ↔ domain; decimals as canonical TEXT (`toCanonicalString()`), never REAL |
| `data/trading/repository/RoomTradingRepository.kt` | The only writer of wallet/ledger |
| `data/preferences/*`, `data/session/*` | DataStore (`pref.*`, `session.*` keys); corrupt file → defaults |
| `sharedLogic/schemas/` | Exported schema JSON, **checked in** |

## Invariants

- **Execution = one `useWriterConnection { it.immediateTransaction { … } }`:** intent exists → `DUPLICATE_ORDER`; re-read wallet; epoch mismatch → `ACCOUNT_CHANGED`; `sequence = max + 1`; `PaperTradingEngine.apply`; save wallet, insert trade, insert intent, save snapshot. No network or quote fetch inside.
- **Reads:** `invalidationTracker.createFlow("wallet", "trades")` → one `deferredTransaction` reading both, so wallet and ledger are never mismatched.
- **Uncertain commit:** handled in `ExecuteTradeUseCase` by `tradeForIntent` under `NonCancellable`. Never auto-retry.
- **Reset:** delete trades, wallet `initial(epoch + 1, revision + 1)`, cash snapshot; one transaction. Intents are kept, so a pre-reset intent stays a duplicate.
- **Init:** `ensureWallet()` inserts only if absent. Never reset on startup or sign-in.
- **Valuation checkpoints:** `RecordValuationCheckpointsUseCase` every 30 s with fresh quotes only; older checkpoints never overwrite newer.
- **Migrations:** no `fallbackToDestructiveMigration`. Bump the version, add a `Migration`, commit the new schema JSON, and test it.
- Do not use Android-only APIs (`withTransaction`, `runInTransaction`) in commonMain.

## Tests

- `jvmTest` (real SQLite files via `TempDatabase` in `PersistenceSupport.kt`; use `runBlocking<Unit>`): `RoomTradingRepositoryTest` (init-once, exact ledger, rejections, dust, duplicate after reset, 25 concurrent orders, rollback → `STORAGE_FAILURE`, reset/epoch, checkpoints, reopen) and `StoragePersistenceTest` (DataStore restart, sign-out, candle cache prune).
- `androidApp/src/androidTest/RoomTradingRepositoryDeviceTest`: reopen persistence and concurrent duplicates on a device.
