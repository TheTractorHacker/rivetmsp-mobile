package com.foleyit.itflow.ui.screens.dashboard

import com.foleyit.itflow.data.api.TicketSummary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import okhttp3.ResponseBody.Companion.toResponseBody
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException

class DashboardNumbersTest {
    private fun ticket(assignedTo: String?) =
        TicketSummary(1, 1, "s", null, null, null, null, assignedTo, null, null, null)

    private val zero = Count.Known(0)
    private fun refused(code: Int) =
        countFailure(HttpException(Response.error<Unit>(code, "".toResponseBody(null))))

    @Test
    fun allClearNeedsEveryVisibleCountToBeLoadedAndZero() {
        assertTrue(Attention(zero, zero, zero, zero).allClear)
        assertFalse(Attention(zero, zero, zero, Count.Failed).allClear)
        assertTrue(Attention(zero, zero, zero, Count.Failed).incomplete)
        assertFalse(Attention(Count.Known(1), zero, zero, zero).allClear)
    }

    @Test
    fun aNumberThisPersonCannotSeeIsNotMissing() {
        val noAlerts = Attention(zero, zero, zero, refused(403))
        assertTrue(noAlerts.allClear)
        assertFalse(noAlerts.incomplete)
        assertEquals(Count.Hidden, refused(404))
        // Nothing visible at all is not "nothing waiting".
        assertFalse(Attention(Count.Hidden, Count.Hidden, Count.Hidden, Count.Hidden).allClear)
    }

    @Test
    fun otherFailuresStayFailures() {
        assertEquals(Count.Failed, refused(500))
        assertEquals(Count.Failed, countFailure(IOException("offline")))
    }

    @Test
    fun unassignedCountIsHiddenWhenTheServerIgnoredTheFilter() {
        assertEquals(Count.Known(3), unassignedCount(3, listOf(ticket(null), ticket(""))))
        assertEquals(Count.Known(0), unassignedCount(0, emptyList()))
        assertEquals(Count.Hidden, unassignedCount(40, listOf(ticket(null), ticket("Alex Morgan"))))
    }
}
