package com.foleyit.itflow.ui.screens.reports

import com.foleyit.itflow.ui.components.RivetListCard
import com.foleyit.itflow.ui.components.Tone
import com.foleyit.itflow.ui.theme.brand
import com.foleyit.itflow.ui.components.RivetHeader
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.foleyit.itflow.data.api.ApiClient
import com.foleyit.itflow.data.api.ExpiringResponse
import com.foleyit.itflow.ui.components.EmptyScreen
import com.foleyit.itflow.ui.components.ErrorScreen
import com.foleyit.itflow.ui.components.LoadingScreen
import com.foleyit.itflow.ui.util.fmtDate
import com.foleyit.itflow.ui.util.userMessage
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExpiringReportScreen(navController: NavController) {
    var state by remember { mutableStateOf<Result<List<Pair<String, ExpiringResponse>>>?>(null) }
    val scope = rememberCoroutineScope()

    fun load() {
        scope.launch {
            state = runCatching {
                listOf("Domains" to "domains", "Certificates" to "certificates").map { (heading, type) ->
                    heading to ApiClient.service().getExpiringReport(type = type, days = 30)
                }
            }
        }
    }
    LaunchedEffect(Unit) { load() }

    Scaffold(
        topBar = {
            RivetHeader("Expiring Soon", onBack = { navController.popBackStack() }) {
                Text("Next 30 days", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.brand.headerMuted)
            }
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            when {
                state == null -> LoadingScreen()
                state!!.isFailure -> ErrorScreen(userMessage(state!!.exceptionOrNull()!!), onRetry = ::load)
                else -> {
                    val groups = state!!.getOrThrow().filter { it.second.items.isNotEmpty() }
                    if (groups.isEmpty()) {
                        EmptyScreen("Nothing expiring in the next 30 days")
                    } else {
                        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            groups.forEach { (heading, report) ->
                                item(key = heading) { Text(heading, style = MaterialTheme.typography.titleMedium) }
                                items(report.items, key = { "$heading${it.id}" }) { item ->
                                    val certificate = heading == "Certificates"
                                    RivetListCard(
                                        title = item.name,
                                        lines = listOf(item.clientName.orEmpty(), "Expires ${fmtDate(item.expireDate)}"),
                                        tone = if (certificate) Tone.Red else Tone.Amber,
                                        badge = { Icon(if (certificate) Icons.Outlined.Lock else Icons.Outlined.Language, null) },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
