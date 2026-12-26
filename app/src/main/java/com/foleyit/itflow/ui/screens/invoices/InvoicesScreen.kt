package com.foleyit.itflow.ui.screens.invoices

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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.foleyit.itflow.data.api.ApiClient
import com.foleyit.itflow.ui.components.*
import com.foleyit.itflow.ui.navigation.Screen
import com.foleyit.itflow.ui.theme.forFinancialStatus
import com.foleyit.itflow.ui.theme.statusColors
import com.foleyit.itflow.ui.util.PullToRefreshList
import com.foleyit.itflow.ui.util.rememberPagedList
import com.foleyit.itflow.ui.util.userMessage
import java.text.NumberFormat
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InvoicesScreen(navController: NavController) {
    val currency = NumberFormat.getCurrencyInstance(Locale.US)
    val list = rememberPagedList<com.foleyit.itflow.data.api.InvoiceSummary> { page, _ ->
        ApiClient.service().getInvoices(page = page)
    }

    Scaffold(topBar = { RivetHeader(title = "Invoices", onBack = { navController.popBackStack() }) }) { padding ->
        val ls = list.state
        when {
            ls.isRefreshing -> LoadingScreen()
            ls.error != null -> ErrorScreen(userMessage(ls.error), onRetry = list::retry)
            ls.items.isEmpty() -> EmptyScreen("No invoices", Icons.AutoMirrored.Outlined.ReceiptLong)
            else -> {
                PullToRefreshList(list) {
LazyColumn(modifier = Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(ls.items, key = { it.id }) { inv ->
                        val statusColor = MaterialTheme.statusColors.forFinancialStatus(inv.status)
                        RivetListCard(
                            title = "Invoice #${inv.number}",
                            lines = listOf(inv.client.orEmpty(), "Due ${inv.dueDate ?: ""}"),
                            badge = { Icon(Icons.AutoMirrored.Outlined.ReceiptLong, null) },
                            onClick = { navController.navigate(Screen.InvoiceDetail.go(inv.id)) },
                            trailing = { AmountAndStatus(currency.format(inv.total ?: 0.0), inv.status, statusColor) },
                        )
                    }
                    if (ls.hasMore) {
                        item(key = "load_more") { LoadMoreRow(ls.isLoadingMore, list::loadMore) }
                    }
                }
}
            }
        }
    }
}
