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

/** Full-screen: New category, opened from New expense. Hides the bottom bar. */
@Serializable
data object NewCategoryKey : NavKey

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

/** The bottom bar shows only when a tab is on top; full-screen destinations hide it. */
fun showsBottomBar(backStack: List<NavKey>): Boolean =
    backStack.lastOrNull().let { top -> TopLevelTab.entries.any { it.key == top } }
