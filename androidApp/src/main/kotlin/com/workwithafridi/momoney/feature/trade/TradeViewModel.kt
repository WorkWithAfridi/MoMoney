package com.workwithafridi.momoney.feature.trade

import androidx.compose.runtime.Immutable
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.workwithafridi.momoney.core.decimal.Decimals
import com.workwithafridi.momoney.core.decimal.toCanonicalString
import com.workwithafridi.momoney.core.designsystem.component.KeypadKey
import com.workwithafridi.momoney.core.format.MoneyFormat
import com.workwithafridi.momoney.core.ui.DateFormats
import com.workwithafridi.momoney.core.ui.toConnectionUi
import com.workwithafridi.momoney.core.ui.ConnectionUi
import com.workwithafridi.momoney.core.ui.userMessage
import com.workwithafridi.momoney.domain.model.AmountUnit
import com.workwithafridi.momoney.domain.model.MarketStatus
import com.workwithafridi.momoney.domain.model.Trade
import com.workwithafridi.momoney.domain.model.TradeSide
import com.workwithafridi.momoney.domain.repository.PreferencesRepository
import com.workwithafridi.momoney.domain.repository.TradingRepository
import com.workwithafridi.momoney.domain.trading.MarketOrder
import com.workwithafridi.momoney.domain.trading.OrderValidation
import com.workwithafridi.momoney.domain.trading.TradeCalculator
import com.workwithafridi.momoney.domain.trading.TradeEstimate
import com.workwithafridi.momoney.domain.trading.TradeResult
import com.workwithafridi.momoney.domain.usecase.ExecuteTradeUseCase
import com.workwithafridi.momoney.domain.usecase.ObserveMarketStatusUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

sealed interface TradeStep {
    data object Edit : TradeStep
    data object Review : TradeStep
    data object Processing : TradeStep
    data class Success(val receipt: ReceiptUi) : TradeStep
    data class Failure(val title: String, val message: String) : TradeStep
}

@Immutable
data class ReceiptUi(val tradeId: String, val headline: String, val total: String, val rows: List<Pair<String, String>>, val isBuy: Boolean)

@Immutable
data class TradeUiState(
    val isOpen: Boolean = false,
    val side: TradeSide = TradeSide.BUY,
    val unit: AmountUnit = AmountUnit.USD,
    val input: String = "",
    val displayAmount: String = "$0",
    val step: TradeStep = TradeStep.Edit,
    val price: String? = null,
    val connection: ConnectionUi? = null,
    val available: String = "",
    val conversion: String? = null,
    val validationMessage: String? = null,
    val selectedPercent: Int? = null,
    val canSubmit: Boolean = false,
    val marketBlockedMessage: String? = null,
    val confirmTrades: Boolean = true,
    val reviewRows: List<Pair<String, String>> = emptyList(),
)

sealed interface TradeAction {
    data class Open(val side: TradeSide) : TradeAction
    data object Dismiss : TradeAction
    data class SwitchSide(val side: TradeSide) : TradeAction
    data object ToggleUnit : TradeAction
    data class Key(val key: KeypadKey) : TradeAction
    data object Clear : TradeAction
    data class Percent(val index: Int) : TradeAction
    /** Primary button in the edit step: review, or execute directly when confirmations are off. */
    data object Submit : TradeAction
    data object Confirm : TradeAction
    data object BackToEdit : TradeAction
}

/** Form state that must survive configuration changes. */
private data class Form(
    val isOpen: Boolean = false,
    val side: TradeSide = TradeSide.BUY,
    val unit: AmountUnit = AmountUnit.USD,
    val input: String = "",
    val step: TradeStep = TradeStep.Edit,
    val selectedPercent: Int? = null,
    val intentId: String? = null,
    /** Account epoch the intent was created against; a reset in between rejects the order. */
    val intentEpoch: Int? = null,
)

