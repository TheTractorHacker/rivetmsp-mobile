package com.foleyit.itflow.ui.screens.invoices

import com.foleyit.itflow.ui.util.lineTitle
import com.foleyit.itflow.ui.util.fmtDate
import com.foleyit.itflow.ui.components.financialTone
import com.foleyit.itflow.ui.components.Tone
import com.foleyit.itflow.ui.theme.brand
import com.foleyit.itflow.ui.components.SecondaryButton
import com.foleyit.itflow.ui.components.LineItemCard
import com.foleyit.itflow.ui.components.KeyValueCard
import com.foleyit.itflow.ui.components.KeyValue
import com.foleyit.itflow.ui.components.RivetHeader
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.foleyit.itflow.data.api.ApiClient
import com.foleyit.itflow.data.api.InvoiceDetail
import com.foleyit.itflow.ui.components.ErrorScreen
import com.foleyit.itflow.ui.components.LoadingScreen
import com.foleyit.itflow.ui.theme.forFinancialStatus
import com.foleyit.itflow.ui.theme.statusColors
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.util.Locale
import com.foleyit.itflow.ui.util.userMessage

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InvoiceDetailScreen(id: Int, navController: NavController) {
    var state by remember { mutableStateOf<Result<InvoiceDetail>?>(null) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val currency = NumberFormat.getCurrencyInstance(Locale.US)
    fun load() { scope.launch { state = runCatching { ApiClient.service().getInvoice(id) } } }
    LaunchedEffect(Unit) { load() }

    Scaffold(
        topBar = {
            val doc = state?.getOrNull()
            RivetHeader(
                "Invoice",
                onBack = { navController.popBackStack() },
                content = if (doc == null) null else ({
                    Text("Invoice #${doc.number}", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    doc.client?.let {
                        Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.brand.headerMuted)
                    }
                }),
            )
        }
    ) { padding ->
    when {
        state == null -> Box(Modifier.fillMaxSize().padding(padding)) { LoadingScreen() }
        state!!.isFailure -> Box(Modifier.fillMaxSize().padding(padding)) { ErrorScreen(userMessage(state!!.exceptionOrNull()!!), onRetry = ::load) }
        else -> {
            val inv = state!!.getOrThrow()
            LazyColumn(modifier = Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    KeyValueCard(listOfNotNull(
                        inv.date?.let { KeyValue("Date", fmtDate(it)) },
                        inv.dueDate?.let { KeyValue("Due", fmtDate(it), if (inv.status == "Overdue") Tone.Red else null) },
                        inv.status?.let { KeyValue("Status", it, financialTone(it)) },
                        // Servers that don't report a balance fall back to the total, labelled "Total" so a part-paid invoice doesn't read as fully owing.
                        KeyValue(if (inv.balance != null) "Balance" else "Total", currency.format(inv.balance ?: inv.total ?: 0.0), if ((inv.balance ?: 0.0) > 0) Tone.Red else null),
                    ))
                }
                item { Text("Line Items", style = MaterialTheme.typography.titleMedium) }
                items(inv.items.size) { i ->
                    val item = inv.items[i]
                    LineItemCard(lineTitle(item.name, item.description), "${item.quantity} × ${currency.format(item.unitPrice ?: 0.0)}",
                        currency.format(item.total ?: 0.0))
                }
                item {
                    KeyValueCard(listOf("Subtotal" to inv.subtotal, "Tax" to inv.tax, "Total" to inv.total)
                        .map { (label, value) -> KeyValue(label, currency.format(value ?: 0.0)) })
                }
                inv.guestUrl?.let { url ->
                    item {
                        SecondaryButton("Open in browser", {
                            com.foleyit.itflow.ui.util.openWebUrl(context, "${ApiClient.serverUrl}$url")
                        }, Modifier.fillMaxWidth(), Icons.Outlined.OpenInBrowser)
                    }
                }
            }
        }
    }
    }
}
