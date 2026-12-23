package com.workwithafridi.momoney.data.trading.repository

import androidx.room.deferredTransaction
import androidx.room.immediateTransaction
import androidx.room.useReaderConnection
import androidx.room.useWriterConnection
import com.workwithafridi.momoney.core.database.MoMoneyDatabase
import com.workwithafridi.momoney.core.time.TimeProvider
import com.workwithafridi.momoney.data.trading.local.OrderIntentEntity
import com.workwithafridi.momoney.data.trading.mapper.snapshotOf
import com.workwithafridi.momoney.data.trading.mapper.toDomain
import com.workwithafridi.momoney.data.trading.mapper.toEntity
import com.workwithafridi.momoney.domain.model.AccountState
import com.workwithafridi.momoney.domain.model.Quote
import com.workwithafridi.momoney.domain.model.Trade
import com.workwithafridi.momoney.domain.model.ValuationCheckpoint
import com.workwithafridi.momoney.domain.model.Wallet
import com.workwithafridi.momoney.domain.repository.TradingRepository
import com.workwithafridi.momoney.domain.trading.MarketOrder
import com.workwithafridi.momoney.domain.trading.PaperTradingEngine
import com.workwithafridi.momoney.domain.trading.RejectionReason
import com.workwithafridi.momoney.domain.trading.TradeResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Room-backed wallet + ledger: the production [TradingRepository].
 *
 * Every mutation runs in one IMMEDIATE write transaction on Room's single writer connection,
 * which serialises concurrent orders at the database level. An order commits the wallet,
 * ledger row, intent record and valuation snapshot together, or nothing at all. The same pure
 * [PaperTradingEngine] used everywhere else does the arithmetic; there is no second engine.
 */
class RoomTradingRepository(
    private val db: MoMoneyDatabase,
    scope: CoroutineScope,
    private val time: TimeProvider,
    private val tradeIdFor: (sequence: Long) -> String = { "MM-" + it.toString().padStart(6, '0') },
) : TradingRepository {

    private val walletDao = db.walletDao()
    private val tradeDao = db.tradeDao()
    private val intentDao = db.orderIntentDao()
    private val snapshotDao = db.portfolioSnapshotDao()

    /**
     * Wallet and ledger are read together in one read transaction whenever either table
     * changes, so observers never see a new wallet paired with an old ledger (or vice versa).
     */
    override val account: StateFlow<AccountState> =
        db.invalidationTracker.createFlow(WALLET_TABLE, TRADES_TABLE, emitInitialState = true)
            .map {
                db.useReaderConnection { tx ->
                    tx.deferredTransaction {
                        val wallet = walletDao.get()
                        if (wallet == null) PLACEHOLDER else AccountState(wallet.toDomain(), tradeDao.all().map { it.toDomain() })
                    }
                }
            }
            .distinctUntilChanged()
            .stateIn(scope, SharingStarted.Eagerly, PLACEHOLDER)

    override val lastValuation: StateFlow<ValuationCheckpoint?> =
        snapshotDao.observe().map { it?.toDomain() }.stateIn(scope, SharingStarted.Eagerly, null)

    init {
        scope.launch { ensureWallet() }
    }

    /** Creates the initial $10,000 / 0 BTC wallet exactly once (no-op when it exists). */
    suspend fun ensureWallet() {
        db.useWriterConnection { tx ->
            tx.immediateTransaction {
                val now = time.nowMillis()
                if (walletDao.insertIfAbsent(Wallet.initial().toEntity(now, now)) != -1L) {
                    snapshotDao.save(snapshotOf(Wallet.initial(), price = null, valuedAtMillis = now))
                }
            }
        }
    }

    override suspend fun executeMarketOrder(order: MarketOrder, quote: Quote): TradeResult =
        db.useWriterConnection { tx ->
            tx.immediateTransaction {
                // Idempotency: an intent commits at most once, across resets and restarts.
                if (intentDao.get(order.intentId) != null) return@immediateTransaction TradeResult.Rejected(RejectionReason.DUPLICATE_ORDER)

                // Re-read the wallet inside the transaction; never trust a UI-side copy.
                val walletRow = walletDao.get() ?: error("wallet missing")
                val wallet = walletRow.toDomain()
                if (order.accountEpoch != null && order.accountEpoch != wallet.epoch) {
                    return@immediateTransaction TradeResult.Rejected(RejectionReason.ACCOUNT_CHANGED)
                }

                val now = time.nowMillis()
                val sequence = (intentDao.maxSequence() ?: 0L) + 1
                val outcome = PaperTradingEngine.apply(
                    state = AccountState(wallet, trades = emptyList()),
                    order = order,
                    quote = quote,
                    tradeId = tradeIdFor(sequence),
                    executedAtMillis = now,
                    sequence = sequence,
                )
                when (outcome) {
                    is PaperTradingEngine.Outcome.Rejected -> TradeResult.Rejected(outcome.reason)
                    is PaperTradingEngine.Outcome.Applied -> {
                        val newWallet = outcome.state.wallet
                        walletDao.save(newWallet.toEntity(walletRow.createdAtMillis, now))
                        tradeDao.insert(outcome.trade.toEntity(wallet.epoch))
                        intentDao.insert(OrderIntentEntity(order.intentId, outcome.trade.id, sequence, wallet.epoch, now))
                        snapshotDao.save(snapshotOf(newWallet, quote.price, quote.timestampMillis))
                        TradeResult.Filled(outcome.trade, newWallet)
                    }
                }
            }
        }

    override suspend fun tradeForIntent(intentId: String): Trade? = tradeDao.byIntent(intentId)?.toDomain()

    override suspend fun recordValuation(quote: Quote) {
        db.useWriterConnection { tx ->
            tx.immediateTransaction {
                val wallet = walletDao.get()?.toDomain() ?: return@immediateTransaction
                val existing = snapshotDao.get()
                // Never let an older checkpoint replace a newer one.
                if (existing != null && existing.epoch == wallet.epoch && existing.walletRevision == wallet.revision &&
                    existing.valuedAtMillis >= quote.timestampMillis
                ) return@immediateTransaction
                snapshotDao.save(snapshotOf(wallet, quote.price, quote.timestampMillis))
            }
        }
    }

    override suspend fun resetAccount() {
        db.useWriterConnection { tx ->
            tx.immediateTransaction {
                val current = walletDao.get() ?: error("wallet missing")
                val now = time.nowMillis()
                // New epoch: any order composed before this point is rejected (ACCOUNT_CHANGED).
                val reset = Wallet.initial(epoch = current.epoch + 1, revision = current.revision + 1)
                tradeDao.deleteAll()
                walletDao.save(reset.toEntity(current.createdAtMillis, now))
                snapshotDao.save(snapshotOf(reset, price = null, valuedAtMillis = now))
            }
        }
    }

    companion object {
        private val PLACEHOLDER = AccountState(Wallet.initial(), emptyList(), isLoaded = false)
        private const val WALLET_TABLE = "wallet"
        private const val TRADES_TABLE = "trades"
    }
}
