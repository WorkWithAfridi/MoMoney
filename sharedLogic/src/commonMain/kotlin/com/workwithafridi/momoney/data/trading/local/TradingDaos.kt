package com.workwithafridi.momoney.data.trading.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface WalletDao {
    @Query("SELECT * FROM wallet WHERE id = 1")
    fun observe(): Flow<WalletEntity?>

    @Query("SELECT * FROM wallet WHERE id = 1")
    suspend fun get(): WalletEntity?

    /** Creates the wallet only if it doesn't exist yet: never resets an existing account. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIfAbsent(wallet: WalletEntity): Long

    @Upsert
    suspend fun save(wallet: WalletEntity)
}

@Dao
interface TradeDao {
    @Query("SELECT * FROM trades ORDER BY sequence DESC")
    fun observeAll(): Flow<List<TradeEntity>>

    @Query("SELECT * FROM trades ORDER BY sequence DESC")
    suspend fun all(): List<TradeEntity>

    @Query("SELECT * FROM trades WHERE intentId = :intentId")
    suspend fun byIntent(intentId: String): TradeEntity?

    /** ABORT on conflict: a duplicate ID or sequence fails the whole transaction. */
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(trade: TradeEntity)

    @Query("DELETE FROM trades")
    suspend fun deleteAll()

    @Query("SELECT COUNT(*) FROM trades")
    suspend fun count(): Int
}

@Dao
interface OrderIntentDao {
    @Query("SELECT * FROM order_intents WHERE intentId = :intentId")
    suspend fun get(intentId: String): OrderIntentEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(intent: OrderIntentEntity)

    @Query("SELECT MAX(sequence) FROM order_intents")
    suspend fun maxSequence(): Long?
}

@Dao
interface PortfolioSnapshotDao {
    @Query("SELECT * FROM portfolio_snapshot WHERE id = 1")
    fun observe(): Flow<PortfolioSnapshotEntity?>

    @Query("SELECT * FROM portfolio_snapshot WHERE id = 1")
    suspend fun get(): PortfolioSnapshotEntity?

    @Upsert
    suspend fun save(snapshot: PortfolioSnapshotEntity)
}
