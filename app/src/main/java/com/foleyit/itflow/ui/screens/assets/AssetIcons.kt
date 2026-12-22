package com.foleyit.itflow.ui.screens.assets

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*

/** Icon per raw asset type, shared by the list and the asset screen. */
internal fun assetTypeIcon(type: String?) = when (type?.trim()?.lowercase()) {
    "laptop" -> Icons.Outlined.LaptopMac
    "desktop" -> Icons.Outlined.DesktopWindows
    "server" -> Icons.Outlined.Dns
    "phone", "mobile", "mobile phone" -> Icons.Outlined.PhoneAndroid
    "tablet" -> Icons.Outlined.TabletAndroid
    "printer" -> Icons.Outlined.Print
    "firewall" -> Icons.Outlined.Security
    "access point" -> Icons.Outlined.Wifi
    "network", "switch", "router" -> Icons.Outlined.Router
    else -> Icons.Outlined.Devices
}
