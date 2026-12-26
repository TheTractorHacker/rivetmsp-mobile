package com.foleyit.itflow.ui.screens.credentials

import androidx.biometric.BiometricPrompt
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.navigation.NavController
import com.foleyit.itflow.data.api.ApiClient
import com.foleyit.itflow.ui.components.*
import com.foleyit.itflow.ui.navigation.Screen
import com.foleyit.itflow.ui.util.BiometricCrypto
import com.foleyit.itflow.ui.util.PullToRefreshList
import com.foleyit.itflow.ui.util.rememberPagedList
import com.foleyit.itflow.ui.util.userMessage

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CredentialsScreen(navController: NavController) {
    var authenticated by remember { mutableStateOf(false) }
    var search by remember { mutableStateOf("") }
    val context = LocalContext.current
    val localActivity = androidx.activity.compose.LocalActivity.current

    fun authenticate() {
        val activity = localActivity as? FragmentActivity ?: return
        val crypto = try { BiometricCrypto.cryptoObject() } catch (_: Exception) { return }
        val executor = ContextCompat.getMainExecutor(context)
        val prompt = BiometricPrompt(activity, executor, object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                if (BiometricCrypto.confirm(result)) authenticated = true
            }
        })
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle("Verify identity")
            .setSubtitle("Access credentials")
            .setAllowedAuthenticators(androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG)
            .setNegativeButtonText("Cancel")
            .build()
        prompt.authenticate(info, crypto)
    }

    if (!authenticated) {
        Scaffold(topBar = { RivetHeader(title = "Credentials", onBack = { navController.popBackStack() }) }) { padding ->
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
                LockedCard("Verify your identity to view credentials", ::authenticate)
            }
        }
        return
    }

    val list = rememberPagedList<com.foleyit.itflow.data.api.CredentialSummary> { page, q ->
        ApiClient.service().getCredentials(search = q, page = page)
    }

    Scaffold(topBar = {
        RivetHeader("Credentials", onBack = { navController.popBackStack() }) {
            HeaderSearchField(search, { search = it; list.onSearchChanged(it) }, "Search credentials…")
        }
    }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            val ls = list.state
            when {
                ls.isRefreshing -> LoadingScreen()
                ls.error != null -> ErrorScreen(userMessage(ls.error), onRetry = list::retry)
                ls.items.isEmpty() -> EmptyScreen("No credentials found", Icons.Outlined.Lock)
                else -> {
                    PullToRefreshList(list) {
LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(ls.items, key = { it.id }) { c ->
                            RivetListCard(
                                title = c.name,
                                lines = listOfNotNull(c.client, c.uri),
                                badge = { Icon(Icons.Outlined.Lock, null) },
                                onClick = { navController.navigate(Screen.CredDetail.go(c.id)) },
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
}
