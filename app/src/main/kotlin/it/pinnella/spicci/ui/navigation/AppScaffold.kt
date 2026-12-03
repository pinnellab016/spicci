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
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.testTag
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
import androidx.navigation3.runtime.metadata
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import it.pinnella.spicci.AppContainer
import it.pinnella.spicci.debug.SampleDataRow
import it.pinnella.spicci.ui.backup.BackupScreen
import it.pinnella.spicci.ui.backup.BackupViewModel
import it.pinnella.spicci.ui.budget.BudgetScreen
import it.pinnella.spicci.ui.components.LimitedFontScale
import it.pinnella.spicci.ui.deletion.DeleteExpensesScreen
import it.pinnella.spicci.ui.deletion.DeleteExpensesViewModel
import it.pinnella.spicci.ui.budget.BudgetViewModel
import it.pinnella.spicci.ui.category.CategoriesScreen
import it.pinnella.spicci.ui.category.CategoriesViewModel
import it.pinnella.spicci.ui.category.NewCategoryScreen
import it.pinnella.spicci.ui.category.NewCategoryViewModel
import it.pinnella.spicci.ui.expense.EditorMode
import it.pinnella.spicci.ui.expense.ExpenseEditorScreen
import it.pinnella.spicci.ui.expense.ExpenseEditorViewModel
import it.pinnella.spicci.ui.expense.UndoDeleteEffect
import it.pinnella.spicci.ui.expense.UndoSnackbar
import it.pinnella.spicci.ui.home.HomeScreen
import it.pinnella.spicci.ui.home.HomeViewModel
import it.pinnella.spicci.ui.payment.PaymentMethodsScreen
import it.pinnella.spicci.ui.payment.PaymentMethodsViewModel
import it.pinnella.spicci.ui.report.CategoryExpensesScreen
import it.pinnella.spicci.ui.report.CategoryExpensesViewModel
import it.pinnella.spicci.ui.report.ReportScreen
import it.pinnella.spicci.ui.report.ReportViewModel
import it.pinnella.spicci.ui.settings.SettingsScreen
import it.pinnella.spicci.ui.settings.SettingsViewModel
import it.pinnella.spicci.ui.theme.Spacing
import java.time.YearMonth

/**
 * Root of the app: one back stack (Navigation 3), the bottom bar with the three tabs, full-screen
 * pages above, and the snackbar of "Annulla" (docs/PIANO-TECNICO.md, section 9).
 */
