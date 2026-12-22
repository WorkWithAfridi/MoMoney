package com.workwithafridi.momoney.data.mock

import com.workwithafridi.momoney.core.time.TimeProvider
import com.workwithafridi.momoney.domain.model.AccountState
import com.workwithafridi.momoney.domain.model.Quote
import com.workwithafridi.momoney.domain.model.Wallet
import com.workwithafridi.momoney.domain.repository.TradingRepository
import com.workwithafridi.momoney.domain.trading.MarketOrder
import com.workwithafridi.momoney.domain.trading.PaperTradingEngine
import com.workwithafridi.momoney.domain.trading.RejectionReason
import com.workwithafridi.momoney.domain.trading.TradeResult
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * In-memory wallet + ledger. A mutex provides the atomic boundary that a Room transaction
 * will provide in the production implementation; intent IDs make execution idempotent.
 */
class MockTradingRepository(
    private val time: TimeProvider,
    initial: AccountState = DemoFixtures.freshAccount(),
    private val processingDelayMillis: Long = 700L,
) : TradingRepository {

    private val mutex = Mutex()
    private val processedIntents = mutableSetOf<String>()
    private var sequence = 0
    private val _account = MutableStateFlow(initial)
    override val account: StateFlow<AccountState> = _account.asStateFlow()

    override suspend fun executeMarketOrder(order: MarketOrder, quote: Quote): TradeResult {
        if (processingDelayMillis > 0) delay(processingDelayMillis)
        return mutex.withLock {
            if (!processedIntents.add(order.intentId)) return@withLock TradeResult.Rejected(RejectionReason.DUPLICATE_ORDER)
            val current = _account.value
            val now = time.nowMillis()
            when (val outcome = PaperTradingEngine.apply(current, order, quote, nextId(now), now)) {
                is PaperTradingEngine.Outcome.Rejected -> {
                    processedIntents.remove(order.intentId)
                    TradeResult.Rejected(outcome.reason)
                }
                is PaperTradingEngine.Outcome.Applied -> {
                    _account.value = outcome.state
                    TradeResult.Filled(outcome.trade, outcome.state.wallet)
                }
            }
        }
    }

    override suspend fun resetAccount() {
        mutex.withLock {
            val epoch = _account.value.wallet.epoch + 1
            _account.value = AccountState(wallet = Wallet.initial(epoch), trades = emptyList())
            processedIntents.clear()
        }
    }

    /** Demo tool: replace the whole account with a deterministic scenario. */
    suspend fun loadScenario(state: AccountState) {
        mutex.withLock {
            val epoch = _account.value.wallet.epoch + 1
            _account.value = state.copy(wallet = state.wallet.copy(epoch = epoch))
            processedIntents.clear()
        }
    }

    private fun nextId(now: Long): String {
        sequence += 1
        val suffix = (now % 1_000_000).toString().padStart(6, '0')
        return "MM-$suffix-${sequence.toString().padStart(3, '0')}"
    }
}
