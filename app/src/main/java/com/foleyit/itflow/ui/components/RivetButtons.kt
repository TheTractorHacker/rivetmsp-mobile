package com.foleyit.itflow.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.foleyit.itflow.ui.theme.ITFlowTheme
import com.foleyit.itflow.ui.theme.brand

@Composable
private fun RowScope.ButtonLabel(text: String, icon: ImageVector?) {
    if (icon != null) {
        Icon(icon, null, Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
    }
    Text(text, textAlign = TextAlign.Center)
}

@Composable
fun PrimaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null, enabled: Boolean = true) {
    Button(
        onClick = onClick,
        modifier = modifier.heightIn(min = 50.dp),
        enabled = enabled,
        shape = CircleShape,
        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.brand.header, contentColor = MaterialTheme.brand.onHeader),
    ) { ButtonLabel(text, icon) }
}

@Composable
fun SecondaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null, enabled: Boolean = true) {
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.heightIn(min = 50.dp),
        enabled = enabled,
        shape = CircleShape,
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = with(MaterialTheme.colorScheme) { if (dark) surfaceContainer else surfaceContainerLowest },
            contentColor = MaterialTheme.colorScheme.onSurface,
        ),
    ) { ButtonLabel(text, icon) }
}

/** The filled action of a dialog; red when it throws something away or signs out. */
@Composable
fun DialogButton(onClick: () -> Unit, destructive: Boolean = false, enabled: Boolean = true, content: @Composable RowScope.() -> Unit) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = CircleShape,
        colors = if (destructive) {
            ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error, contentColor = MaterialTheme.colorScheme.onError)
        } else {
            ButtonDefaults.buttonColors(containerColor = MaterialTheme.brand.header, contentColor = MaterialTheme.brand.onHeader)
        },
        content = content,
    )
}

/** A choice chip used in sheets and forms. */
@Composable
fun RivetChip(label: String, selected: Boolean, onClick: () -> Unit, icon: ImageVector? = null) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label) },
        leadingIcon = if (icon == null) null else ({ Icon(icon, null, Modifier.size(16.dp)) }),
        shape = CircleShape,
        colors = rivetChipColors(),
    )
}

@Composable
fun rivetChipColors() = FilterChipDefaults.filterChipColors(
    selectedContainerColor = MaterialTheme.brand.header,
    selectedLabelColor = MaterialTheme.brand.onHeader,
    selectedLeadingIconColor = MaterialTheme.brand.onHeader,
)

@Preview
@Composable
private fun RivetButtonsPreview() {
    ITFlowTheme {
        Column(Modifier.padding(16.dp)) {
            PrimaryButton("New Ticket", {}, Modifier.fillMaxWidth(), Icons.Outlined.Add)
            SecondaryButton("Cancel", {}, Modifier.fillMaxWidth())
        }
    }
}
