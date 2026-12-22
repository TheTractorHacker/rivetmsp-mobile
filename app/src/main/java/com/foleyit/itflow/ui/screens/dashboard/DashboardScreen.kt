package com.foleyit.itflow.ui.screens.dashboard

import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import com.foleyit.itflow.ui.screens.tickets.TicketPreset
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextOverflow
import com.foleyit.itflow.ui.screens.tickets.isOverdue
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavController
import com.foleyit.itflow.data.api.ApiClient
import com.foleyit.itflow.data.api.Appointment
import com.foleyit.itflow.data.api.DashboardResponse
import com.foleyit.itflow.data.api.TicketSummary
import com.foleyit.itflow.data.local.WorkClock
import com.foleyit.itflow.data.local.WorkSession
import com.foleyit.itflow.ui.components.ErrorScreen
import com.foleyit.itflow.ui.components.LoadingScreen
import com.foleyit.itflow.ui.components.pressScale
import com.foleyit.itflow.ui.navigation.Screen
import com.foleyit.itflow.ui.theme.forPriority
import com.foleyit.itflow.ui.theme.statusColors
import com.foleyit.itflow.ui.util.fmtDate
import kotlinx.coroutines.launch
import java.util.Calendar
import com.foleyit.itflow.ui.util.userMessage

