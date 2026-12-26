package com.foleyit.itflow.ui.screens.clients

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.foleyit.itflow.data.api.ApiClient
import com.foleyit.itflow.ui.components.*
import com.foleyit.itflow.ui.navigation.Screen
import com.foleyit.itflow.ui.util.initialOf
import com.foleyit.itflow.ui.util.nameOrFallback
import com.foleyit.itflow.ui.util.PullToRefreshList
import com.foleyit.itflow.ui.util.rememberPagedList
import com.foleyit.itflow.ui.util.userMessage

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClientsScreen(navController: NavController) {
    var search by remember { mutableStateOf("") }
    val list = rememberPagedList<com.foleyit.itflow.data.api.ClientSummary> { page, q ->
        ApiClient.service().getClients(search = q, page = page)
    }

    Column(Modifier.fillMaxSize()) {
        RootHeader("Clients") {
            HeaderSearchField(search, { search = it; list.onSearchChanged(it) }, "Search clients…")
        }
        val ls = list.state
        when {
            ls.isRefreshing -> LoadingScreen()
            ls.error != null -> ErrorScreen(userMessage(ls.error), onRetry = list::retry)
            ls.items.isEmpty() -> EmptyScreen("No clients found", Icons.Outlined.Business)
            else -> {
                PullToRefreshList(list) {
LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(ls.items, key = { it.id }) { c ->
                        RivetListCard(
                            title = nameOrFallback(c.name, "Unnamed client"),
                            lines = listOfNotNull(c.city?.let { "$it, ${c.state ?: ""}" }),
                            badge = { Text(initialOf(c.name)) },
                            onClick = { navController.navigate(Screen.ClientDetail.go(c.id)) },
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
