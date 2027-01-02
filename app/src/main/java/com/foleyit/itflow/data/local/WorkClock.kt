package com.foleyit.itflow.data.local

import android.content.Context
import android.util.Log
import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** One ticket the technician is clocking time against. [runningSince] is null while paused. */
data class WorkSession(
    val ticketId: Int,
    val number: Int,
    val subject: String,
    val client: String?,
    val accumulatedMs: Long = 0L,
    val runningSince: Long? = null,
) {
    val running: Boolean get() = runningSince != null

    fun elapsedMs(now: Long): Long =
        accumulatedMs + (runningSince?.let { (now - it).coerceAtLeast(0L) } ?: 0L)
}

/**
 * All of the technician's open work sessions. At most one runs at a time (starting another pauses
 * it, like switching tickets on a job), the rest stay paused with their time kept.
 * Immutable; every operation returns the next state so the rules are unit-testable without Android.
 */
data class WorkClockState(
    val sessions: List<WorkSession> = emptyList(),
    /** Ticket whose reply sheet should open the next time its detail screen is shown. */
    val logRequestFor: Int? = null,
) {
    /** The session to show in the bar: the running one, else the most recently touched paused one. */
    val active: WorkSession? get() = sessions.firstOrNull { it.running } ?: sessions.lastOrNull()

    fun sessionFor(ticketId: Int): WorkSession? = sessions.firstOrNull { it.ticketId == ticketId }

    /** Start (or resume) [ticketId]; any other running session is paused first. */
    fun start(ticketId: Int, number: Int, subject: String, client: String?, now: Long): WorkClockState {
        val paused = pauseAll(now).sessions
        val existing = paused.firstOrNull { it.ticketId == ticketId }
        val started = (existing ?: WorkSession(ticketId, number, subject, client)).copy(runningSince = now)
        return copy(sessions = paused.filterNot { it.ticketId == ticketId } + started)
    }

    fun pause(ticketId: Int, now: Long): WorkClockState = copy(
        sessions = sessions.map { if (it.ticketId == ticketId) it.paused(now) else it },
    )

    fun pauseAll(now: Long): WorkClockState = copy(sessions = sessions.map { it.paused(now) })

    /** Drop a session, e.g. once its time has been logged on the ticket or the user discards it. */
    fun stop(ticketId: Int): WorkClockState = copy(
        sessions = sessions.filterNot { it.ticketId == ticketId },
        logRequestFor = logRequestFor.takeUnless { it == ticketId },
    )

    fun requestLog(ticketId: Int, now: Long): WorkClockState = pause(ticketId, now).copy(logRequestFor = ticketId)

    private fun WorkSession.paused(now: Long): WorkSession =
        if (runningSince == null) this else copy(accumulatedMs = elapsedMs(now), runningSince = null)

    /**
     * Written and read field by field, never by reflection: the release build renames fields, and
     * that once left a saved timer unreadable and crashed the app at every start.
     */
    fun encode(): String = JsonObject().apply {
        add("sessions", JsonArray().also { array ->
            sessions.forEach { s ->
                array.add(JsonObject().apply {
                    addProperty("ticketId", s.ticketId)
                    addProperty("number", s.number)
                    addProperty("subject", s.subject)
                    addProperty("client", s.client)
                    addProperty("accumulatedMs", s.accumulatedMs)
                    addProperty("runningSince", s.runningSince)
                })
            }
        })
        addProperty("logRequestFor", logRequestFor)
    }.toString()

    companion object {
        /**
         * Never throws: whatever cannot be read is dropped and reported to [onDropped]. Also reads
         * what releases up to 1.34.0 stored, under the one-letter names the shrinker gave the fields.
         */
        fun decode(json: String?, onDropped: (String) -> Unit = {}): WorkClockState {
            if (json.isNullOrBlank()) return WorkClockState()
            val root = runCatching { JsonParser.parseString(json).asJsonObject }.getOrNull()
                ?: return WorkClockState().also { onDropped("saved work timers are not readable") }
            val stored = root.read("sessions", "a") { asJsonArray }
            val sessions = stored?.mapNotNull { element ->
                val session = runCatching { element.asJsonObject }.getOrNull()?.let(::session)
                if (session == null) onDropped("a saved work timer is not readable")
                session
            }.orEmpty()
            return WorkClockState(
                sessions = sessions.distinctBy { it.ticketId },
                logRequestFor = root.read("logRequestFor", "b") { asInt },
            )
        }

        /** Only the ticket is required; a damaged field must not lose the start time. */
        private fun session(o: JsonObject): WorkSession? {
            val ticketId = o.read("ticketId", "a") { asInt }?.takeIf { it > 0 } ?: return null
            return WorkSession(
                ticketId = ticketId,
                number = o.read("number", "b") { asInt } ?: 0,
                subject = o.read("subject", "c") { asString }.orEmpty(),
                client = o.read("client", "d") { asString },
                accumulatedMs = (o.read("accumulatedMs", "e") { asLong } ?: 0L).coerceAtLeast(0L),
                runningSince = o.read("runningSince", "f") { asLong },
            )
        }

        private fun <T> JsonObject.read(name: String, oldName: String, value: JsonElement.() -> T): T? {
            val element = get(name) ?: get(oldName) ?: return null
            return if (element.isJsonNull) null else runCatching { element.value() }.getOrNull()
        }
    }
}

