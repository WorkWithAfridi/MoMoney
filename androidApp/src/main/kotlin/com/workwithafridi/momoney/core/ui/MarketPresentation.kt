package com.workwithafridi.momoney.core.ui

import androidx.compose.runtime.Immutable
import com.ionspin.kotlin.bignum.decimal.BigDecimal
import com.workwithafridi.momoney.core.decimal.toDisplayDouble
import com.workwithafridi.momoney.core.designsystem.chart.ChartCandle
import com.workwithafridi.momoney.core.designsystem.chart.ChartData
import com.workwithafridi.momoney.core.designsystem.component.StatusTone
import com.workwithafridi.momoney.core.designsystem.component.Trend
import com.workwithafridi.momoney.domain.model.Candle
import com.workwithafridi.momoney.domain.model.CandleInterval
import com.workwithafridi.momoney.domain.model.ConnectionState
import com.workwithafridi.momoney.domain.model.MarketDataSource
import com.workwithafridi.momoney.domain.model.MarketStatus
import com.workwithafridi.momoney.domain.model.PriceFreshness
import com.workwithafridi.momoney.domain.trading.RejectionReason

@Immutable
data class ConnectionUi(val label: String, val tone: StatusTone, val pulsing: Boolean)

/** Banner explaining why prices can't be trusted right now (null when everything is fresh). */
@Immutable
data class MarketAlertUi(val title: String, val message: String, val tone: StatusTone, val canReconnect: Boolean)

fun MarketStatus.toConnectionUi(): ConnectionUi {
    val feed = if (connection.source == MarketDataSource.SIMULATED) "Demo feed" else "Binance"
    return when (connection.state) {
        ConnectionState.CONNECTING -> ConnectionUi("Connecting…", StatusTone.Neutral, pulsing = true)
        ConnectionState.RECONNECTING -> ConnectionUi("Reconnecting…", StatusTone.Warning, pulsing = true)
        ConnectionState.DISCONNECTED -> ConnectionUi("Disconnected", StatusTone.Negative, pulsing = false)
        ConnectionState.OFFLINE -> ConnectionUi("Offline", StatusTone.Negative, pulsing = false)
        ConnectionState.LIVE -> when (val f = freshness) {
            is PriceFreshness.Fresh -> ConnectionUi("$feed · Live", StatusTone.Positive, pulsing = true)
            is PriceFreshness.Stale -> ConnectionUi("Stale · ${f.ageMillis / 1000}s", StatusTone.Warning, pulsing = false)
            PriceFreshness.Unavailable -> ConnectionUi("Waiting for price", StatusTone.Neutral, pulsing = true)
        }
    }
}

fun MarketStatus.toAlertUi(): MarketAlertUi? {
    val last = quote
    return when {
    connection.state == ConnectionState.OFFLINE && last != null -> MarketAlertUi(
        "You're offline",
        "Showing the last price from ${DateFormats.timeWithSeconds(last.timestampMillis)}. Trading resumes when you're back online.",
        StatusTone.Negative,
        canReconnect = false,
    )
    connection.state == ConnectionState.OFFLINE -> MarketAlertUi(
        "You're offline",
        "Connect to the internet to load live prices. Trading is paused.",
        StatusTone.Negative,
        canReconnect = false,
    )
    connection.state == ConnectionState.DISCONNECTED && last != null -> MarketAlertUi(
        "Market feed disconnected",
        "Showing the last price from ${DateFormats.timeWithSeconds(last.timestampMillis)}. Trading is paused.",
        StatusTone.Negative,
        canReconnect = true,
    )
    connection.state == ConnectionState.DISCONNECTED -> MarketAlertUi(
        "Market feed unavailable",
        connection.detail?.let { "$it Trading is paused until the feed reconnects." } ?: "No market price is available. Trading is paused until the feed reconnects.",
        StatusTone.Negative,
        canReconnect = true,
    )
    connection.state == ConnectionState.RECONNECTING -> MarketAlertUi(
        "Reconnecting to market feed",
        "Prices will resume shortly. Trading is paused.",
        StatusTone.Warning,
        canReconnect = false,
    )
    freshness is PriceFreshness.Stale -> MarketAlertUi(
        "Price is stale",
        "No update for ${(freshness as PriceFreshness.Stale).ageMillis / 1000}s. Trades need a price under 5s old.",
        StatusTone.Warning,
        canReconnect = true,
    )
    else -> null
    }
}

fun BigDecimal.trend(): Trend = when (signum()) {
    1 -> Trend.Up
    -1 -> Trend.Down
    else -> Trend.Flat
}

fun List<Candle>.toChartData(interval: CandleInterval): ChartData = ChartData(
    candles = map {
        ChartCandle(
            openTime = it.openTimeMillis,
            open = it.open.toDisplayDouble().toFloat(),
            high = it.high.toDisplayDouble().toFloat(),
            low = it.low.toDisplayDouble().toFloat(),
            close = it.close.toDisplayDouble().toFloat(),
            volume = it.volume.toDisplayDouble().toFloat(),
            closed = it.isClosed,
        )
    },
    intervalMillis = interval.durationMillis,
)

fun RejectionReason.userMessage(): String = when (this) {
    RejectionReason.INVALID_AMOUNT -> "Enter a valid amount."
    RejectionReason.BELOW_MINIMUM -> "Minimum order is $1.00."
    RejectionReason.TOO_MANY_DECIMALS -> "Too many decimal places."
    RejectionReason.INSUFFICIENT_USD -> "Not enough USD available."
    RejectionReason.INSUFFICIENT_BTC -> "Not enough BTC available."
    RejectionReason.PRICE_UNAVAILABLE -> "No market price is available right now."
    RejectionReason.STALE_PRICE -> "The market price is out of date. Trading resumes when the feed is live."
    RejectionReason.DUPLICATE_ORDER -> "This order was already submitted."
    RejectionReason.ACCOUNT_CHANGED -> "Your account was reset after this order was prepared. Nothing was traded."
    RejectionReason.STORAGE_FAILURE -> "The order couldn't be saved on this device. No funds were moved."
}
