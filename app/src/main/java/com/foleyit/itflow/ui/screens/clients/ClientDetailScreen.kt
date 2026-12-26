package com.foleyit.itflow.ui.screens.clients

import com.foleyit.itflow.ui.screens.assets.assetTypeIcon
import com.foleyit.itflow.ui.components.toneForPriority
import com.foleyit.itflow.ui.components.ActionTile
import com.foleyit.itflow.ui.components.KeyValueCard
import com.foleyit.itflow.ui.components.KeyValue
import com.foleyit.itflow.ui.components.Tone
import com.foleyit.itflow.ui.components.RivetPill
import com.foleyit.itflow.ui.components.RivetCard
import com.foleyit.itflow.ui.components.RivetListCard
import com.foleyit.itflow.ui.theme.brand
import com.foleyit.itflow.ui.components.HeaderChips
import com.foleyit.itflow.ui.components.RivetHeader
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.foleyit.itflow.data.api.*
import com.foleyit.itflow.ui.components.EmptyScreen
import com.foleyit.itflow.ui.components.ErrorScreen
import com.foleyit.itflow.ui.components.LoadingScreen
import com.foleyit.itflow.ui.navigation.Screen
import com.foleyit.itflow.ui.util.BiometricCrypto
import com.foleyit.itflow.ui.util.initialOf
import com.foleyit.itflow.ui.util.nameOrFallback
import kotlinx.coroutines.launch
import com.foleyit.itflow.ui.util.userMessage

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClientDetailScreen(id: Int, navController: NavController) {
    var clientState by remember { mutableStateOf<Result<ClientDetail>?>(null) }
    var selectedTab by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    fun loadClient() { scope.launch { clientState = runCatching { ApiClient.service().getClient(id) } } }
    LaunchedEffect(Unit) { loadClient() }

    val tabs = listOf("Info", "Tickets", "Contacts", "Assets", "Locations", "Credentials", "Contracts", "Files")

    Scaffold(
        topBar = {
            val client = clientState?.getOrNull()
            RivetHeader(
                client?.let { nameOrFallback(it.name, "Unnamed client") } ?: "Client",
                onBack = { navController.popBackStack() },
                content = if (client == null) null else ({
                    val place = listOfNotNull(client.city, client.state).filter { it.isNotBlank() }.joinToString(", ")
                    Text(
                        listOf(place, "${client.openTickets} open").filter { it.isNotBlank() }.joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.brand.headerMuted,
                    )
                    HeaderChips(tabs, selectedTab) { selectedTab = it }
                }),
            )
        }
    ) { padding ->
        when {
            clientState == null -> LoadingScreen()
            clientState!!.isFailure -> ErrorScreen(userMessage(clientState!!.exceptionOrNull()!!), onRetry = ::loadClient)
            else -> {
                val client = clientState!!.getOrThrow()
                Column(Modifier.fillMaxSize().padding(padding)) {
                    // Tab content
                    when (selectedTab) {
                        0 -> ClientInfoTab(client, context)
                        1 -> ClientTicketsTab(id, navController)
                        2 -> ClientContactsTab(client.contacts, context)
                        3 -> ClientAssetsTab(id, navController)
                        4 -> ClientLocationsTab(id, context)
                        5 -> ClientCredentialsTab(id, navController)
                        6 -> ClientContractsTab(id, navController)
                        7 -> ClientFilesTab(id, navController)
                    }
                }
            }
        }
    }
}

@Composable
private fun ClientInfoTab(client: ClientDetail, context: android.content.Context) {
    val dial = client.phone?.takeIf { it.isNotBlank() }?.let { phone ->
        { context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phone"))) }
    }
    val browse = client.website?.takeIf { it.isNotBlank() }?.let { site ->
        { com.foleyit.itflow.ui.util.openWebUrl(context, site); Unit }
    }
    val address = listOf(
        client.address.orEmpty(),
        listOfNotNull(client.city, client.state).filter { it.isNotBlank() }.joinToString(", "),
        client.zip.orEmpty(),
    ).filter { it.isNotBlank() }.joinToString(", ")
    val rows = listOfNotNull(
        client.phone?.takeIf { it.isNotBlank() }?.let { KeyValue("Phone", it, onClick = dial) },
        client.website?.takeIf { it.isNotBlank() }?.let { KeyValue("Website", it, onClick = browse) },
        address.takeIf { it.isNotBlank() }?.let { KeyValue("Address", it) },
    )
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (dial != null || browse != null) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (dial != null) ActionTile(Icons.Outlined.Phone, "Call", dial, Modifier.weight(1f))
                    if (browse != null) ActionTile(Icons.Outlined.Language, "Website", browse, Modifier.weight(1f))
                }
            }
        }
        if (rows.isNotEmpty()) {
            item { Text("Contact Info", style = MaterialTheme.typography.titleMedium) }
            item { KeyValueCard(rows) }
        }
        if (!client.notes.isNullOrBlank()) {
            item { Text("Notes", style = MaterialTheme.typography.titleMedium) }
            item { RivetCard { Text(client.notes) } }
        }
    }
}

