package com.workwithafridi.momoney

import com.ionspin.kotlin.bignum.decimal.BigDecimal
import com.workwithafridi.momoney.core.decimal.Decimals
import kotlin.test.assertTrue

fun dec(value: String): BigDecimal = Decimals.of(value)

fun assertDecimalEquals(expected: String, actual: BigDecimal?, message: String? = null) {
    assertTrue(actual != null && actual.compareTo(dec(expected)) == 0, "${message ?: ""} expected <$expected> but was <${actual?.toStringExpanded()}>")
}

class MutableTime(var now: Long) : com.workwithafridi.momoney.core.time.TimeProvider {
    override fun nowMillis(): Long = now
}
