package com.foleyit.itflow.ui.screens.reports

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import com.foleyit.itflow.ui.components.HeaderChip
import com.foleyit.itflow.ui.components.RivetHeader
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.foleyit.itflow.data.api.ApiClient
import com.foleyit.itflow.data.api.TimeReportResponse
import com.foleyit.itflow.ui.components.ErrorScreen
import com.foleyit.itflow.ui.components.LoadingScreen
import androidx.navigation.NavController
import kotlinx.coroutines.launch
import com.foleyit.itflow.ui.util.userMessage

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimeSummaryScreen(navController: NavController) {
    var period by remember { mutableStateOf("week") }
    var mineOnly by remember { mutableStateOf(false) }
    var state by remember { mutableStateOf<Result<TimeReportResponse>?>(null) }
    val scope = rememberCoroutineScope()

    fun load() {
        scope.launch {
            state = runCatching {
                ApiClient.service().getTimeReport(period, if (mineOnly) 1 else 0)
            }
        }
    }
    LaunchedEffect(period, mineOnly) { load() }

    Scaffold(
        topBar = {
            RivetHeader("Time Summary", onBack = { navController.popBackStack() }) {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("week" to "7 Days", "month" to "30 Days", "all" to "All Time").forEach { (v, label) ->
                        HeaderChip(label, period == v) { period = v }
                    }
                    HeaderChip("Mine", mineOnly) { mineOnly = !mineOnly }
                }
            }
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            when {
                state == null -> LoadingScreen()
                state!!.isFailure -> ErrorScreen(userMessage(state!!.exceptionOrNull()!!), onRetry = ::load)
                else -> {
                    val report = state!!.getOrThrow()
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Total summary card
                        item {
                            ReportHeroStat(
                                label = "Total Hours",
                                value = "%.1f hrs".format(report.totalHours),
                                icon = Icons.Outlined.Timer
                            )
                        }

                        if (report.entries.isEmpty()) {
                            item {
                                Box(Modifier.fillMaxWidth().padding(32.dp),
                                    contentAlignment = Alignment.Center) {
                                    Text("No time logged in this period",
                                        color = MaterialTheme.colorScheme.outline)
                                }
                            }
                        } else {
                            item {
                                val most = report.entries.maxOf { it.hours }.coerceAtLeast(0.1)
                                ReportBarCard("Hours by client") {
                                    report.entries.forEach { entry ->
                                        ReportBarRow(
                                            label = entry.client,
                                            value = "%.1f".format(entry.hours),
                                            fraction = (entry.hours / most).toFloat(),
                                            subtitle = "${entry.ticketCount} ticket${if (entry.ticketCount != 1) "s" else ""}",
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
}