@Composable
fun DashboardScreen(navController: NavController) {
    var state by remember { mutableStateOf<Result<DashboardResponse>?>(null) }
    var attention by remember { mutableStateOf<Attention?>(null) }
    // When the numbers on screen are a saved copy, the time the oldest of them was fetched.
    var savedAt by remember { mutableStateOf<Long?>(null) }
    var refreshing by remember { mutableStateOf(false) }
    var appointmentsToday by remember { mutableStateOf<List<Appointment>>(emptyList()) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    LaunchedEffect(Unit) { WorkClock.attach(context) }
    val clock by WorkClock.state.collectAsState()

    suspend fun count(mine: Int? = null, overdue: Int? = null, dueToday: Int? = null, assigned: String? = null) =
        runCatching {
            freshOrSaved(
                { ApiClient.service().getTicketCount(mine, overdue, dueToday, assigned) },
                { ApiClient.service().getTicketCountSaved(mine, overdue, dueToday, assigned) },
            )
        }

    suspend fun loadAll() = coroutineScope {
        val dashboard = async {
            runCatching {
                freshOrSaved(
                    { ApiClient.service().getDashboardResponse() },
                    { ApiClient.service().getDashboardSaved() },
                )
            }
        }
        val overdue = async { count(mine = 1, overdue = 1) }
        val today = async { count(mine = 1, dueToday = 1) }
        val unassigned = async { count(assigned = "unassigned") }
        val alerts = async { runCatching { ApiClient.service().getAlerts(status = "new").total } }
        val appointments = async {
            runCatching { ApiClient.service().getAppointments(when_ = "today", mine = 1) }.getOrDefault(emptyList())
        }

        val result = dashboard.await()
        val counts = listOf(overdue.await(), today.await(), unassigned.await())
        fun <T> Result<T>.toCount(read: (T) -> Count) = fold(read, ::countFailure)
        attention = Attention(
            myOverdue = counts[0].toCount { Count.Known(it.body.total) },
            myToday = counts[1].toCount { Count.Known(it.body.total) },
            unassigned = counts[2].toCount { unassignedCount(it.body.total, it.body.data) },
            alerts = alerts.await().toCount { Count.Known(it) },
        )
        appointmentsToday = appointments.await()
        savedAt = (counts.mapNotNull { it.getOrNull()?.savedAt } + listOfNotNull(result.getOrNull()?.savedAt)).minOrNull()
        state = result.map { it.body }
        result.getOrNull()?.body?.let { dash ->
            context.getSharedPreferences("widget_cache", android.content.Context.MODE_PRIVATE)
                .edit()
                .putInt("open", dash.allOpen)
                .putInt("overdue", dash.overdue)
                .apply()
            context.sendBroadcast(android.content.Intent("android.appwidget.action.APPWIDGET_UPDATE"))
        }
    }

    fun load() { scope.launch { loadAll() } }

    fun open(preset: TicketPreset) = navController.navigate(Screen.TicketList.go(preset))

    LaunchedEffect(Unit) { load() }

    when {
        state == null -> LoadingScreen()
        state!!.isFailure -> ErrorScreen(userMessage(state!!.exceptionOrNull()!!), onRetry = ::load)
        else -> {
            val dash = state!!.getOrThrow()
            val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
            val greeting = when (hour) {
                in 5..11  -> "Good morning"
                in 12..16 -> "Good afternoon"
                in 17..20 -> "Good evening"
                else      -> "Working late?"
            }

            @OptIn(ExperimentalMaterial3Api::class)
            PullToRefreshBox(
                isRefreshing = refreshing,
                onRefresh = { scope.launch { refreshing = true; loadAll(); refreshing = false } },
            ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Greeting header
                item {
                    Column(modifier = Modifier.padding(top = 4.dp, bottom = 4.dp)) {
                        Text(
                            greeting,
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(3.dp))
                        if (dash.unread > 0) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Outlined.Notifications, null,
                                    modifier = Modifier.size(14.dp),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    "${dash.unread} unread notification${if (dash.unread != 1) "s" else ""}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        } else {
                            Text(
                                "All caught up",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.outline
                            )
                        }
                    }
                }

                savedAt?.let { time ->
                    item {
                        Text(
                            "Saved numbers from " + android.text.format.DateUtils.formatDateTime(
                                context, time,
                                android.text.format.DateUtils.FORMAT_SHOW_TIME or
                                    (if (android.text.format.DateUtils.isToday(time)) 0
                                     else android.text.format.DateUtils.FORMAT_SHOW_DATE),
                            ),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                attention?.let { waiting ->
                    item {
                        NeedsYou(waiting, savedCopy = savedAt != null, ::open) {
                            navController.navigate(Screen.Alerts.route)
                        }
                    }
                }

                // Quick actions
                item {
                    QuickActionsRow(navController)
                }

                if (appointmentsToday.isNotEmpty()) {
                    item {
                        Text(
                            "Today's Schedule",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                    items(appointmentsToday) { appt ->
                        AppointmentSummaryCard(appt) {
                            navController.navigate(Screen.TicketDetail.go(appt.ticketId))
                        }
                    }
                }

                // My Queue section header
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                "My Queue",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            if (dash.queue.isNotEmpty()) {
                                Text(
                                    "${dash.myOpen} ticket${if (dash.myOpen != 1) "s" else ""}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.outline
                                )
                            }
                        }
                        TextButton(onClick = { navController.navigate(Screen.Tickets.route) }) {
                            Text("All tickets")
                        }
                    }
                }

                if (dash.queue.isEmpty()) {
                    item {
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.padding(32.dp).fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    Icons.Outlined.CheckCircle, null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(48.dp)
                                )
                                Spacer(Modifier.height(8.dp))
                                Text("Queue is clear!", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "No tickets assigned to you",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.outline
                                )
                            }
                        }
                    }
                } else {
                    items(dash.queue.take(5), key = { it.id }) { ticket ->
                        QueueTicketCard(
                            ticket,
                            session = clock.sessionFor(ticket.id),
                            onToggleClock = {
                                val running = clock.sessionFor(ticket.id)?.running == true
                                if (running) WorkClock.pause(ticket.id)
                                else WorkClock.start(ticket.id, ticket.number, ticket.subject, ticket.client)
                            },
                        ) {
                            navController.navigate(Screen.TicketDetail.go(ticket.id))
                        }
                    }
                }

                // Everyone's figures, below what is waiting on this technician.
                item {
                    Column(Modifier.padding(top = 4.dp)) {
                        Text("Company", style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(8.dp))
                        val pulse = buildList {
                            add(PulseChip(dash.allOpen, "open", false) { open(TicketPreset.ALL_OPEN) })
                            if (dash.overdue > 0) add(PulseChip(dash.overdue, "overdue", false) { open(TicketPreset.ALL_OVERDUE) })
                            if ((dash.dueToday ?: 0) > 0) add(PulseChip(dash.dueToday!!, "due today", false) { open(TicketPreset.ALL_TODAY) })
                            if ((dash.onsiteOpen ?: 0) > 0) add(PulseChip(dash.onsiteOpen!!, "on-site", false) { open(TicketPreset.ALL_ONSITE) })
                        }
                        @OptIn(ExperimentalLayoutApi::class)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            pulse.forEach { PulseChipView(it) }
                        }
                    }
                }
            }
            }
        }
    }
}

