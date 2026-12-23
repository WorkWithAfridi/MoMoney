package com.workwithafridi.momoney.data.market.local

import com.workwithafridi.momoney.core.decimal.Decimals
import com.workwithafridi.momoney.core.decimal.toCanonicalString
import com.workwithafridi.momoney.core.time.TimeProvider
import com.workwithafridi.momoney.domain.model.Candle
import com.workwithafridi.momoney.domain.model.CandleInterval
import com.workwithafridi.momoney.domain.model.TradingPair

/** Room-backed [CandleCache] with bounded retention per interval. */
class RoomCandleCache(
    private val dao: CandleDao,
    private val time: TimeProvider,
    private val retention: Int = 500,
) : CandleCache {
    override suspend fun load(interval: CandleInterval, limit: Int): List<Candle> =
        dao.latest(TradingPair.SYMBOL, interval.label, limit).asReversed().map { it.toDomain() }

    override suspend fun save(interval: CandleInterval, candles: List<Candle>) {
        if (candles.isEmpty()) return
        val now = time.nowMillis()
        dao.upsert(candles.map { it.toEntity(interval, now) })
        dao.prune(TradingPair.SYMBOL, interval.label, retention)
    }

    private fun Candle.toEntity(interval: CandleInterval, now: Long) = CandleEntity(
        symbol = TradingPair.SYMBOL,
        interval = interval.label,
        openTimeMillis = openTimeMillis,
        closeTimeMillis = openTimeMillis + interval.durationMillis - 1,
        open = open.toCanonicalString(),
        high = high.toCanonicalString(),
        low = low.toCanonicalString(),
        close = close.toCanonicalString(),
        volume = volume.toCanonicalString(),
        isClosed = isClosed,
        updatedAtMillis = now,
    )

    private fun CandleEntity.toDomain() = Candle(
        openTimeMillis = openTimeMillis,
        open = Decimals.of(open),
        high = Decimals.of(high),
        low = Decimals.of(low),
        close = Decimals.of(close),
        volume = Decimals.of(volume),
        isClosed = isClosed,
    )
}
