package com.foleyit.itflow.ui.components

import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.style.TextOverflow
import com.foleyit.itflow.ui.theme.brand
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.foleyit.itflow.ui.navigation.BottomNavItem
import com.foleyit.itflow.ui.navigation.Screen

/** Company artwork takes precedence; product artwork is only the unconfigured fallback. */
@Composable
fun BrandMark(size: Dp, modifier: Modifier = Modifier) {
    com.foleyit.itflow.ui.branding.CompanyLogo(modifier.width(size * 2.6f).height(size))
}

@Composable
fun UnreadDot(modifier: Modifier = Modifier) {
    Box(
        modifier
            .size(8.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.error)
    )
}

@Composable
private fun DrawerLeadingIcon(icon: androidx.compose.ui.graphics.vector.ImageVector, showDot: Boolean = false) {
    Box {
        Icon(icon, null, tint = MaterialTheme.colorScheme.primary)
        if (showDot) {
            UnreadDot(Modifier.align(Alignment.TopEnd).offset(x = 3.dp, y = (-2).dp))
        }
    }
}

private val DrawerItemPadding = Modifier.padding(horizontal = 12.dp)

/**
 * Nav drawer content: header band (avatar + name + email — the app has no separate "role"
 * field on [com.foleyit.itflow.data.api.UserInfo], so email fills that line, same as the
 * account menu it replaces used to show), two grouped item lists, a divider, then Profile /
 * dark-mode row / Sign out pinned at the bottom. Opening a nav item is expected to close the
 * drawer (caller's [onNavigate] should do that); the dark-mode row deliberately does not.
 */
