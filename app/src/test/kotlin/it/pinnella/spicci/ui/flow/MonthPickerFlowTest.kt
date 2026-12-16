package it.pinnella.spicci.ui.flow

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import it.pinnella.spicci.AppContainer
import it.pinnella.spicci.data.repo.CreateCategoryResult
import it.pinnella.spicci.data.testContainer
import it.pinnella.spicci.domain.validation.ExpenseDraft
import it.pinnella.spicci.ui.components.MonthPickerTags
import it.pinnella.spicci.ui.home.HomeTags
import it.pinnella.spicci.ui.navigation.AppScaffold
import it.pinnella.spicci.ui.report.ReportTags
import it.pinnella.spicci.ui.theme.SpicciTheme
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** F22: a tap on the month title opens a picker of month and year (Home, Categorie, Andamento). */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w390dp-h844dp-port")
class MonthPickerFlowTest {
    @get:Rule(order = 0)
    val closeDatabase = object : ExternalResource() {
        override fun after() = container.database.close()
    }

    @get:Rule(order = 1)
    val compose = createComposeRule()

    private lateinit var container: AppContainer
    private val today = LocalDate.of(2026, 11, 15)

    @Before
    fun setUp() {
        val clock = Clock.fixed(Instant.parse("2026-11-15T10:00:00Z"), ZoneId.of("Europe/Rome"))
        container = testContainer(clock)
        runBlocking {
            val category = (container.categoryRepository.create("Alimentari", 4, "cart") as CreateCategoryResult.Created).id
            // The oldest expense is in 2024: the picker goes back to that year, not before.
            container.expenseRepository.add(ExpenseDraft(1_000, LocalDate.of(2024, 6, 3), category), today, 1L)
            container.expenseRepository.add(ExpenseDraft(2_000, today, category), today, 2L)
        }
        compose.setContent { SpicciTheme { AppScaffold(container) } }
        compose.waitUntilAtLeastOneExists(hasTestTag(HomeTags.MONTH_TITLE), 5_000)
    }

    private fun openPickerFrom(titleTag: String) {
        compose.onNodeWithTag(titleTag).performClick()
        compose.waitUntilAtLeastOneExists(isDialog(), 5_000)
    }

    private fun waitForTitle(tag: String, text: String) {
        compose.waitUntilAtLeastOneExists(hasTestTag(tag) and hasText(text), 5_000)
        compose.waitForIdle()
    }

    @Test
    fun theHomeJumpsToAMonthOfAnotherYear() {
        openPickerFrom(HomeTags.MONTH_TITLE)
        compose.onNodeWithTag(MonthPickerTags.YEAR).assertTextEquals("2026")
        compose.onNodeWithTag(MonthPickerTags.month(YearMonth.of(2026, 11))).assertIsSelected()
        compose.onNodeWithTag(MonthPickerTags.month(YearMonth.of(2026, 12))).assertIsNotEnabled()
        compose.onNodeWithTag(MonthPickerTags.NEXT_YEAR).assertIsNotEnabled()
        compose.onNodeWithTag(MonthPickerTags.PREVIOUS_YEAR).performClick()
        compose.onNodeWithTag(MonthPickerTags.PREVIOUS_YEAR).performClick()
        compose.onNodeWithTag(MonthPickerTags.YEAR).assertTextEquals("2024")
        // 2024 is the year of the oldest expense: no going further back.
        compose.onNodeWithTag(MonthPickerTags.PREVIOUS_YEAR).assertIsNotEnabled()
        compose.onNodeWithTag(MonthPickerTags.month(YearMonth.of(2024, 6))).assertIsEnabled().performClick()
        waitForTitle(HomeTags.MONTH_TITLE, "Giugno 2024")
        compose.onNodeWithTag(HomeTags.NEXT_MONTH).assertIsEnabled()
    }

    @Test
    fun currentMonthBringsTheHomeBack() {
        openPickerFrom(HomeTags.MONTH_TITLE)
        compose.onNodeWithTag(MonthPickerTags.PREVIOUS_YEAR).performClick()
        compose.onNodeWithTag(MonthPickerTags.month(YearMonth.of(2025, 3))).performClick()
        waitForTitle(HomeTags.MONTH_TITLE, "Marzo 2025")
        openPickerFrom(HomeTags.MONTH_TITLE)
        compose.onNodeWithTag(MonthPickerTags.YEAR).assertTextEquals("2025")
        compose.onNodeWithTag(MonthPickerTags.CURRENT).performClick()
        waitForTitle(HomeTags.MONTH_TITLE, "Novembre 2026")
        compose.onNodeWithTag(HomeTags.NEXT_MONTH).assertIsNotEnabled()
    }

    /** F24: the calendar icon opens the same dialog; it is only on the Home. */
    @Test
    fun theCalendarIconOpensThePickerOnTheHomeOnly() {
        openPickerFrom(HomeTags.OPEN_PICKER)
        compose.onNodeWithTag(MonthPickerTags.month(YearMonth.of(2026, 3))).performClick()
        waitForTitle(HomeTags.MONTH_TITLE, "Marzo 2026")
        compose.onNodeWithTag("tab_report").performClick()
        compose.waitUntilAtLeastOneExists(hasTestTag(ReportTags.MONTH_TITLE), 5_000)
        compose.onNodeWithTag(HomeTags.OPEN_PICKER).assertDoesNotExist()
    }

    @Test
    fun cancelChangesNothing() {
        openPickerFrom(HomeTags.MONTH_TITLE)
        compose.onNodeWithTag(MonthPickerTags.PREVIOUS_YEAR).performClick()
        compose.onNodeWithTag(MonthPickerTags.CANCEL).performClick()
        waitForTitle(HomeTags.MONTH_TITLE, "Novembre 2026")
    }

    @Test
    fun theReportsUseThePickerToo() {
        compose.onNodeWithTag("tab_report").performClick()
        compose.waitUntilAtLeastOneExists(hasTestTag(ReportTags.MONTH_TITLE), 5_000)
        openPickerFrom(ReportTags.MONTH_TITLE)
        compose.onNodeWithTag(MonthPickerTags.PREVIOUS_YEAR).performClick()
        compose.onNodeWithTag(MonthPickerTags.PREVIOUS_YEAR).performClick()
        compose.onNodeWithTag(MonthPickerTags.month(YearMonth.of(2024, 6))).performClick()
        waitForTitle(ReportTags.MONTH_TITLE, "Giugno 2024")
        compose.onNodeWithTag(ReportTags.TOTAL).assertTextEquals("10,00 €")
        // Andamento shows the same month, and its title opens the picker as well.
        compose.onNodeWithTag(ReportTags.TAB_TREND).performClick()
        waitForTitle(ReportTags.MONTH_TITLE, "Giugno 2024")
        openPickerFrom(ReportTags.MONTH_TITLE)
        compose.onNodeWithTag(MonthPickerTags.CURRENT).performClick()
        waitForTitle(ReportTags.MONTH_TITLE, "Novembre 2026")
    }
}