/** What is waiting on this technician, each row opening its list. */
@Composable
private fun NeedsYou(
    attention: Attention,
    savedCopy: Boolean,
    open: (TicketPreset) -> Unit,
    openAlerts: () -> Unit,
) {
    fun Count.shown() = (this as? Count.Known)?.value?.takeIf { it > 0 }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        attention.myOverdue.shown()?.let {
            NeedRow(it, "of my tickets overdue", Icons.Outlined.Warning, true) { open(TicketPreset.MY_OVERDUE) }
        }
        attention.myToday.shown()?.let {
            NeedRow(it, "of my tickets due today", Icons.Outlined.Today, false) { open(TicketPreset.MY_TODAY) }
        }
        attention.unassigned.shown()?.let {
            NeedRow(it, "unassigned", Icons.Outlined.PersonOff, false) { open(TicketPreset.UNASSIGNED) }
        }
        attention.alerts.shown()?.let {
            NeedRow(it, if (it == 1) "new alert" else "new alerts", Icons.Outlined.NotificationsActive, true, openAlerts)
        }
        val quiet = when {
            attention.allClear -> "Nothing is waiting on you."
            // Offline, the "Saved numbers from" line says enough; pulling down cannot help.
            attention.incomplete && !savedCopy -> "Some numbers couldn't be loaded. Pull down to try again."
            else -> null
        }
        quiet?.let {
            Text(it, style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun NeedRow(
    value: Int,
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    urgent: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = if (urgent) MaterialTheme.colorScheme.errorContainer
                else MaterialTheme.colorScheme.surfaceVariant,
        contentColor = if (urgent) MaterialTheme.colorScheme.onErrorContainer
                       else MaterialTheme.colorScheme.onSurfaceVariant,
    ) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, Modifier.size(22.dp))
            Spacer(Modifier.width(12.dp))
            Text(value.toString(), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Spacer(Modifier.width(10.dp))
            Text(label, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            Icon(Icons.Outlined.ChevronRight, null)
        }
    }
}

private data class PulseChip(val value: Int, val label: String, val urgent: Boolean, val onClick: () -> Unit)

@Composable
private fun PulseChipView(chip: PulseChip) {
    Surface(
        onClick = chip.onClick,
        shape = MaterialTheme.shapes.large,
        color = if (chip.urgent) MaterialTheme.colorScheme.errorContainer
                else MaterialTheme.colorScheme.surfaceVariant,
        contentColor = if (chip.urgent) MaterialTheme.colorScheme.onErrorContainer
                       else MaterialTheme.colorScheme.onSurfaceVariant,
    ) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(chip.value.toString(), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.width(5.dp))
            Text(chip.label, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun QuickActionsRow(navController: NavController) {
    val glowColor = MaterialTheme.colorScheme.primary
    val gradient = Brush.linearGradient(
        listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.inversePrimary),
        start = Offset.Zero,
        end = Offset.Infinite
    )
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Surface(
            onClick = { navController.navigate(Screen.CreateTicket.go()) },
            modifier = Modifier
                .weight(1f)
                .pressScale()
                .shadow(
                    elevation = 10.dp,
                    shape = MaterialTheme.shapes.extraLarge,
                    ambientColor = glowColor,
                    spotColor = glowColor
                ),
            shape = MaterialTheme.shapes.extraLarge,
            color = Color.Transparent
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(gradient)
                    .padding(vertical = 12.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Outlined.Add, null, tint = Color.White, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text(
                    "Ticket",
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold,
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
        OutlinedButton(
            onClick = { navController.navigate(Screen.ScanBarcode.route) },
            modifier = Modifier.weight(1f).pressScale(),
            shape = MaterialTheme.shapes.extraLarge,
            contentPadding = PaddingValues(vertical = 12.dp, horizontal = 12.dp)
        ) {
            Icon(Icons.Outlined.QrCodeScanner, null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(4.dp))
            Text("Scan", style = MaterialTheme.typography.labelLarge)
        }
        OutlinedButton(
            onClick = { navController.navigate(Screen.Search.route) },
            modifier = Modifier.weight(1f).pressScale(),
            shape = MaterialTheme.shapes.extraLarge,
            contentPadding = PaddingValues(vertical = 12.dp, horizontal = 12.dp)
        ) {
            Icon(Icons.Outlined.Search, null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(4.dp))
            Text("Search", style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun AppointmentSummaryCard(appt: Appointment, onClick: () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth(), onClick = onClick) {
        Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(
                if (appt.onsite) Icons.Outlined.LocationOn else Icons.Outlined.VideoCall,
                null, modifier = Modifier.size(20.dp),
                tint = MaterialTheme.colorScheme.tertiary
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                appt.schedule?.let {
                    Text(fmtDate(it), style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.tertiary, fontWeight = FontWeight.SemiBold)
                }
                Text(appt.subject, style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                appt.client?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.outline)
                }
            }
            Icon(Icons.Outlined.ChevronRight, null, tint = MaterialTheme.colorScheme.outline)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QueueTicketCard(
    ticket: TicketSummary,
    session: WorkSession?,
    onToggleClock: () -> Unit,
    onClick: () -> Unit,
) {
    val priorityColor = MaterialTheme.statusColors.forPriority(ticket.priority)
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val overdue = isOverdue(false, ticket.dueAt, ticket.resolvedAt,
        java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.US).format(java.util.Date()))
    Card(modifier = Modifier.fillMaxWidth(), onClick = onClick) {
        // The bar is drawn behind the row so it follows the card height at any text size.
        Row(
            modifier = Modifier
                .padding(16.dp)
                .drawBehind {
                    val width = 4.dp.toPx()
                    drawRoundRect(
                        color = priorityColor,
                        topLeft = Offset(if (layoutDirection == LayoutDirection.Ltr) 0f else size.width - width, 0f),
                        size = Size(width, size.height),
                        cornerRadius = CornerRadius(width / 2),
                    )
                }
                .then(
                    ticket.priority?.takeIf { it.isNotBlank() }
                        ?.let { Modifier.semantics { contentDescription = "Priority $it" } } ?: Modifier
                )
                .padding(start = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    listOfNotNull("#${ticket.number}", ticket.status?.takeIf { it.isNotBlank() }).joinToString(" · "),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                Spacer(Modifier.height(4.dp))
                Text(ticket.subject, style = MaterialTheme.typography.titleSmall,
                    maxLines = 3, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (!ticket.client.isNullOrBlank()) {
                        Text(ticket.client, style = MaterialTheme.typography.bodySmall, color = muted)
                    }
                    ticket.dueAt?.takeIf { it.isNotBlank() }?.let { due ->
                        Text(
                            (if (overdue) "Overdue " else "Due ") + fmtDate(due),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = if (overdue) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (overdue) MaterialTheme.colorScheme.error else muted,
                        )
                    }
                }
            }
            Spacer(Modifier.width(8.dp))
            val running = session?.running == true
            FilledTonalIconButton(onClick = onToggleClock) {
                Icon(
                    if (running) Icons.Outlined.PauseCircle else Icons.Outlined.PlayCircle,
                    contentDescription = if (running) "Pause timer on #${ticket.number}"
                                         else "Start timer on #${ticket.number}",
                )
            }
        }
    }
}
