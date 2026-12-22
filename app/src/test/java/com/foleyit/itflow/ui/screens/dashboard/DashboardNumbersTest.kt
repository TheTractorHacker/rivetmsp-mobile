package com.foleyit.itflow.ui.screens.dashboard

import com.foleyit.itflow.data.api.TicketSummary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DashboardNumbersTest {
    private fun ticket(assignedTo: String?) =
        TicketSummary(1, 1, "s", null, null, null, null, assignedTo, null, null, null)

    @Test
    fun allClearNeedsEveryCountToBeLoadedAndZero() {
        assertTrue(Attention(0, 0, 0, 0).allClear)
        assertFalse(Attention(0, 0, 0, null).allClear)
        assertTrue(Attention(0, 0, 0, null).incomplete)
        assertFalse(Attention(1, 0, 0, 0).allClear)
    }

    @Test
    fun unassignedCountIsDroppedWhenTheServerIgnoredTheFilter() {
        assertEquals(3, unassignedCount(3, listOf(ticket(null), ticket(""))))
        assertEquals(0, unassignedCount(0, emptyList()))
        assertNull(unassignedCount(40, listOf(ticket(null), ticket("Alex Morgan"))))
    }
}
