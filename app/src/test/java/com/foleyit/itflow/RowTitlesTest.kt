package com.foleyit.itflow

import com.foleyit.itflow.ui.util.joinPresent
import com.foleyit.itflow.ui.util.lineTitle
import com.foleyit.itflow.ui.util.quoteTitle
import org.junit.Assert.assertEquals
import org.junit.Test

class RowTitlesTest {
    @Test
    fun aQuoteWithoutASubjectShowsItsNumber() {
        assertEquals("New laptops", quoteTitle("New laptops", "7"))
        assertEquals("Quote #7", quoteTitle(null, "7"))
        assertEquals("Quote #7", quoteTitle("  ", "7"))
        assertEquals("Quote", quoteTitle(null, null))
    }

    @Test
    fun aLineItemIsNeverBlank() {
        assertEquals("Labour", lineTitle("Labour", "Two hours on site"))
        assertEquals("Two hours on site", lineTitle(null, "Two hours on site"))
        assertEquals("Item", lineTitle("", null))
    }

    @Test
    fun missingPartsLeaveNoStraySeparator() {
        assertEquals("#33", joinPresent("#33", null))
        assertEquals("#33", joinPresent("#33", ""))
        assertEquals("#33 · Acme", joinPresent("#33", "Acme"))
    }
}