/** HH:MM:SS for display, no wrap at 24h. */
fun formatClock(ms: Long): String {
    val total = (ms / 1000).coerceAtLeast(0)
    return "%d:%02d:%02d".format(total / 3600, (total % 3600) / 60, total % 60)
}

/**
 * Value for the reply sheet's "time worked" field (HH:MM:SS, seconds always 00, which is what the
 * server's time_worked column takes). Rounds to the nearest minute; under 30 s there is nothing to log.
 */
fun timeWorkedField(ms: Long): String {
    val minutes = (ms + 30_000L) / 60_000L
    if (minutes <= 0) return ""
    return "%02d:%02d:00".format(minutes / 60, minutes % 60)
}

/**
 * Where open timers are kept: one saved value for each person on each server, so that nobody else is
 * shown the ticket subjects and client names in them, and signing out does not lose running time.
 */
class TimerStore(
    private val read: (String) -> String?,
    private val write: (String, String?) -> Unit,
    private val onDropped: (String) -> Unit = {},
) {
    fun load(owner: String): WorkClockState = WorkClockState.decode(read(keyOf(owner)), onDropped)

    fun save(owner: String, state: WorkClockState) = write(keyOf(owner), state.encode())

    /**
     * Releases up to 1.35.0 kept one value with no owner. It goes to whoever is signed in when the
     * updated app first starts. With nobody signed in there is no telling whose it is, so it is set
     * aside unread and never shown.
     */
    fun claimUnowned(signedIn: String?) {
        val old = read(UNOWNED) ?: return
        val target = signedIn?.let(::keyOf) ?: SET_ASIDE
        if (read(target) == null) write(target, old)
        write(UNOWNED, null)
    }

    private fun keyOf(owner: String) = "$UNOWNED@$owner"

    private companion object {
        const val UNOWNED = "state"
        const val SET_ASIDE = "state.unowned"
    }
}

/**
 * Process-wide holder, persisted so a running session survives leaving the ticket, the app being
 * swiped away and the phone rebooting (the start time is wall-clock, so time keeps counting).
 * It only ever holds the timers of whoever is signed in; see [show].
 */
object WorkClock {
    private const val PREFS = "work_clock"

    private val _state = MutableStateFlow(WorkClockState())
    val state: StateFlow<WorkClockState> = _state.asStateFlow()

    private var store: TimerStore? = null
    private var owner: String? = null

    /** Once, at app start. [signedIn] is "userId@serverUrl", or null when nobody is signed in. */
    @Synchronized
    fun attach(context: Context, signedIn: String?) {
        if (store != null) return
        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        store = TimerStore(
            // getString throws if something else was stored under the key; that must not stop the app.
            read = { runCatching { prefs.getString(it, null) }.getOrNull() },
            write = { key, value -> prefs.edit().putString(key, value).apply() },
            onDropped = { Log.w("WorkClock", "Dropped: $it") },
        ).also { it.claimUnowned(signedIn) }
        show(signedIn)
    }

    /** Call on every sign-in and sign-out. Other people's timers stay saved, unseen. */
    @Synchronized
    fun show(owner: String?) {
        this.owner = owner
        _state.value = owner?.let { store?.load(it) } ?: WorkClockState()
    }

    fun start(ticketId: Int, number: Int, subject: String, client: String?) =
        mutate { it.start(ticketId, number, subject, client, System.currentTimeMillis()) }

    fun pause(ticketId: Int) = mutate { it.pause(ticketId, System.currentTimeMillis()) }
    fun stop(ticketId: Int) = mutate { it.stop(ticketId) }
    fun requestLog(ticketId: Int) = mutate { it.requestLog(ticketId, System.currentTimeMillis()) }

    /** True once if a log was requested for [ticketId]; the request is cleared by the read. */
    fun consumeLogRequest(ticketId: Int): Boolean {
        if (_state.value.logRequestFor != ticketId) return false
        mutate { it.copy(logRequestFor = null) }
        return true
    }

    @Synchronized
    private fun mutate(change: (WorkClockState) -> WorkClockState) {
        val current = owner ?: return
        val next = change(_state.value)
        _state.value = next
        store?.save(current, next)
    }
}
