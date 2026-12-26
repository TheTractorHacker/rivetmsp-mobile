package com.foleyit.itflow.ui.screens.contracts

import com.foleyit.itflow.ui.components.Tone
import com.foleyit.itflow.ui.components.RivetPill
import com.foleyit.itflow.ui.components.RivetListCard
import com.foleyit.itflow.ui.components.HeaderChips
import com.foleyit.itflow.ui.components.HeaderSearchField
import com.foleyit.itflow.ui.components.RivetHeader
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.foleyit.itflow.data.api.ApiClient
import com.foleyit.itflow.data.api.ContractSummary
import com.foleyit.itflow.ui.components.EmptyScreen
import com.foleyit.itflow.ui.components.ErrorScreen
import com.foleyit.itflow.ui.components.LoadMoreRow
import com.foleyit.itflow.ui.components.LoadingScreen
import com.foleyit.itflow.ui.navigation.Screen
import com.foleyit.itflow.ui.util.fmtDate
import com.foleyit.itflow.ui.util.isFeatureUnavailable
import com.foleyit.itflow.ui.util.PullToRefreshList
import com.foleyit.itflow.ui.util.rememberPagedList
import com.foleyit.itflow.ui.util.userMessage

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ContractsScreen(navController: NavController) {
    var search by remember { mutableStateOf("") }
    var expiringOnly by remember { mutableStateOf(false) }

    val list = rememberPagedList<ContractSummary>(expiringOnly) { page, q ->
        ApiClient.service().getContracts(search = q, page = page, expiring = if (expiringOnly) 1 else 0)
    }

    Scaffold(contentWindowInsets = WindowInsets(0, 0, 0, 0)) { scaffoldPadding ->
        Column(Modifier.fillMaxSize().padding(bottom = scaffoldPadding.calculateBottomPadding())) {
            RivetHeader("Contracts", onBack = { navController.popBackStack() }) {
                HeaderSearchField(search, { search = it; list.onSearchChanged(it) }, "Search contracts…")
                HeaderChips(listOf("All", "Expiring / Expired"), if (expiringOnly) 1 else 0) { expiringOnly = it == 1 }
            }
            val ls = list.state
            when {
                ls.isRefreshing -> LoadingScreen()
                ls.error?.isFeatureUnavailable() == true ->
                    EmptyScreen("Contracts aren't available on this server", Icons.Outlined.Description)
                ls.error != null -> ErrorScreen(userMessage(ls.error), onRetry = list::retry)
                ls.items.isEmpty() -> EmptyScreen("No contracts found", Icons.Outlined.Description)
                else -> {
                    PullToRefreshList(list) {
LazyColumn(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(ls.items, key = { it.id }) { c ->
                            ContractCard(c) { navController.navigate(Screen.ContractDetail.go(c.id)) }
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
}

@Composable
private fun ContractCard(c: ContractSummary, onClick: () -> Unit) {
    RivetListCard(
        title = c.name,
        lines = listOf(
            listOfNotNull(c.type, c.client).joinToString(" · "),
            c.renewalDate?.takeIf { it.isNotBlank() }?.let { "Renews ${fmtDate(it)}" }.orEmpty(),
        ),
        badge = { Icon(Icons.Outlined.Description, null) },
        onClick = onClick,
        trailing = when {
            c.isExpired -> ({ RivetPill("Expired", Tone.Red) })
            c.isDueSoon -> ({ RivetPill("Due Soon", Tone.Amber) })
            else -> null
        },
    )
}
