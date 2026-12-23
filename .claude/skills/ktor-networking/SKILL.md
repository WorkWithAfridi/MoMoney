---
name: ktor-networking
description: Use when changing MoMoney's Binance market data in sharedLogic, including Ktor REST klines/ticker, the combined WebSocket stream, DTO parsing, candle merging, reconnection/backoff, freshness, offline/background handling and MockEngine or fake-stream tests.
---

# Ktor REST + WebSocket market data (built in Phase 2; ADR-013, 016, 017)

## Map (`sharedLogic/src/commonMain/.../momoney/`)

| File | Role |
|---|---|
| `core/network/HttpClients.kt` | `createHttpClient(engine)`, `MarketJson`, `Throwable.toDataError()`. Engines: OkHttp (android/jvm), Darwin (ios) via `defaultHttpEngine()` |
| `core/error/DataError.kt` | Sealed `DataError` (`NoConnection`, `Timeout`, `Http`, `RateLimited`, `InvalidData`, `Unknown`) + `DataException` |
| `core/platform/NetworkMonitor.kt` | Online signal; `AndroidNetworkMonitor` in androidMain, `ManualNetworkMonitor` for tests/iOS |
| `data/market/dto`, `data/market/mapper/BinanceParsers.kt` | DTOs; strings parsed **directly** to `BigDecimal`; malformed/foreign frames → `null`, never a crash |
| `data/market/remote/BinanceRestApi.kt` | `klines(interval, 200)`, `ticker24h()`; 3 attempts 500 ms→4 s; 429 honours Retry-After (≤30 s); 418 never retried |
| `data/market/remote/MarketStreamTransport.kt` | `fun interface MarketStreamTransport { open(url): Flow<String> }`; `BinanceStreams.combinedUrl` |
| `data/market/repository/CandleMerger.kt` | Merge by open time; closed beats open, else higher volume; obsolete updates ignored |
| `data/market/repository/Backoff.kt` | 1 s → 30 s, ×2, ±20% jitter |
| `data/market/repository/BinanceMarketRepository.kt` | The single owner of the socket; connection lifecycle, quotes, candles, stats |
| `data/market/local/RoomCandleCache.kt` | Closed candles persisted (≤500 per interval); restored before REST |

## Rules that must not regress

- **Endpoints:** REST `https://data-api.binance.vision` (`/api/v3/klines`, `/api/v3/ticker/24hr`); WS `wss://data-stream.binance.vision/stream?streams=btcusdt@trade/btcusdt@kline_1m/...`. Public data only: no keys, no private endpoints.
- **One socket per app**, opened by one `collectLatest` over (foreground, online, restartToken). Background → `DISCONNECTED`; offline → `OFFLINE`; both bump the connection generation.
- **Executable price:** WS trade quote only, current generation, state LIVE, price > 0, age ≤ 5 s on `TimeProvider.elapsedMillis()` (monotonic). REST prices never execute. `PriceFreshnessPolicy` enforces it, and `ExecuteTradeUseCase` reads the raw `latestQuote.value`.
- **Out-of-order trades** (lower trade id) are dropped. Frames from an old generation are ignored.
- **Silence watchdog:** `Flow.timeout` (15 s). Catch `TimeoutCancellationException` **before** `CancellationException`.
- **History** is fetched per interval on demand with subscriber counting; after a reconnect, on-screen intervals are refetched and the rest invalidated. Memory is bounded (`maxCandles` 500).
- **Presentation** samples quotes (`ObserveMarketStatusUseCase`, 250 ms); never recompose per tick.

## Tests (`commonTest`)

- `MarketFixtures.kt`: `SchedulerTime`, `Frames` (trade/kline/rest rows), `FakeStreamTransport` (send/close/fail/refuseNext).
- `MockEngine` must use the test dispatcher: `MockEngine.create { dispatcher = StandardTestDispatcher(testScheduler); addHandler { … } }`, otherwise it runs on real IO outside virtual time.
- Existing suites: `BinanceParsersTest`, `BinanceRestApiTest`, `CandleMergerTest`, `BinanceMarketRepositoryTest` (live/generation, stale, out-of-order, backoff, watchdog, server close, offline, background, manual reconnect, history race, interval switch, cache fallback, reconnect refresh, stats). Add a case here for any behaviour change.
