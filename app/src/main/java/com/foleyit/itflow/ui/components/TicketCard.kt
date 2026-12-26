package com.foleyit.itflow.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/** The colour of a ticket's number square. */
fun toneForPriority(priority: String?): Tone = when (priority?.lowercase()) {
    "critical", "high" -> Tone.Red
    "medium" -> Tone.Amber
    "low" -> Tone.Blue
    else -> Tone.Gray
}

/** A ticket in a list: number square, subject, a detail line, the due date and an optional button. */
@Composable
fun RivetTicketCard(
    number: String,
    subject: String,
    detail: String,
    due: String?,
    overdue: Boolean,
    priority: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    RivetCard(modifier, onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                if (priority.isNullOrBlank()) Modifier
                else Modifier.semantics { contentDescription = "Priority $priority" }
            ) {
                RivetBadge(toneForPriority(priority)) { Text(number, maxLines = 1) }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(subject, style = MaterialTheme.typography.titleSmall, maxLines = 3, overflow = TextOverflow.Ellipsis)
                if (detail.isNotBlank()) {
                    Text(detail, style = MaterialTheme.typography.bodySmall, color = muted)
                }
                if (due != null) {
                    Text(
                        due,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = if (overdue) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (overdue) MaterialTheme.colorScheme.error else muted,
                    )
                }
            }
            if (trailing != null) {
                Spacer(Modifier.width(8.dp))
                trailing()
            }
        }
    }
}
