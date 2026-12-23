package com.workwithafridi.momoney.core.database

import androidx.room.ConstructedBy
import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.RoomDatabaseConstructor
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.workwithafridi.momoney.data.market.local.CandleDao
import com.workwithafridi.momoney.data.market.local.CandleEntity
import com.workwithafridi.momoney.data.trading.local.OrderIntentDao
import com.workwithafridi.momoney.data.trading.local.OrderIntentEntity
import com.workwithafridi.momoney.data.trading.local.PortfolioSnapshotDao
import com.workwithafridi.momoney.data.trading.local.PortfolioSnapshotEntity
import com.workwithafridi.momoney.data.trading.local.TradeDao
import com.workwithafridi.momoney.data.trading.local.TradeEntity
import com.workwithafridi.momoney.data.trading.local.WalletDao
import com.workwithafridi.momoney.data.trading.local.WalletEntity
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO

/**
 * The app's single SQLite database (Room KMP). Schema is exported to `sharedLogic/schemas`;
 * future versions must ship explicit migrations. There is deliberately no destructive
 * fallback: wiping financial state silently is never acceptable (ADR-014).
 */
@Database(
    entities = [
        WalletEntity::class,
        TradeEntity::class,
        OrderIntentEntity::class,
        PortfolioSnapshotEntity::class,
        CandleEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
@ConstructedBy(MoMoneyDatabaseConstructor::class)
abstract class MoMoneyDatabase : RoomDatabase() {
    abstract fun walletDao(): WalletDao
    abstract fun tradeDao(): TradeDao
    abstract fun orderIntentDao(): OrderIntentDao
    abstract fun portfolioSnapshotDao(): PortfolioSnapshotDao
    abstract fun candleDao(): CandleDao

    companion object {
        const val FILE_NAME = "momoney.db"
    }
}

// Room's KSP processor generates the `actual` for every target.
@Suppress("KotlinNoActualForExpect")
expect object MoMoneyDatabaseConstructor : RoomDatabaseConstructor<MoMoneyDatabase> {
    override fun initialize(): MoMoneyDatabase
}

/** Finishes a platform builder with the bundled SQLite driver (same engine on every platform). */
fun RoomDatabase.Builder<MoMoneyDatabase>.buildMoMoneyDatabase(
    queryDispatcher: CoroutineDispatcher = Dispatchers.IO,
): MoMoneyDatabase = setDriver(BundledSQLiteDriver())
    .setQueryCoroutineContext(queryDispatcher)
    .build()
