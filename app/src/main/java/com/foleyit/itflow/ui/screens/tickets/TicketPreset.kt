package com.foleyit.itflow.ui.screens.tickets

/** The filtered ticket lists the dashboard's numbers open. [params] match a saved view's. */
enum class TicketPreset(val title: String, val params: Map<String, String>) {
    MY_OVERDUE("My overdue", mapOf("mine" to "1", "overdue" to "1")),
    MY_TODAY("Mine due today", mapOf("mine" to "1", "due_today" to "1")),
    UNASSIGNED("Unassigned", mapOf("assigned" to "unassigned")),
    ALL_OPEN("All open tickets", emptyMap()),
    ALL_OVERDUE("All overdue", mapOf("overdue" to "1")),
    ALL_TODAY("All due today", mapOf("due_today" to "1")),
    ALL_ONSITE("Open on-site", mapOf("onsite" to "1"));
}
