package com.foleyit.itflow.ui.screens.assets

import com.foleyit.itflow.ui.components.RivetCard
import com.foleyit.itflow.ui.components.SectionLabel
import com.foleyit.itflow.ui.components.KeyValueCard
import com.foleyit.itflow.ui.components.KeyValue
import com.foleyit.itflow.ui.components.RivetListCard
import com.foleyit.itflow.ui.theme.brand
import com.foleyit.itflow.ui.components.Tone
import com.foleyit.itflow.ui.components.RivetPill
import com.foleyit.itflow.ui.components.PrimaryButton
import com.foleyit.itflow.ui.components.RivetHeader
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.foleyit.itflow.data.api.ApiClient
import com.foleyit.itflow.data.api.AssetDetail
import com.foleyit.itflow.ui.util.fmtDate
import com.foleyit.itflow.ui.navigation.Screen
import com.foleyit.itflow.ui.components.ErrorScreen
import com.foleyit.itflow.ui.components.LoadingScreen
import kotlinx.coroutines.launch
import com.foleyit.itflow.ui.util.userMessage

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AssetDetailScreen(id: Int, navController: NavController) {
    var state by remember { mutableStateOf<Result<AssetDetail>?>(null) }
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboard.current
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }

    fun load() { scope.launch { state = runCatching { ApiClient.service().getAsset(id) } } }
    LaunchedEffect(Unit) { load() }

    Scaffold(
        topBar = {
            val asset = state?.getOrNull()
            RivetHeader(
                "Asset",
                onBack = { navController.popBackStack() },
                content = if (asset == null) null else ({
                    Text(asset.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    val what = assetSubtitle(asset.type, asset.make, asset.model)
                    if (what.isNotEmpty()) {
                        Text(what, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.brand.headerMuted)
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        asset.status?.takeIf { it.isNotBlank() }?.let { RivetPill(it, Tone.Green) }
                        if (warrantyExpiredToday(asset.warrantyExpire)) RivetPill("Warranty expired", Tone.Red)
                    }
                }),
            )
        },
        snackbarHost = { SnackbarHost(snackbar) }
    ) { padding ->
        when {
            state == null -> LoadingScreen()
            state!!.isFailure -> ErrorScreen(userMessage(state!!.exceptionOrNull()!!), onRetry = ::load)
            else -> {
                val a = state!!.getOrThrow()
                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(padding),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item {
                        PrimaryButton(
                            "Create ticket for this asset",
                            onClick = { navController.navigate(Screen.CreateTicket.go(a.id)) },
                            modifier = Modifier.fillMaxWidth(),
                            icon = Icons.Outlined.Add,
                        )
                    }

                    // Serial number with copy
                    if (!a.serial.isNullOrBlank()) {
                        item {
                            RivetListCard(
                                title = a.serial,
                                lines = listOf("Serial Number"),
                                badge = { Icon(Icons.Outlined.QrCode, null) },
                                trailing = {
                                    IconButton(onClick = {
                                        scope.launch {
                                            clipboard.setClipEntry(
                                                ClipEntry(android.content.ClipData.newPlainText("Serial", a.serial))
                                            )
                                            snackbar.showSnackbar("Serial copied")
                                        }
                                    }) {
                                        Icon(Icons.Outlined.ContentCopy, "Copy", tint = MaterialTheme.colorScheme.primary)
                                    }
                                },
                            )
                        }
                    }

                    val expired = warrantyExpiredToday(a.warrantyExpire)
                    val rows = buildList {
                        fun row(label: String, value: String?, tone: Tone? = null) {
                            if (!value.isNullOrBlank()) add(KeyValue(label, value, tone))
                        }
                        row("Client", a.client)
                        row("Make", a.make)
                        row("Model", a.model)
                        row("OS", a.os)
                        row("Location", a.locationName?.takeIf { it.isNotBlank() } ?: a.physicalLocation)
                        row("Contact", a.contactName)
                        a.contactPhone?.takeIf { it.isNotBlank() }?.let { phone ->
                            add(KeyValue("Phone", phone, actionLabel = "Call") {
                                // A tablet without a dialer must not crash the screen.
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", phone, null)))
                                }.onFailure {
                                    scope.launch { snackbar.showSnackbar("No app on this device can call") }
                                }
                            })
                        }
                        row("Purchase Date", fmtDate(a.purchaseDate))
                        row("Warranty Expires",
                            fmtDate(a.warrantyExpire).let { if (expired && it.isNotBlank()) "$it (expired)" else it },
                            if (expired) Tone.Red else null)
                    }
                    if (rows.isNotEmpty()) {
                        item { SectionLabel("Details") }
                        item { KeyValueCard(rows) }
                    }

                    if (!a.description.isNullOrBlank()) {
                        item { SectionLabel("Description") }
                        item { RivetCard { Text(a.description) } }
                    }

                    // Notes
                    if (!a.notes.isNullOrBlank()) {
                        item { SectionLabel("Notes") }
                        item { RivetCard { Text(a.notes) } }
                    }
                }
            }
        }
    }
}

internal fun assetSubtitle(type: String?, make: String?, model: String?): String {
    val device = listOfNotNull(make, model).filter { it.isNotBlank() }.joinToString(" ")
    return listOfNotNull(type, device).filter { it.isNotBlank() }.joinToString(" · ")
}

private fun warrantyExpiredToday(expires: String?): Boolean = isWarrantyExpired(
    expires, java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date()))
