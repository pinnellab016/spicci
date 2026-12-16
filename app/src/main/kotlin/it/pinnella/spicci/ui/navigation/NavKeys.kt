package it.pinnella.spicci.ui.navigation

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.navigation3.runtime.NavKey
import it.pinnella.spicci.R
import kotlinx.serialization.Serializable

@Serializable
data object HomeKey : NavKey

@Serializable
data object ReportKey : NavKey

@Serializable
data object SettingsKey : NavKey

/** Full-screen: New expense. Hides the bottom bar. */
@Serializable
data object NewExpenseKey : NavKey

/** Full-screen: Edit expense, opened by tapping a row of the Home. Hides the bottom bar. */
@Serializable
data class EditExpenseKey(val expenseId: Long) : NavKey

/** Full-screen: New expense filled with a copy of [sourceId], dated today (F19). Hides the bottom bar. */
@Serializable
data class DuplicateExpenseKey(val sourceId: Long) : NavKey

/** Full-screen: New category, opened from the expense editor or from Categorie. Hides the bottom bar. */
@Serializable
data object NewCategoryKey : NavKey

/** Full-screen: Categorie (F7, F8), opened from Settings. Hides the bottom bar. */
@Serializable
data object CategoriesKey : NavKey

/** Full-screen: Edit category, the New category screen opened from Categorie. Hides the bottom bar. */
@Serializable
data class EditCategoryKey(val categoryId: Long) : NavKey

/** Full-screen: Metodi di pagamento (F18), opened from Settings. Hides the bottom bar. */
@Serializable
data object PaymentMethodsKey : NavKey

/** Full-screen: Monthly budget, opened from Settings or from the Home without a budget. Hides the bottom bar. */
@Serializable
data object BudgetKey : NavKey

/** Full-screen: Elimina spese (F21), opened from Settings. Hides the bottom bar. */
@Serializable
data object DeleteExpensesKey : NavKey

/** Full-screen: Backup (export and import), opened from Settings. Hides the bottom bar. */
@Serializable
data object BackupKey : NavKey

/**
 * Spese di categoria (F12), opened from the Categorie report. Keeps the bottom bar, with Report selected, as in
 * spese-di-categoria.html. [month] is a [java.time.YearMonth] as text ("2026-11"), so the key is serializable.
 * [filter] (F26) is the filter of the report, as PaymentFilter.toKey writes it; null for every expense.
 */
@Serializable
data class CategoryExpensesKey(val categoryId: Long, val month: String, val filter: String? = null) : NavKey

/** The three tabs of the bottom bar, in display order. */
enum class TopLevelTab(
    val key: NavKey,
    @param:StringRes val label: Int,
    @param:DrawableRes val icon: Int,
) {
    Home(HomeKey, R.string.nav_home, R.drawable.ic_nav_home),
    Report(ReportKey, R.string.nav_report, R.drawable.ic_nav_bar_chart),
    Settings(SettingsKey, R.string.nav_settings, R.drawable.ic_nav_settings),
}

/**
 * Back stack after choosing [tab]: Home always stays at the bottom, the other tabs replace
 * whatever sits above it. So Back from Report or Settings returns to Home.
 */
fun backStackForTab(tab: TopLevelTab): List<NavKey> =
    if (tab == TopLevelTab.Home) listOf(HomeKey) else listOf(HomeKey, tab.key)

/** The tab to highlight: the top-most tab key in the stack. */
fun selectedTab(backStack: List<NavKey>): TopLevelTab =
    backStack.asReversed().firstNotNullOfOrNull { key -> TopLevelTab.entries.find { it.key == key } }
        ?: TopLevelTab.Home

/** The bottom bar shows when a tab is on top, and on Spese di categoria; other full-screen destinations hide it. */
fun showsBottomBar(backStack: List<NavKey>): Boolean =
    backStack.lastOrNull().let { top -> top is CategoryExpensesKey || TopLevelTab.entries.any { it.key == top } }
