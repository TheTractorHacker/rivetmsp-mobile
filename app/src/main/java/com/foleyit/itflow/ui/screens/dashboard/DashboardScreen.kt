package com.foleyit.itflow.ui.screens.dashboard

import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import com.foleyit.itflow.ui.screens.tickets.TicketPreset
import androidx.compose.ui.text.style.TextOverflow
import com.foleyit.itflow.ui.screens.tickets.isOverdue
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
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
import com.foleyit.itflow.ui.components.ActionTile
import com.foleyit.itflow.ui.components.LocalRootChrome
import com.foleyit.itflow.ui.components.RivetBadge
import com.foleyit.itflow.ui.components.RivetCard
import com.foleyit.itflow.ui.components.RivetTicketCard
import com.foleyit.itflow.ui.components.RootHeader
import com.foleyit.itflow.ui.components.StatTile
import com.foleyit.itflow.ui.components.Tone
import com.foleyit.itflow.ui.theme.brand
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import com.foleyit.itflow.ui.navigation.Screen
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

    val chrome = LocalRootChrome.current
    val dash = state?.getOrNull()
    if (dash == null) {
        Column(Modifier.fillMaxSize()) {
            RootHeader()
            val failure = state?.exceptionOrNull()
            if (failure == null) LoadingScreen() else ErrorScreen(userMessage(failure), onRetry = ::load)
        }
        return
    }
    val greeting = greetingFor(Calendar.getInstance().get(Calendar.HOUR_OF_DAY), chrome.userName)

    @OptIn(ExperimentalMaterial3Api::class)
    Box(Modifier.fillMaxSize()) {
        PullToRefreshBox(
            isRefreshing = refreshing,
            onRefresh = { scope.launch { refreshing = true; loadAll(); refreshing = false } },
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    RootHeader {
                        Text(greeting, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                        Text(
                            if (dash.unread > 0) "${dash.unread} unread notification${if (dash.unread != 1) "s" else ""}"
                            else "All caught up",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.brand.headerMuted,
                        )
                        savedAt?.let { time ->
                            Text(
                                "Saved numbers from " + android.text.format.DateUtils.formatDateTime(
                                    context, time,
                                    android.text.format.DateUtils.FORMAT_SHOW_TIME or
                                        (if (android.text.format.DateUtils.isToday(time)) 0
                                         else android.text.format.DateUtils.FORMAT_SHOW_DATE),
                                ),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.brand.headerMuted,
                            )
                        }
                        HeaderNumbers(attention, dash.allOpen, savedCopy = savedAt != null, ::open) {
                            navController.navigate(Screen.Alerts.route)
                        }
                    }
                }

                item { QuickActionsRow(navController, Modifier.padding(horizontal = 16.dp)) }

                if (appointmentsToday.isNotEmpty()) {
                    item { SectionTitle("Today's Schedule") }
                    items(appointmentsToday) { appt ->
                        AppointmentSummaryCard(appt) {
                            navController.navigate(Screen.TicketDetail.go(appt.ticketId))
                        }
                    }
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("My Queue", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            if (dash.queue.isNotEmpty()) {
                                Text(
                                    "${dash.myOpen} ticket${if (dash.myOpen != 1) "s" else ""}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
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
                        RivetCard(Modifier.padding(horizontal = 16.dp)) {
                            Column(Modifier.padding(16.dp).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(Icons.Outlined.CheckCircle, null, tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(48.dp))
                                Spacer(Modifier.height(8.dp))
                                Text("Queue is clear!", style = MaterialTheme.typography.titleSmall)
                                Text("No tickets assigned to you", style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                item { SectionTitle("Company") }
                item {
                    val pulse = buildList {
                        add(Triple(dash.allOpen, "open", TicketPreset.ALL_OPEN))
                        if (dash.overdue > 0) add(Triple(dash.overdue, "overdue", TicketPreset.ALL_OVERDUE))
                        if ((dash.dueToday ?: 0) > 0) add(Triple(dash.dueToday!!, "due today", TicketPreset.ALL_TODAY))
                        if ((dash.onsiteOpen ?: 0) > 0) add(Triple(dash.onsiteOpen!!, "on-site", TicketPreset.ALL_ONSITE))
                    }
                    Row(
                        Modifier.padding(horizontal = 16.dp).height(IntrinsicSize.Min),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        pulse.forEach { (value, label, preset) ->
                            StatTile(value.toString(), label, onHeader = false, modifier = Modifier.weight(1f).fillMaxHeight(),
                                alert = preset == TicketPreset.ALL_OVERDUE) { open(preset) }
                        }
                    }
                }
            }
        }
        // Keeps the status bar dark once the header has scrolled away.
        Box(Modifier.fillMaxWidth().windowInsetsTopHeight(WindowInsets.statusBars).background(MaterialTheme.brand.header))
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp))
}

/** What is waiting on this technician, each number opening its list. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HeaderNumbers(
    attention: Attention?,
    allOpen: Int,
    savedCopy: Boolean,
    open: (TicketPreset) -> Unit,
    openAlerts: () -> Unit,
) {
    if (attention == null) return
    fun Count.shown() = (this as? Count.Known)?.value?.takeIf { it > 0 }
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        maxItemsInEachRow = 3,
    ) {
        val tile = Modifier.weight(1f)
        attention.myOverdue.shown()?.let {
            StatTile("$it", "My overdue", true, tile, alert = true) { open(TicketPreset.MY_OVERDUE) }
        }
        attention.myToday.shown()?.let {
            StatTile("$it", "Due today", true, tile) { open(TicketPreset.MY_TODAY) }
        }
        attention.unassigned.shown()?.let {
            StatTile("$it", "Unassigned", true, tile) { open(TicketPreset.UNASSIGNED) }
        }
        attention.alerts.shown()?.let {
            StatTile("$it", if (it == 1) "New alert" else "New alerts", true, tile, alert = true, onClick = openAlerts)
        }
        StatTile("$allOpen", "Open", true, tile) { open(TicketPreset.ALL_OPEN) }
    }
    val quiet = when {
        attention.allClear -> "Nothing is waiting on you."
        // Offline, the "Saved numbers from" line says enough; pulling down cannot help.
        attention.incomplete && !savedCopy -> "Some numbers couldn't be loaded. Pull down to try again."
        else -> null
    }
    quiet?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.brand.headerMuted) }
}

@Composable
private fun QuickActionsRow(navController: NavController, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        val tile = Modifier.weight(1f).pressScale()
        ActionTile(Icons.Outlined.Add, "Ticket", { navController.navigate(Screen.CreateTicket.go()) }, tile)
        ActionTile(Icons.Outlined.QrCodeScanner, "Scan", { navController.navigate(Screen.ScanBarcode.route) }, tile)
        ActionTile(Icons.Outlined.Search, "Search", { navController.navigate(Screen.Search.route) }, tile)
        ActionTile(Icons.AutoMirrored.Outlined.MenuBook, "KB", { navController.navigate(Screen.KnowledgeBase.route) }, tile)
    }
}

@Composable
private fun AppointmentSummaryCard(appt: Appointment, onClick: () -> Unit) {
    RivetCard(Modifier.padding(horizontal = 16.dp), onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            val time = appt.schedule?.let { timeOfDay(it) }
            RivetBadge(Tone.Blue) {
                if (time != null) Text(time)
                else Icon(if (appt.onsite) Icons.Outlined.LocationOn else Icons.Outlined.VideoCall, null)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(appt.subject, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(
                    listOfNotNull(appt.client, if (appt.onsite) "On-site" else "Remote").joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                appt.schedule?.let {
                    Text(fmtDate(it), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Icon(Icons.Outlined.ChevronRight, null, tint = MaterialTheme.colorScheme.outline)
        }
    }
}

@Composable
private fun QueueTicketCard(
    ticket: TicketSummary,
    session: WorkSession?,
    onToggleClock: () -> Unit,
    onClick: () -> Unit,
) {
    val overdue = isOverdue(false, ticket.dueAt, ticket.resolvedAt,
        java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.US).format(java.util.Date()))
    val running = session?.running == true
    RivetTicketCard(
        number = "${ticket.number}",
        subject = ticket.subject,
        detail = listOfNotNull(ticket.client, ticket.status).filter { it.isNotBlank() }.joinToString(" · "),
        due = ticket.dueAt?.takeIf { it.isNotBlank() }?.let { (if (overdue) "Overdue " else "Due ") + fmtDate(it) },
        overdue = overdue,
        priority = ticket.priority,
        onClick = onClick,
        modifier = Modifier.padding(horizontal = 16.dp),
    ) {
        FilledTonalIconButton(onClick = onToggleClock) {
            Icon(
                if (running) Icons.Outlined.PauseCircle else Icons.Outlined.PlayCircle,
                contentDescription = if (running) "Pause timer on #${ticket.number}"
                                     else "Start timer on #${ticket.number}",
            )
        }
    }
}