@Composable
private fun ClientTicketsTab(clientId: Int, navController: NavController) {
    var state by remember { mutableStateOf<Result<List<TicketSummary>>?>(null) }
    val scope = rememberCoroutineScope()
    fun load() { scope.launch { state = runCatching { ApiClient.service().getClientTickets(clientId) } } }
    LaunchedEffect(Unit) { load() }
    when {
        state == null -> LoadingScreen()
        state!!.isFailure -> ErrorScreen(userMessage(state!!.exceptionOrNull()!!), onRetry = ::load)
        else -> {
            val tickets = state!!.getOrThrow()
            if (tickets.isEmpty()) { EmptyScreen("No tickets", Icons.Outlined.ConfirmationNumber); return }
            LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(tickets) { t ->
                    TicketRow(t) { navController.navigate(Screen.TicketDetail.go(t.id)) }
                }
            }
        }
    }
}

@Composable
private fun TicketRow(t: TicketSummary, onClick: () -> Unit) {
    RivetListCard(
        title = t.subject,
        lines = listOfNotNull(t.status),
        tone = if (t.resolvedAt != null) Tone.Green else toneForPriority(t.priority),
        badge = { Text("${t.number}") },
        onClick = onClick,
    )
}

@Composable
private fun ClientContactsTab(contacts: List<Contact>, context: android.content.Context) {
    if (contacts.isEmpty()) { EmptyScreen("No contacts", Icons.Outlined.People); return }
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(contacts) { c ->
            RivetListCard(
                title = c.name,
                lines = listOfNotNull(c.title, c.phone),
                badge = { Text(initialOf(c.name)) },
                trailing = {
                    Row {
                        c.phone?.takeIf { it.isNotBlank() }?.let { phone ->
                            IconButton(onClick = { context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phone"))) }) {
                                Icon(Icons.Outlined.Phone, "Call")
                            }
                        }
                        c.email?.takeIf { it.isNotBlank() }?.let { email ->
                            IconButton(onClick = { context.startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:$email"))) }) {
                                Icon(Icons.Outlined.Email, "Email")
                            }
                        }
                    }
                },
            )
        }
    }
}

@Composable
private fun ClientAssetsTab(clientId: Int, navController: NavController) {
    var state by remember { mutableStateOf<Result<List<AssetSummary>>?>(null) }
    val scope = rememberCoroutineScope()
    fun load() { scope.launch { state = runCatching { ApiClient.service().getClientAssets(clientId) } } }
    LaunchedEffect(Unit) { load() }
    when {
        state == null -> LoadingScreen()
        state!!.isFailure -> ErrorScreen(userMessage(state!!.exceptionOrNull()!!), onRetry = ::load)
        else -> {
            val assets = state!!.getOrThrow()
            if (assets.isEmpty()) { EmptyScreen("No assets", Icons.Outlined.Devices); return }
            LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(assets) { a ->
                    RivetListCard(
                        title = a.name,
                        lines = listOf(listOfNotNull(a.type, listOfNotNull(a.make, a.model).joinToString(" "))
                            .filter { it.isNotBlank() }.joinToString(" · ")),
                        tone = Tone.Green,
                        badge = { Icon(assetTypeIcon(a.type), null) },
                        onClick = { navController.navigate(Screen.AssetDetail.go(a.id)) },
                    )
                }
            }
        }
    }
}

