package com.foleyit.itflow.ui.screens.appointments

import com.foleyit.itflow.ui.util.joinPresent
import com.foleyit.itflow.ui.components.RivetHeader
import com.foleyit.itflow.ui.components.RivetChip
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.Dialog
import com.foleyit.itflow.ui.components.RivetTextField
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.shape.CircleShape
import com.foleyit.itflow.ui.screens.dashboard.timeOfDay
import com.foleyit.itflow.ui.components.SecondaryButton
import com.foleyit.itflow.ui.components.PrimaryButton
import com.foleyit.itflow.ui.components.toneForPriority
import com.foleyit.itflow.ui.components.Tone
import com.foleyit.itflow.ui.components.RivetPill
import com.foleyit.itflow.ui.components.RivetBadge
import com.foleyit.itflow.ui.components.RivetCard
import androidx.compose.foundation.horizontalScroll
import com.foleyit.itflow.ui.components.HeaderChip
import com.foleyit.itflow.ui.components.RootHeader
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import com.foleyit.itflow.ui.util.addAppointmentToCalendar
import com.foleyit.itflow.ui.util.fmtDate
import com.foleyit.itflow.ui.util.userMessage
import com.foleyit.itflow.data.api.ApiClient
import com.foleyit.itflow.data.api.Appointment
import com.foleyit.itflow.data.api.CreateAppointmentRequest
import com.foleyit.itflow.data.api.TicketSummary
import com.foleyit.itflow.ui.components.EmptyScreen
import com.foleyit.itflow.ui.components.ErrorScreen
import com.foleyit.itflow.ui.components.LoadingScreen
import com.foleyit.itflow.ui.components.pressScale
import com.foleyit.itflow.ui.theme.forPriority
import com.foleyit.itflow.ui.theme.statusColors
import com.foleyit.itflow.ui.navigation.Screen
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppointmentsScreen(navController: NavController) {
    var when_ by remember { mutableStateOf("future") }
    var mineOnly by remember { mutableStateOf(false) }
    var state by remember { mutableStateOf<Result<List<Appointment>>?>(null) }
    var showAdd by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }

    fun load() {
        scope.launch {
            state = runCatching { ApiClient.service().getAppointments(when_, if (mineOnly) 1 else 0) }
        }
    }
    LaunchedEffect(when_, mineOnly) { load() }

    if (showAdd) {
        AddAppointmentSheet(
            onDismiss = { showAdd = false },
            onCreate = { ticketId, start, end, onsite, notes ->
                scope.launch {
                    runCatching {
                        ApiClient.service().createAppointment(
                            CreateAppointmentRequest(ticketId, start, end, onsite, notes)
                        )
                    }.onSuccess {
                        load()
                        snackbar.showSnackbar("Appointment added")
                    }.onFailure {
                        snackbar.showSnackbar("Failed to add appointment: ${userMessage(it)}")
                    }
                }
                showAdd = false
            }
        )
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showAdd = true },
                // Named explicitly: the extended button's label is not exposed on its own.
                modifier = Modifier.pressScale(0.90f).semantics { contentDescription = "Add Appointment" },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shape = CircleShape,
                icon = { Icon(Icons.Outlined.Add, null) },
                text = { Text("Add Appointment") },
            )
        }
    ) { scaffoldPadding ->
    Column(Modifier.fillMaxSize().padding(bottom = scaffoldPadding.calculateBottomPadding())) {
        RootHeader("Appointments") {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("past" to "Past", "today" to "Today", "future" to "Upcoming").forEach { (key, label) ->
                    HeaderChip(label, when_ == key) { when_ = key }
                }
                HeaderChip("Mine", mineOnly) { mineOnly = !mineOnly }
            }
        }

        when {
            state == null -> LoadingScreen()
            state!!.isFailure -> ErrorScreen(userMessage(state!!.exceptionOrNull()!!), onRetry = ::load)
            else -> {
                val appts = state!!.getOrThrow()
                if (appts.isEmpty()) {
                    EmptyScreen(
                        message = when {
                            mineOnly && when_ == "today" -> "No appointments scheduled for you today"
                            when_ == "today" -> "No appointments scheduled today"
                            when_ == "past" -> "No past appointments"
                            else -> "No upcoming appointments"
                        },
                        icon = Icons.Outlined.CalendarMonth
                    )
                } else {
                    LazyColumn(
                        // bottom inset keeps the last card clear of the floating + button
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 88.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(appts) { appt ->
                            AppointmentCard(appt) {
                                navController.navigate(Screen.TicketDetail.go(appt.ticketId))
                            }
                        }
                    }
                }
            }
        }
    }
    }
}

