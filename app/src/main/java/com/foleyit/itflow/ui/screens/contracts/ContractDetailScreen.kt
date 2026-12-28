package com.foleyit.itflow.ui.screens.contracts

import com.foleyit.itflow.ui.components.money
import com.foleyit.itflow.ui.components.RivetCard
import com.foleyit.itflow.ui.components.KeyValueCard
import com.foleyit.itflow.ui.components.KeyValue
import com.foleyit.itflow.ui.theme.brand
import com.foleyit.itflow.ui.components.Tone
import com.foleyit.itflow.ui.components.RivetPill
import com.foleyit.itflow.ui.components.RivetListCard
import com.foleyit.itflow.ui.components.RivetHeader
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.foleyit.itflow.data.api.ApiClient
import com.foleyit.itflow.data.api.ContractAllowancePeriod
import com.foleyit.itflow.data.api.ContractDetail
import com.foleyit.itflow.data.api.ContractDocument
import com.foleyit.itflow.ui.components.EmptyScreen
import com.foleyit.itflow.ui.components.ErrorScreen
import com.foleyit.itflow.ui.components.LoadingScreen
import com.foleyit.itflow.ui.components.SectionLabel
import com.foleyit.itflow.ui.util.fmtDate
import kotlinx.coroutines.launch
import com.foleyit.itflow.ui.util.userMessage
import com.foleyit.itflow.ui.util.isFeatureUnavailable

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ContractDetailScreen(id: Int, navController: NavController) {
    var state by remember { mutableStateOf<Result<ContractDetail>?>(null) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    fun load() { scope.launch { state = runCatching { ApiClient.service().getContract(id) } } }
    LaunchedEffect(Unit) { load() }

    val contract = state?.getOrNull()

    Scaffold(
        topBar = {
            RivetHeader(
                "Contract",
                onBack = { navController.popBackStack() },
                content = if (contract == null) null else ({
                    Text(contract.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(
                        listOfNotNull(contract.client, contract.type).joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.brand.headerMuted,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        contract.status?.takeIf { it.isNotBlank() }?.let { RivetPill(it, Tone.Green) }
                        if (contract.isExpired) RivetPill("Expired", Tone.Red)
                        else if (contract.isDueSoon) RivetPill("Due Soon", Tone.Amber)
                    }
                }),
            )
        }
    ) { padding ->
        when {
            state == null -> LoadingScreen()
            state!!.exceptionOrNull()?.isFeatureUnavailable() == true ->
                EmptyScreen("Contract details aren't available on this server")
            state!!.isFailure -> ErrorScreen(userMessage(state!!.exceptionOrNull()!!), onRetry = ::load)
            else -> {
                val c = state!!.getOrThrow()
                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(padding),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Details
                    val details = buildList {
                        fun row(label: String, value: String?) { if (!value.isNullOrBlank()) add(KeyValue(label, value)) }
                        row("Value", c.value?.let { money(it) })
                        row("Renewal", c.renewalFrequency)
                        row("Start", fmtDate(c.startDate))
                        row("End", fmtDate(c.endDate))
                        row("Renewal Date", fmtDate(c.renewalDate))
                    }
                    if (details.isNotEmpty()) {
                        item { SectionLabel("Details") }
                        item { KeyValueCard(details) }
                    }

                    // SLA
                    val sla = listOf("High" to c.sla.high, "Medium" to c.sla.medium, "Low" to c.sla.low)
                        .filter { (_, tier) -> tier.responseTime != null || tier.resolutionTime != null }
                        .map { (label, tier) ->
                            KeyValue(label, listOfNotNull(
                                tier.responseTime?.let { "${it}h response" },
                                tier.resolutionTime?.let { "${it}h resolution" },
                            ).joinToString(" / "))
                        }
                    if (sla.isNotEmpty()) {
                        item { SectionLabel("SLA") }
                        item { KeyValueCard(sla) }
                    }

                    // Included hours allowance
                    val hasAllowance = c.allowance.remote.included != null || c.allowance.onsite.included != null
                    if (hasAllowance) {
                        item { SectionLabel("Included Hours — This Month") }
                        item {
                            RivetCard {
                                if (c.allowance.remote.included != null) {
                                    AllowanceRow("Remote", c.allowance.remote)
                                    Spacer(Modifier.height(8.dp))
                                }
                                if (c.allowance.onsite.included != null) {
                                    AllowanceRow("Onsite", c.allowance.onsite)
                                }
                            }
                        }
                    }

                    // Notes
                    if (!c.details.isNullOrBlank()) {
                        item { SectionLabel("Notes") }
                        item { RivetCard { Text(c.details, style = MaterialTheme.typography.bodyMedium) } }
                    }

                    // Documents
                    if (c.documents.isNotEmpty()) {
                        item { SectionLabel("Documents") }
                        items(c.documents, key = { "d${it.id}" }) { doc -> DocumentRow(doc, context) }
                    }
                }
            }
        }
    }
}

@Composable
private fun AllowanceRow(label: String, period: ContractAllowancePeriod) {
    val included = period.included ?: 0.0
    val progress = if (included > 0) (period.used / included).toFloat().coerceIn(0f, 1f) else 0f
    Column {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodySmall)
            Text(
                "${"%.1f".format(period.used)} / ${"%.1f".format(included)} hrs",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.height(4.dp))
        LinearProgressIndicator(
            trackColor = MaterialTheme.colorScheme.outlineVariant, gapSize = 0.dp, drawStopIndicator = {},
            progress = { progress },
            modifier = Modifier.fillMaxWidth().height(6.dp).clip(MaterialTheme.shapes.extraLarge),
            color = if ((period.remaining ?: 0.0) < 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
        )
    }
}

@Composable
private fun DocumentRow(doc: ContractDocument, context: Context) {
    RivetListCard(
        title = doc.name,
        lines = listOf(fmtDate(doc.uploadedAt)),
        tone = Tone.Red,
        badge = { Icon(Icons.Outlined.AttachFile, null) },
        trailing = {
            IconButton(onClick = { openContractDocument(context, doc.url) }) {
                Icon(Icons.AutoMirrored.Outlined.OpenInNew, "Open")
            }
        },
    )
}

/** Restricted to http(s) only, matching the same defense-in-depth convention as KB attachment links. */
private fun openContractDocument(context: Context, relativeOrAbsoluteUrl: String) {
    val url = if (relativeOrAbsoluteUrl.startsWith("http")) relativeOrAbsoluteUrl else "${ApiClient.serverUrl}$relativeOrAbsoluteUrl"
    val uri = Uri.parse(url)
    if (uri.scheme?.lowercase() !in setOf("http", "https")) return
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, uri))
    } catch (_: ActivityNotFoundException) {
        android.widget.Toast.makeText(context, "No app found to open this document", android.widget.Toast.LENGTH_SHORT).show()
    }
}
