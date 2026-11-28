package it.pinnella.spicci.ui.navigation

import org.junit.Assert.assertEquals
import org.junit.Test

class NavKeysTest {
    @Test
    fun homeTabLeavesOnlyHome() {
        assertEquals(listOf(HomeKey), backStackForTab(TopLevelTab.Home))
    }

    @Test
    fun otherTabsSitAboveHome() {
        assertEquals(listOf(HomeKey, ReportKey), backStackForTab(TopLevelTab.Report))
        assertEquals(listOf(HomeKey, SettingsKey), backStackForTab(TopLevelTab.Settings))
    }

    @Test
    fun selectedTabIsTheTopMostTab() {
        assertEquals(TopLevelTab.Home, selectedTab(listOf(HomeKey)))
        assertEquals(TopLevelTab.Report, selectedTab(listOf(HomeKey, ReportKey)))
        assertEquals(TopLevelTab.Home, selectedTab(emptyList()))
    }

    @Test
    fun bottomBarOnlyUnderTabs() {
        assertEquals(true, showsBottomBar(listOf(HomeKey)))
        assertEquals(true, showsBottomBar(listOf(HomeKey, SettingsKey)))
        assertEquals(false, showsBottomBar(listOf(HomeKey, NewExpenseKey)))
        assertEquals(false, showsBottomBar(listOf(HomeKey, NewExpenseKey, NewCategoryKey)))
        assertEquals(false, showsBottomBar(listOf(HomeKey, EditExpenseKey(1))))
        assertEquals(false, showsBottomBar(listOf(HomeKey, DuplicateExpenseKey(1), NewCategoryKey)))
    }
}