@Composable
private fun AppointmentCard(appt: Appointment, onClick: () -> Unit) {
    val ctx = LocalContext.current
    val fullAddress = listOfNotNull(appt.address, appt.city, appt.state).joinToString(", ")
    RivetCard(onClick = onClick) {
        Row(verticalAlignment = Alignment.Top) {
            val time = appt.schedule?.let { timeOfDay(it) }
            RivetBadge(toneForPriority(appt.priority)) {
                if (time != null) Text(time)
                else Icon(if (appt.onsite) Icons.Outlined.LocationOn else Icons.Outlined.VideoCall, null)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(appt.subject, style = MaterialTheme.typography.titleSmall)
                val muted = MaterialTheme.colorScheme.onSurfaceVariant
                Text(
                    listOfNotNull(appt.client, if (appt.onsite) "Onsite visit" else "Remote", appt.assignedTo)
                        .filter { it.isNotBlank() }.joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall, color = muted,
                )
                appt.schedule?.let { schedule ->
                    Text(
                        fmtDate(schedule) + (appt.scheduleEnd?.let { " – ${fmtDate(it)}" } ?: ""),
                        style = MaterialTheme.typography.bodySmall, color = muted,
                    )
                }
                appt.notes?.takeIf { it.isNotBlank() }?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = muted, maxLines = 2)
                }
                if (appt.address != null) {
                    Text(fullAddress, style = MaterialTheme.typography.bodySmall, color = muted)
                }
            }
            appt.status?.let { RivetPill(it, Tone.Gray) }
        }
        if (appt.contactPhone != null || appt.address != null) {
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                appt.contactPhone?.let { phone ->
                    SecondaryButton("Call", {
                        ctx.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phone")))
                    }, Modifier.weight(1f), Icons.Outlined.Phone)
                }
                appt.address?.let {
                    SecondaryButton("Drive", {
                        ctx.startActivity(Intent(
                            Intent.ACTION_VIEW,
                            Uri.parse("https://www.google.com/maps/search/?api=1&query=" + Uri.encode(fullAddress))
                        ))
                    }, Modifier.weight(1f), Icons.Outlined.Directions)
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
            TextButton(onClick = onClick) { Text("#${appt.number}") }
            if (appt.schedule != null) {
                TextButton(onClick = { addAppointmentToCalendar(ctx, appt) }) { Text("Add to Calendar") }
            }
        }
    }
}

