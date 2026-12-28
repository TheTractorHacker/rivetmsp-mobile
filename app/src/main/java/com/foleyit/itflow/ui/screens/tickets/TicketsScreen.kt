package com.foleyit.itflow.ui.screens.tickets

import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.RowScope
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.FocusRequester
import com.foleyit.itflow.ui.components.PrimaryButton
import com.foleyit.itflow.ui.components.rivetChipColors
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.foleyit.itflow.data.api.ApiClient
import com.foleyit.itflow.data.api.SavedTicketView
import com.foleyit.itflow.data.api.TicketCategory
import com.foleyit.itflow.data.api.TicketSummary
import com.foleyit.itflow.ui.components.EmptyScreen
import com.foleyit.itflow.ui.components.HeaderChip
import com.foleyit.itflow.ui.components.HeaderSearchField
import com.foleyit.itflow.ui.components.RivetHeader
import com.foleyit.itflow.ui.components.RivetTicketCard
import com.foleyit.itflow.ui.components.RootHeader
import com.foleyit.itflow.ui.components.ErrorScreen
import com.foleyit.itflow.ui.components.LoadMoreRow
import com.foleyit.itflow.ui.components.LoadingScreen
import com.foleyit.itflow.ui.components.SectionLabel
import com.foleyit.itflow.ui.components.pressScale
import com.foleyit.itflow.ui.navigation.Screen
import com.foleyit.itflow.ui.util.fmtDate
import com.foleyit.itflow.ui.util.PullToRefreshList
import com.foleyit.itflow.ui.util.rememberPagedList
import com.foleyit.itflow.ui.util.userMessage

