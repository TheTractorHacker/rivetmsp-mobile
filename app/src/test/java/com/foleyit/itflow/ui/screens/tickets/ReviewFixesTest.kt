package com.foleyit.itflow.ui.screens.tickets

import com.foleyit.itflow.ui.components.Tone
import com.foleyit.itflow.ui.components.financialTone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReviewFixesTest {
    @Test fun `a saved draft keeps who can see it, whichever button reopens it`() {
        assertFalse(replyVisibility("internal only", current = false, asked = true))
        assertTrue(replyVisibility("dear client", current = true, asked = false))
    }

    @Test fun `with no draft the button decides`() {
        assertTrue(replyVisibility("  ", current = false, asked = true))
        assertFalse(replyVisibility("", current = true, asked = false))
    }

    @Test fun `overdue and paid do not look alike`() {
        assertEquals(Tone.Red, financialTone("Overdue"))
        assertEquals(Tone.Green, financialTone("Paid"))
        assertEquals(Tone.Amber, financialTone("Partial"))
        assertNull(financialTone("Sent"))
    }
}