@Composable
fun AppScaffold(container: AppContainer) {
    val backStack = rememberNavBackStack(HomeKey)
    // Id of the category just created from the expense editor, handed back to it once.
    var createdCategoryId by rememberSaveable { mutableStateOf<Long?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }
    val onTab = showsBottomBar(backStack)
    // Centre of the + button and the page area, in the same coordinates: New expense grows from the button.
    var addButtonCenter by remember { mutableStateOf<Offset?>(null) }
    var pageBounds by remember { mutableStateOf<Rect?>(null) }
    val addExpenseOrigin = { AddExpenseTransition.origin(addButtonCenter, pageBounds) }

    UndoDeleteEffect(
        recentlyDeleted = container.recentlyDeleted,
        expenses = container.expenseRepository,
        clock = container.clock,
        snackbarHostState = snackbarHostState,
        visible = onTab,
    )

    @Composable
    fun ExpenseEditorEntry(mode: EditorMode, key: NavKey, onDuplicate: (() -> Unit)? = null) {
        val viewModel: ExpenseEditorViewModel = viewModel(factory = ExpenseEditorViewModel.factory(container, mode))
        LaunchedEffect(createdCategoryId) {
            createdCategoryId?.let { id ->
                viewModel.onCategoryCreated(id)
                createdCategoryId = null
            }
        }
        ExpenseEditorScreen(
            viewModel = viewModel,
            onClose = { backStack.popIf(key) },
            onNewCategory = { backStack.pushIfNotOnTop(NewCategoryKey) },
            onDuplicate = onDuplicate,
        )
    }

    Scaffold(
        // Lets Maestro find composables by their test tag as resource id.
        modifier = Modifier.semantics { testTagsAsResourceId = true },
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.padding(start = Spacing.s4, end = Spacing.s4, bottom = Spacing.s4),
                snackbar = { UndoSnackbar(it) },
            )
        },
        bottomBar = {
            if (onTab) {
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
                .imePadding()
                .onGloballyPositioned { pageBounds = it.boundsInRoot() },
            entryDecorators = listOf(
                rememberSaveableStateHolderNavEntryDecorator(),
                rememberViewModelStoreNavEntryDecorator(),
            ),
            entryProvider = entryProvider<NavKey> {
                entry<HomeKey> {
                    HomeScreen(
                        viewModel = viewModel(factory = HomeViewModel.factory(container)),
                        snackbarShown = snackbarHostState.currentSnackbarData != null,
                        onAddExpense = { backStack.pushIfNotOnTop(NewExpenseKey) },
                        onExpenseClick = { id -> backStack.pushIfNotOnTop(EditExpenseKey(id)) },
                        onDuplicateExpense = { id -> backStack.pushIfNotOnTop(DuplicateExpenseKey(id)) },
                        onSetBudget = { backStack.pushIfNotOnTop(BudgetKey) },
                        addButtonModifier = Modifier.onGloballyPositioned { addButtonCenter = it.boundsInRoot().center },
                    )
                }
                entry<ReportKey> {
                    ReportScreen(
                        viewModel = viewModel(factory = ReportViewModel.factory(container)),
                        onCategoryClick = { id, month -> backStack.pushIfNotOnTop(CategoryExpensesKey(id, month.toString())) },
                    )
                }
                entry<CategoryExpensesKey> { key ->
                    CategoryExpensesScreen(
                        viewModel = viewModel(
                            factory = CategoryExpensesViewModel.factory(container, key.categoryId, YearMonth.parse(key.month)),
                        ),
                        onBack = { backStack.popIf(key) },
                        onExpenseClick = { id -> backStack.pushIfNotOnTop(EditExpenseKey(id)) },
                    )
                }
                entry<SettingsKey> {
                    SettingsScreen(
                        viewModel = viewModel(factory = SettingsViewModel.factory(container)),
                        onBudget = { backStack.pushIfNotOnTop(BudgetKey) },
                        onBackup = { backStack.pushIfNotOnTop(BackupKey) },
                        onDeleteExpenses = { backStack.pushIfNotOnTop(DeleteExpensesKey) },
                        onCategories = { backStack.pushIfNotOnTop(CategoriesKey) },
                        onPaymentMethods = { backStack.pushIfNotOnTop(PaymentMethodsKey) },
                        extra = { SampleDataRow(container) },
                    )
                }
                entry<CategoriesKey> {
                    CategoriesScreen(
                        viewModel = viewModel(factory = CategoriesViewModel.factory(container)),
                        onBack = { backStack.popIf(CategoriesKey) },
                        onNewCategory = { backStack.pushIfNotOnTop(NewCategoryKey) },
                        onEditCategory = { id -> backStack.pushIfNotOnTop(EditCategoryKey(id)) },
                    )
                }
                entry<EditCategoryKey> { key ->
                    NewCategoryScreen(
                        viewModel = viewModel(factory = NewCategoryViewModel.factory(container, editId = key.categoryId)),
                        onCreated = { },
                        onClose = { backStack.popIf(key) },
                    )
                }
                entry<PaymentMethodsKey> {
                    PaymentMethodsScreen(
                        viewModel = viewModel(factory = PaymentMethodsViewModel.factory(container)),
                        onBack = { backStack.popIf(PaymentMethodsKey) },
                    )
                }
                entry<BackupKey> {
                    BackupScreen(
                        viewModel = viewModel(factory = BackupViewModel.factory(container)),
                        onClose = { backStack.popIf(BackupKey) },
                    )
                }
                entry<DeleteExpensesKey> {
                    DeleteExpensesScreen(
                        viewModel = viewModel(factory = DeleteExpensesViewModel.factory(container)),
                        onBackup = { backStack.pushIfNotOnTop(BackupKey) },
                        onClose = { backStack.popIf(DeleteExpensesKey) },
                    )
                }
                entry<BudgetKey> {
                    BudgetScreen(
                        viewModel = viewModel(factory = BudgetViewModel.factory(container)),
                        onClose = { backStack.popIf(BudgetKey) },
                    )
                }
                entry<NewExpenseKey>(
                    metadata = metadata {
                        put(NavDisplay.TransitionKey) { AddExpenseTransition.open(addExpenseOrigin()) }
                        put(NavDisplay.PopTransitionKey) { AddExpenseTransition.close(addExpenseOrigin()) }
                        put(NavDisplay.PredictivePopTransitionKey) { AddExpenseTransition.close(addExpenseOrigin()) }
                    },
                ) { key -> ExpenseEditorEntry(EditorMode.New, key) }
                entry<EditExpenseKey> { key ->
                    ExpenseEditorEntry(
                        mode = EditorMode.Edit(key.expenseId),
                        key = key,
                        // The copy replaces Edit: unsaved changes to the original are dropped, as with Close.
                        onDuplicate = { backStack.replaceTop(key, DuplicateExpenseKey(key.expenseId)) },
                    )
                }
                entry<DuplicateExpenseKey> { key -> ExpenseEditorEntry(EditorMode.Duplicate(key.sourceId), key) }
                entry<NewCategoryKey> {
                    NewCategoryScreen(
                        viewModel = viewModel(factory = NewCategoryViewModel.factory(container)),
                        onCreated = { id ->
                            // Handed back only to the expense editor below; from Categorie the list shows it.
                            if (backStack.getOrNull(backStack.lastIndex - 1).isExpenseEditor()) createdCategoryId = id
                            backStack.popIf(NewCategoryKey)
                        },
                        onClose = { backStack.popIf(NewCategoryKey) },
                    )
                }
            },
        )
    }
}

private fun NavKey?.isExpenseEditor(): Boolean =
    this is NewExpenseKey || this is EditExpenseKey || this is DuplicateExpenseKey

/** Ignores a double tap that would open the same page twice. */
private fun NavBackStack<NavKey>.pushIfNotOnTop(key: NavKey) {
    if (lastOrNull() != key) add(key)
}

/** Closes [key] only if it is still on top, so a late callback cannot close another page. */
private fun NavBackStack<NavKey>.popIf(key: NavKey) {
    if (size > 1 && lastOrNull() == key) removeAt(lastIndex)
}

/** Swaps [key] for [replacement] if [key] is still on top. */
private fun NavBackStack<NavKey>.replaceTop(key: NavKey, replacement: NavKey) {
    if (lastOrNull() == key) set(lastIndex, replacement)
}

@Composable
private fun BottomBar(selected: TopLevelTab, onSelect: (TopLevelTab) -> Unit) {
    val colors = MaterialTheme.colorScheme
    LimitedFontScale(max = 1.3f) {
        NavigationBar(containerColor = colors.surfaceContainer) {
            TopLevelTab.entries.forEach { tab ->
                val isSelected = tab == selected
                NavigationBarItem(
                    selected = isSelected,
                    onClick = { onSelect(tab) },
                    // "tab_home", "tab_report", "tab_settings": Maestro would otherwise confuse "Home" with the system key.
                    modifier = Modifier.testTag("tab_${tab.name.lowercase()}"),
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
}
