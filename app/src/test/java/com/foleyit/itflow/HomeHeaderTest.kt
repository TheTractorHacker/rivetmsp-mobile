package com.foleyit.itflow

import com.foleyit.itflow.ui.components.Tone
import com.foleyit.itflow.ui.components.toneForPriority
import com.foleyit.itflow.ui.screens.dashboard.greetingFor
import com.foleyit.itflow.ui.screens.dashboard.timeOfDay
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HomeHeaderTest {
    @Test
    fun greetingUsesFirstNameAndNeverSaysWorkingLate() {
        assertEquals("Good morning, Alex", greetingFor(8, "Alex Morgan"))
        assertEquals("Good afternoon, Alex", greetingFor(13, "Alex Morgan"))
        assertEquals("Good evening, Alex", greetingFor(23, "Alex Morgan"))
        assertEquals("Good evening, Alex", greetingFor(2, "Alex Morgan"))
    }

    @Test
    fun greetingWithoutNameHasNoComma() {
        assertEquals("Good morning", greetingFor(8, "  "))
    }

    @Test
    fun scheduleBadgeShowsClockTime() {
        assertEquals("9:30\nAM", timeOfDay("2026-12-25 09:30:00"))
        assertEquals("1:00\nPM", timeOfDay("2026-12-25 13:00:00"))
        assertNull(timeOfDay("tomorrow"))
    }

    @Test
    fun priorityTones() {
        assertEquals(Tone.Red, toneForPriority("Critical"))
        assertEquals(Tone.Red, toneForPriority("High"))
        assertEquals(Tone.Amber, toneForPriority("medium"))
        assertEquals(Tone.Blue, toneForPriority("Low"))
        assertEquals(Tone.Gray, toneForPriority(null))
    }
}
