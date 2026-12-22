package com.workwithafridi.momoney.domain.repository

import com.workwithafridi.momoney.domain.model.AccountState
import com.workwithafridi.momoney.domain.model.CandleInterval
import com.workwithafridi.momoney.domain.model.CandleSeriesState
import com.workwithafridi.momoney.domain.model.ConnectionStatus
import com.workwithafridi.momoney.domain.model.Quote
import com.workwithafridi.momoney.domain.model.SessionState
import com.workwithafridi.momoney.domain.model.ThemePreference
import com.workwithafridi.momoney.domain.model.UserPreferences
import com.workwithafridi.momoney.domain.trading.MarketOrder
import com.workwithafridi.momoney.domain.trading.TradeResult
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

/**
 * Market data contract. One instance owns the market stream for the whole app.
 * Phase 1: [com.workwithafridi.momoney.data.mock.MockMarketRepository].
 * Next phase: a Ktor REST + WebSocket Binance implementation with a candle cache.
 */
interface MarketRepository {
    val latestQuote: StateFlow<Quote?>
    val connection: StateFlow<ConnectionStatus>

    /** Candles for [interval], newest last, including the live (open) candle. */
    fun candles(interval: CandleInterval): Flow<CandleSeriesState>

    /** Last 24h of hourly candles used to derive daily statistics. */
    fun dailyCandles(): Flow<CandleSeriesState> = candles(CandleInterval.ONE_HOUR)

    fun refreshCandles(interval: CandleInterval)

    /** Manually request a reconnect of the market stream. */
    suspend fun reconnect()
}

/**
 * Wallet + ledger contract. The only component allowed to mutate balances.
 * Next phase: Room KMP implementation with atomic transactions and revision guards.
 */
interface TradingRepository {
    val account: StateFlow<AccountState>

    /** Executes [order] at exactly [quote]. Implementations must be atomic and idempotent per intent. */
    suspend fun executeMarketOrder(order: MarketOrder, quote: Quote): TradeResult

    /** Restores initial virtual funds and clears the ledger, atomically. */
    suspend fun resetAccount()
}

/** Local demo session. Next phase: DataStore-backed implementation. */
interface SessionRepository {
    val session: StateFlow<SessionState>
    suspend fun completeOnboarding()
    suspend fun signInWithDemoAccount()
    suspend fun signOut()
}

/** User preferences. Next phase: DataStore-backed implementation. */
interface PreferencesRepository {
    val preferences: StateFlow<UserPreferences>
    suspend fun setTheme(theme: ThemePreference)
    suspend fun setDefaultInterval(interval: CandleInterval)
    suspend fun setHapticsEnabled(enabled: Boolean)
    suspend fun setConfirmTrades(enabled: Boolean)
}
