package com.foleyit.itflow.ui.screens.quotes

import com.foleyit.itflow.ui.util.fmtDate
import com.foleyit.itflow.ui.components.financialTone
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
import com.foleyit.itflow.data.api.QuoteDetail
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
fun QuoteDetailScreen(id: Int, navController: NavController) {
    var state by remember { mutableStateOf<Result<QuoteDetail>?>(null) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val currency = NumberFormat.getCurrencyInstance(Locale.US)
    fun load() { scope.launch { state = runCatching { ApiClient.service().getQuote(id) } } }
    LaunchedEffect(Unit) { load() }

    Scaffold(
        topBar = {
            val doc = state?.getOrNull()
            RivetHeader(
                "Quote",
                onBack = { navController.popBackStack() },
                content = if (doc == null) null else ({
                    Text(quoteHeading(doc), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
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
            val q = state!!.getOrThrow()
            LazyColumn(modifier = Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    KeyValueCard(listOfNotNull(
                        q.date?.let { KeyValue("Date", fmtDate(it)) },
                        q.status?.let { KeyValue("Status", it, financialTone(it)) },
                    ))
                }
                item { Text("Line Items", style = MaterialTheme.typography.titleMedium) }
                items(q.items.size) { i ->
                    val item = q.items[i]
                    LineItemCard(item.description ?: "", "${item.quantity} × ${currency.format(item.unitPrice ?: 0.0)}",
                        currency.format(item.total ?: 0.0))
                }
                item {
                    KeyValueCard(listOf("Subtotal" to q.subtotal, "Tax" to q.tax, "Total" to q.total)
                        .map { (label, value) -> KeyValue(label, currency.format(value ?: 0.0)) })
                }
                q.guestUrl?.let { url ->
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

/** Quotes often have no subject; fall back to the quote number so the screen still identifies itself. */
private fun quoteHeading(q: QuoteDetail): String =
    q.subject?.takeIf { it.isNotBlank() } ?: q.number?.let { "Quote #$it" } ?: "Quote"
