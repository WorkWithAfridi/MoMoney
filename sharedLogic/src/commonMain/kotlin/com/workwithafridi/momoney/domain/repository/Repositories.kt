package com.workwithafridi.momoney.domain.repository

import com.workwithafridi.momoney.domain.model.AccountState
import com.workwithafridi.momoney.domain.model.CandleInterval
import com.workwithafridi.momoney.domain.model.CandleSeriesState
import com.workwithafridi.momoney.domain.model.ConnectionStatus
import com.workwithafridi.momoney.domain.model.MarketStats
import com.workwithafridi.momoney.domain.model.Quote
import com.workwithafridi.momoney.domain.model.SessionState
import com.workwithafridi.momoney.domain.model.ThemePreference
import com.workwithafridi.momoney.domain.model.Trade
import com.workwithafridi.momoney.domain.model.UserPreferences
import com.workwithafridi.momoney.domain.model.ValuationCheckpoint
import com.workwithafridi.momoney.domain.trading.MarketOrder
import com.workwithafridi.momoney.domain.trading.TradeResult
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

/**
 * Market data contract. One instance owns the market stream for the whole app.
 * Production: [com.workwithafridi.momoney.data.market.repository.BinanceMarketRepository].
 * Demo/tests: [com.workwithafridi.momoney.data.mock.MockMarketRepository].
 */
interface MarketRepository {
    /**
     * The raw latest trade quote, updated on every trade event. Execution reads this directly;
     * presentation should sample it rather than recompose on every tick.
     */
    val latestQuote: StateFlow<Quote?>
    val connection: StateFlow<ConnectionStatus>

    /** Candles for [interval], oldest first, including the live (open) candle. */
    fun candles(interval: CandleInterval): Flow<CandleSeriesState>

    /** Rolling 24h statistics (without the live price applied); null until known. */
    fun dailyStats(): Flow<MarketStats?>

    fun refreshCandles(interval: CandleInterval)

    /** Manually request a reconnect of the market stream (resets backoff). */
    suspend fun reconnect()
}

/**
 * Wallet + ledger contract. The only component allowed to mutate balances.
 * Production: Room KMP implementation with atomic transactions and epoch/revision guards.
 */
interface TradingRepository {
    val account: StateFlow<AccountState>

    /** Latest persisted valuation checkpoint, used to show a last-known value offline. */
    val lastValuation: StateFlow<ValuationCheckpoint?>

    /** Executes [order] at exactly [quote]. Implementations must be atomic and idempotent per intent. */
    suspend fun executeMarketOrder(order: MarketOrder, quote: Quote): TradeResult

    /** The committed trade for [intentId], if any: resolves uncertain commit outcomes. */
    suspend fun tradeForIntent(intentId: String): Trade?

    /** Persists a valuation checkpoint at [quote]; ignored if it would be older than the stored one. */
    suspend fun recordValuation(quote: Quote)

    /** Restores initial virtual funds and clears the ledger, atomically. */
    suspend fun resetAccount()
}

/** Local demo session. Production: DataStore-backed implementation. */
interface SessionRepository {
    val session: StateFlow<SessionState>
    suspend fun completeOnboarding()
    suspend fun signInWithDemoAccount()
    suspend fun signOut()
}

/** User preferences. Production: DataStore-backed implementation. */
interface PreferencesRepository {
    val preferences: StateFlow<UserPreferences>
    suspend fun setTheme(theme: ThemePreference)
    suspend fun setDefaultInterval(interval: CandleInterval)
    suspend fun setHapticsEnabled(enabled: Boolean)
    suspend fun setConfirmTrades(enabled: Boolean)
}
