package com.foleyit.itflow.ui.screens.tickets

import org.junit.Assert.assertEquals
import org.junit.Test

class ReplyKindTest {
    @Test
    fun serverTypes() {
        assertEquals(ReplyKind.INTERNAL_NOTE, ReplyKind.of("Internal"))
        assertEquals(ReplyKind.INTERNAL_NOTE, ReplyKind.of("note"))
        assertEquals(ReplyKind.TO_CLIENT, ReplyKind.of("Public"))
        assertEquals(ReplyKind.FROM_CLIENT, ReplyKind.of("Client"))
        assertEquals(ReplyKind.SYSTEM, ReplyKind.of("System"))
    }

    @Test
    fun unknownTypeIsNotShownAsSentToTheClient() {
        assertEquals(ReplyKind.INTERNAL_NOTE, ReplyKind.of("something-new"))
    }
}