private fun ticketStatusColor(hex: String?): Color = try {
    Color(android.graphics.Color.parseColor(if (hex?.startsWith("#") == true) hex else "#${hex}"))
} catch (_: Exception) { Color.Gray }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TicketsScreen(navController: NavController, preset: TicketPreset? = null) {
    var search by remember { mutableStateOf("") }
    var mineOnly by remember { mutableStateOf(false) }
    var selectedTab by remember { mutableIntStateOf(0) }
    var priorityFilter by remember { mutableStateOf<String?>(null) }
    var onsiteFilter by remember { mutableStateOf<Int?>(null) }  // null=all, 1=onsite, 0=remote
    var categoryFilter by remember { mutableStateOf<Int?>(null) }
    var categories by remember { mutableStateOf<List<TicketCategory>>(emptyList()) }
    var savedViews by remember { mutableStateOf<List<SavedTicketView>>(emptyList()) }
    var activeView by remember {
        mutableStateOf(preset?.let { SavedTicketView(id = 0, name = it.title, icon = null, params = it.params) })
    }
    var searching by rememberSaveable { mutableStateOf(false) }
    var showViewsMenu by remember { mutableStateOf(false) }
    var showFilterSheet by remember { mutableStateOf(false) }
    val filtersActive = priorityFilter != null || onsiteFilter != null || categoryFilter != null

    val list = rememberPagedList(selectedTab, mineOnly, priorityFilter, onsiteFilter, categoryFilter, activeView) { page, q ->
        val view = activeView
        if (view != null) {
            val p = view.params
            ApiClient.service().getTickets(
                status = p["status"] ?: "open",
                mine = p["mine"]?.toIntOrNull() ?: 0,
                search = p["search"] ?: q,
                priority = p["priority"]?.takeIf { it.isNotBlank() },
                onsite = p["onsite"]?.toIntOrNull(),
                categoryId = p["category_id"]?.toIntOrNull(),
                overdue = p["overdue"]?.toIntOrNull(),
                dueToday = p["due_today"]?.toIntOrNull(),
                assigned = p["assigned"],
                page = page
            )
        } else {
            ApiClient.service().getTickets(
                status = if (selectedTab == 0) "open" else "closed",
                mine = if (mineOnly) 1 else 0,
                search = q,
                priority = priorityFilter?.takeIf { it.isNotBlank() },
                onsite = onsiteFilter,
                categoryId = categoryFilter,
                page = page
            )
        }
    }

    fun applyView(view: SavedTicketView) { activeView = view }

    LaunchedEffect(Unit) {
        runCatching { categories = ApiClient.service().getTicketCategories() }
        runCatching { savedViews = ApiClient.service().getSavedTicketViews() }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { navController.navigate(Screen.CreateTicket.go()) },
                // The extended button's label is not exposed to accessibility services on its own.
                modifier = Modifier.pressScale(0.90f).semantics { contentDescription = "New Ticket" },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shape = CircleShape,
                icon = { Icon(Icons.Outlined.Add, null) },
                text = { Text("New Ticket") },
            )
        }
    ) { scaffoldPadding ->
    // Only use bottom padding — the header handles the top
    Column(Modifier.fillMaxSize().padding(bottom = scaffoldPadding.calculateBottomPadding())) {
        val headerContent: @Composable ColumnScope.() -> Unit = {
            if (searching || search.isNotEmpty()) {
                val focus = remember { FocusRequester() }
                LaunchedEffect(Unit) { if (search.isEmpty()) focus.requestFocus() }
                HeaderSearchField(search, { search = it; list.onSearchChanged(it) }, "Search", Modifier.focusRequester(focus))
            }
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (preset == null) {
                    HeaderChip("Open", selectedTab == 0) { selectedTab = 0 }
                    HeaderChip("Closed", selectedTab == 1) { selectedTab = 1 }
                    HeaderChip("Mine", mineOnly) { mineOnly = !mineOnly }
                HeaderChip(
                    "Filters",
                    showFilterSheet || filtersActive,
                    leading = { Icon(Icons.Outlined.Tune, null, Modifier.size(16.dp)) },
                ) { showFilterSheet = true }
                if (savedViews.isNotEmpty()) {
                    Box {
                        HeaderChip("Saved Views", activeView != null) { showViewsMenu = true }
                        DropdownMenu(expanded = showViewsMenu, onDismissRequest = { showViewsMenu = false }) {
                            savedViews.forEach { view ->
                                DropdownMenuItem(
                                    text = { Text(view.name) },
                                    onClick = { showViewsMenu = false; applyView(view) }
                                )
                            }
                        }
                    }
                }
                }
            }
        }
        val searchAction: @Composable RowScope.() -> Unit = {
            IconButton(onClick = {
                if (searching && search.isNotEmpty()) { search = ""; list.onSearchChanged("") }
                searching = !searching
            }) {
                if (searching) Icon(Icons.Outlined.Close, "Close search") else Icon(Icons.Outlined.Search, "Search")
            }
        }
        if (preset == null) RootHeader("Tickets", searchAction, headerContent)
        else RivetHeader(preset.title, onBack = { navController.popBackStack() }, actions = searchAction, content = headerContent)

        activeView?.takeIf { preset == null }?.let { view ->
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = MaterialTheme.shapes.extraSmall
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(view.name, modifier = Modifier.padding(start = 8.dp, top = 4.dp, bottom = 4.dp),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer)
                        IconButton(onClick = { activeView = null }, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Outlined.Close, "Clear view", Modifier.size(14.dp))
                        }
                    }
                }
            }
        }

        val ls = list.state
        when {
            ls.isRefreshing -> LoadingScreen()
            ls.error != null -> ErrorScreen(userMessage(ls.error), onRetry = list::retry)
            ls.items.isEmpty() -> EmptyScreen("No tickets found", Icons.Outlined.ConfirmationNumber)
            selectedTab == 0 -> {
                // Open tickets — grouped by status
                val tickets = ls.items
                val statusOrder = tickets.map { it.status ?: "Unknown" }.distinct()
                val grouped = tickets.groupBy { it.status ?: "Unknown" }
                PullToRefreshList(list) {
                // bottom inset keeps the last card clear of the floating + button
                LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 88.dp)) {
                    statusOrder.forEach { status ->
                        val group = grouped[status] ?: return@forEach
                        val color = group.firstOrNull()?.statusColor
                        item(key = "header_$status") {
                            Row(
                                Modifier.fillMaxWidth()
                                    .padding(top = 12.dp, bottom = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    color = ticketStatusColor(color),
                                    shape = MaterialTheme.shapes.extraSmall,
                                    modifier = Modifier.size(10.dp)
                                ) {}
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    "$status  ·  ${group.size}",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        items(group, key = { it.id }) { t ->
                            TicketCard(t) { navController.navigate(Screen.TicketDetail.go(t.id)) }
                            Spacer(Modifier.height(8.dp))
                        }
                    }
                    if (ls.hasMore) {
                        item(key = "load_more") {
                            LoadMoreRow(ls.isLoadingMore, list::loadMore)
                        }
                    }
                }
}
            }
            else -> {
                // Closed tickets — simple flat list
                PullToRefreshList(list) {
LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 88.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(ls.items, key = { it.id }) { t ->
                        TicketCard(t, closed = true) { navController.navigate(Screen.TicketDetail.go(t.id)) }
                    }
                    if (ls.hasMore) {
                        item(key = "load_more") {
                            LoadMoreRow(ls.isLoadingMore, list::loadMore)
                        }
                    }
                }
}
            }
        }
    }

    if (showFilterSheet) {
        ModalBottomSheet(onDismissRequest = { showFilterSheet = false }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp)
                    .navigationBarsPadding()
                    .padding(bottom = 16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Filters", style = MaterialTheme.typography.titleLarge)
                    TextButton(onClick = {
                        priorityFilter = null
                        onsiteFilter = null
                        categoryFilter = null
                    }) {
                        Text("Clear all")
                    }
                }

                Spacer(Modifier.height(8.dp))
                SectionLabel("Priority")
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(null to "All", "critical" to "Critical", "high" to "High",
                           "medium" to "Medium", "low" to "Low").forEach { (value, label) ->
                        FilterChip(
                            colors = rivetChipColors(), shape = CircleShape,
                            selected = priorityFilter == value,
                            onClick = { priorityFilter = if (priorityFilter == value && value != null) null else value },
                            label = { Text(label) }
                        )
                    }
                }

                Spacer(Modifier.height(16.dp))
                SectionLabel("Location")
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        colors = rivetChipColors(), shape = CircleShape,
                        selected = onsiteFilter == null,
                        onClick = { onsiteFilter = null },
                        label = { Text("All") },
                    )
                    FilterChip(
                            colors = rivetChipColors(), shape = CircleShape,
                        selected = onsiteFilter == 1,
                        onClick = { onsiteFilter = if (onsiteFilter == 1) null else 1 },
                        label = { Text("On-Site") },
                        leadingIcon = { Icon(Icons.Outlined.LocationOn, null, Modifier.size(14.dp)) }
                    )
                    FilterChip(
                            colors = rivetChipColors(), shape = CircleShape,
                        selected = onsiteFilter == 0,
                        onClick = { onsiteFilter = if (onsiteFilter == 0) null else 0 },
                        label = { Text("Remote") },
                        leadingIcon = { Icon(Icons.Outlined.Wifi, null, Modifier.size(14.dp)) }
                    )
                }

                if (categories.isNotEmpty()) {
                    Spacer(Modifier.height(16.dp))
                    SectionLabel("Category")
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            colors = rivetChipColors(), shape = CircleShape,
                            selected = categoryFilter == null,
                            onClick = { categoryFilter = null },
                            label = { Text("All") },
                        )
                        categories.forEach { cat ->
                            FilterChip(
                            colors = rivetChipColors(), shape = CircleShape,
                                selected = categoryFilter == cat.id,
                                onClick = { categoryFilter = if (categoryFilter == cat.id) null else cat.id },
                                label = { Text(cat.name) },
                                leadingIcon = {
                                    Surface(
                                        color = ticketStatusColor(cat.color),
                                        shape = MaterialTheme.shapes.extraSmall,
                                        modifier = Modifier.size(10.dp)
                                    ) {}
                                }
                            )
                        }
                    }
                }

                Spacer(Modifier.height(24.dp))
                PrimaryButton("Done", { showFilterSheet = false }, Modifier.fillMaxWidth())
            }
        }
    }
    } // end Scaffold
}

@Composable
fun TicketCard(ticket: TicketSummary, closed: Boolean = false, onClick: () -> Unit) {
    val overdue = isOverdue(closed, ticket.dueAt, ticket.resolvedAt,
        java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.US).format(java.util.Date()))
    RivetTicketCard(
        number = "${ticket.number}",
        subject = ticket.subject,
        detail = listOfNotNull(ticket.client, ticket.assignedTo).filter { it.isNotBlank() }.joinToString(" · "),
        due = ticket.dueAt?.takeIf { it.isNotBlank() }?.let { (if (overdue) "Overdue " else "Due ") + fmtDate(it) },
        overdue = overdue,
        priority = ticket.priority,
        onClick = onClick,
    )
}
