package com.workwithafridi.momoney.core.ui

import org.junit.Test
import kotlin.test.assertEquals

class FormattersTest {
    @Test
    fun countOfUsesTheSingularOnlyForOne() {
        assertEquals("0 trades", countOf(0, "trade"))
        assertEquals("1 trade", countOf(1, "trade"))
        assertEquals("2 buys", countOf(2, "buy"))
    }
}