@Composable
fun AppDrawerContent(
    userName: String,
    userEmail: String,
    hasUnreadNotifications: Boolean,
    isDarkMode: Boolean,
    onToggleDarkMode: (Boolean) -> Unit,
    onNavigate: (String) -> Unit,
    onSignOut: () -> Unit,
) {
    ModalDrawerSheet(
        modifier = Modifier.width(300.dp).fillMaxHeight(),
        drawerContainerColor = with(MaterialTheme.colorScheme) { if (isDarkMode) surfaceContainer else surfaceContainerLowest },
        windowInsets = WindowInsets(0, 0, 0, 0),
    ) {
        Surface(color = MaterialTheme.brand.header, contentColor = MaterialTheme.brand.onHeader, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth().statusBarsPadding().padding(20.dp)) {
                Text(
                    userName.ifBlank { "Account" }, style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                Text(
                    userEmail.ifBlank { "No email on file" }, style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.brand.headerMuted, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                Text("Signed in · Account", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.brand.headerMuted)
            }
        }
        // Scrollable middle section — everything below (Profile/dark-mode/Sign out) must stay
        // pinned and visible even when this list alone is taller than the screen (header + 3 +
        // divider + 6 items comfortably exceeds a typical phone height once you add the pinned
        // section on top; without its own scroll, a plain Column would just clip the overflow
        // instead of scrolling it, silently hiding Sign out on shorter devices).
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
        ) {
            Spacer(Modifier.height(8.dp))

            NavigationDrawerItem(
                label = { Text("Home") }, icon = { DrawerLeadingIcon(Icons.Outlined.Dashboard) },
                selected = false, onClick = { onNavigate(Screen.Dashboard.route) }, modifier = DrawerItemPadding,
            )
            NavigationDrawerItem(
                label = { Text("Search") }, icon = { DrawerLeadingIcon(Icons.Outlined.Search) },
                selected = false, onClick = { onNavigate(Screen.Search.route) }, modifier = DrawerItemPadding,
            )
            NavigationDrawerItem(
                label = { Text("Notifications") },
                icon = { DrawerLeadingIcon(Icons.Outlined.Notifications, hasUnreadNotifications) },
                selected = false, onClick = { onNavigate(Screen.Notifications.route) }, modifier = DrawerItemPadding,
            )
            NavigationDrawerItem(
                label = { Text("Alerts") }, icon = { DrawerLeadingIcon(Icons.Outlined.Warning) },
                selected = false, onClick = { onNavigate(Screen.Alerts.route) }, modifier = DrawerItemPadding,
            )

            HorizontalDivider(Modifier.padding(vertical = 8.dp, horizontal = 12.dp))

            NavigationDrawerItem(
                label = { Text("Projects") }, icon = { DrawerLeadingIcon(Icons.Outlined.AccountTree) },
                selected = false, onClick = { onNavigate(Screen.Projects.route) }, modifier = DrawerItemPadding,
            )
            NavigationDrawerItem(
                label = { Text("Reports") }, icon = { DrawerLeadingIcon(Icons.Outlined.Assessment) },
                selected = false, onClick = { onNavigate(Screen.ReportsHub.route) }, modifier = DrawerItemPadding,
            )
            NavigationDrawerItem(
                label = { Text("Knowledge Base") }, icon = { DrawerLeadingIcon(Icons.AutoMirrored.Outlined.MenuBook) },
                selected = false, onClick = { onNavigate(Screen.KnowledgeBase.route) }, modifier = DrawerItemPadding,
            )
            NavigationDrawerItem(
                label = { Text("Credentials") }, icon = { DrawerLeadingIcon(Icons.Outlined.Lock) },
                selected = false, onClick = { onNavigate(Screen.Credentials.route) }, modifier = DrawerItemPadding,
            )
            NavigationDrawerItem(
                label = { Text("Contracts") }, icon = { DrawerLeadingIcon(Icons.Outlined.Description) },
                selected = false, onClick = { onNavigate(Screen.Contracts.route) }, modifier = DrawerItemPadding,
            )
            NavigationDrawerItem(
                label = { Text("Quotes") }, icon = { DrawerLeadingIcon(Icons.Outlined.RequestQuote) },
                selected = false, onClick = { onNavigate(Screen.Quotes.route) }, modifier = DrawerItemPadding,
            )
            NavigationDrawerItem(
                label = { Text("Invoices") }, icon = { DrawerLeadingIcon(Icons.AutoMirrored.Outlined.ReceiptLong) },
                selected = false, onClick = { onNavigate(Screen.Invoices.route) }, modifier = DrawerItemPadding,
            )
            NavigationDrawerItem(
                label = { Text("Expenses") }, icon = { DrawerLeadingIcon(Icons.Outlined.Payments) },
                selected = false, onClick = { onNavigate(Screen.Expenses.route) }, modifier = DrawerItemPadding,
            )
        }

        HorizontalDivider(Modifier.padding(vertical = 8.dp, horizontal = 12.dp))

        NavigationDrawerItem(
            label = { Text("Profile") }, icon = { DrawerLeadingIcon(Icons.Outlined.Person) },
            selected = false, onClick = { onNavigate(Screen.Profile.route) }, modifier = DrawerItemPadding,
        )
        Row(
            Modifier
                .fillMaxWidth()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) { onToggleDarkMode(!isDarkMode) }
                .padding(horizontal = 24.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(if (isDarkMode) Icons.Outlined.DarkMode else Icons.Outlined.LightMode, null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(20.dp))
            Text("Dark mode", style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
            Switch(checked = isDarkMode, onCheckedChange = onToggleDarkMode)
        }
        NavigationDrawerItem(
            label = { Text("Sign out") },
            icon = { DrawerLeadingIcon(Icons.AutoMirrored.Outlined.Logout) },
            selected = false, onClick = onSignOut, modifier = DrawerItemPadding,
        )
        Spacer(Modifier.height(12.dp))
        Spacer(Modifier.navigationBarsPadding())
    }
}

/** The flat bar with the five main tabs. */
@Composable
fun RivetBottomBar(
    items: List<BottomNavItem>,
    isSelected: (BottomNavItem) -> Boolean,
    onSelect: (String) -> Unit,
) {
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = with(MaterialTheme.colorScheme) { if (dark) surfaceContainer else surfaceContainerLowest },
        shadowElevation = 4.dp,
    ) {
        Row(Modifier.navigationBarsPadding().height(64.dp), verticalAlignment = Alignment.CenterVertically) {
            items.forEach { item ->
                NavBarItem(item, isSelected(item)) { onSelect(item.screen.route) }
            }
        }
    }
}

@Composable
private fun RowScope.NavBarItem(item: BottomNavItem, selected: Boolean, onClick: () -> Unit) {
    val contentColor = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        modifier = Modifier
            .fillMaxHeight()
            .weight(1f)
            .clickable(onClick = onClick)
            .pressScale(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            if (selected) item.selectedIcon else item.icon, item.label,
            tint = contentColor, modifier = Modifier.size(24.dp),
        )
        Spacer(Modifier.height(2.dp))
        Text(
            item.label, style = MaterialTheme.typography.labelSmall,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            color = contentColor,
        )
    }
}
