package com.workwithafridi.momoney

import com.workwithafridi.momoney.demo.PortfolioDemoFacade
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The SwiftUI demo only renders these strings; they must match the shared calculators. */
class PortfolioDemoFacadeTest {
    private val facade = PortfolioDemoFacade()

    @Test
    fun sampleScenarioMatchesTheFixtures() {
        val s = facade.summary(PortfolioDemoFacade.SAMPLE)
        assertEquals("$10,280.33", s.totalValue)
        assertEquals("$5,330.70", s.btcValue)
        assertEquals("0.05655915 BTC", s.btcBalance)
        assertFalse(s.isPnlNegative)
        assertFalse(s.isPnlFlat)
    }

    @Test
    fun newAccountHasAFlatNotPositivePnl() {
        val s = facade.summary(PortfolioDemoFacade.FRESH)
        assertEquals("$10,000.00", s.totalValue)
        assertEquals("$0.00", s.totalPnl)
        assertTrue(s.isPnlFlat)
        assertFalse(s.isPnlNegative)
    }
}
