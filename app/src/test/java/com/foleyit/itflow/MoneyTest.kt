package com.foleyit.itflow

import com.foleyit.itflow.ui.components.money
import org.junit.Assert.assertEquals
import org.junit.Test

class MoneyTest {
    @Test
    fun `an amount has a currency sign, thousands separators and two decimals`() {
        assertEquals("$8,000.00", money(8000.0))
        assertEquals("$12,823.45", money(12823.45))
        assertEquals("$0.50", money(0.5))
    }
}
