package com.foleyit.itflow.ui.components

import java.util.Locale
import java.text.NumberFormat
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/** "$8,000.00". */
fun money(amount: Double): String = NumberFormat.getCurrencyInstance(Locale.US).format(amount)

/** An amount with its status tag under it, for the end of a list row. */
@Composable
fun AmountAndStatus(amount: String, status: String?, statusColor: Color) {
    Column(horizontalAlignment = Alignment.End) {
        Text(amount, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        if (!status.isNullOrBlank()) {
            Spacer(Modifier.height(4.dp))
            StatusTag(status, statusColor)
        }
    }
}

@Composable
fun StatusTag(status: String, statusColor: Color) {
    Surface(color = statusColor.copy(alpha = 0.12f), shape = RoundedCornerShape(8.dp)) {
        Text(status, Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            style = MaterialTheme.typography.labelSmall, color = statusColor)
    }
}

/** One line of a quote or invoice. */
@Composable
fun LineItemCard(description: String, detail: String, total: String) {
    RivetCard {
        Row {
            Column(Modifier.weight(1f)) {
                Text(description, style = MaterialTheme.typography.titleSmall)
                Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.width(12.dp))
            Text(total, fontWeight = FontWeight.Bold)
        }
    }
}