class TradeViewModel(
    trading: TradingRepository,
    preferences: PreferencesRepository,
    observeMarketStatus: ObserveMarketStatusUseCase,
    private val executeTrade: ExecuteTradeUseCase,
    private val savedState: SavedStateHandle,
) : ViewModel() {

    private val form = MutableStateFlow(restoreForm())
    private var latestStatus: MarketStatus? = null
    private var latestEstimate: TradeEstimate? = null
    private var latestAccount = trading.account.value

    val state: StateFlow<TradeUiState> = combine(
        form,
        observeMarketStatus(),
        trading.account,
        preferences.preferences,
    ) { f, status, account, prefs ->
        latestStatus = status
        latestAccount = account
        buildState(f, status, account, prefs.confirmTrades)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TradeUiState(isOpen = form.value.isOpen))

    private val confirmTrades get() = state.value.confirmTrades

    fun onAction(action: TradeAction) {
        when (action) {
            is TradeAction.Open -> updateForm { Form(isOpen = true, side = action.side, unit = defaultUnit(action.side)) }
            TradeAction.Dismiss -> if (form.value.step != TradeStep.Processing) updateForm { Form() }
            is TradeAction.SwitchSide -> updateForm {
                if (it.side == action.side) it else Form(isOpen = true, side = action.side, unit = defaultUnit(action.side))
            }
            TradeAction.ToggleUnit -> updateForm { toggleUnit(it) }
            is TradeAction.Key -> updateForm { it.copy(input = applyKey(it.input, action.key, it.unit), selectedPercent = null, intentId = null) }
            TradeAction.Clear -> updateForm { it.copy(input = "", selectedPercent = null, intentId = null) }
            is TradeAction.Percent -> applyPercent(action.index)
            TradeAction.Submit -> if (state.value.canSubmit) {
                if (confirmTrades) {
                    updateForm { it.copy(step = TradeStep.Review, intentId = it.intentId ?: newIntent(), intentEpoch = latestAccount.wallet.epoch) }
                } else execute()
            }
            TradeAction.Confirm -> execute()
            TradeAction.BackToEdit -> updateForm { it.copy(step = TradeStep.Edit) }
        }
    }

    private fun execute() {
        val current = form.value
        if (current.step == TradeStep.Processing) return // duplicate tap guard
        val amount = Decimals.parseOrNull(current.input) ?: return
        val intent = current.intentId ?: newIntent()
        val epoch = current.intentEpoch ?: latestAccount.wallet.epoch
        updateForm { it.copy(step = TradeStep.Processing, intentId = intent) }
        viewModelScope.launch {
            // Success is only shown after the repository reports a committed transaction.
            val result = executeTrade(MarketOrder(intent, current.side, amount, current.unit, accountEpoch = epoch))
            updateForm {
                when (result) {
                    is TradeResult.Filled -> it.copy(step = TradeStep.Success(result.trade.toReceipt()), intentId = null)
                    is TradeResult.Rejected -> it.copy(
                        step = TradeStep.Failure("Order rejected", result.reason.userMessage()),
                        intentId = null,
                    )
                }
            }
        }
    }

    private fun applyPercent(index: Int) {
        val f = form.value
        val fraction = PERCENTAGES[index].second
        val price = latestStatus?.quote?.price
        val amount = TradeCalculator.amountForFraction(f.side, Decimals.of(fraction), f.unit, price, latestAccount.wallet) ?: return
        updateForm { it.copy(input = amount.toCanonicalString().let { s -> if (s == "0") "" else s }, selectedPercent = index, intentId = null) }
    }

    private fun toggleUnit(f: Form): Form {
        val next = if (f.unit == AmountUnit.USD) AmountUnit.BTC else AmountUnit.USD
        val estimate = latestEstimate
        val converted = if (estimate != null && f.input.isNotEmpty() && estimate.btcQuantity.signum() > 0) {
            when (next) {
                AmountUnit.BTC -> estimate.btcQuantity.toCanonicalString()
                AmountUnit.USD -> Decimals.floorUsd(estimate.notionalUsd).toCanonicalString()
            }
        } else ""
        return f.copy(unit = next, input = converted, selectedPercent = null, intentId = null)
    }

    private fun buildState(f: Form, status: MarketStatus, account: com.workwithafridi.momoney.domain.model.AccountState, confirm: Boolean): TradeUiState {
        val wallet = account.wallet
        val quote = status.quote
        val amount = Decimals.parseOrNull(f.input)
        val estimate = quote?.let { TradeCalculator.estimate(f.side, amount, f.unit, it.price, wallet) }
        latestEstimate = estimate
        val validation = estimate?.validation
        val conversion = when {
            estimate == null -> null
            estimate.btcQuantity.signum() == 0 -> null
            f.unit == AmountUnit.USD -> "≈ " + MoneyFormat.btc(estimate.btcQuantity)
            else -> "≈ " + MoneyFormat.usd(estimate.notionalUsd)
        }
        val blocked = when {
            quote == null -> "No market price available. Trading is paused."
            !status.canTrade -> "Price is not live. Trading resumes when the feed updates."
            else -> null
        }
        val sideWord = if (f.side == TradeSide.BUY) "Buy" else "Sell"
        return TradeUiState(
            isOpen = f.isOpen,
            side = f.side,
            unit = f.unit,
            input = f.input,
            displayAmount = displayAmount(f.input, f.unit),
            step = f.step,
            price = quote?.let { MoneyFormat.usd(it.price) },
            connection = status.toConnectionUi(),
            available = when (f.side) {
                TradeSide.BUY -> "Available " + MoneyFormat.usd(wallet.usd)
                TradeSide.SELL -> "Available " + MoneyFormat.btc(wallet.btc)
            },
            conversion = conversion,
            validationMessage = (validation as? OrderValidation.Invalid)?.reason?.userMessage(),
            selectedPercent = f.selectedPercent,
            canSubmit = validation == OrderValidation.Valid && blocked == null,
            marketBlockedMessage = blocked,
            confirmTrades = confirm,
            reviewRows = if (estimate == null) emptyList() else listOf(
                "Order" to "Market $sideWord · BTC/USD",
                "Estimated price" to MoneyFormat.usd(estimate.referencePrice),
                "Quantity" to MoneyFormat.btc(estimate.btcQuantity),
                (if (f.side == TradeSide.BUY) "Estimated cost" else "Estimated proceeds") to MoneyFormat.usd(estimate.notionalUsd),
                "Fees" to "$0.00 (simulated)",
                "USD after" to MoneyFormat.usd(estimate.usdAfter),
                "BTC after" to MoneyFormat.btc(estimate.btcAfter),
            ),
        )
    }

    private fun Trade.toReceipt(): ReceiptUi {
        val isBuy = side == TradeSide.BUY
        return ReceiptUi(
            tradeId = id,
            headline = (if (isBuy) "Bought " else "Sold ") + MoneyFormat.btc(btcQuantity),
            total = MoneyFormat.usd(notionalUsd),
            isBuy = isBuy,
            rows = listOf(
                "Execution price" to MoneyFormat.usd(price),
                "Quantity" to MoneyFormat.btc(btcQuantity),
                (if (isBuy) "Total cost" else "Total proceeds") to MoneyFormat.usd(notionalUsd),
                "Executed" to DateFormats.receipt(executedAtMillis),
                "Order ID" to id,
            ),
        )
    }

    private fun updateForm(transform: (Form) -> Form) {
        form.update(transform)
        persist(form.value)
    }

    private fun persist(f: Form) {
        savedState[KEY_OPEN] = f.isOpen
        savedState[KEY_SIDE] = f.side.name
        savedState[KEY_UNIT] = f.unit.name
        savedState[KEY_INPUT] = f.input
    }

    private fun restoreForm(): Form {
        val open = savedState.get<Boolean>(KEY_OPEN) ?: false
        if (!open) return Form()
        return Form(
            isOpen = true,
            side = savedState.get<String>(KEY_SIDE)?.let(TradeSide::valueOf) ?: TradeSide.BUY,
            unit = savedState.get<String>(KEY_UNIT)?.let(AmountUnit::valueOf) ?: AmountUnit.USD,
            input = savedState.get<String>(KEY_INPUT).orEmpty(),
        )
    }

    companion object {
        val PERCENTAGES = listOf("25%" to "0.25", "50%" to "0.5", "75%" to "0.75", "Max" to "1")
        private const val KEY_OPEN = "trade.open"
        private const val KEY_SIDE = "trade.side"
        private const val KEY_UNIT = "trade.unit"
        private const val KEY_INPUT = "trade.input"
        private const val MAX_INTEGER_DIGITS = 9

        private fun newIntent() = UUID.randomUUID().toString()

        fun defaultUnit(side: TradeSide) = if (side == TradeSide.BUY) AmountUnit.USD else AmountUnit.BTC

        /** Keypad editing with unit-aware decimal limits. Pure, so it's unit-tested directly. */
        fun applyKey(current: String, key: KeypadKey, unit: AmountUnit): String {
            val maxDecimals = TradeCalculator.maxInputDecimals(unit)
            return when (key) {
                KeypadKey.Backspace -> current.dropLast(1)
                KeypadKey.Decimal -> when {
                    current.contains('.') -> current
                    current.isEmpty() -> "0."
                    else -> "$current."
                }
                is KeypadKey.Digit -> {
                    val dot = current.indexOf('.')
                    when {
                        dot >= 0 && current.length - dot - 1 >= maxDecimals -> current
                        dot < 0 && current.length >= MAX_INTEGER_DIGITS -> current
                        current == "0" -> if (key.value == '0') current else key.value.toString()
                        else -> current + key.value
                    }
                }
            }
        }

        fun displayAmount(input: String, unit: AmountUnit): String {
            val text = input.ifEmpty { "0" }
            val dot = text.indexOf('.')
            val integer = if (dot < 0) text else text.substring(0, dot)
            val fraction = if (dot < 0) "" else text.substring(dot)
            val grouped = integer.ifEmpty { "0" }.reversed().chunked(3).joinToString(",").reversed() + fraction
            return if (unit == AmountUnit.USD) "$$grouped" else "$grouped BTC"
        }
    }
}
