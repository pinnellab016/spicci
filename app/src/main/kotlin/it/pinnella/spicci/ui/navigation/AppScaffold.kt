package it.pinnella.spicci.ui.navigation

import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.font.FontWeight
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import it.pinnella.spicci.AppContainer
import it.pinnella.spicci.ui.category.NewCategoryScreen
import it.pinnella.spicci.ui.category.NewCategoryViewModel
import it.pinnella.spicci.ui.expense.NewExpenseScreen
import it.pinnella.spicci.ui.expense.NewExpenseViewModel
import it.pinnella.spicci.ui.home.HomeScreen
import it.pinnella.spicci.ui.home.HomeViewModel
import it.pinnella.spicci.ui.report.ReportScreen
import it.pinnella.spicci.ui.settings.SettingsScreen

/** Root of the app: one back stack (Navigation 3), the bottom bar with the three tabs, full-screen pages above. */
@Composable
fun AppScaffold(container: AppContainer) {
    val backStack = rememberNavBackStack(HomeKey)
    // Id of the category just created from New expense, handed back to it once.
    var createdCategoryId by rememberSaveable { mutableStateOf<Long?>(null) }

    Scaffold(
        // Lets Maestro find composables by their test tag as resource id.
        modifier = Modifier.semantics { testTagsAsResourceId = true },
        bottomBar = {
            if (showsBottomBar(backStack)) {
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
            }
        },
    ) { innerPadding ->
        NavDisplay(
            backStack = backStack,
            onBack = { if (backStack.size > 1) backStack.removeAt(backStack.lastIndex) },
            modifier = Modifier
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
                .imePadding(),
            entryDecorators = listOf(
                rememberSaveableStateHolderNavEntryDecorator(),
                rememberViewModelStoreNavEntryDecorator(),
            ),
            entryProvider = entryProvider<NavKey> {
                entry<HomeKey> {
                    HomeScreen(
                        viewModel = viewModel(factory = HomeViewModel.factory(container)),
                        onAddExpense = { backStack.pushIfNotOnTop(NewExpenseKey) },
                    )
                }
                entry<ReportKey> { ReportScreen() }
                entry<SettingsKey> { SettingsScreen() }
                entry<NewExpenseKey> {
                    val viewModel: NewExpenseViewModel = viewModel(factory = NewExpenseViewModel.factory(container))
                    LaunchedEffect(createdCategoryId) {
                        createdCategoryId?.let { id ->
                            viewModel.onCategoryCreated(id)
                            createdCategoryId = null
                        }
                    }
                    NewExpenseScreen(
                        viewModel = viewModel,
                        onClose = { backStack.popIf(NewExpenseKey) },
                        onNewCategory = { backStack.pushIfNotOnTop(NewCategoryKey) },
                    )
                }
                entry<NewCategoryKey> {
                    NewCategoryScreen(
                        viewModel = viewModel(factory = NewCategoryViewModel.factory(container)),
                        onCreated = { id ->
                            createdCategoryId = id
                            backStack.popIf(NewCategoryKey)
                        },
                        onClose = { backStack.popIf(NewCategoryKey) },
                    )
                }
            },
        )
    }
}

/** Ignores a double tap that would open the same page twice. */
private fun NavBackStack<NavKey>.pushIfNotOnTop(key: NavKey) {
    if (lastOrNull() != key) add(key)
}

/** Closes [key] only if it is still on top, so a late callback cannot close another page. */
private fun NavBackStack<NavKey>.popIf(key: NavKey) {
    if (size > 1 && lastOrNull() == key) removeAt(lastIndex)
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
