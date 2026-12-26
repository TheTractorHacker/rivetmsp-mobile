package com.foleyit.itflow.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** One row of a list: a coloured square, a title, detail lines and an optional trailing part. */
@Composable
fun RivetListCard(
    title: String,
    modifier: Modifier = Modifier,
    lines: List<String> = emptyList(),
    tone: Tone = Tone.Blue,
    badge: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    below: (@Composable ColumnScope.() -> Unit)? = null,
) {
    RivetCard(modifier, onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (badge != null) {
                RivetBadge(tone, badge)
                Spacer(Modifier.width(12.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                lines.filter { it.isNotBlank() }.forEach {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (trailing != null) {
                Spacer(Modifier.width(8.dp))
                trailing()
            } else if (onClick != null) {
                Icon(Icons.Outlined.ChevronRight, null, tint = MaterialTheme.colorScheme.outline)
            }
        }
        if (below != null) below()
    }
}
