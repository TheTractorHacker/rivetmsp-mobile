package com.foleyit.itflow.ui.screens.dashboard

import com.foleyit.itflow.data.api.TicketSummary
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException

/** What is waiting on this technician. A null count could not be loaded. */
internal data class Attention(
    val myOverdue: Int? = null,
    val myToday: Int? = null,
    val unassigned: Int? = null,
    val alerts: Int? = null,
) {
    private val all get() = listOf(myOverdue, myToday, unassigned, alerts)

    /** Only when every count loaded and is zero; a failed load never reads as "all clear". */
    val allClear: Boolean get() = all.all { it == 0 }
    val incomplete: Boolean get() = all.any { it == null }
}

/**
 * A server too old to know the "unassigned" filter ignores it and returns every ticket. Its rows
 * then carry an assignee, and the count must not be shown.
 */
internal fun unassignedCount(total: Int, rows: List<TicketSummary>): Int? =
    if (rows.any { !it.assignedTo.isNullOrBlank() }) null else total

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
