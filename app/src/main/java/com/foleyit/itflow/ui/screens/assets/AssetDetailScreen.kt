package com.foleyit.itflow.ui.screens.assets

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
                    asset.type?.let {
                        Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.brand.headerMuted)
                    }
                    asset.status?.let { RivetPill(it, Tone.Green) }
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
                            Card(modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large) {
                                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Outlined.QrCode, null,
                                        tint = MaterialTheme.colorScheme.outline, modifier = Modifier.size(20.dp))
                                    Spacer(Modifier.width(10.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text("Serial Number", style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.outline)
                                        Text(a.serial, fontFamily = FontFamily.Monospace,
                                            fontWeight = FontWeight.Medium)
                                    }
                                    IconButton(onClick = {
                                        scope.launch {
                                            clipboard.setClipEntry(
                                                ClipEntry(android.content.ClipData.newPlainText("Serial", a.serial))
                                            )
                                            snackbar.showSnackbar("Serial copied")
                                        }
                                    }) {
                                        Icon(Icons.Outlined.ContentCopy, "Copy", Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }

                    // Details
                    item {
                        Card(modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large) {
                            Column(Modifier.padding(16.dp)) {
                                Text("Details", style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Spacer(Modifier.height(8.dp))
                                AssetRow("Client", a.client)
                                AssetRow("Make", a.make)
                                AssetRow("Model", a.model)
                                AssetRow("OS", a.os)
                                AssetRow("Location", a.locationName?.takeIf { it.isNotBlank() }
                                    ?: a.physicalLocation)
                                AssetRow("Contact", a.contactName)
                                a.contactPhone?.takeIf { it.isNotBlank() }?.let { phone ->
                                    Row(
                                        Modifier.fillMaxWidth()
                                            .clickable(onClickLabel = "Call", role = Role.Button) {
                                                // A tablet without a dialer must not crash the screen.
                                                runCatching {
                                                    context.startActivity(Intent(Intent.ACTION_DIAL,
                                                        Uri.fromParts("tel", phone, null)))
                                                }.onFailure {
                                                    scope.launch { snackbar.showSnackbar("No app on this device can call") }
                                                }
                                            }
                                            .heightIn(min = 48.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text("Phone", modifier = Modifier.width(120.dp),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Icon(Icons.Outlined.Phone, null, Modifier.size(16.dp),
                                            tint = MaterialTheme.colorScheme.primary)
                                        Spacer(Modifier.width(6.dp))
                                        Text(phone, style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.primary)
                                    }
                                }
                                AssetRow("Purchase Date", fmtDate(a.purchaseDate))
                                val expired = isWarrantyExpired(a.warrantyExpire,
                                    java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date()))
                                AssetRow("Warranty Expires",
                                    fmtDate(a.warrantyExpire).let { if (expired) "$it (expired)" else it },
                                    alert = expired)
                            }
                        }
                    }

                    if (!a.description.isNullOrBlank()) {
                        item {
                            Card(modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large) {
                                Column(Modifier.padding(16.dp)) {
                                    Text("Description", style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Spacer(Modifier.height(8.dp))
                                    Text(a.description)
                                }
                            }
                        }
                    }

                    // Notes
                    if (!a.notes.isNullOrBlank()) {
                        item {
                            Card(modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large) {
                                Column(Modifier.padding(16.dp)) {
                                    Text("Notes", style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Spacer(Modifier.height(8.dp))
                                    Text(a.notes)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AssetRow(label: String, value: String?, alert: Boolean = false) {
    if (value.isNullOrBlank()) return
    Row(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
        Text(label, modifier = Modifier.width(120.dp),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (alert) FontWeight.SemiBold else FontWeight.Medium,
            color = if (alert) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
    }
}
