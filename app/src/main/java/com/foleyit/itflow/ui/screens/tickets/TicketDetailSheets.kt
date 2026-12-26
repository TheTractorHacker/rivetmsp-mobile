package com.foleyit.itflow.ui.screens.tickets

import androidx.compose.ui.platform.LocalContext
import com.foleyit.itflow.data.local.ReplyDraft
import com.foleyit.itflow.ITFlowApplication
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import android.content.Intent
import android.net.Uri
import androidx.compose.ui.semantics.Role
import android.text.Html
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation.NavController
import com.foleyit.itflow.data.api.*
import com.foleyit.itflow.data.local.WorkClock
import com.foleyit.itflow.data.local.formatClock
import com.foleyit.itflow.data.local.timeWorkedField
import com.foleyit.itflow.ui.navigation.Screen
import com.foleyit.itflow.ui.util.fmtDate
import java.text.NumberFormat
import java.util.Locale
import com.foleyit.itflow.ui.components.ErrorScreen
import com.foleyit.itflow.ui.components.LoadingScreen
import com.foleyit.itflow.ui.components.PriorityBadge
import com.foleyit.itflow.ui.util.userMessage
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

fun parseStatusColor(hex: String): Color = try {
    Color(android.graphics.Color.parseColor(if (hex.startsWith("#")) hex else "#$hex"))
} catch (_: Exception) { Color.Gray }

