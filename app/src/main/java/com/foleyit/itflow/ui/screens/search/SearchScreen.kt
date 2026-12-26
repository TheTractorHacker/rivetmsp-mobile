package com.foleyit.itflow.ui.screens.search

import com.foleyit.itflow.ui.components.toneForPriority
import com.foleyit.itflow.ui.components.Tone
import com.foleyit.itflow.ui.components.RivetListCard
import androidx.compose.foundation.layout.Box
import com.foleyit.itflow.ui.components.HeaderSearchField
import com.foleyit.itflow.ui.components.RivetHeader
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.foleyit.itflow.data.api.ApiClient
import com.foleyit.itflow.data.api.AssetSummary
import com.foleyit.itflow.data.api.ClientSummary
import com.foleyit.itflow.data.api.SearchResult
import com.foleyit.itflow.data.api.TicketSummary
import com.foleyit.itflow.ui.components.EmptyScreen
import com.foleyit.itflow.ui.components.ErrorScreen
import com.foleyit.itflow.ui.components.LoadingScreen
import com.foleyit.itflow.ui.navigation.Screen
import com.foleyit.itflow.ui.theme.forPriority
import com.foleyit.itflow.ui.theme.statusColors
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.foleyit.itflow.ui.util.userMessage

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(navController: NavController) {
    var query by remember { mutableStateOf("") }
    var result by remember { mutableStateOf<SearchResult?>(null) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val focus = remember { FocusRequester() }
    var searchJob by remember { mutableStateOf<Job?>(null) }

    LaunchedEffect(Unit) { focus.requestFocus() }

    fun search(q: String) {
        searchJob?.cancel()
        error = null
        if (q.length < 2) { result = null; return }
        searchJob = scope.launch {
            delay(300)
            loading = true
            val r = runCatching { ApiClient.service().search(q) }
            result = r.getOrNull()
            error = r.exceptionOrNull()?.let { userMessage(it) }
            loading = false
        }
    }

    Scaffold(
        topBar = {
            RivetHeader("Search", onBack = { navController.popBackStack() }) {
                HeaderSearchField(
                    query,
                    { query = it; search(it); if (it.isEmpty()) { result = null; error = null } },
                    "Search…",
                    Modifier.focusRequester(focus),
                )
            }
        }
    ) { padding ->
        val r = result
        val hasResults = r != null && (r.tickets.isNotEmpty() || r.clients.isNotEmpty() || r.assets.isNotEmpty())
        Box(Modifier.fillMaxSize().padding(padding)) {
        when {
            loading -> LoadingScreen()
            error != null -> ErrorScreen(error ?: "Something went wrong")
            query.length < 2 -> EmptyScreen("Type at least 2 characters to search", Icons.Outlined.Search)
            !hasResults -> EmptyScreen("No results for \"$query\"", Icons.Outlined.SearchOff)
            else -> {
                val rr = r!!
                LazyColumn(
                    Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (rr.tickets.isNotEmpty()) {
                        item { SectionHeader("Tickets") }
                        items(rr.tickets) { t ->
                            TicketResultCard(t) { navController.navigate(Screen.TicketDetail.go(t.id)) }
                        }
                    }
                    if (rr.clients.isNotEmpty()) {
                        item { SectionHeader("Clients") }
                        items(rr.clients) { c ->
                            ClientResultCard(c) { navController.navigate(Screen.ClientDetail.go(c.id)) }
                        }
                    }
                    if (rr.assets.isNotEmpty()) {
                        item { SectionHeader("Assets") }
                        items(rr.assets) { a ->
                            AssetResultCard(a) { navController.navigate(Screen.AssetDetail.go(a.id)) }
                        }
                    }
                }
            }
        }
        }
    }
}

/** Ticket result row: the number sits in a square tinted by priority. */
@Composable
private fun TicketResultCard(t: TicketSummary, onClick: () -> Unit) {
    RivetListCard(
        title = t.subject,
        lines = listOf(listOfNotNull(t.status, t.client).filter { it.isNotBlank() }.joinToString(" · ")),
        tone = toneForPriority(t.priority),
        badge = { Text("${t.number}", style = MaterialTheme.typography.labelLarge) },
        onClick = onClick,
    )
}

@Composable
private fun ClientResultCard(c: ClientSummary, onClick: () -> Unit) {
    RivetListCard(
        title = c.name,
        badge = { Text(c.name.firstOrNull()?.uppercaseChar()?.toString() ?: "?") },
        onClick = onClick,
    )
}

@Composable
private fun AssetResultCard(a: AssetSummary, onClick: () -> Unit) {
    RivetListCard(
        title = a.name,
        lines = listOf(
            listOf(listOfNotNull(a.make, a.model).joinToString(" "), a.client.orEmpty())
                .filter { it.isNotBlank() }.joinToString(" · ")
        ),
        tone = Tone.Green,
        badge = { Icon(Icons.Outlined.Devices, null) },
        onClick = onClick,
    )
}

@Composable
private fun SectionHeader(title: String) {
    Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 6.dp))
}
