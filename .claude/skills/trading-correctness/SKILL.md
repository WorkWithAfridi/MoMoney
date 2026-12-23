---
name: trading-correctness
description: Use for any change touching money, quantities, prices, order validation, execution, portfolio valuation, P/L, rounding or formatting of financial values. Defines MoMoney's trading rules, decimal policy and the required tests.
---

# Financial calculations and trading-engine correctness

## Code map (`sharedLogic/.../domain/trading`, `core/decimal`, `core/format`)

| File | Role |
|---|---|
| `TradeCalculator` | `quantityFor`, `estimate`, `validate`, `amountForFraction`, `maxInputDecimals` |
| `PaperTradingEngine` | **Pure** application of an order to a wallet: `Outcome.Applied`/`Rejected` |
| `PortfolioCalculator` | Total value, allocation, average cost, realized and unrealized P/L |
| `MarketPolicies` | `PriceFreshnessPolicy` (5s), `MarketStatsCalculator` |
| `ExecuteTradeUseCase` | Captures **one** immutable quote at confirmation; rejects unavailable or stale quotes |
| `RoomTradingRepository` | Production atomic boundary: one immediate transaction, dedup by intent ID, epoch guard, sequence (ADR-014). `MockTradingRepository` mirrors it with a `Mutex` for tests/demo |
| `RecordValuationCheckpointsUseCase` | Persists the last fresh valuation for offline display |

## Invariants (ADR-009, ADR-015); breaking one is a bug

- Notionals are **exact** (no cent rounding) in the ledger and wallet; rounding happens only in display. A SELL of the **whole** BTC balance is allowed below $1 (dust liquidation).
- Only a fresh WS trade quote (current generation, Live, ≤5 s monotonic) executes; REST prices never do.


1. **Buy:** `qty = floor(usd / price, 8)` and `debit = qty × price` (exact, ≤ the requested USD). `usd ≥ debit`.
2. **Sell:** `proceeds = qty × price`, and `qty ≤ btcBalance`.
3. **Minimum notional** is $1.
   - USD input allows ≤2 decimals; BTC input allows ≤8.
   - Reject zero, negative and non-numeric input.
4. **The execution price** is the quote captured at confirm time, never a UI-sampled or later price. The receipt shows exactly what was committed.
5. **Stale or unavailable price** (older than 5s, or connection not Live) means the trade is rejected and trading is disabled in the UI.
6. **Duplicate intent ID** means it is rejected (`DUPLICATE_ORDER`); a double tap never executes twice.
7. **Balances never go negative.**
   - Wallet and ledger change together (atomically) or not at all.
   - `revision` increments per trade; `epoch` increments per reset.
8. **Total value** is `usd + btc × markPrice`. When there is no valid price, the valuation is `Unavailable` or `Stale` and is never fabricated.

## Decimal rules

- **Type:** use ionspin `BigDecimal` via `Decimals`. Float and Double are forbidden except `toDisplayDouble()` for charts and bars.
- **Division:** always use `Decimals.divide` (bounded precision, FLOOR). Raw `/` on bignum can throw for non-terminating results.
- **Rounding:** only at deliberate points: `floorBtc` for quantities, `floorUsd`/`roundHalfUp` for display. Never round intermediate values.
- **Strings:** use `toCanonicalString()` for storage and keys. **Never** `toPlainString()`, the bignum member that emits trailing zeros.
- **Comparisons:** use `isGreaterThanZero` / `isLessThanZero` / `compareTo`. Never use `==` across different scales.
- **Display:** go through `MoneyFormat` only; BTC display floors to 8 digits.

## Required tests (`commonTest/TradeCalculatorTest`, `TradingRepositoryTest`)

Any change needs tests for:
- prices that give exact fractions and ones that give repeating decimals (e.g. $100 at $30,000.03);
- the floor-at-8 boundary;
- Max buy and sell leaving dust correctly;
- each `RejectionReason`;
- dedup;
- reset during a pending order;
- P/L after a buy → partial sell → buy sequence.

Compare values with `assertDecimalEquals(expected, actual)`.
