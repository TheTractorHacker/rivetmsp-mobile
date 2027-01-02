package com.foleyit.itflow.ui.components

import androidx.compose.ui.unit.sp
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.foleyit.itflow.ui.theme.ITFlowTheme
import com.foleyit.itflow.ui.theme.brand

private val CardShape = RoundedCornerShape(18.dp)

private val isDarkTheme: Boolean
    @Composable get() = MaterialTheme.colorScheme.background.luminance() < 0.5f

private val cardColor: Color
    @Composable get() = with(MaterialTheme.colorScheme) { if (isDarkTheme) surfaceContainer else surfaceContainerLowest }

@Composable
fun RivetCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val elevation = if (isDarkTheme) 0.dp else 1.dp
    val body: @Composable () -> Unit = {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), content = content)
    }
    if (onClick != null) {
        Surface(onClick = onClick, modifier = modifier.fillMaxWidth(), shape = CardShape, color = cardColor, shadowElevation = elevation, content = body)
    } else {
        Surface(modifier = modifier.fillMaxWidth(), shape = CardShape, color = cardColor, shadowElevation = elevation, content = body)
    }
}

enum class Tone { Red, Amber, Blue, Green, Gray, Violet }

/** Background and text colour of a tone, chosen to keep text readable in both themes. */
@Composable
private fun toneColors(tone: Tone): Pair<Color, Color> {
    val (bg, fg) = if (isDarkTheme) when (tone) {
        Tone.Red -> 0xFF4A1F1D to 0xFFFF9C94
        Tone.Amber -> 0xFF43310D to 0xFFFFC56B
        Tone.Blue -> 0xFF163657 to 0xFFA8D1FF
        Tone.Green -> 0xFF10392A to 0xFF6FD6A8
        Tone.Gray -> 0xFF262F3D to 0xFFC3CCDA
        Tone.Violet -> 0xFF322450 to 0xFFCDB2F5
    } else when (tone) {
        Tone.Red -> 0xFFFCE8E6 to 0xFFB3261E
        Tone.Amber -> 0xFFFFF0D6 to 0xFF8A5300
        Tone.Blue -> 0xFFE3F0FD to 0xFF004A94
        Tone.Green -> 0xFFE2F4EC to 0xFF0B6B45
        Tone.Gray -> 0xFFEEF0F4 to 0xFF475063
        Tone.Violet -> 0xFFEFE7FA to 0xFF5B3696
    }
    return Color(bg) to Color(fg)
}

@Composable
fun RivetPill(text: String, tone: Tone) {
    val (bg, fg) = toneColors(tone)
    Surface(color = bg, contentColor = fg, shape = RoundedCornerShape(8.dp)) {
        Text(text, Modifier.padding(horizontal = 10.dp, vertical = 4.dp), style = MaterialTheme.typography.labelMedium)
    }
}

/** The coloured square at the start of a list card: a ticket number, initials or an icon. */
@Composable
fun RivetBadge(tone: Tone, content: @Composable () -> Unit) {
    val (bg, fg) = toneColors(tone)
    Box(
        Modifier.defaultMinSize(minWidth = 44.dp, minHeight = 44.dp).background(bg, RoundedCornerShape(12.dp)).padding(horizontal = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        CompositionLocalProvider(LocalContentColor provides fg) {
            ProvideTextStyle(MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), content)
        }
    }
}

data class KeyValue(
    val label: String,
    val value: String,
    val tone: Tone? = null,
    val actionLabel: String? = null,
    val onClick: (() -> Unit)? = null,
)

@Composable
fun KeyValueCard(rows: List<KeyValue>) {
    RivetCard {
        rows.forEachIndexed { index, row ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .then(if (row.onClick != null) Modifier.clickable(onClickLabel = row.actionLabel, role = Role.Button, onClick = row.onClick).heightIn(min = 48.dp) else Modifier)
                    .padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(row.label, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    row.value,
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.End,
                    fontWeight = FontWeight.Medium,
                    color = when {
                        row.tone != null -> toneColors(row.tone).second.takeIf { isDarkTheme || row.tone != Tone.Blue } ?: MaterialTheme.colorScheme.primary
                        row.onClick != null -> MaterialTheme.colorScheme.primary
                        else -> MaterialTheme.colorScheme.onSurface
                    },
                )
            }
            if (index < rows.lastIndex) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
        }
    }
}

/** A large number with a caption. [onHeader] places it on the dark header. */
@Composable
fun StatTile(
    value: String,
    label: String,
    onHeader: Boolean,
    modifier: Modifier = Modifier,
    alert: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    val container = when {
        onHeader && alert -> Color(0xFFA3302A)
        onHeader -> MaterialTheme.brand.headerTile
        else -> cardColor
    }
    val content = when {
        onHeader -> MaterialTheme.brand.onHeader
        alert -> toneColors(Tone.Red).second
        else -> MaterialTheme.colorScheme.onSurface
    }
    val body: @Composable () -> Unit = {
        Column(Modifier.padding(12.dp)) {
            Text(value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            // One line that shrinks: at large text sizes a long word would otherwise break in the middle.
            Text(label, style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false,
                autoSize = TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = MaterialTheme.typography.labelMedium.fontSize))
        }
    }
    val shape = RoundedCornerShape(16.dp)
    if (onClick != null) {
        Surface(onClick = onClick, modifier = modifier, shape = shape, color = container, contentColor = content, content = body)
    } else {
        Surface(modifier = modifier, shape = shape, color = container, contentColor = content, content = body)
    }
}

@Composable
fun ActionTile(icon: ImageVector, label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        onClick = onClick,
        modifier = modifier.heightIn(min = 66.dp),
        shape = RoundedCornerShape(16.dp),
        color = cardColor,
        contentColor = MaterialTheme.colorScheme.primary,
        shadowElevation = if (isDarkTheme) 0.dp else 1.dp,
    ) {
        Column(
            Modifier.padding(vertical = 10.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(icon, null, Modifier.size(22.dp))
            Spacer(Modifier.height(4.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, maxLines = 1)
        }
    }
}

@Preview
@Composable
private fun RivetCardsPreview() {
    ITFlowTheme {
        Column(Modifier.background(MaterialTheme.colorScheme.background).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            RivetCard { RivetBadge(Tone.Amber) { Text("109") }; RivetPill("Overdue", Tone.Red) }
            KeyValueCard(listOf(KeyValue("Assigned", "Alex Morgan"), KeyValue("Due", "Oct 9", Tone.Red)))
            StatTile("34", "Unassigned", onHeader = false)
        }
    }
}

/** Invoice and quote states that need a colour; the others stay plain. */
fun financialTone(status: String?): Tone? = when (status) {
    "Paid", "Accepted" -> Tone.Green
    "Overdue", "Declined" -> Tone.Red
    "Partial" -> Tone.Amber
    else -> null
}
