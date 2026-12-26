package com.foleyit.itflow.ui.components

import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.Search
import androidx.compose.ui.graphics.luminance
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

/** Keeps the status bar dark once a scrolling header has moved away. */
@Composable
fun StatusBarScrim() {
    Box(Modifier.fillMaxWidth().windowInsetsTopHeight(WindowInsets.statusBars).background(MaterialTheme.brand.header))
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
            HeaderChip(label, index == selected) { onSelect(index) }
        }
    }
}

@Composable
fun HeaderChip(label: String, selected: Boolean, leading: (@Composable () -> Unit)? = null, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        modifier = Modifier.semantics { this.selected = selected },
        shape = CircleShape,
        color = if (selected) Color.White else MaterialTheme.brand.headerTile,
        contentColor = if (selected) MaterialTheme.brand.header else MaterialTheme.brand.onHeader,
    ) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Medium, maxLines = 1)
            if (leading != null) {
                Spacer(Modifier.width(6.dp))
                leading()
            }
        }
    }
}

/** The search box that sits in a header. */
@Composable
fun HeaderSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    onSearch: (() -> Unit)? = null,
) {
    val container = with(MaterialTheme.colorScheme) {
        if (background.luminance() < 0.5f) surfaceContainer else surfaceContainerLowest
    }
    TextField(
        value = value,
        onValueChange = onValueChange,
        keyboardOptions = KeyboardOptions(imeAction = if (onSearch != null) ImeAction.Search else ImeAction.Default),
        keyboardActions = KeyboardActions(onSearch = { onSearch?.invoke() }),
        modifier = modifier.fillMaxWidth(),
        placeholder = { Text(placeholder, maxLines = 1) },
        leadingIcon = { Icon(Icons.Outlined.Search, null, Modifier.size(20.dp)) },
        trailingIcon = if (value.isEmpty()) null else {
            { IconButton(onClick = { onValueChange("") }) { Icon(Icons.Outlined.Clear, "Clear search", Modifier.size(18.dp)) } }
        },
        singleLine = true,
        shape = CircleShape,
        colors = TextFieldDefaults.colors(
            focusedContainerColor = container,
            unfocusedContainerColor = container,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
        ),
    )
}

@Preview
@Composable
private fun RivetHeaderPreview() {
    ITFlowTheme {
        RivetHeader("Tickets", onMenu = {}) { HeaderChips(listOf("Open", "Closed", "Mine"), 0) {} }
    }
}
