package com.foleyit.itflow.ui.components

import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.foleyit.itflow.ui.branding.LocalCompanyBranding

/** What the headers of the main screens need from the app frame. */
data class RootChrome(
    val openMenu: () -> Unit = {},
    val openAlerts: () -> Unit = {},
    val openNotifications: () -> Unit = {},
    val hasUnread: Boolean = false,
    val userName: String = "",
)

val LocalRootChrome = compositionLocalOf { RootChrome() }

/** Header of a main screen: menu, title (the company name by default), alerts and notifications. */
@Composable
fun RootHeader(
    title: String? = null,
    screenActions: @Composable RowScope.() -> Unit = {},
    content: (@Composable ColumnScope.() -> Unit)? = null,
) {
    val chrome = LocalRootChrome.current
    val brand = LocalCompanyBranding.current
    // A server without an uploaded logo gets its name only (no duplicate text mark).
    val showMark = title == null && (brand.bitmap != null || !brand.fromServer)
    RivetHeader(
        title = title ?: brand.name,
        onMenu = chrome.openMenu,
        titleIcon = if (showMark) ({ BrandMark(size = 28.dp) }) else null,
        actions = {
            screenActions()
            IconButton(onClick = chrome.openAlerts) { Icon(Icons.Outlined.Warning, "Alerts") }
            IconButton(onClick = chrome.openNotifications) {
                Box {
                    Icon(Icons.Outlined.Notifications, "Notifications")
                    if (chrome.hasUnread) UnreadDot(Modifier.align(Alignment.TopEnd))
                }
            }
        },
        content = content,
    )
}
