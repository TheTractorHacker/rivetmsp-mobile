package com.foleyit.itflow.ui.screens.tickets

import org.junit.Assert.assertEquals
import org.junit.Test

class ReplyMetaTest {
    @Test fun `name, date, time worked and place are joined`() {
        assertEquals("Alex · 12/20/2026 9:15 AM · 00:25:00 · On-site", replyMeta("Alex", "12/20/2026 9:15 AM", "00:25:00", true))
    }

    @Test fun `missing parts and zero time are left out`() {
        assertEquals("Remote", replyMeta(null, "", "00:00:00", false))
        assertEquals("Alex", replyMeta("Alex", "", null, null))
    }
}
