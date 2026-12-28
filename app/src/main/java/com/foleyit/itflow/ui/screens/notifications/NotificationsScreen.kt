package com.foleyit.itflow.ui.screens.notifications

import com.foleyit.itflow.ui.util.fmtDate
import com.foleyit.itflow.ui.theme.brand
import com.foleyit.itflow.ui.components.RivetListCard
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
import androidx.compose.ui.unit.dp
import com.foleyit.itflow.data.api.ApiClient
import com.foleyit.itflow.data.api.Notification
import com.foleyit.itflow.ui.components.EmptyScreen
import com.foleyit.itflow.ui.components.ErrorScreen
import com.foleyit.itflow.ui.components.LoadingScreen
import kotlinx.coroutines.launch
import com.foleyit.itflow.ui.util.userMessage

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationsScreen(onBack: () -> Unit) {
    var state by remember { mutableStateOf<Result<com.foleyit.itflow.data.api.NotificationsResponse>?>(null) }
    val scope = rememberCoroutineScope()
    fun load() { scope.launch { state = runCatching { ApiClient.service().getNotifications() } } }
    LaunchedEffect(Unit) { load() }

    Scaffold(topBar = {
        val count = state?.getOrNull()?.total ?: 0
        RivetHeader(
            "Notifications",
            onBack = onBack,
            content = if (count == 0) null else ({
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("$count unread", style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.brand.headerMuted, modifier = Modifier.weight(1f))
                    TextButton(
                        onClick = { scope.launch { runCatching { ApiClient.service().markAllRead() }; load() } },
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.brand.onHeader),
                    ) { Text("Mark all read") }
                }
            }),
        )
    }) { padding ->
        when {
            state == null -> LoadingScreen()
            state!!.isFailure -> ErrorScreen(userMessage(state!!.exceptionOrNull()!!), onRetry = ::load)
            else -> {
                val notifs = state!!.getOrThrow().data
                if (notifs.isEmpty()) EmptyScreen("No new notifications", Icons.Outlined.NotificationsNone)
                else LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(padding),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(notifs, key = { it.id }) { n ->
                        val dismissState = rememberSwipeToDismissBoxState(confirmValueChange = {
                            if (it == SwipeToDismissBoxValue.EndToStart) {
                                scope.launch { runCatching { ApiClient.service().markRead(n.id) }; load() }
                            }
                            true
                        })
                        SwipeToDismissBox(
                            state = dismissState,
                            backgroundContent = {
                                Surface(
                                    modifier = Modifier.fillMaxSize(),
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    shape = MaterialTheme.shapes.large
                                ) {
                                    Box(Modifier.fillMaxSize().padding(end = 24.dp), contentAlignment = Alignment.CenterEnd) {
                                        Icon(
                                            Icons.Outlined.Check,
                                            contentDescription = "Mark read",
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }
                                }
                            },
                            content = {
                                NotifItem(n) {
                                    scope.launch { runCatching { ApiClient.service().markRead(n.id) }; load() }
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NotifItem(n: Notification, onMarkRead: () -> Unit) {
    val icon = when {
        n.type.contains("ticket") -> Icons.Outlined.ConfirmationNumber
        n.type.contains("invoice") -> Icons.AutoMirrored.Outlined.ReceiptLong
        else -> Icons.Outlined.Notifications
    }
    RivetListCard(
        title = n.message,
        lines = listOfNotNull(n.timestamp?.let { fmtDate(it) }),
        badge = { Icon(icon, null) },
        trailing = { TextButton(onClick = onMarkRead) { Text("Mark read") } },
    )
}
