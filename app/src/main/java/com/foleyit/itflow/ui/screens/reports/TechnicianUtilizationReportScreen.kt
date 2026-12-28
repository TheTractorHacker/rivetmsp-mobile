package com.foleyit.itflow.ui.screens.reports

import com.foleyit.itflow.ui.components.RivetHeader
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.foleyit.itflow.data.api.ApiClient
import com.foleyit.itflow.data.api.TechUtilizationReportResponse
import com.foleyit.itflow.ui.components.EmptyScreen
import com.foleyit.itflow.ui.components.ErrorScreen
import com.foleyit.itflow.ui.components.LoadingScreen
import com.foleyit.itflow.ui.util.userMessage
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TechnicianUtilizationReportScreen(navController: NavController) {
    var preset by remember { mutableStateOf(DateRangePreset.THIS_MONTH) }
    var state by remember { mutableStateOf<Result<TechUtilizationReportResponse>?>(null) }
    val scope = rememberCoroutineScope()

    fun load() {
        scope.launch {
            val (from, to) = preset.toRange()
            state = runCatching { ApiClient.service().getTechUtilizationReport(from, to) }
        }
    }
    LaunchedEffect(preset) { load() }

    Scaffold(
        topBar = {
            RivetHeader(title = "Technician Utilization", onBack = { navController.popBackStack() }) {
                DateRangePresetPicker(preset) { preset = it }
            }
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            when {
                state == null -> LoadingScreen()
                state!!.isFailure -> ErrorScreen(userMessage(state!!.exceptionOrNull()!!), onRetry = ::load)
                else -> {
                    val report = state!!.getOrThrow()
                    if (report.technicians.isEmpty()) {
                        EmptyScreen("No technician activity in this range")
                    } else {
                        val capacity = report.capacity
                        val totals = report.totals
                        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            item {
                                ReportHeroStat(
                                    label = "Team Utilization",
                                    value = totals.teamUtilizationPct?.let { "%.0f%%".format(it) } ?: "N/A",
                                    icon = Icons.Outlined.Speed
                                )
                            }
                            item {
                                Text(
                                    "${capacity.businessDays} business days · ${capacity.capacityHoursPerTech}h capacity per tech",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            item {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    ReportStatCard(
                                        label = "Billable",
                                        value = formatSeconds(totals.billableSeconds),
                                        subtitle = "$%,.2f billed".format(totals.billableValue),
                                        modifier = Modifier.weight(1f)
                                    )
                                    ReportStatCard(
                                        label = "Non-billable",
                                        value = formatSeconds(totals.nonbillableSeconds),
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                            item {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    ReportStatCard(
                                        label = "Tickets Closed",
                                        value = totals.ticketsClosed.toString(),
                                        modifier = Modifier.weight(1f)
                                    )
                                    ReportStatCard(
                                        label = "CSAT Avg",
                                        value = totals.csatAvgRating?.let { "%.1f".format(it) } ?: "N/A",
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                            item { Spacer(Modifier.height(8.dp)); Text("By Technician", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                            items(report.technicians, key = { it.userId }) { t ->
                                ReportPersonCard(t.name, listOf("${formatSeconds(t.billableSeconds)} billable · ${formatSeconds(t.nonbillableSeconds)} non-billable · ${t.ticketsClosed} closed")) {
                                    Text(t.utilizationPct?.let { "%.0f%%".format(it) } ?: "N/A", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