// Statuses are admin-configurable on the server, so names beyond this common set can't be
// predicted — anything unrecognized falls back to a plain dot-in-circle treatment.
internal fun statusIcon(name: String): androidx.compose.ui.graphics.vector.ImageVector =
    when (name.lowercase()) {
        "open", "new" -> Icons.Outlined.RadioButtonUnchecked
        "in progress" -> Icons.Outlined.Sync
        "waiting", "pending" -> Icons.Outlined.Schedule
        "closed", "resolved" -> Icons.Outlined.CheckCircle
        else -> Icons.Outlined.Circle
    }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ReplySheet(
    draft: String,
    onDraftChange: (String) -> Unit,
    sending: Boolean,
    error: String?,
    isPublic: Boolean,
    onPublicChange: (Boolean) -> Unit,
    onsite: Boolean,
    onOnsiteChange: (Boolean) -> Unit,
    selectedStatusId: Int?,
    onStatusChange: (Int?) -> Unit,
    onDiscard: () -> Unit,
    defaultTimeWorked: String,
    statuses: List<TicketStatus>,
    onDismiss: () -> Unit,
    onSubmit: (reply: String, type: String, timeWorked: String, onsite: Boolean, statusId: Int?) -> Unit
) {
    val (initialH, initialM) = remember(defaultTimeWorked) { parseHoursMinutes(defaultTimeWorked) }
    var hours by rememberSaveable { mutableIntStateOf(initialH) }
    var minutes by rememberSaveable { mutableIntStateOf(initialM) }
    // True when the sheet opens with text left over from before.
    var restored by rememberSaveable { mutableStateOf(draft.isNotBlank()) }
    // The API takes type "note" (stored Internal, staff-only) or "reply" (agent reply the client
    // can see; the server also moves the ticket to Waiting on Customer unless a status is chosen).

    // Mirrors the web app's reply-form "Submit & set status to…" dropdown, which excludes
    // "New" (not a status a reply returns a ticket to) and "Closed" (only ever reached via
    // "Resolved", which the backend remaps automatically).
    val statusOptions = remember(statuses) {
        statuses.filter { it.name != "New" && it.name != "Closed" }
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(modifier = Modifier
            .padding(horizontal = 16.dp)
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()) {
            Text(if (isPublic) "Reply to Client" else "Add Note",
                style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            if (restored && draft.isNotBlank()) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Unsent draft", style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                    TextButton(onClick = { restored = false; onDiscard() }, enabled = !sending) {
                        Text("Discard")
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            // Internal note / public reply toggle
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = !isPublic,
                    onClick = { onPublicChange(false) },
                    label = { Text("Internal note") },
                    leadingIcon = { Icon(Icons.Outlined.Lock, null, Modifier.size(16.dp)) }
                )
                FilterChip(
                    selected = isPublic,
                    onClick = { onPublicChange(true) },
                    label = { Text("Public reply") },
                    leadingIcon = { Icon(Icons.Outlined.Forum, null, Modifier.size(16.dp)) }
                )
            }
            if (isPublic) {
                Spacer(Modifier.height(4.dp))
                Text("Visible to the client.", style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.height(12.dp))
            // Remote / On-Site toggle
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = !onsite,
                    onClick = { onOnsiteChange(false) },
                    label = { Text("Remote") },
                    leadingIcon = { Icon(Icons.Outlined.Wifi, null, Modifier.size(16.dp)) }
                )
                FilterChip(
                    selected = onsite,
                    onClick = { onOnsiteChange(true) },
                    label = { Text("On-Site") },
                    leadingIcon = { Icon(Icons.Outlined.LocationOn, null, Modifier.size(16.dp)) }
                )
            }
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = draft, onValueChange = onDraftChange,
                enabled = !sending,
                modifier = Modifier.fillMaxWidth(),
                label = { Text(if (isPublic) "Reply" else "Note") },
                minLines = 4, maxLines = 8
            )
            Spacer(Modifier.height(16.dp))
            Text("Time worked", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                TimeStepper(label = "hr", value = hours, step = 1, range = 0..23, onChange = { hours = it })
                TimeStepper(label = "min", value = minutes, step = 5, range = 0..59, onChange = { minutes = it })
            }
            if (statusOptions.isNotEmpty()) {
                Spacer(Modifier.height(16.dp))
                Text("Set status (optional)", style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(6.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    FilterChip(
                        selected = selectedStatusId == null,
                        onClick = { onStatusChange(null) },
                        label = { Text("No change") }
                    )
                    statusOptions.forEach { s ->
                        FilterChip(
                            selected = selectedStatusId == s.id,
                            onClick = { onStatusChange(s.id) },
                            label = { Text(s.name) }
                        )
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            if (error != null) {
                Surface(color = MaterialTheme.colorScheme.errorContainer, shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite }) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.ErrorOutline, null, Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.onErrorContainer)
                        Spacer(Modifier.width(8.dp))
                        Text(error, style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer)
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onDismiss) { Text("Cancel") }
                Spacer(Modifier.width(8.dp))
                Button(
                    onClick = {
                        if (draft.isNotBlank()) {
                            val timeWorked = if (hours > 0 || minutes > 0)
                                "${hours.toString().padStart(2, '0')}:${minutes.toString().padStart(2, '0')}:00"
                            else ""
                            onSubmit(draft, if (isPublic) "reply" else "note", timeWorked, onsite, selectedStatusId)
                        }
                    },
                    enabled = draft.isNotBlank() && !sending
                ) {
                    if (sending) {
                        CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(8.dp))
                        Text("Sending…")
                    } else Text(if (isPublic) "Send Reply" else "Add Note")
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

internal fun parseHoursMinutes(hhmmss: String): Pair<Int, Int> {
    val parts = hhmmss.split(":")
    val h = parts.getOrNull(0)?.toIntOrNull() ?: 0
    val m = parts.getOrNull(1)?.toIntOrNull() ?: 0
    return h to m
}

@Composable
internal fun TimeStepper(label: String, value: Int, step: Int, range: IntRange, onChange: (Int) -> Unit) {
    Surface(color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f), shape = MaterialTheme.shapes.medium) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 4.dp)) {
            IconButton(onClick = { onChange((value - step).coerceIn(range)) }, modifier = Modifier.size(36.dp)) {
                Icon(Icons.Outlined.Remove, "Decrease $label", Modifier.size(18.dp))
            }
            Text(
                "$value $label",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.widthIn(min = 48.dp),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
            IconButton(onClick = { onChange((value + step).coerceIn(range)) }, modifier = Modifier.size(36.dp)) {
                Icon(Icons.Outlined.Add, "Increase $label", Modifier.size(18.dp))
            }
        }
    }
}

