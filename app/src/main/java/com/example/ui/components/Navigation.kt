package com.example.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.ui.graphics.vector.ImageVector

enum class HakimiTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    DASHBOARD("dashboard", "Accueil", Icons.Filled.Dashboard, Icons.Outlined.Dashboard),
    MEMBERS("members", "Adhérents", Icons.Filled.Groups, Icons.Outlined.Groups),
    SEARCH("search", "Recherche", Icons.Filled.Search, Icons.Outlined.Search),
    FINANCES("finances", "Finances", Icons.Filled.AccountBalanceWallet, Icons.Outlined.AccountBalanceWallet),
    SETTINGS("settings", "Réglages", Icons.Filled.Settings, Icons.Outlined.Settings)
}
