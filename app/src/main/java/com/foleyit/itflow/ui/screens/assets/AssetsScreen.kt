package com.foleyit.itflow.ui.screens.assets

import com.foleyit.itflow.ui.components.HeaderChips
import com.foleyit.itflow.ui.components.HeaderSearchField
import com.foleyit.itflow.ui.components.RootHeader
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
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
import com.foleyit.itflow.ui.components.EmptyScreen
import com.foleyit.itflow.ui.components.ErrorScreen
import com.foleyit.itflow.ui.components.LoadMoreRow
import com.foleyit.itflow.ui.components.LoadingScreen
import com.foleyit.itflow.ui.components.pressScale
import com.foleyit.itflow.ui.navigation.Screen
import com.foleyit.itflow.ui.util.PullToRefreshList
import com.foleyit.itflow.ui.util.rememberPagedList
import com.foleyit.itflow.ui.util.userMessage

/** Fixed, user-facing type categories — the raw API type strings vary too much to show directly as chips. */
private val ASSET_CATEGORY_ORDER = listOf("Workstations", "Servers", "Network", "Printers", "Mobile", "Other")

/** Maps a raw asset type string (as returned by the API) to one of the fixed filter categories. */
private fun assetCategoryFor(rawType: String): String = when (rawType.trim().lowercase()) {
    "desktop", "laptop", "workstation" -> "Workstations"
    "server" -> "Servers"
    "switch", "router", "network", "firewall", "access point" -> "Network"
    "printer" -> "Printers"
    "phone", "mobile", "tablet" -> "Mobile"
    else -> "Other"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AssetsScreen(navController: NavController) {
    var search by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<String?>(null) }
    var types by remember { mutableStateOf<List<String>>(emptyList()) }

    LaunchedEffect(Unit) {
        types = runCatching { ApiClient.service().getAssetTypes() }.getOrDefault(emptyList())
    }

    // Group the raw fetched types by category, then only surface a category chip when at least
    // one real type maps into it — never one chip per raw type.
    val typesByCategory = remember(types) { types.groupBy { assetCategoryFor(it) } }
    val availableCategories = remember(typesByCategory) {
        ASSET_CATEGORY_ORDER.filter { typesByCategory.containsKey(it) }
    }

    // The server's `type` filter only accepts a single raw type string, but a category can span
    // several of them — so fetch unfiltered (by search only) and filter client-side by category
    // for display. This never drops matching assets; loading more pages surfaces more of them.
    val list = rememberPagedList<com.foleyit.itflow.data.api.AssetSummary>(Unit) { page, q ->
        ApiClient.service().getAssets(search = q, page = page, type = "")
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        floatingActionButton = {
            FloatingActionButton(
                onClick = { navController.navigate(Screen.ScanBarcode.route) },
                modifier = Modifier.pressScale(0.90f),
            ) {
                Icon(Icons.Outlined.DocumentScanner, "Scan Barcode")
            }
        }
    ) { scaffoldPadding ->
        Column(Modifier.fillMaxSize().padding(bottom = scaffoldPadding.calculateBottomPadding())) {
            RootHeader("Assets") {
                HeaderSearchField(search, { search = it; list.onSearchChanged(it) }, "Search")
                if (availableCategories.isNotEmpty()) {
                    val options = listOf("All") + availableCategories
                    HeaderChips(options, selectedCategory?.let { options.indexOf(it) } ?: 0) { i ->
                        selectedCategory = options.getOrNull(i)?.takeIf { i > 0 && it != selectedCategory }
                    }
                }
            }
            val ls = list.state
            val displayedItems = remember(ls.items, selectedCategory) {
                selectedCategory?.let { cat -> ls.items.filter { assetCategoryFor(it.type ?: "") == cat } }
                    ?: ls.items
            }
            when {
                ls.isRefreshing -> LoadingScreen()
                ls.error != null -> ErrorScreen(userMessage(ls.error), onRetry = list::retry)
                // Only treat this as a true dead end once every page has been fetched — a
                // category filter can legitimately have zero matches on the pages loaded so far
                // while more still exist further in the (unfiltered) paginated list; falling
                // through to `else` keeps the LoadMoreRow reachable so the user can page further
                // instead of getting stuck on a false "No assets found".
                displayedItems.isEmpty() && !ls.hasMore -> EmptyScreen("No assets found", Icons.Outlined.Devices)
                else -> {
                    PullToRefreshList(list) {
                    LazyColumn(
                        // bottom inset keeps the last row clear of the scan / + buttons
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 88.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(displayedItems, key = { it.id }) { a ->
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = MaterialTheme.shapes.large,
                                onClick = { navController.navigate(Screen.AssetDetail.go(a.id)) }
                            ) {
                                ListItem(
                                    leadingContent = {
                                        Box(
                                            modifier = Modifier
                                                .size(40.dp)
                                                .background(
                                                    MaterialTheme.colorScheme.secondaryContainer,
                                                    MaterialTheme.shapes.medium
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                assetTypeIcon(a.type),
                                                null,
                                                tint = MaterialTheme.colorScheme.onSecondaryContainer
                                            )
                                        }
                                    },
                                    headlineContent = { Text(a.name, fontWeight = FontWeight.Medium) },
                                    supportingContent = {
                                        Column {
                                            val model = assetModelLine(a.make, a.model, a.type)
                                            if (model.isNotBlank()) Text(model)
                                            if (!a.client.isNullOrBlank()) {
                                                Text(a.client, style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                            val extra = listOfNotNull(
                                                a.serial?.takeIf { it.isNotBlank() }?.let { "Serial $it" },
                                                // Almost everything is deployed, so only say when it is not.
                                                a.status?.takeIf { it.isNotBlank() && !it.equals("Deployed", true) },
                                            ).joinToString(" · ")
                                            if (extra.isNotBlank()) {
                                                Text(extra, style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                        }
                                    },
                                    trailingContent = { Icon(Icons.Outlined.ChevronRight, null) }
                                )
                            }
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
