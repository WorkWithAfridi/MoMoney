package com.workwithafridi.momoney

import com.workwithafridi.momoney.core.decimal.Decimals
import com.workwithafridi.momoney.core.decimal.toCanonicalString
import com.workwithafridi.momoney.core.format.MoneyFormat
import com.workwithafridi.momoney.domain.model.AmountUnit
import com.workwithafridi.momoney.domain.model.TradeSide
import com.workwithafridi.momoney.domain.model.Wallet
import com.workwithafridi.momoney.domain.trading.OrderValidation
import com.workwithafridi.momoney.domain.trading.RejectionReason
import com.workwithafridi.momoney.domain.trading.TradeCalculator
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class TradeCalculatorTest {
    private val wallet = Wallet.initial()
    private val price = dec("94250.00")

    @Test
    fun buyInUsdRoundsQuantityDownToEightDecimals() {
        val estimate = TradeCalculator.estimate(TradeSide.BUY, dec("1000"), AmountUnit.USD, price, wallet)
        // 1000 / 94250 = 0.010610079575...
        assertDecimalEquals("0.01061007", estimate.btcQuantity)
        assertDecimalEquals("999.9990975", estimate.notionalUsd)
        assertDecimalEquals("9000.0009025", estimate.usdAfter)
        assertEquals(OrderValidation.Valid, estimate.validation)
    }

    @Test
    fun buyMoreThanBalanceIsInsufficient() {
        val estimate = TradeCalculator.estimate(TradeSide.BUY, dec("10000.01"), AmountUnit.USD, price, wallet)
        assertEquals(OrderValidation.Invalid(RejectionReason.INSUFFICIENT_USD), estimate.validation)
    }

    @Test
    fun sellWithoutBtcIsInsufficient() {
        val estimate = TradeCalculator.estimate(TradeSide.SELL, dec("0.001"), AmountUnit.BTC, price, wallet)
        assertEquals(OrderValidation.Invalid(RejectionReason.INSUFFICIENT_BTC), estimate.validation)
    }

    @Test
    fun sellProceedsAreExact() {
        val holder = wallet.copy(btc = dec("0.5"))
        val estimate = TradeCalculator.estimate(TradeSide.SELL, dec("0.12345678"), AmountUnit.BTC, price, holder)
        assertDecimalEquals("11635.801515", estimate.notionalUsd)
        assertDecimalEquals("0.37654322", estimate.btcAfter)
        assertEquals(OrderValidation.Valid, estimate.validation)
    }

    @Test
    fun emptyZeroAndTinyAmountsAreRejected() {
        assertEquals(OrderValidation.Empty, TradeCalculator.estimate(TradeSide.BUY, null, AmountUnit.USD, price, wallet).validation)
        assertEquals(OrderValidation.Empty, TradeCalculator.estimate(TradeSide.BUY, dec("0"), AmountUnit.USD, price, wallet).validation)
        assertEquals(
            OrderValidation.Invalid(RejectionReason.BELOW_MINIMUM),
            TradeCalculator.estimate(TradeSide.BUY, dec("0.50"), AmountUnit.USD, price, wallet).validation,
        )
    }

    @Test
    fun tooManyDecimalsIsRejected() {
        val estimate = TradeCalculator.estimate(TradeSide.BUY, dec("10.001"), AmountUnit.USD, price, wallet)
        assertIs<OrderValidation.Invalid>(estimate.validation)
        assertEquals(RejectionReason.TOO_MANY_DECIMALS, estimate.validation.reason)
    }

    @Test
    fun percentageShortcutsNeverExceedBalance() {
        val odd = wallet.copy(usd = dec("1234.5678"), btc = dec("0.123456789"))
        assertDecimalEquals("1234.56", TradeCalculator.amountForFraction(TradeSide.BUY, dec("1"), AmountUnit.USD, price, odd))
        assertDecimalEquals("617.28", TradeCalculator.amountForFraction(TradeSide.BUY, dec("0.5"), AmountUnit.USD, price, odd))
        assertDecimalEquals("0.03086419", TradeCalculator.amountForFraction(TradeSide.SELL, dec("0.25"), AmountUnit.BTC, price, odd))
    }

    @Test
    fun canonicalStringTrimsArithmeticScale() {
        val half = Decimals.floorBtc(dec("0.02652801") * dec("0.5"))
        assertEquals("0.013264", half.toCanonicalString())
        assertEquals(6, Decimals.fractionDigits(half))
        assertEquals("10000", (dec("2500") * dec("4")).toCanonicalString())
    }

    @Test
    fun parsingRejectsMalformedInput() {
        assertEquals(null, Decimals.parseOrNull("abc"))
        assertEquals(null, Decimals.parseOrNull("1.2.3"))
        assertEquals(null, Decimals.parseOrNull("-5"))
        assertDecimalEquals("0.5", Decimals.parseOrNull(".5"))
        assertDecimalEquals("12", Decimals.parseOrNull("12."))
    }

    @Test
    fun formattingIsStable() {
        assertEquals("$10,000.00", MoneyFormat.usd(dec("10000")))
        assertEquals("+$1,234.57", MoneyFormat.usd(dec("1234.567"), signed = true))
        assertEquals("−$0.50", MoneyFormat.usd(dec("-0.5")))
        assertEquals("0.01061007 BTC", MoneyFormat.btc(dec("0.010610079")))
        assertEquals("+1.25%", MoneyFormat.percent(dec("1.2468")))
        // A tiny move that rounds to zero keeps its direction, matching the trend colour of the
        // dollar amount beside it ("−$0.31 −0.00%"), while an exact zero stays unsigned.
        assertEquals("−0.00%", MoneyFormat.percent(dec("-0.0031")))
        assertEquals("+0.00%", MoneyFormat.percent(dec("0.004")))
        assertEquals("0.00%", MoneyFormat.percent(dec("0")))
        assertEquals("0.0%", MoneyFormat.percent(dec("0.004"), signed = false, decimals = 1))
        assertEquals("94,250.00", MoneyFormat.price(dec("94250")))
    }
}
