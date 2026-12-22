package com.foleyit.itflow.data.local

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WorkClockStorageTest {
    private val running = WorkSession(3, 103, "Wi-Fi drops", "Fox River", 5_000L, 1_797_900_000_000L)

    @Test
    fun savedTimersComeBack() {
        val state = WorkClockState(listOf(running, WorkSession(4, 109, "Slow", null, 60_000L)), logRequestFor = 4)
        assertEquals(state, WorkClockState.decode(state.encode()))
    }

    /** The exact shape 1.34.0 wrote: the shrinker had renamed the fields. */
    @Test
    fun readsWhatRelease134Stored() {
        val old = """{"a":[{"a":3,"b":103,"c":"Wi-Fi drops","d":"Fox River","e":5000,"f":1797900000000}]}"""
        assertEquals(listOf(running), WorkClockState.decode(old).sessions)
    }

    @Test
    fun damagedDataIsDroppedNotThrown() {
        val dropped = mutableListOf<String>()
        listOf("not json", "[1,2]", "{", "\"text\"", """{"sessions":5}""", """{"a":"x"}""").forEach {
            assertEquals(emptyList<WorkSession>(), WorkClockState.decode(it) { m -> dropped += m }.sessions)
        }
        val mixed = """{"sessions":[null,7,{"number":1},{"ticketId":"x"},{"ticketId":3,"subject":[],"runningSince":1797900000000}]}"""
        val kept = WorkClockState.decode(mixed) { dropped += it }.sessions.single()
        // The start time survives a damaged subject.
        assertEquals(1_797_900_000_000L, kept.runningSince)
        assertEquals("", kept.subject)
        assertNull(kept.client)
        assert(dropped.isNotEmpty())
    }
}
