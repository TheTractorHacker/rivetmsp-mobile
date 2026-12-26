package com.foleyit.itflow.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import com.foleyit.itflow.ui.util.rememberIsOnline
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.foleyit.itflow.ui.theme.ITFlowTheme
import com.foleyit.itflow.ui.theme.brand

/** The dark block at the top of a screen: navigation, title, actions and optional extra content. */
@Composable
fun RivetHeader(
    title: String,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    onMenu: (() -> Unit)? = null,
    titleIcon: (@Composable () -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    content: (@Composable ColumnScope.() -> Unit)? = null,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.brand.header,
        contentColor = MaterialTheme.brand.onHeader,
        shape = RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp),
    ) {
        val online by rememberIsOnline()
        Column(Modifier.statusBarsPadding().padding(bottom = if (content != null || !online) 16.dp else 8.dp)) {
            Row(
                Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                when {
                    onBack != null -> IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back") }
                    onMenu != null -> IconButton(onClick = onMenu) { Icon(Icons.Outlined.Menu, "Menu") }
                    else -> Spacer(Modifier.width(12.dp))
                }
                if (titleIcon != null) {
                    Spacer(Modifier.width(8.dp))
                    titleIcon()
                }
                Text(
                    title,
                    modifier = Modifier.weight(1f).padding(start = 8.dp),
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                actions()
            }
            if (!online) Box(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) { OfflineBanner() }
            if (content != null) {
                Column(
                    Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    content = content,
                )
            }
        }
    }
}

/** Filter or tab chips drawn on the header. The selected chip is kept in view. */
@Composable
fun HeaderChips(options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    val state = rememberLazyListState()
    LaunchedEffect(selected) {
        if (selected in options.indices && state.layoutInfo.visibleItemsInfo.none { it.index == selected }) {
            state.animateScrollToItem(selected)
        }
    }
    LazyRow(state = state, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        itemsIndexed(options) { index, label ->
            val on = index == selected
            Surface(
                onClick = { onSelect(index) },
                modifier = Modifier.semantics { this.selected = on },
                shape = CircleShape,
                color = if (on) Color.White else MaterialTheme.brand.headerTile,
                contentColor = if (on) MaterialTheme.brand.header else MaterialTheme.brand.onHeader,
            ) {
                Text(
                    label,
                    Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Medium,
                )
            }
        }
    }
}

@Preview
@Composable
private fun RivetHeaderPreview() {
    ITFlowTheme {
        RivetHeader("Tickets", onMenu = {}) { HeaderChips(listOf("Open", "Closed", "Mine"), 0) {} }
    }
}
