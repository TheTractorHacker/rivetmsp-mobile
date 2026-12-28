package com.foleyit.itflow.ui.screens.dashboard

import org.junit.Assert.assertEquals
import org.junit.Test

class HomeSubtitleTest {
    @Test
    fun `overdue tickets come before unread notifications`() {
        assertEquals("2 of your tickets are overdue · 14 unread notifications", homeSubtitle(Count.Known(2), 14))
        assertEquals("1 of your tickets is overdue · 1 unread notification", homeSubtitle(Count.Known(1), 1))
    }

    @Test
    fun `only what there is to say is said`() {
        assertEquals("14 unread notifications", homeSubtitle(Count.Known(0), 14))
        assertEquals("2 of your tickets are overdue", homeSubtitle(Count.Known(2), 0))
        assertEquals("All caught up", homeSubtitle(Count.Known(0), 0))
    }

    @Test
    fun `it never claims all caught up when the overdue number did not load`() {
        assertEquals("", homeSubtitle(Count.Failed, 0))
        assertEquals("3 unread notifications", homeSubtitle(Count.Failed, 3))
        assertEquals("All caught up", homeSubtitle(Count.Hidden, 0))
    }
}