@Composable
internal fun InfoRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String,
    actionLabel: String? = null,
    alert: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    val tappable = onClick != null
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (onClick != null) {
                    Modifier.clickable(onClickLabel = actionLabel, role = Role.Button, onClick = onClick)
                        .heightIn(min = 48.dp)
                } else Modifier.padding(bottom = 6.dp)
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, modifier = Modifier.size(15.dp),
            tint = when {
                alert -> MaterialTheme.colorScheme.error
                tappable -> MaterialTheme.colorScheme.primary
                else -> MaterialTheme.colorScheme.outline
            })
        Spacer(Modifier.width(8.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (alert) FontWeight.SemiBold else null,
            color = when {
                alert -> MaterialTheme.colorScheme.error
                tappable -> MaterialTheme.colorScheme.primary
                else -> MaterialTheme.colorScheme.onSurface
            })
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ReplyCard(reply: TicketReply, ticketId: Int, onDeleted: () -> Unit, onDeleteFailed: (String) -> Unit = {}) {
    // Backend type is 'Internal' going forward (matches the web app's own customer-hiding
    // filter); 'note' is kept for reading older entries created before that fix.
    val kind = ReplyKind.of(reply.type)
    val isNote = kind == ReplyKind.INTERNAL_NOTE
    val scope = rememberCoroutineScope()
    var showDeleteDialog by remember { mutableStateOf(false) }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("Delete ${if (isNote) "Note" else "Reply"}?") },
            text = { Text("This will permanently remove this ${if (isNote) "note" else "reply"}. This cannot be undone.") },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteDialog = false
                    scope.launch {
                        runCatching { ApiClient.service().deleteReply(ticketId, reply.id) }
                            .onSuccess { onDeleted() }
                            .onFailure { onDeleteFailed(userMessage(it)) }
                    }
                }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) { Text("Cancel") }
            }
        )
    }

    Surface(
        color = if (isNote) MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.3f)
                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
        shape = MaterialTheme.shapes.medium,
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            if (isNote) MaterialTheme.colorScheme.tertiary.copy(alpha = 0.3f)
            else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(shape = MaterialTheme.shapes.extraLarge,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(32.dp)) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(reply.by?.firstOrNull()?.uppercaseChar()?.toString() ?: "?",
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer)
                    }
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(reply.by ?: "", style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold)
                    Text(fmtDate(reply.createdAt), style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = { showDeleteDialog = true }) {
                    Icon(Icons.Outlined.Delete, contentDescription = "Delete",
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.error.copy(alpha = 0.8f))
                }
            }
            Spacer(Modifier.height(8.dp))
            // Badges wrap below the name so large text does not squeeze them.
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)) {
                ReplyBadge(
                    when (kind) {
                        ReplyKind.INTERNAL_NOTE -> Icons.Outlined.Lock
                        ReplyKind.TO_CLIENT -> Icons.Outlined.Forum
                        ReplyKind.FROM_CLIENT -> Icons.Outlined.PersonOutline
                        ReplyKind.SYSTEM -> Icons.Outlined.Settings
                    },
                    kind.label,
                    if (isNote) MaterialTheme.colorScheme.tertiaryContainer
                    else MaterialTheme.colorScheme.secondaryContainer,
                    if (isNote) MaterialTheme.colorScheme.onTertiaryContainer
                    else MaterialTheme.colorScheme.onSecondaryContainer,
                )
                reply.onsite?.let { onSite ->
                    ReplyBadge(
                        if (onSite) Icons.Outlined.LocationOn else Icons.Outlined.Wifi,
                        if (onSite) "On-Site" else "Remote",
                        MaterialTheme.colorScheme.surfaceVariant,
                        MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                reply.timeWorked?.takeIf { it.isNotBlank() && it != "00:00:00" }?.let {
                    ReplyBadge(Icons.Outlined.Timer, it,
                        MaterialTheme.colorScheme.primaryContainer,
                        MaterialTheme.colorScheme.onPrimaryContainer)
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(stripHtml(reply.body))
        }
    }
}

@Composable
internal fun ReplyBadge(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    container: androidx.compose.ui.graphics.Color,
    content: androidx.compose.ui.graphics.Color,
) {
    Surface(color = container, shape = MaterialTheme.shapes.extraSmall) {
        Row(Modifier.padding(horizontal = 6.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, Modifier.size(12.dp), tint = content)
            Spacer(Modifier.width(3.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, color = content)
        }
    }
}

@Composable
internal fun ChargesCard(cr: ChargesResponse?, onSaveCharge: ((name: String, desc: String, qty: Double, price: Double) -> Unit)? = null) {
    val currency = NumberFormat.getCurrencyInstance(Locale.US)
    var expanded by rememberSaveable { mutableStateOf(false) }
    Card(modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large) {
        Column(Modifier.padding(16.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically) {
                Text("Charges", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (cr != null && cr.charges.isNotEmpty()) {
                        Text(currency.format(cr.total), fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                    }
                    onSaveCharge?.let {
                        FilledTonalIconButton(onClick = { expanded = !expanded }, modifier = Modifier.size(32.dp)) {
                            Icon(
                                if (expanded) Icons.Outlined.Close else Icons.Outlined.Add,
                                if (expanded) "Close" else "Add Charge",
                                Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
            if (cr == null || cr.charges.isEmpty()) {
                Spacer(Modifier.height(8.dp))
                Text("No charges on this ticket.", style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.outline)
            } else {
                Spacer(Modifier.height(12.dp))
                cr.charges.forEachIndexed { i, charge ->
                    Row(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                        Column(Modifier.weight(1f)) {
                            Text(charge.name, fontWeight = FontWeight.Medium)
                            if (!charge.description.isNullOrBlank()) {
                                Text(charge.description, style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text("${charge.quantity} × ${currency.format(charge.unitPrice)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.outline)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(currency.format(charge.total), fontWeight = FontWeight.Medium)
                            if (charge.invoiced) {
                                Surface(color = MaterialTheme.colorScheme.secondaryContainer,
                                    shape = MaterialTheme.shapes.extraSmall) {
                                    Text("Invoiced", modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer)
                                }
                            }
                        }
                    }
                    if (i < cr.charges.size - 1) HorizontalDivider()
                }
            }
            if (onSaveCharge != null) {
                AnimatedVisibility(visible = expanded) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth().padding(top = 12.dp)
                    ) {
                        AddChargeForm(
                            onCancel = { expanded = false },
                            onSave = { name, desc, qty, price ->
                                onSaveCharge(name, desc, qty, price)
                                expanded = false
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun WorksheetsCard(
    worksheets: List<WorksheetSummary>,
    outtakes: List<OuttakeSummary>,
    navController: NavController,
    onAddWorksheet: (() -> Unit)? = null,
    onAddOuttake: (() -> Unit)? = null,
    onDeleteWorksheet: ((Int) -> Unit)? = null,
    onDeleteOuttake: ((Int) -> Unit)? = null,
    onToggleWorksheetComplete: ((Int, Boolean) -> Unit)? = null
) {
    Card(modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large) {
        Column(Modifier.padding(16.dp)) {
            // ── Worksheets ───────────────────────────────────────────────
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically) {
                Text("Worksheets", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                onAddWorksheet?.let { action ->
                    FilledTonalIconButton(onClick = action, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Outlined.Add, "Add Worksheet", Modifier.size(16.dp))
                    }
                }
            }
            if (worksheets.isEmpty()) {
                Spacer(Modifier.height(4.dp))
                Text("No worksheets.", style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.outline)
            } else {
                Spacer(Modifier.height(8.dp))
                WorksheetItems(worksheets, navController, onDeleteWorksheet, onToggleWorksheetComplete)
            }

            Spacer(Modifier.height(16.dp))
            HorizontalDivider()
            Spacer(Modifier.height(12.dp))

            // ── Outtake Forms ────────────────────────────────────────────
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically) {
                Column {
                    Text("Outtake Forms", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text("Client signs on pickup", style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.outline)
                }
                onAddOuttake?.let { action ->
                    FilledTonalIconButton(onClick = action, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Outlined.Add, "Add Outtake Form", Modifier.size(16.dp))
                    }
                }
            }
            if (outtakes.isEmpty()) {
                Spacer(Modifier.height(4.dp))
                Text("No outtake forms.", style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.outline)
            } else {
                Spacer(Modifier.height(8.dp))
                OuttakeItems(outtakes, navController, onDeleteOuttake)
            }
        }
    }
}

@Composable
internal fun WorksheetItems(
    entries: List<WorksheetSummary>,
    navController: NavController,
    onDelete: ((Int) -> Unit)? = null,
    onToggleComplete: ((Int, Boolean) -> Unit)? = null
) {
    var deleteTarget by remember { mutableStateOf<WorksheetSummary?>(null) }

    if (deleteTarget != null) {
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Delete Worksheet?") },
            text = { Text("\"${deleteTarget!!.templateName ?: "Worksheet"}\" will be permanently deleted.") },
            confirmButton = {
                TextButton(onClick = {
                    onDelete?.invoke(deleteTarget!!.id)
                    deleteTarget = null
                }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text("Cancel") }
            }
        )
    }

    entries.forEachIndexed { i, ws ->
        val completed = ws.completedAt != null
        Row(
            Modifier
                .fillMaxWidth()
                .clickable { navController.navigate(Screen.FillWorksheet.go(ws.id)) }
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = completed,
                onCheckedChange = { onToggleComplete?.invoke(ws.id, it) },
                enabled = !ws.signed
            )
            Column(Modifier.weight(1f)) {
                Text(ws.templateName ?: "Worksheet", fontWeight = FontWeight.Medium)
                Text(
                    when {
                        ws.signed -> "Signed by ${ws.signedName}"
                        completed -> "Completed · by ${ws.createdBy ?: ""}"
                        else -> "Not started · by ${ws.createdBy ?: ""}"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (completed) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.outline
                )
            }
            IconButton(onClick = { deleteTarget = ws }, modifier = Modifier.size(32.dp)) {
                Icon(Icons.Outlined.DeleteOutline, "Delete",
                    Modifier.size(18.dp), tint = MaterialTheme.colorScheme.outline)
            }
        }
        if (i < entries.size - 1) HorizontalDivider()
    }
}

@Composable
internal fun OuttakeItems(
    entries: List<OuttakeSummary>,
    navController: NavController,
    onDelete: ((Int) -> Unit)? = null
) {
    var deleteTarget by remember { mutableStateOf<OuttakeSummary?>(null) }

    if (deleteTarget != null) {
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Delete Outtake Form?") },
            text = { Text("This outtake form will be permanently deleted.") },
            confirmButton = {
                TextButton(onClick = {
                    onDelete?.invoke(deleteTarget!!.id)
                    deleteTarget = null
                }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text("Cancel") }
            }
        )
    }

    entries.forEachIndexed { i, ot ->
        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Icon(
                if (ot.signed) Icons.Outlined.CheckCircle else Icons.Outlined.Draw,
                null, modifier = Modifier.size(20.dp),
                tint = if (ot.signed) MaterialTheme.colorScheme.primary
                       else MaterialTheme.colorScheme.outline
            )
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text("Outtake Form", fontWeight = FontWeight.Medium)
                Text(
                    if (ot.signed) "Signed by ${ot.signedName}"
                    else "Not signed · by ${ot.createdBy ?: ""}",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (ot.signed) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.outline
                )
            }
            if (!ot.signed) {
                FilledTonalButton(
                    onClick = { navController.navigate(Screen.OuttakeSign.go(ot.id)) },
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Outlined.Draw, null, Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Sign", style = MaterialTheme.typography.labelMedium)
                }
                Spacer(Modifier.width(4.dp))
            }
            IconButton(onClick = { deleteTarget = ot }, modifier = Modifier.size(32.dp)) {
                Icon(Icons.Outlined.DeleteOutline, "Delete",
                    Modifier.size(18.dp), tint = MaterialTheme.colorScheme.outline)
            }
        }
        if (i < entries.size - 1) HorizontalDivider()
    }
}

// Inline "Add Charge" panel rendered directly inside ChargesCard (an expanding panel, not a
// separate sheet route) — same product-catalog quick-pick, fields, and live total as before.
@Composable
internal fun AddChargeForm(
    onCancel: () -> Unit,
    onSave: (name: String, desc: String, qty: Double, price: Double) -> Unit
) {
    var name by rememberSaveable { mutableStateOf("") }
    var desc by rememberSaveable { mutableStateOf("") }
    var qty by rememberSaveable { mutableIntStateOf(1) }
    var price by rememberSaveable { mutableStateOf("") }
    var productSearch by rememberSaveable { mutableStateOf("") }
    var products by remember { mutableStateOf<List<Product>>(emptyList()) }
    val total = remember(qty, price) { qty * (price.toDoubleOrNull() ?: 0.0) }
    val currency = NumberFormat.getCurrencyInstance(Locale.US)

    LaunchedEffect(Unit) {
        products = runCatching { ApiClient.service().getProducts() }.getOrDefault(emptyList())
    }

    // Show the first several products as quick picks even before typing; narrow to a text match once searching.
    val filteredProducts = remember(productSearch, products) {
        if (productSearch.isBlank()) products.take(8)
        else products.filter {
            it.name.contains(productSearch, ignoreCase = true) ||
            it.description?.contains(productSearch, ignoreCase = true) == true
        }.take(8)
    }

    Column(Modifier.fillMaxWidth().padding(16.dp)) {
        Text("Add Charge", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(12.dp))

        // Product catalog search
        if (products.isNotEmpty()) {
            Text("From Catalog", style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(
                value = productSearch,
                onValueChange = { productSearch = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("Search products & services…") },
                leadingIcon = { Icon(Icons.Outlined.Search, null) },
                trailingIcon = {
                    if (productSearch.isNotEmpty()) {
                        IconButton(onClick = { productSearch = "" }) {
                            Icon(Icons.Outlined.Clear, "Clear search")
                        }
                    }
                },
                singleLine = true,
                shape = MaterialTheme.shapes.extraLarge
            )
            if (filteredProducts.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                filteredProducts.forEach { product ->
                    Surface(
                        onClick = {
                            name = product.name
                            desc = product.description ?: ""
                            price = product.price.toString()
                            qty = 1
                            productSearch = ""
                        },
                        shape = MaterialTheme.shapes.medium,
                        // Contrasts against this form's own surfaceVariant panel background.
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp)
                    ) {
                        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(product.name, fontWeight = FontWeight.Medium,
                                    style = MaterialTheme.typography.bodyMedium)
                                product.type?.let {
                                    Text(it, style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.outline)
                                }
                            }
                            Text(currency.format(product.price), fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
            HorizontalDivider(Modifier.padding(vertical = 12.dp))
        }

        OutlinedTextField(value = name, onValueChange = { name = it },
            label = { Text("Item Name *") },
            modifier = Modifier.fillMaxWidth(), singleLine = true)
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(value = desc, onValueChange = { desc = it },
            label = { Text("Description") },
            modifier = Modifier.fillMaxWidth(), minLines = 2, maxLines = 3)
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column {
                Text("Quantity", style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(4.dp))
                QtyStepper(value = qty, onChange = { qty = it })
            }
            OutlinedTextField(
                value = price, onValueChange = { price = it }, label = { Text("Unit Price") },
                leadingIcon = { Text("$") }, modifier = Modifier.weight(1f), singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
            )
        }
        Spacer(Modifier.height(12.dp))
        Surface(
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f),
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("New line total", style = MaterialTheme.typography.labelLarge)
                Text(currency.format(total), fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary)
            }
        }
        Spacer(Modifier.height(16.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = onCancel) { Text("Cancel") }
            Spacer(Modifier.width(8.dp))
            Button(
                onClick = {
                    if (name.isNotBlank()) onSave(name, desc, qty.toDouble(), price.toDoubleOrNull() ?: 0.0)
                },
                enabled = name.isNotBlank()
            ) { Text("Add Charge") }
        }
    }
}

@Composable
internal fun QtyStepper(value: Int, onChange: (Int) -> Unit) {
    Surface(color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f), shape = MaterialTheme.shapes.medium) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 4.dp)) {
            IconButton(onClick = { onChange((value - 1).coerceAtLeast(1)) }, modifier = Modifier.size(40.dp)) {
                Icon(Icons.Outlined.Remove, "Decrease quantity", Modifier.size(18.dp))
            }
            Text("$value", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.widthIn(min = 28.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            IconButton(onClick = { onChange(value + 1) }, modifier = Modifier.size(40.dp)) {
                Icon(Icons.Outlined.Add, "Increase quantity", Modifier.size(18.dp))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun OuttakeSheet(onDismiss: () -> Unit, onCreate: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier.padding(horizontal = 24.dp).navigationBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                shape = MaterialTheme.shapes.extraLarge,
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(64.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.Draw, null, Modifier.size(32.dp),
                        tint = MaterialTheme.colorScheme.onPrimaryContainer)
                }
            }
            Spacer(Modifier.height(16.dp))
            Text("Outtake Form", style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            Text(
                "Creates a sign-off form so the client can sign when picking up their device.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(24.dp))
            Button(onClick = onCreate, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Outlined.Draw, null, Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Create & Sign")
            }
            Spacer(Modifier.height(8.dp))
            TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) { Text("Cancel") }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SelectTemplateSheet(
    title: String,
    onDismiss: () -> Unit,
    onCreate: (templateId: Int) -> Unit
) {
    var templates by remember { mutableStateOf<List<WorksheetTemplate>>(emptyList()) }

    LaunchedEffect(Unit) {
        templates = runCatching { ApiClient.service().getWorksheetTemplates() }.getOrDefault(emptyList())
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.padding(horizontal = 16.dp).navigationBarsPadding()) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(12.dp))
            if (templates.isEmpty()) {
                Text("No worksheet templates available.", color = MaterialTheme.colorScheme.outline,
                    style = MaterialTheme.typography.bodySmall)
            } else {
                Text("Select Template", style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(8.dp))
                templates.forEach { t ->
                    Surface(
                        onClick = { onCreate(t.id) },
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
                    ) {
                        Column(Modifier.padding(16.dp)) {
                            Text(t.name, fontWeight = FontWeight.Medium)
                            t.description?.takeIf { it.isNotBlank() }?.let {
                                Text(it, style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) { Text("Cancel") }
            Spacer(Modifier.height(8.dp))
        }
    }
}
