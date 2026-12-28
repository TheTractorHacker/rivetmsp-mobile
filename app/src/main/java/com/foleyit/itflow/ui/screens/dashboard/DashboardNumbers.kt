package com.foleyit.itflow.ui.screens.dashboard

import com.foleyit.itflow.data.api.TicketSummary
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException

/** One of the numbers about what is waiting on this technician. */
internal sealed interface Count {
    data class Known(val value: Int) : Count
    /** Not for this person or this server: the row is left out and nothing is missing. */
    object Hidden : Count
    /** Should have loaded and did not. */
    object Failed : Count
}

/** A 403 is a role without the right; a 404 is an older server or a module that is off. */
internal fun countFailure(error: Throwable): Count =
    if (error is HttpException && (error.code() == 403 || error.code() == 404)) Count.Hidden else Count.Failed

internal data class Attention(
    val myOverdue: Count,
    val myToday: Count,
    val unassigned: Count,
    val alerts: Count,
) {
    private val visible get() = listOf(myOverdue, myToday, unassigned, alerts).filter { it != Count.Hidden }

    /** Only when every number this person can see loaded and is zero; a failed load never is. */
    val allClear: Boolean get() = visible.isNotEmpty() && visible.all { it == Count.Known(0) }
    val incomplete: Boolean get() = visible.any { it == Count.Failed }
}

/**
 * A server too old to know the "unassigned" filter ignores it and returns every ticket. Its rows
 * then carry an assignee, and the count must not be shown.
 */
internal fun unassignedCount(total: Int, rows: List<TicketSummary>): Count =
    if (rows.any { !it.assignedTo.isNullOrBlank() }) Count.Hidden else Count.Known(total)

/** A response body, and when it was fetched if it is a saved copy rather than a fresh one. */
internal data class Fetched<T>(val body: T, val savedAt: Long?)

/** The fresh response, or the saved copy when the server cannot be reached. */
internal suspend fun <T> freshOrSaved(
    fresh: suspend () -> Response<T>,
    saved: suspend () -> Response<T>,
): Fetched<T> {
    val response = try {
        fresh()
    } catch (e: IOException) {
        val copy = runCatching { saved() }.getOrNull()
        if (copy?.isSuccessful != true) throw e
        copy
    }
    val body = response.body()
    if (!response.isSuccessful || body == null) throw HttpException(response)
    val raw = response.raw()
    return Fetched(body, if (raw.networkResponse == null) raw.receivedResponseAtMillis else null)
}

/** The line under the greeting. Empty when nothing is known to be worth saying. */
internal fun homeSubtitle(myOverdue: Count, unread: Int): String {
    val parts = listOfNotNull(
        (myOverdue as? Count.Known)?.value?.takeIf { it > 0 }
            ?.let { "$it of your tickets ${if (it == 1) "is" else "are"} overdue" },
        unread.takeIf { it > 0 }?.let { "$it unread notification${if (it != 1) "s" else ""}" },
    )
    return when {
        parts.isNotEmpty() -> parts.joinToString(" · ")
        myOverdue == Count.Failed -> ""
        else -> "All caught up"
    }
}

/** "Good morning, Alex". Night hours read as evening. */
fun greetingFor(hour: Int, name: String): String {
    val part = when (hour) {
        in 5..11 -> "Good morning"
        in 12..16 -> "Good afternoon"
        else -> "Good evening"
    }
    val first = name.trim().substringBefore(' ')
    return if (first.isEmpty()) part else "$part, $first"
}

/** "9:30" over "AM" from a server date-time, or null when it has no time part. */
fun timeOfDay(dateTime: String): String? {
    val match = Regex("""\d{4}-\d{2}-\d{2} (\d{2}):(\d{2}).*""").matchEntire(dateTime) ?: return null
    val (hour, minute) = match.destructured
    return "${(hour.toInt() + 11) % 12 + 1}:$minute\n${if (hour.toInt() < 12) "AM" else "PM"}"
}
