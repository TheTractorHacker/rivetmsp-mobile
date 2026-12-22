package com.foleyit.itflow.ui.screens.tickets

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TicketOverdueTest {
    private val now = "2026-12-21 12:00:00"
    private val past = "2026-12-20 09:00:00"

    private fun overdue(dueAt: String?, resolvedAt: String? = null, closed: Boolean = false) =
        isOverdue(closed, dueAt, resolvedAt, now)

    @Test
    fun pastAndOpenIsOverdue() {
        assertTrue(overdue(past))
        assertTrue(overdue(past, resolvedAt = ""))
    }

    @Test
    fun resolvedOrClosedIsNotOverdue() {
        assertFalse(overdue(past, resolvedAt = "2026-12-20 10:00:00"))
        assertFalse(overdue(past, closed = true))
    }

    @Test
    fun futureIsNotOverdue() = assertFalse(overdue("2026-12-22 09:00:00"))

    @Test
    fun missingDateIsNotOverdue() {
        assertFalse(overdue(null))
        assertFalse(overdue(""))
    }
}