private val sqlDateTimeFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:00", Locale.US)
private val displayDateFormat = SimpleDateFormat("EEE, MMM d", Locale.US)
private val displayTimeFormat = SimpleDateFormat("h:mm a", Locale.US)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddAppointmentSheet(
    onDismiss: () -> Unit,
    onCreate: (ticketId: Int, start: String, end: String?, onsite: Boolean, notes: String) -> Unit
) {
    val ctx = LocalContext.current
    var ticketSearch by remember { mutableStateOf("") }
    var tickets by remember { mutableStateOf<List<TicketSummary>>(emptyList()) }
    var selectedTicket by remember { mutableStateOf<TicketSummary?>(null) }
    var onsite by remember { mutableStateOf(true) }
    var notes by remember { mutableStateOf("") }
    var hasEnd by remember { mutableStateOf(false) }

    val startCal = remember { Calendar.getInstance().apply { add(Calendar.DAY_OF_MONTH, 1); set(Calendar.MINUTE, 0) } }
    var startMillis by remember { mutableLongStateOf(startCal.timeInMillis) }
    var endMillis by remember { mutableLongStateOf(startCal.timeInMillis + 60 * 60 * 1000) }

    LaunchedEffect(ticketSearch) {
        if (selectedTicket != null) return@LaunchedEffect
        delay(300)
        tickets = runCatching {
            ApiClient.service().getTickets(status = "open", search = ticketSearch).data
        }.getOrDefault(emptyList())
    }

    fun pickDateTime(initial: Long, onPicked: (Long) -> Unit) {
        val cal = Calendar.getInstance().apply { timeInMillis = initial }
        DatePickerDialog(ctx, { _, y, m, d ->
            cal.set(y, m, d)
            TimePickerDialog(ctx, { _, h, min ->
                cal.set(Calendar.HOUR_OF_DAY, h)
                cal.set(Calendar.MINUTE, min)
                onPicked(cal.timeInMillis)
            }, cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE), false).show()
        }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show()
    }

    // A full screen over the list, so Back and the header arrow both just close it.
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        // A dialog has its own window: ask for light status bar icons over the dark header there too.
        val view = androidx.compose.ui.platform.LocalView.current
        SideEffect {
            (view.parent as? androidx.compose.ui.window.DialogWindowProvider)?.window?.let { window ->
                androidx.core.view.WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = false
            }
        }
        Scaffold(topBar = { RivetHeader("New Appointment", onBack = onDismiss) }) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).imePadding().padding(horizontal = 16.dp).verticalScroll(rememberScrollState())
        ) {
            Spacer(Modifier.height(16.dp))

            if (selectedTicket == null) {
                RivetTextField(
                    value = ticketSearch,
                    onValueChange = { ticketSearch = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = "Ticket",
                    placeholder = "Search open tickets…",
                    singleLine = true,
                )
                Spacer(Modifier.height(6.dp))
                tickets.take(8).forEach { t ->
                    Surface(
                        onClick = { selectedTicket = t },
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp)
                    ) {
                        Column(Modifier.padding(12.dp)) {
                            Text(t.subject, fontWeight = FontWeight.Medium, style = MaterialTheme.typography.bodyMedium)
                            Text(joinPresent("#${t.number}", t.client), style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.outline)
                        }
                    }
                }
            } else {
                FieldLabel("Ticket")
                RivetCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("#${selectedTicket!!.number} ${selectedTicket!!.subject}")
                            selectedTicket!!.client?.let {
                                Text(it, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        TextButton(onClick = { selectedTicket = null; ticketSearch = "" }) { Text("Change ticket") }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
            FieldLabel("Start")
            PickerField("${displayDateFormat.format(startMillis)} · ${displayTimeFormat.format(startMillis)}", Icons.Outlined.CalendarMonth) {
                pickDateTime(startMillis) { picked -> startMillis = picked; if (endMillis <= startMillis) endMillis = startMillis + 60 * 60 * 1000 }
            }

            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = hasEnd, onCheckedChange = { hasEnd = it })
                Text("Set an end time")
            }
            if (hasEnd) {
                PickerField("${displayDateFormat.format(endMillis)} · ${displayTimeFormat.format(endMillis)}", Icons.Outlined.Schedule) {
                    pickDateTime(endMillis) { picked -> endMillis = picked }
                }
            }

            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                RivetChip("Onsite visit", onsite, { onsite = true })
                RivetChip("Remote", !onsite, { onsite = false })
            }

            Spacer(Modifier.height(12.dp))
            RivetTextField(
                value = notes,
                onValueChange = { notes = it },
                label = "Notes",
                modifier = Modifier.fillMaxWidth(),
                minLines = 2,
                maxLines = 4,
            )

            Spacer(Modifier.height(16.dp))
            PrimaryButton(
                "Create",
                onClick = {
                    selectedTicket?.let { t ->
                        onCreate(
                            t.id,
                            sqlDateTimeFormat.format(startMillis),
                            if (hasEnd) sqlDateTimeFormat.format(endMillis) else null,
                            onsite,
                            notes
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = selectedTicket != null,
            )
            Spacer(Modifier.height(8.dp))
            SecondaryButton("Cancel", onDismiss, Modifier.fillMaxWidth())
            Spacer(Modifier.height(16.dp))
        }
        }
    }
}

@Composable
private fun FieldLabel(text: String) {
    Text(text, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Spacer(Modifier.height(6.dp))
}

/** A field that opens a date or time picker. */
@Composable
private fun PickerField(value: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    RivetCard(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(value, Modifier.weight(1f))
            Icon(icon, "Change", Modifier.size(20.dp))
        }
    }
}
