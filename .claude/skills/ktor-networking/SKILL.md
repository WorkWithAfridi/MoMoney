---
name: ktor-networking
description: Use when implementing Phase 2 market data with Ktor in sharedLogic, including Binance REST klines, WebSocket trade/kline streams, DTO parsing, reconnection/backoff, staleness and MockEngine tests. Only after the user has opened Phase 2.
---

# Ktor REST + WebSocket (Phase 2; check the gate in `docs/agent/PROGRESS.md`)

## Target design

- **Repository:** `data/market/BinanceMarketRepository` implements the **existing** `MarketRepository`. It must emit the same `Quote`, `ConnectionStatus` and `CandleSeriesState` types the UI already handles, so do not change the screens.
- **One instance** is created in `AppContainer` with the application `CoroutineScope`, and it owns exactly one WebSocket.
- **Data source:** use `MarketDataSource.BINANCE`. Remove the "Simulated" labels only for real data paths.

## Dependencies (via `libs.versions.toml`; verify KMP compatibility with Kotlin 2.5.0)

| Source set | Artifacts |
|---|---|
| commonMain | `ktor-client-core`, `ktor-client-content-negotiation`, `ktor-serialization-kotlinx-json`, `ktor-client-websockets` |
| androidMain | `ktor-client-okhttp` |
| iosMain | `ktor-client-darwin` (supports WebSockets) |
| commonTest | `ktor-client-mock` |

- Add the `kotlinSerialization` plugin to `sharedLogic`.
- Inject the engine. `HttpClient` is constructed in the platform layer, or via an `expect fun httpEngine()`.

## Endpoints (spec §7)

- **REST:** `GET https://data-api.binance.vision/api/v3/klines?symbol=BTCUSDT&interval=<1m|5m|15m|1h>&limit=200`
- **WebSocket:** `wss://data-stream.binance.vision/stream?streams=btcusdt@trade/btcusdt@kline_<interval>`
  - The combined envelope is `{"stream": "...", "data": {...}}`.

## Parsing rules

- **Klines are heterogeneous JSON arrays:** `[openTime, "open", "high", "low", "close", "volume", closeTime, …]`.
  - Decode them as `JsonArray`.
  - Parse price and volume **strings directly** to `BigDecimal`. Never go through `Double`.
- **Trade event:** `p` is the price string and `T` the trade time.
- **Kline event:** fields live under `k`: `t` (open time), `o`/`h`/`l`/`c`/`v`, `x` (closed) and `i` (interval).
- **Validate:** if an event is malformed (missing fields, non-positive price, `h < l`), drop it and log it; never crash.

## Synchronization

- **Merge key:** candles are merged by `(interval, openTime)`.
  - A WS update replaces the candle with the same open time.
  - A newer open time is appended.
  - **Ignore** events older than the last open time (obsolete callbacks).
- **Interval switch:**
  - Cancel the previous REST and stream collection (`flatMapLatest`).
  - Never let a late response overwrite the current interval.
- **Reconnect:**
  - Use capped exponential backoff with jitter: 1s → 2s → 4s … max 30s, ±20%.
  - Expose `reconnectAttempts` in `ConnectionStatus`.
  - Re-fetch REST candles after reconnecting.
  - Manual `reconnect()` resets the backoff.
- **Freshness:** `PriceFreshnessPolicy` (≤5s and connection Live) already gates trading. Feed it the real `lastMessageAtMillis` from `TimeProvider`.
- **Lifecycle:** keep the socket alive app-wide. Pausing when the app is in the background is an optional decision that needs an ADR.

## Tests (`commonTest`, `runTest` + `MockEngine`)

Cover:
- kline parsing from fixture JSON;
- malformed payloads;
- merge, dedupe, and rejecting obsolete events;
- interval-switch cancellation;
- backoff sequence (inject random and delay);
- stale transition on silence.

Use an in-memory WS fake behind a small `MarketStream` interface, so the logic is testable without a socket.
