package com.foleyit.itflow.ui.screens.alerts

import com.foleyit.itflow.ui.components.RivetCard
import com.foleyit.itflow.ui.components.HeaderChips
import com.foleyit.itflow.ui.components.RivetHeader
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.foleyit.itflow.data.api.AlertActionRequest
import com.foleyit.itflow.data.api.AlertItem
import com.foleyit.itflow.data.api.ApiClient
import com.foleyit.itflow.ui.components.EmptyScreen
import com.foleyit.itflow.ui.components.ErrorScreen
import com.foleyit.itflow.ui.components.LoadingScreen
import com.foleyit.itflow.ui.navigation.Screen
import com.foleyit.itflow.ui.theme.forAlertSeverity
import com.foleyit.itflow.ui.theme.forAlertStatus
import com.foleyit.itflow.ui.theme.statusColors
import kotlinx.coroutines.launch
import com.foleyit.itflow.ui.util.userMessage

private val STATUS_TABS = listOf("new" to "New", "acknowledged" to "Acked", "resolved" to "Resolved", "all" to "All")

@Composable
fun AlertsScreen(navController: NavController) {
    var status by remember { mutableStateOf("new") }
    var state by remember { mutableStateOf<Result<List<AlertItem>>?>(null) }
    val scope = rememberCoroutineScope()

    fun load() {
        scope.launch {
            state = runCatching { ApiClient.service().getAlerts(status = status).data }
        }
    }
    LaunchedEffect(status) { load() }

    fun act(alert: AlertItem, action: String) {
        scope.launch {
            runCatching { ApiClient.service().actOnAlert(AlertActionRequest(alert.source, alert.id, action)) }
            load()
        }
    }

    Column(Modifier.fillMaxSize()) {
        RivetHeader("Alerts", onBack = { navController.popBackStack() }) {
            val tabs = STATUS_TABS.toList()
            HeaderChips(tabs.map { it.second }, tabs.indexOfFirst { it.first == status }) { status = tabs[it].first }
        }

        when {
            state == null -> LoadingScreen()
            state!!.isFailure -> ErrorScreen(userMessage(state!!.exceptionOrNull()!!), onRetry = ::load)
            else -> {
                val alerts = state!!.getOrThrow()
                if (alerts.isEmpty()) {
                    EmptyScreen("No alerts here", Icons.Outlined.CheckCircle)
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(alerts, key = { it.source + it.id }) { alert ->
                            AlertCard(
                                alert = alert,
                                onAcknowledge = { act(alert, "acknowledge") },
                                onResolve = { act(alert, "resolve") },
                                onViewTicket = {
                                    alert.ticketId?.let { navController.navigate(Screen.TicketDetail.go(it)) }
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AlertCard(
    alert: AlertItem,
    onAcknowledge: () -> Unit,
    onResolve: () -> Unit,
    onViewTicket: () -> Unit
) {
    val severityColor = MaterialTheme.statusColors.forAlertSeverity(alert.severity)
    val statusColor = MaterialTheme.statusColors.forAlertStatus(alert.status)
    val who = listOfNotNull(alert.subject, alert.clientName).filter { it.isNotBlank() }.joinToString(" · ")
    RivetCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val backup = alert.source == "backup"
            Icon(if (backup) Icons.Outlined.CloudUpload else Icons.Outlined.Dns, if (backup) "Backup alert" else "Device alert",
                Modifier.size(20.dp), tint = severityColor)
            Surface(color = severityColor.copy(alpha = 0.15f), shape = MaterialTheme.shapes.extraSmall) {
                Text(alert.severity, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    style = MaterialTheme.typography.labelMedium, color = severityColor)
            }
            Surface(color = statusColor.copy(alpha = 0.15f), shape = MaterialTheme.shapes.extraSmall) {
                Text(alert.status, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    style = MaterialTheme.typography.labelMedium, color = statusColor)
            }
        }
        if (who.isNotBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(who, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(4.dp))
        Text(alert.message ?: "", style = MaterialTheme.typography.bodyLarge)
        if (alert.status != "resolved") {
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (alert.status == "new") {
                    OutlinedButton(onClick = onAcknowledge, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) { Text("Acknowledge") }
                }
                OutlinedButton(onClick = onResolve, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) { Text("Resolve") }
            }
        }
        if (alert.ticketId != null) {
            TextButton(onClick = onViewTicket, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                Text(alert.ticketLabel?.takeIf { it.isNotBlank() } ?: "View Ticket")
            }
        }
    }
}
