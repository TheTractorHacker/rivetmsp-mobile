package com.foleyit.itflow.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.foleyit.itflow.ui.branding.CompanyLogo
import com.foleyit.itflow.ui.theme.brand

/** The header of the screens shown before sign-in: company logo, title and one line under it. */
@Composable
fun AuthHeader(title: String, subtitle: String) {
    Surface(
        color = MaterialTheme.brand.header,
        contentColor = MaterialTheme.brand.onHeader,
        shape = RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.statusBarsPadding().padding(start = 24.dp, end = 24.dp, top = 32.dp, bottom = 28.dp)) {
            CompanyLogo(Modifier.width(180.dp).height(62.dp))
            Spacer(Modifier.height(16.dp))
            Text(title, style = MaterialTheme.typography.headlineMedium)
            Spacer(Modifier.height(4.dp))
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.brand.headerMuted)
        }
    }
}
