package com.foleyit.itflow.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

/** The "prove it is you" card shown before anything secret. It only draws; the caller authenticates. */
@Composable
fun LockedCard(message: String, onAuthenticate: () -> Unit, error: String? = null) {
    RivetCard(Modifier.padding(16.dp)) {
        Column(Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            RivetBadge(Tone.Blue) { Icon(Icons.Outlined.Lock, null, Modifier.padding(8.dp).size(28.dp)) }
            Spacer(Modifier.height(16.dp))
            Text("Authentication Required", style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
            Spacer(Modifier.height(6.dp))
            Text(message, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
            error?.let {
                Spacer(Modifier.height(12.dp))
                Text(it, color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center)
            }
            Spacer(Modifier.height(16.dp))
            PrimaryButton("Authenticate", onAuthenticate, Modifier.fillMaxWidth(), Icons.Outlined.Fingerprint)
        }
    }
}
