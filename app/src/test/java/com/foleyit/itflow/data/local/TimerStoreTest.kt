package com.foleyit.itflow.data.local

import org.junit.Assert.assertEquals
import org.junit.Test

class TimerStoreTest {
    private val saved = mutableMapOf<String, String>()
    private val store = TimerStore(saved::get, { key, value ->
        if (value == null) saved.remove(key) else saved[key] = value
    })
    private val alex = "1@https://one.example"
    private val timers = WorkClockState(listOf(WorkSession(3, 103, "Wi-Fi drops", "Fox River", 0L, 1_797_900_000_000L)))
    private val nothing = WorkClockState()

    @Test
    fun timersAreShownOnlyToTheirOwnerOnTheirServer() {
        store.save(alex, timers)

        assertEquals(nothing, store.load("2@https://one.example"))
        assertEquals(nothing, store.load("1@https://two.example"))
        store.save("2@https://one.example", nothing)

        assertEquals(timers, store.load(alex))
    }

    @Test
    fun anUpdateGivesExistingTimersToThePersonSignedIn() {
        saved["state"] = timers.encode()

        store.claimUnowned(alex)

        assertEquals(timers, store.load(alex))
        store.claimUnowned("2@https://one.example")
        assertEquals(nothing, store.load("2@https://one.example"))
    }

    @Test
    fun timersLeftByNobodyKnownAreKeptButNeverShown() {
        saved["state"] = timers.encode()

        store.claimUnowned(null)
        store.claimUnowned(alex)

        assertEquals(nothing, store.load(alex))
        assertEquals(timers.encode(), saved["state.unowned"])
    }
}
