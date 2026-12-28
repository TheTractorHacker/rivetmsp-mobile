package com.foleyit.itflow.ui.screens.expenses

import com.foleyit.itflow.ui.util.fmtDate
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.foleyit.itflow.data.api.ApiClient
import com.foleyit.itflow.ui.components.*
import com.foleyit.itflow.ui.navigation.Screen
import com.foleyit.itflow.ui.util.PullToRefreshList
import com.foleyit.itflow.ui.util.rememberPagedList
import com.foleyit.itflow.ui.util.userMessage
import java.text.NumberFormat
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExpensesScreen(navController: NavController) {
    val currency = NumberFormat.getCurrencyInstance(Locale.US)
    val list = rememberPagedList<com.foleyit.itflow.data.api.ExpenseSummary> { page, _ ->
        ApiClient.service().getExpenses(page = page)
    }

    Scaffold(
        topBar = { RivetHeader(title = "Expenses", onBack = { navController.popBackStack() }) },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { navController.navigate(Screen.AddExpense.route) },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shape = androidx.compose.foundation.shape.CircleShape,
                icon = { Icon(Icons.Outlined.Add, null) },
                text = { Text("Add Expense") },
                // The extended FAB's label isn't exposed to accessibility services on its own
                // (TalkBack/UI Automator saw an unnamed button), so name it explicitly.
                modifier = Modifier.pressScale(0.90f).semantics { contentDescription = "Add Expense" },
            )
        }
    ) { padding ->
        val ls = list.state
        when {
            ls.isRefreshing -> LoadingScreen()
            ls.error != null -> ErrorScreen(userMessage(ls.error), onRetry = list::retry)
            ls.items.isEmpty() -> EmptyScreen("No expenses. Tap + to add one.", Icons.Outlined.Receipt)
            else -> {
                PullToRefreshList(list) {
LazyColumn(modifier = Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 88.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(ls.items, key = { it.id }) { e ->
                        RivetListCard(
                            title = e.description ?: "",
                            lines = listOf(
                                listOfNotNull(fmtDate(e.date), e.paymentMethod).filter { it.isNotBlank() }.joinToString(" · "),
                                e.client.orEmpty(),
                            ),
                            badge = { Icon(if (e.hasReceipt) Icons.AutoMirrored.Outlined.ReceiptLong else Icons.Outlined.Receipt, null) },
                            trailing = {
                                Text(currency.format(e.amount ?: 0.0), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            },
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
