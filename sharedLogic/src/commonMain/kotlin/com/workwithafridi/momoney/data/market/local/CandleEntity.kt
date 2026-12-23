package com.workwithafridi.momoney.data.market.local

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Query
import androidx.room.Upsert

/** Cached candle, unique by (symbol, interval, open time). OHLCV are canonical decimal TEXT. */
@Entity(tableName = "candles", primaryKeys = ["symbol", "interval", "openTimeMillis"])
data class CandleEntity(
    val symbol: String,
    val interval: String,
    val openTimeMillis: Long,
    val closeTimeMillis: Long,
    val open: String,
    val high: String,
    val low: String,
    val close: String,
    val volume: String,
    val isClosed: Boolean,
    val updatedAtMillis: Long,
)

@Dao
interface CandleDao {
    @Query("SELECT * FROM candles WHERE symbol = :symbol AND interval = :interval ORDER BY openTimeMillis DESC LIMIT :limit")
    suspend fun latest(symbol: String, interval: String, limit: Int): List<CandleEntity>

    @Upsert
    suspend fun upsert(candles: List<CandleEntity>)

    /** Bounded retention: keep only the newest [keep] candles of a series. */
    @Query(
        """DELETE FROM candles WHERE symbol = :symbol AND interval = :interval AND openTimeMillis NOT IN
           (SELECT openTimeMillis FROM candles WHERE symbol = :symbol AND interval = :interval ORDER BY openTimeMillis DESC LIMIT :keep)""",
    )
    suspend fun prune(symbol: String, interval: String, keep: Int)
}
