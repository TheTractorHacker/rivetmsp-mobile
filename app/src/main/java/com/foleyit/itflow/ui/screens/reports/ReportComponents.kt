package com.foleyit.itflow.ui.screens.reports

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import com.foleyit.itflow.ui.util.initialOf
import com.foleyit.itflow.ui.theme.brand
import com.foleyit.itflow.ui.components.RivetListCard
import com.foleyit.itflow.ui.components.HeaderChips
import com.foleyit.itflow.ui.components.RivetCard
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/**
 * Shared "headline stat" card for report detail screens — e.g. "Avg. Resolution Time" on the
 * CSAT/RMM/Service Desk reports. Every report screen currently renders its top-line number as
 * plain Text with no card treatment at all; this is the one shared piece the design spec calls
 * for ("hero stat card, primary-container") that didn't already exist anywhere in this file, so
 * screens can adopt it directly instead of each hand-rolling their own version.
 */
@Composable
fun ReportHeroStat(
    label: String,
    value: String,
    icon: ImageVector = Icons.Outlined.Insights,
    modifier: Modifier = Modifier,
    // Overridable for reports whose headline number carries its own semantic (e.g. a Profit &
    // Loss card that should read as an error/loss state, not brand-primary, when negative) —
    // all four default to the original fixed primary/primaryContainer look, so every call site
    // that doesn't pass these renders identically to before this parameter existed.
    containerColor: Color = MaterialTheme.colorScheme.primaryContainer,
    contentColor: Color = MaterialTheme.colorScheme.onPrimaryContainer,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    onAccentColor: Color = MaterialTheme.colorScheme.onPrimary,
) {
    // White like every other card; a caller that passes its own colours (a loss, say) still gets them.
    val tinted = containerColor != MaterialTheme.colorScheme.primaryContainer
    RivetCard(modifier) {
        Text(value, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold,
            color = if (tinted) accentColor else MaterialTheme.colorScheme.onSurface)
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** A small white card holding one number, for the grids under a headline figure. */
@Composable
fun ReportStatCard(label: String, value: String, modifier: Modifier = Modifier, subtitle: String? = null) {
    RivetCard(modifier) {
        Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text(
            listOfNotNull(label, subtitle).joinToString(" · "),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** One card holding a set of [ReportBarRow]s. */
@Composable
fun ReportBarCard(title: String? = null, content: @Composable ColumnScope.() -> Unit) {
    RivetCard {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (title != null) Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            content()
        }
    }
}

/** A labeled value with a bar proportional to [fraction] (0f..1f) of the series' max. */
@Composable
fun ReportBarRow(
    label: String,
    value: String,
    fraction: Float,
    subtitle: String? = null,
    barColor: Color = MaterialTheme.colorScheme.primary
) {
    Column {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Column(Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.bodyMedium)
                subtitle?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Spacer(Modifier.width(8.dp))
            Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(4.dp))
        Box(
            Modifier.fillMaxWidth().height(6.dp).clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Box(Modifier.fillMaxHeight().fillMaxWidth(fraction.coerceIn(0f, 1f)).clip(CircleShape).background(barColor))
        }
    }
}

/** A client or technician in a report: initials, name, detail lines and an optional figure. */
@Composable
fun ReportPersonCard(name: String, lines: List<String>, trailing: (@Composable () -> Unit)? = null) {
    RivetListCard(title = name, lines = lines, badge = { Text(initialOf(name)) }, trailing = trailing)
}

private val MONTH_LABELS = listOf("J", "F", "M", "A", "M", "J", "J", "A", "S", "O", "N", "D")

/** Lightweight month-over-month bar chart (no external charting dependency). [values] and
 * [labels] must be the same length; [labels] defaults to the 12 fixed month initials used by
 * the `?year=` reports — callers driven by a variable-length `from`/`to` range pass their own. */
@Composable
fun MonthlyTrendChart(
    values: List<Double>,
    labels: List<String> = MONTH_LABELS,
    modifier: Modifier = Modifier,
    barColor: Color = MaterialTheme.colorScheme.primary
) {
    val max = (values.maxOrNull() ?: 0.0).coerceAtLeast(1.0)
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    RivetCard(modifier) {
        Canvas(Modifier.fillMaxWidth().height(140.dp)) {
            val barCount = values.size.coerceAtLeast(1)
            val gap = size.width * 0.015f
            val barWidth = (size.width - gap * (barCount - 1)) / barCount
            values.forEachIndexed { i, v ->
                val barHeight = (v / max).toFloat().coerceIn(0f, 1f) * size.height
                val x = i * (barWidth + gap)
                if (barHeight > 0f) {
                    drawRoundRect(
                        color = barColor,
                        topLeft = Offset(x, size.height - barHeight),
                        size = Size(barWidth, barHeight),
                        cornerRadius = CornerRadius(4.dp.toPx()),
                    )
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        Row(Modifier.fillMaxWidth()) {
            labels.forEach { l ->
                Text(
                    l,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.labelSmall,
                    color = labelColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
            }
        }
    }
}

/** Prev/year/next selector drawn in the header of every `?year=` report. */
@Composable
fun YearPicker(year: Int, onYearChange: (Int) -> Unit) {
    val current = Calendar.getInstance().get(Calendar.YEAR)
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            if (year == current) "This Year · $year" else "$year",
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.brand.headerMuted,
        )
        IconButton(onClick = { onYearChange(year - 1) }) { Icon(Icons.Outlined.ChevronLeft, "Previous year") }
        IconButton(onClick = { onYearChange(year + 1) }) { Icon(Icons.Outlined.ChevronRight, "Next year") }
    }
}

fun formatSeconds(seconds: Long?): String {
    if (seconds == null) return "-"
    val h = seconds / 3600
    val m = (seconds % 3600) / 60
    return if (h > 0) "${h}h ${m}m" else "${m}m"
}

/** Preset date ranges for the `from`/`to`-based reports (CSAT, RMM Health, Service Desk,
 * Technician Utilization) — a lightweight alternative to a full calendar picker, consistent
 * with the rest of the reports section's minimal chrome. */
enum class DateRangePreset(val label: String) {
    THIS_MONTH("This Month"),
    LAST_30_DAYS("Last 30 Days"),
    LAST_90_DAYS("Last 90 Days"),
    THIS_YEAR("This Year")
}

private val reportDateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)

/** Computes the (from, to) 'yyyy-MM-dd' pair for a preset, anchored on "today". */
fun DateRangePreset.toRange(): Pair<String, String> {
    val to = Calendar.getInstance()
    val from = Calendar.getInstance()
    when (this) {
        DateRangePreset.THIS_MONTH -> from.set(Calendar.DAY_OF_MONTH, 1)
        DateRangePreset.LAST_30_DAYS -> from.add(Calendar.DAY_OF_YEAR, -30)
        DateRangePreset.LAST_90_DAYS -> from.add(Calendar.DAY_OF_YEAR, -90)
        DateRangePreset.THIS_YEAR -> from.set(Calendar.DAY_OF_YEAR, 1)
    }
    return reportDateFormat.format(from.time) to reportDateFormat.format(to.time)
}

/** Single-select preset chips drawn in the header of every `from`/`to` report. */
@Composable
fun DateRangePresetPicker(selected: DateRangePreset, onSelect: (DateRangePreset) -> Unit) {
    HeaderChips(DateRangePreset.entries.map { it.label }, selected.ordinal) { onSelect(DateRangePreset.entries[it]) }
}
