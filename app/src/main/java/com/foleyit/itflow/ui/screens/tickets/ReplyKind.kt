package com.foleyit.itflow.ui.screens.tickets

/** Who a ticket reply is for, from the server's `ticket_reply_type`. */
internal enum class ReplyKind(val label: String) {
    INTERNAL_NOTE("Internal note"),
    TO_CLIENT("Reply to client"),
    FROM_CLIENT("From client"),
    SYSTEM("System");

    companion object {
        fun of(type: String): ReplyKind = when (type.lowercase()) {
            "client" -> FROM_CLIENT
            "public", "reply" -> TO_CLIENT
            "system" -> SYSTEM
            // "note" is what older entries used. Anything unknown is treated as staff-only, so the
            // app never claims a client has seen something they may not have.
            else -> INTERNAL_NOTE
        }
    }
}
