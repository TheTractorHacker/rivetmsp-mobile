package com.foleyit.itflow.ui.screens.tickets

import androidx.compose.material3.minimumInteractiveComponentSize
import com.foleyit.itflow.ui.components.ActionTile
import com.foleyit.itflow.ui.components.KeyValue
import com.foleyit.itflow.ui.components.KeyValueCard
import com.foleyit.itflow.ui.components.PrimaryButton
import com.foleyit.itflow.ui.components.RivetCard
import com.foleyit.itflow.ui.components.RivetHeader
import com.foleyit.itflow.ui.components.RivetPill
import com.foleyit.itflow.ui.components.SecondaryButton
import com.foleyit.itflow.ui.components.StatusBarScrim
import com.foleyit.itflow.ui.components.Tone
import com.foleyit.itflow.ui.components.toneForPriority
import com.foleyit.itflow.ui.theme.brand
import androidx.compose.foundation.shape.RoundedCornerShape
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

fun stripHtml(html: String?): String {
    if (html.isNullOrBlank()) return ""
    return Html.fromHtml(html, Html.FROM_HTML_MODE_COMPACT).toString().trim()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TicketDetailScreen(id: Int, navController: NavController) {
    var state by remember { mutableStateOf<Result<TicketDetail>?>(null) }
    var statuses by remember { mutableStateOf<List<TicketStatus>>(emptyList()) }
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }

    // Timer: the clock is app-wide (see WorkClock) so it keeps running when leaving this screen.
    val context = androidx.compose.ui.platform.LocalContext.current
    LaunchedEffect(Unit) { WorkClock.attach(context) }
    val clock by WorkClock.state.collectAsState()
    val session = clock.sessionFor(id)
    val timerRunning = session?.running == true
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(timerRunning) {
        while (timerRunning) { now = System.currentTimeMillis(); delay(1000) }
        now = System.currentTimeMillis()
    }
    val elapsedMs = session?.elapsedMs(now) ?: 0L

    // Sheets
    var showReply by rememberSaveable { mutableStateOf(false) }
    // The unsent reply lives here so a failed send or a swiped-away sheet does not lose it. Who it
    // is for is kept with the text: a client reply must not come back as an internal note.
    var replyDraft by rememberSaveable { mutableStateOf("") }
    var replyPublic by rememberSaveable { mutableStateOf(false) }
    var replyOnsite by rememberSaveable { mutableStateOf(false) }
    var replyStatusId by rememberSaveable { mutableStateOf<Int?>(null) }
    // Also kept on the phone, so it survives the app being closed by a call or a restart.
    val prefs = (LocalContext.current.applicationContext as ITFlowApplication).prefs
    var draftOwner by remember(id) { mutableStateOf<String?>(null) }
    LaunchedEffect(id) {
        val owner = prefs.replyDraftOwner() ?: return@LaunchedEffect
        if (replyDraft.isEmpty()) prefs.loadReplyDraft(owner, id)?.let {
            replyDraft = it.text
            replyPublic = it.isPublic
            replyOnsite = it.onsite
            replyStatusId = it.statusId
        }
        draftOwner = owner
    }
    LaunchedEffect(draftOwner, replyDraft, replyPublic, replyOnsite, replyStatusId) {
        draftOwner?.let { prefs.saveReplyDraft(it, id, ReplyDraft(replyDraft, replyPublic, replyOnsite, replyStatusId)) }
    }
    fun clearReplyDraft() {
        // Removed here too: the screen may be gone before the effect above runs again.
        draftOwner?.let { prefs.saveReplyDraft(it, id, null) }
        replyDraft = ""
        replyPublic = false
        replyOnsite = false
        replyStatusId = null
    }
    var replySending by remember { mutableStateOf(false) }
    var replyError by remember { mutableStateOf<String?>(null) }
    var showStatusPicker by rememberSaveable { mutableStateOf(false) }
    var showAddWorksheet by rememberSaveable { mutableStateOf(false) }
    var showAddOuttake by rememberSaveable { mutableStateOf(false) }
    var showResolveConfirm by rememberSaveable { mutableStateOf(false) }
    var charges by remember { mutableStateOf<ChargesResponse?>(null) }
    var worksheets by remember { mutableStateOf<List<WorksheetSummary>>(emptyList()) }
    var outtakes by remember { mutableStateOf<List<OuttakeSummary>>(emptyList()) }
    // A failed charges/worksheets/forms request must not read as "No charges on this ticket."
    var sectionsFailed by remember { mutableStateOf(false) }
    var refresh by remember { mutableIntStateOf(0) }

    val timerDisplay = formatClock(elapsedMs)
    val timeWorkedString = timeWorkedField(elapsedMs)

    fun load() {
        scope.launch {
            state = runCatching { ApiClient.service().getTicket(id) }
            val chargesResult = runCatching { ApiClient.service().getTicketCharges(id) }
            val worksheetsResult = runCatching { ApiClient.service().getTicketWorksheets(id) }
            val outtakesResult = runCatching { ApiClient.service().getTicketOuttakes(id) }
            charges = chargesResult.getOrNull()
            worksheets = worksheetsResult.getOrDefault(emptyList())
            outtakes = outtakesResult.getOrDefault(emptyList())
            sectionsFailed = chargesResult.isFailure || worksheetsResult.isFailure || outtakesResult.isFailure
            if (statuses.isEmpty()) {
                statuses = runCatching { ApiClient.service().getTicketStatuses() }.getOrDefault(emptyList())
            }
        }
    }
    LaunchedEffect(refresh) { load() }
    // "Stop and log time" on the clock bar lands here with the reply sheet ready, time prefilled.
    LaunchedEffect(clock.logRequestFor) {
        if (WorkClock.consumeLogRequest(id)) showReply = true
    }

    // Reload whenever this screen comes back to the foreground — e.g. returning from signing a
    // worksheet/outtake or the fill-worksheet screen, none of which otherwise trigger a refresh.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) load()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    if (showAddWorksheet) {
        SelectTemplateSheet(
            title = "New Worksheet",
            onDismiss = { showAddWorksheet = false },
            onCreate = { templateId ->
                scope.launch {
                    runCatching {
                        ApiClient.service().createWorksheet(id, CreateWorksheetRequest(templateId, 0))
                    }.onSuccess { ws ->
                        load()
                        ws["id"]?.let { wsId -> navController.navigate(Screen.FillWorksheet.go(wsId)) }
                    }.onFailure {
                        snackbar.showSnackbar("Failed to create worksheet: ${userMessage(it)}")
                    }
                }
                showAddWorksheet = false
            }
        )
    }

    if (showAddOuttake) {
        OuttakeSheet(
            onDismiss = { showAddOuttake = false },
            onCreate = {
                scope.launch {
                    runCatching {
                        ApiClient.service().createOuttake(id, CreateWorksheetRequest())
                    }.onSuccess { form ->
                        load()
                        form["id"]?.let { formId -> navController.navigate(Screen.OuttakeSign.go(formId)) }
                    }.onFailure {
                        snackbar.showSnackbar("Failed to create outtake form: ${userMessage(it)}")
                    }
                }
                showAddOuttake = false
            }
        )
    }

    if (showReply) {
        ReplySheet(
            draft = replyDraft,
            onDraftChange = { replyDraft = it; replyError = null },
            sending = replySending,
            error = replyError,
            defaultTimeWorked = timeWorkedString,
            statuses = statuses,
            isPublic = replyPublic,
            onPublicChange = { replyPublic = it },
            onsite = replyOnsite,
            onOnsiteChange = { replyOnsite = it },
            selectedStatusId = replyStatusId,
            onStatusChange = { replyStatusId = it },
            onDiscard = { clearReplyDraft(); replyError = null },
            onDismiss = {
                showReply = false
                replyError = null
                // With nothing typed there is no draft, so the next one starts as an internal note.
                if (replyDraft.isBlank() && !replySending) clearReplyDraft()
            },
            onSubmit = { reply, type, timeWorked, onsite, statusId ->
                replySending = true
                replyError = null
                scope.launch {
                    runCatching {
                        ApiClient.service().addReply(id, reply, type = type,
                            timeWorked = timeWorked.ifBlank { null }, onsite = onsite, statusId = statusId)
                    }.onSuccess {
                        replySending = false
                        clearReplyDraft()
                        showReply = false
                        load()
                        WorkClock.stop(id)
                    }.onFailure {
                        replySending = false
                        // A dropped connection can happen after the server saved it, so do not
                        // promise that nothing was sent.
                        val message = if (it is java.io.IOException) {
                            "No connection, so it may not have been sent. Your text is kept. Check the ticket before sending again."
                        } else "Not saved: ${userMessage(it)} Your text is kept."
                        if (showReply) replyError = message else snackbar.showSnackbar(message)
                    }
                }
            }
        )
    }

    // "Closed" is the one status name the backend treats specially (sets resolved/closed
    // timestamps); matched by exact name here to mirror that server-side check.
    val closedStatusId = statuses.firstOrNull { it.name == "Closed" }?.id
    val isResolved = state?.getOrNull()?.status == "Closed"

    if (showResolveConfirm) {
        AlertDialog(
            onDismissRequest = { showResolveConfirm = false },
            title = { Text("Resolve Ticket?") },
            text = { Text("This will mark the ticket as Closed.") },
            confirmButton = {
                TextButton(onClick = {
                    showResolveConfirm = false
                    closedStatusId?.let { csid ->
                        scope.launch {
                            runCatching { ApiClient.service().updateTicketStatus(id, mapOf("status_id" to csid)) }
                                .onSuccess { load(); snackbar.showSnackbar("Ticket resolved") }
                                .onFailure { snackbar.showSnackbar("Failed to resolve ticket: ${userMessage(it)}") }
                        }
                    }
                }) { Text("Resolve") }
            },
            dismissButton = {
                TextButton(onClick = { showResolveConfirm = false }) { Text("Cancel") }
            }
        )
    }

    if (showStatusPicker && statuses.isNotEmpty()) {
        ModalBottomSheet(onDismissRequest = { showStatusPicker = false }, containerColor = MaterialTheme.colorScheme.background) {
            Column(Modifier.padding(16.dp).navigationBarsPadding()) {
                Text("Change Status", style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(12.dp))
                statuses.forEach { s ->
                    val isCurrentStatus = state?.getOrNull()?.status == s.name
                    val statusColor = parseStatusColor(s.color)
                    Surface(
                        onClick = {
                            showStatusPicker = false
                            scope.launch {
                                try {
                                    ApiClient.service().updateTicketStatus(id, mapOf("status_id" to s.id))
                                    load()
                                } catch (e: Exception) {
                                    snackbar.showSnackbar("Failed to update status: ${userMessage(e)}")
                                }
                            }
                        },
                        color = if (isCurrentStatus) MaterialTheme.colorScheme.secondaryContainer
                                else MaterialTheme.colorScheme.background,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                color = statusColor.copy(alpha = 0.15f),
                                shape = MaterialTheme.shapes.extraLarge,
                                modifier = Modifier.size(36.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(statusIcon(s.name), null, Modifier.size(20.dp), tint = statusColor)
                                }
                            }
                            Spacer(Modifier.width(12.dp))
                            Text(s.name, style = MaterialTheme.typography.bodyMedium)
                            if (isCurrentStatus) {
                                Spacer(Modifier.weight(1f))
                                Icon(Icons.Outlined.Check, null, Modifier.size(16.dp),
                                    tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                    HorizontalDivider()
                }
            }
        }
    }

    // A tablet without a dialer or a phone without a mail app must not crash the screen.
    fun openContact(intent: Intent) {
        runCatching { context.startActivity(intent) }
            .onFailure { scope.launch { snackbar.showSnackbar("No app on this device can do that") } }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            Row(
                modifier = Modifier.fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .navigationBarsPadding(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SecondaryButton(
                    "Reply to Client",
                    { replyPublic = replyVisibility(replyDraft, replyPublic, true); showReply = true },
                    Modifier.weight(1f),
                    Icons.Outlined.Forum,
                )
                PrimaryButton(
                    "Add Note",
                    { replyPublic = replyVisibility(replyDraft, replyPublic, false); showReply = true },
                    Modifier.weight(1f),
                    Icons.AutoMirrored.Outlined.StickyNote2,
                )
            }
        }
    ) { padding ->
        val loaded = state?.getOrNull()
        if (loaded == null) {
            Column(Modifier.fillMaxSize().padding(padding)) {
                RivetHeader("Ticket", onBack = { navController.popBackStack() })
                val failure = state?.exceptionOrNull()
                if (failure == null) LoadingScreen() else ErrorScreen(userMessage(failure), onRetry = ::load)
            }
        } else {
            val ticket = loaded
            val overdue = isOverdue(isResolved, ticket.dueAt, ticket.resolvedAt,
                java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.US).format(java.util.Date()))
            val toggleTimer = {
                if (timerRunning) WorkClock.pause(id)
                else WorkClock.start(id, ticket.number, ticket.subject, ticket.client)
                Unit
            }
            Box(Modifier.fillMaxSize().padding(padding)) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        RivetHeader(
                            "Ticket #${ticket.number}",
                            onBack = { navController.popBackStack() },
                            actions = {
                                IconButton(onClick = { navController.navigate(Screen.TicketChat.go(id)) }) {
                                    Icon(Icons.Outlined.Forum, "Live Chat")
                                }
                            },
                        ) {
                            Text(ticket.subject, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            val who = listOfNotNull(ticket.client, ticket.contactName).filter { it.isNotBlank() }
                            if (who.isNotEmpty()) {
                                Text(who.joinToString(" · "), style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.brand.headerMuted)
                            }
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                itemVerticalAlignment = Alignment.CenterVertically) {
                                ticket.status?.let { status ->
                                    Box(
                                        Modifier.clickable(onClickLabel = "Change Status") { showStatusPicker = true }
                                            .minimumInteractiveComponentSize(),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        RivetPill("$status ▾", Tone.Blue)
                                    }
                                }
                                ticket.priority?.takeIf { it.isNotBlank() }?.let { RivetPill(it, toneForPriority(it)) }
                                if (overdue) RivetPill("Overdue", Tone.Red)
                                if (ticket.billable) RivetPill("Billable", Tone.Violet)
                            }
                        }
                    }

                    item {
                        Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            val tile = Modifier.weight(1f)
                            ActionTile(
                                if (timerRunning) Icons.Outlined.PauseCircle else Icons.Outlined.PlayCircle,
                                "Timer", toggleTimer, tile,
                            )
                            ticket.contactPhone?.takeIf { it.isNotBlank() }?.let { phone ->
                                ActionTile(Icons.Outlined.Phone, "Call", {
                                    openContact(Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", phone, null)))
                                }, tile)
                            }
                            ticket.contactEmail?.takeIf { it.isNotBlank() }?.let { email ->
                                ActionTile(Icons.Outlined.Email, "Email", {
                                    openContact(Intent(Intent.ACTION_SENDTO, Uri.fromParts("mailto", email, null)))
                                }, tile)
                            }
                            if (!isResolved && closedStatusId != null) {
                                ActionTile(Icons.Outlined.CheckCircle, "Resolve", { showResolveConfirm = true }, tile)
                            }
                        }
                    }

                    // Timer bar
                    if (session != null) {
                        item {
                            Surface(color = MaterialTheme.brand.header, contentColor = MaterialTheme.brand.onHeader,
                                shape = RoundedCornerShape(18.dp), modifier = Modifier.padding(horizontal = 16.dp)) {
                                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Outlined.Timer, null)
                                    Spacer(Modifier.width(8.dp))
                                    Text(timerDisplay, fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = MaterialTheme.typography.titleLarge.fontSize)
                                    Spacer(Modifier.weight(1f))
                                    val button = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.brand.onHeader)
                                    TextButton(onClick = { WorkClock.stop(id) }, colors = button) { Text("Discard") }
                                    TextButton(onClick = { showReply = true }, colors = button) { Text("Log Time") }
                                }
                            }
                        }
                    }

                    item {
                        val rows = buildList {
                            ticket.assignedTo?.takeIf { it.isNotBlank() }?.let { add(KeyValue("Assigned", it)) }
                            ticket.dueAt?.takeIf { it.isNotBlank() }?.let {
                                add(KeyValue("Due", fmtDate(it), if (overdue) Tone.Red else null))
                            }
                            ticket.createdAt?.let { add(KeyValue("Opened", fmtDate(it))) }
                            ticket.contactPhone?.takeIf { it.isNotBlank() }?.let { phone ->
                                add(KeyValue("Phone", phone, actionLabel = "Call") {
                                    openContact(Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", phone, null)))
                                })
                            }
                            ticket.contactEmail?.takeIf { it.isNotBlank() }?.let { email ->
                                add(KeyValue("Email", email, actionLabel = "Email") {
                                    openContact(Intent(Intent.ACTION_SENDTO, Uri.fromParts("mailto", email, null)))
                                })
                            }
                        }
                        if (rows.isNotEmpty()) Box(Modifier.padding(horizontal = 16.dp)) { KeyValueCard(rows) }
                    }

                    // Description
                    if (!ticket.details.isNullOrBlank()) {
                        item {
                            RivetCard(Modifier.padding(horizontal = 16.dp)) {
                                Text("Description", style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Spacer(Modifier.height(8.dp))
                                Text(stripHtml(ticket.details))
                            }
                        }
                    }

                    if (sectionsFailed) {
                        item {
                            Surface(
                                color = MaterialTheme.colorScheme.errorContainer,
                                shape = RoundedCornerShape(18.dp),
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
                            ) {
                                Row(
                                    Modifier.padding(start = 16.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        "Charges, worksheets or forms couldn't be loaded.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier.weight(1f)
                                    )
                                    TextButton(onClick = { load() }) { Text("Retry") }
                                }
                            }
                        }
                    }

                    // Reply count header
                    if (ticket.replies.isNotEmpty()) {
                        item {
                            Text("${ticket.replies.size} ${if (ticket.replies.size == 1) "reply" else "replies"}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
                        }
                    }

                    // Replies
                    items(ticket.replies) { reply ->
                        Box(Modifier.padding(horizontal = 16.dp)) { ReplyCard(
                            reply, ticketId = id,
                            onDeleted = { refresh++ },
                            onDeleteFailed = { msg ->
                                scope.launch { snackbar.showSnackbar("Failed to delete: $msg") }
                            }
                        ) }
                    }

                    // Charges
                    item {
                        Box(Modifier.padding(horizontal = 16.dp)) { ChargesCard(charges, onSaveCharge = { name, desc, qty, price ->
                            scope.launch {
                                runCatching { ApiClient.service().addCharge(id, AddChargeRequest(name, desc, qty, price)) }
                                    .onSuccess { load() }
                                    .onFailure { snackbar.showSnackbar("Failed to add charge: ${userMessage(it)}") }
                            }
                        }) }
                    }

                    // Worksheets + Outtake Forms (separate sections)
                    item {
                        Box(Modifier.padding(horizontal = 16.dp)) { WorksheetsCard(
                            worksheets = worksheets,
                            outtakes = outtakes,
                            navController = navController,
                            onAddWorksheet = { showAddWorksheet = true },
                            onAddOuttake = { showAddOuttake = true },
                            onDeleteWorksheet = { wsId ->
                                scope.launch {
                                    runCatching { ApiClient.service().deleteWorksheet(wsId) }
                                        .onSuccess { load() }
                                        .onFailure { snackbar.showSnackbar("Failed to delete worksheet: ${userMessage(it)}") }
                                }
                            },
                            onToggleWorksheetComplete = { wsId, completed ->
                                scope.launch {
                                    runCatching { ApiClient.service().completeWorksheet(wsId, CompleteWorksheetRequest(completed)) }
                                        .onSuccess { load() }
                                        .onFailure { snackbar.showSnackbar("Failed to update worksheet: ${userMessage(it)}") }
                                }
                            },
                            onDeleteOuttake = { otId ->
                                scope.launch {
                                    runCatching { ApiClient.service().deleteOuttake(otId) }
                                        .onSuccess { load() }
                                        .onFailure { snackbar.showSnackbar("Failed to delete outtake form: ${userMessage(it)}") }
                                }
                            }
                        ) }
                    }
                }
                StatusBarScrim()
            }
        }
    }
}

/** A saved draft keeps who can see it: a button only chooses for an empty one. */
internal fun replyVisibility(draft: String, current: Boolean, asked: Boolean): Boolean =
    if (draft.isBlank()) asked else current