@Composable
private fun ClientLocationsTab(clientId: Int, context: android.content.Context) {
    var state by remember { mutableStateOf<Result<List<ClientLocation>>?>(null) }
    val scope = rememberCoroutineScope()
    fun load() { scope.launch { state = runCatching { ApiClient.service().getClientLocations(clientId) } } }
    LaunchedEffect(Unit) { load() }
    when {
        state == null -> LoadingScreen()
        state!!.isFailure -> ErrorScreen(userMessage(state!!.exceptionOrNull()!!), onRetry = ::load)
        else -> {
            val locs = state!!.getOrThrow()
            if (locs.isEmpty()) { EmptyScreen("No locations", Icons.Outlined.LocationOn); return }
            LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(locs) { loc ->
                    RivetListCard(
                        title = loc.name ?: "Location",
                        lines = listOf(
                            loc.address.orEmpty(),
                            listOfNotNull(loc.city, loc.state, loc.zip).filter { it.isNotBlank() }.joinToString(", "),
                        ),
                        badge = { Icon(Icons.Outlined.Business, null) },
                        trailing = { if (loc.primary) RivetPill("Primary", Tone.Blue) },
                        below = loc.phone?.takeIf { it.isNotBlank() }?.let { phone ->
                            {
                                TextButton(onClick = { context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phone"))) }) {
                                    Icon(Icons.Outlined.Phone, null, Modifier.size(16.dp)); Spacer(Modifier.width(6.dp)); Text(phone)
                                }
                            }
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun ClientCredentialsTab(clientId: Int, navController: NavController) {
    var biometricPassed by remember { mutableStateOf(false) }
    var state by remember { mutableStateOf<Result<List<CredentialSummary>>?>(null) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val localActivity = androidx.activity.compose.LocalActivity.current
    fun load() { scope.launch { state = runCatching { ApiClient.service().getClientCredentials(clientId) } } }

    // Biometric gate — must pass before fetching or showing any credentials
    if (!biometricPassed) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Outlined.Fingerprint, null, modifier = Modifier.size(64.dp),
                    tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.height(16.dp))
                Text("Authentication required to view credentials",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(16.dp))
                Button(onClick = {
                    val activity = localActivity as? androidx.fragment.app.FragmentActivity ?: return@Button
                    val crypto = try { BiometricCrypto.cryptoObject() } catch (_: Exception) { return@Button }
                    val executor = androidx.core.content.ContextCompat.getMainExecutor(context)
                    val prompt = androidx.biometric.BiometricPrompt(activity, executor,
                        object : androidx.biometric.BiometricPrompt.AuthenticationCallback() {
                            override fun onAuthenticationSucceeded(result: androidx.biometric.BiometricPrompt.AuthenticationResult) {
                                if (BiometricCrypto.confirm(result)) {
                                    biometricPassed = true
                                    load()
                                }
                            }
                        })
                    prompt.authenticate(androidx.biometric.BiometricPrompt.PromptInfo.Builder()
                        .setTitle("Verify identity")
                        .setSubtitle("Access client credentials")
                        .setAllowedAuthenticators(androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG)
                        .setNegativeButtonText("Cancel")
                        .build(),
                        crypto)
                }) {
                    Icon(Icons.Outlined.Fingerprint, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Authenticate")
                }
            }
        }
        return
    }
    // Only reaches here after biometric success
    when {
        state == null -> LoadingScreen()
        state!!.isFailure -> ErrorScreen(userMessage(state!!.exceptionOrNull()!!), onRetry = ::load)
        else -> {
            val creds = state!!.getOrThrow()
            if (creds.isEmpty()) { EmptyScreen("No credentials", Icons.Outlined.Lock); return }
            LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(creds) { c ->
                    RivetListCard(
                        title = c.name,
                        lines = listOfNotNull(c.uri),
                        badge = { Icon(Icons.Outlined.Lock, null) },
                        onClick = { navController.navigate(Screen.CredDetail.go(c.id)) },
                    )
                }
            }
        }
    }
}

@Composable
private fun ClientContractsTab(clientId: Int, navController: NavController) {
    var state by remember { mutableStateOf<Result<List<ClientContract>>?>(null) }
    val scope = rememberCoroutineScope()
    fun load() { scope.launch { state = runCatching { ApiClient.service().getClientContracts(clientId) } } }
    LaunchedEffect(Unit) { load() }
    when {
        state == null -> LoadingScreen()
        state!!.isFailure -> ErrorScreen(userMessage(state!!.exceptionOrNull()!!), onRetry = ::load)
        else -> {
            val contracts = state!!.getOrThrow()
            if (contracts.isEmpty()) { EmptyScreen("No contracts", Icons.Outlined.Description); return }
            LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(contracts) { c ->
                    RivetListCard(
                        title = c.name ?: "",
                        lines = listOf(listOfNotNull(c.type, c.status).filter { it.isNotBlank() }.joinToString(" · ")),
                        badge = { Icon(Icons.Outlined.Description, null) },
                        onClick = { navController.navigate(Screen.ContractDetail.go(c.id)) },
                    )
                }
            }
        }
    }
}

@Composable
private fun ClientFilesTab(clientId: Int, navController: NavController) {
    var state by remember { mutableStateOf<Result<List<ClientFile>>?>(null) }
    val scope = rememberCoroutineScope()
    fun load() { scope.launch { state = runCatching { ApiClient.service().getClientFiles(clientId) } } }
    LaunchedEffect(Unit) { load() }
    when {
        state == null -> LoadingScreen()
        state!!.isFailure -> ErrorScreen(userMessage(state!!.exceptionOrNull()!!), onRetry = ::load)
        else -> {
            val files = state!!.getOrThrow()
            if (files.isEmpty()) { EmptyScreen("No signed forms yet", Icons.Outlined.Description); return }
            LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(files) { f ->
                    RivetListCard(
                        title = "Outtake Form · #${f.ticketNumber}",
                        lines = listOfNotNull(f.ticketSubject, "Signed by ${f.signedName ?: "?"}"),
                        tone = Tone.Green,
                        badge = { Icon(Icons.Outlined.Draw, null) },
                        onClick = { navController.navigate(Screen.OuttakeSign.go(f.id)) },
                    )
                }
            }
        }
    }
}
