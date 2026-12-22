package com.foleyit.itflow.ui.screens.tickets

/**
 * Whether a ticket is past due, by the website's rule (agent/tickets.php): a resolved ticket is
 * never overdue. Server dates are `yyyy-MM-dd HH:mm:ss`, so they compare as text. [now] is the
 * phone's clock, which can differ from the server's by hours across time zones; that is acceptable
 * for a label on a list.
 */
internal fun isOverdue(closed: Boolean, dueAt: String?, resolvedAt: String?, now: String): Boolean =
    !closed && resolvedAt.isNullOrBlank() && !dueAt.isNullOrBlank() && dueAt < now
