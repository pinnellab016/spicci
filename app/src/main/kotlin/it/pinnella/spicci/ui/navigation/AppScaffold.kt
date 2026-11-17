package it.pinnella.spicci.ui.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import it.pinnella.spicci.ui.home.HomeScreen
import it.pinnella.spicci.ui.report.ReportScreen
import it.pinnella.spicci.ui.settings.SettingsScreen

/** Root of the app: one back stack (Navigation 3) and the bottom bar with the three tabs. */
@Composable
fun AppScaffold() {
    val backStack = rememberNavBackStack(HomeKey)

    Scaffold(
        bottomBar = {
            BottomBar(
                selected = selectedTab(backStack),
                onSelect = { tab ->
                    val target = backStackForTab(tab)
                    if (backStack.toList() != target) {
                        backStack.clear()
                        backStack.addAll(target)
                    }
                },
            )
        },
    ) { innerPadding ->
        NavDisplay(
            backStack = backStack,
            onBack = { if (backStack.size > 1) backStack.removeAt(backStack.lastIndex) },
            modifier = Modifier.padding(innerPadding),
            entryProvider = entryProvider<NavKey> {
                entry<HomeKey> { HomeScreen() }
                entry<ReportKey> { ReportScreen() }
                entry<SettingsKey> { SettingsScreen() }
            },
        )
    }
}

@Composable
private fun BottomBar(selected: TopLevelTab, onSelect: (TopLevelTab) -> Unit) {
    val colors = MaterialTheme.colorScheme
    NavigationBar(containerColor = colors.surfaceContainer) {
        TopLevelTab.entries.forEach { tab ->
            val isSelected = tab == selected
            NavigationBarItem(
                selected = isSelected,
                onClick = { onSelect(tab) },
                icon = { Icon(painterResource(tab.icon), contentDescription = null) },
                label = {
                    Text(
                        text = stringResource(tab.label),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    )
                },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = colors.onSecondaryContainer,
                    selectedTextColor = colors.onSurface,
                    indicatorColor = colors.secondaryContainer,
                    unselectedIconColor = colors.onSurfaceVariant,
                    unselectedTextColor = colors.onSurfaceVariant,
                ),
            )
        }
    }
}
