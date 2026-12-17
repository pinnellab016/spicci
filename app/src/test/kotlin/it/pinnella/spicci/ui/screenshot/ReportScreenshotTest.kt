package it.pinnella.spicci.ui.screenshot

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import com.github.takahirom.roborazzi.captureRoboImage
import it.pinnella.spicci.AppContainer
import it.pinnella.spicci.data.repo.CreateCategoryResult
import it.pinnella.spicci.data.repo.CreateSubcategoryResult
import it.pinnella.spicci.data.testContainer
import it.pinnella.spicci.domain.model.PaymentGroup
import it.pinnella.spicci.domain.validation.ExpenseDraft
import it.pinnella.spicci.ui.navigation.AppScaffold
import it.pinnella.spicci.ui.report.CategoryExpensesTags
import it.pinnella.spicci.ui.report.ReportTags
import it.pinnella.spicci.ui.theme.SpicciTheme
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Screenshots of the M6 screens with the sample data of report-categorie.html, report-andamento.html,
 * report-mesi.html and spese-di-categoria.html (clock fixed on 15 November 2026). Compared by eye with
 * docs/design/screens. Record them with `recordRoborazziDebug`; the PNGs land in app/build/outputs/roborazzi.
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w390dp-h844dp-port-xhdpi")
class ReportScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private lateinit var container: AppContainer
    private val today = LocalDate.of(2026, 11, 15)
    private var groceries = 0L

    @Before
    fun setUp() {
        val clock = Clock.fixed(Instant.parse("2026-11-15T10:00:00Z"), ZoneId.of("Europe/Rome"))
        container = testContainer(clock)
        fillSampleData()
    }

    @After
    fun tearDown() {
        container.database.close()
    }

    private fun launch(dark: Boolean, fontScale: Float = 1f) {
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
                SpicciTheme(darkTheme = dark) { AppScaffold(container) }
            }
        }
        compose.onNodeWithTag("tab_report").performClick()
        compose.waitUntilAtLeastOneExists(hasTestTag(ReportTags.TAB_CATEGORIES), 5_000)
    }

    private fun shoot(name: String, dark: Boolean, fontScale: Float = 1f) {
        compose.waitForIdle()
        val scale = if (fontScale == 1f) "" else "_font${(fontScale * 100).toInt()}"
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/${name}${scale}_${if (dark) "scuro" else "chiaro"}.png")
    }

    private fun waitForTag(tag: String) = compose.waitUntilAtLeastOneExists(hasTestTag(tag), 5_000)

    private fun fillSampleData() = runBlocking {
        val categories = container.categoryRepository
        fun id(result: CreateCategoryResult) = (result as CreateCategoryResult.Created).id
        val house = id(categories.create("Casa", 8, "home"))
        groceries = id(categories.create("Alimentari", 4, "cart"))
        val transport = id(categories.create("Trasporti", 2, "car"))
        val leisure = id(categories.create("Svago", 9, "star"))
        val health = id(categories.create("Salute", 5, "heart"))
        val supermarket = (categories.createSubcategory(groceries, "Supermercato") as CreateSubcategoryResult.Created).id
        val market = (categories.createSubcategory(groceries, "Mercato") as CreateSubcategoryResult.Created).id
        val methods = container.paymentMethodRepository.observeAll().first()
        val cash = methods.first { it.name == "Contanti" }.id
        val card = methods.first { it.name == "Carta" }.id

        container.budgetRepository.setFromCurrentMonth(140_000, LocalDate.of(2025, 12, 1))
        suspend fun add(cents: Long, date: LocalDate, category: Long, sub: Long? = null, method: Long? = null) {
            container.expenseRepository.add(ExpenseDraft(cents, date, category, sub, method), today, createdAtMillis = date.toEpochDay())
        }
        // November, as report-categorie.html: 987,40 € in five categories.
        add(65_000, LocalDate.of(2026, 11, 1), house, method = card)
        add(4_110, LocalDate.of(2026, 11, 4), groceries, supermarket, card)
        add(1_200, LocalDate.of(2026, 11, 8), groceries, null, card)
        add(6_240, LocalDate.of(2026, 11, 10), groceries, supermarket, card)
        add(2_450, LocalDate.of(2026, 11, 12), groceries, market, cash)
        add(1_830, LocalDate.of(2026, 11, 15), groceries, supermarket, card)
        add(9_200, LocalDate.of(2026, 11, 7), transport, method = card)
        add(4_710, LocalDate.of(2026, 11, 9), leisure, method = cash)
        add(4_000, LocalDate.of(2026, 11, 13), health)
        // October (1.462,40 €) and September, as report-mesi.html.
        add(65_000, LocalDate.of(2026, 10, 3), house, method = card)
        add(41_230, LocalDate.of(2026, 10, 12), groceries, method = card)
        add(17_210, LocalDate.of(2026, 10, 18), leisure, method = cash)
        add(14_800, LocalDate.of(2026, 10, 20), transport)
        add(8_000, LocalDate.of(2026, 10, 25), health)
        add(65_000, LocalDate.of(2026, 9, 3), house)
        add(37_410, LocalDate.of(2026, 9, 12), groceries)
        add(10_800, LocalDate.of(2026, 9, 18), leisure)
        add(16_950, LocalDate.of(2026, 9, 20), transport)
        add(6_400, LocalDate.of(2026, 9, 25), health)
        // The other months, one expense each, for the shape of the chart.
        listOf(
            YearMonth.of(2025, 12) to 128_400L, YearMonth.of(2026, 1) to 110_600L, YearMonth.of(2026, 2) to 107_700L,
            YearMonth.of(2026, 3) to 117_400L, YearMonth.of(2026, 4) to 113_200L, YearMonth.of(2026, 5) to 122_900L,
            YearMonth.of(2026, 6) to 109_600L, YearMonth.of(2026, 7) to 136_000L, YearMonth.of(2026, 8) to 145_200L,
        ).forEach { (month, cents) -> add(cents, month.atDay(10), house, method = card) }
    }

    private fun categories(dark: Boolean, fontScale: Float = 1f) {
        launch(dark, fontScale)
        waitForTag(ReportTags.category(groceries))
        shoot("report-categorie", dark, fontScale)
    }

    private fun trend(dark: Boolean, fontScale: Float = 1f) {
        launch(dark, fontScale)
        compose.onNodeWithTag(ReportTags.TAB_TREND).performClick()
        waitForTag(ReportTags.TREND_QUOTA)
        shoot("report-andamento", dark, fontScale)
    }

    private fun months(dark: Boolean, fontScale: Float = 1f) {
        launch(dark, fontScale)
        compose.onNodeWithTag(ReportTags.TAB_MONTHS).performClick()
        waitForTag(ReportTags.MONTHS_CHART)
        shoot("report-mesi", dark, fontScale)
    }

    private fun categoryPage(dark: Boolean) {
        launch(dark)
        waitForTag(ReportTags.category(groceries))
        compose.onNodeWithTag(ReportTags.category(groceries)).performClick()
        waitForTag(CategoryExpensesTags.LIST)
        shoot("spese-di-categoria", dark)
    }

    /** report-categorie-filtro.html, report-andamento-filtro.html; Mesi and Spese di categoria have no mockup with a filter. */
    private fun filtered(dark: Boolean, fontScale: Float = 1f) {
        launch(dark, fontScale)
        waitForTag(ReportTags.category(groceries))
        compose.onNodeWithTag(ReportTags.filterGroup(PaymentGroup.Electronic)).performScrollTo().performClick()
        waitForTag(ReportTags.FILTER_ALL_OF_GROUP)
        waitForText("Speso a novembre in 3 categorie")
        shoot("report-categorie-filtro", dark, fontScale)
        compose.onNodeWithTag(ReportTags.TAB_MONTHS).performClick()
        waitForTag(ReportTags.MONTHS_CHART)
        shoot("report-mesi-filtro", dark, fontScale)
        compose.onNodeWithTag(ReportTags.TAB_TREND).performClick()
        waitForTag(ReportTags.TREND_CHART)
        compose.onNodeWithTag(ReportTags.filterGroup(PaymentGroup.Cash)).performScrollTo().performClick()
        waitForText("71,60\u00A0€")
        shoot("report-andamento-filtro", dark, fontScale)
        compose.onNodeWithTag(ReportTags.TAB_CATEGORIES).performClick()
        waitForTag(ReportTags.category(groceries))
        compose.onNodeWithTag(ReportTags.category(groceries)).performClick()
        waitForTag(CategoryExpensesTags.FILTER)
        shoot("spese-di-categoria-filtro", dark, fontScale)
    }

    private fun waitForText(text: String) = compose.waitUntilAtLeastOneExists(hasText(text), 5_000)

    @Test fun filteredLight() = filtered(dark = false)
    @Test fun filteredDark() = filtered(dark = true)
    @Test fun filteredHugeFontLight() = filtered(dark = false, fontScale = 2f)
    @Test fun categoriesLight() = categories(dark = false)
    @Test fun categoriesDark() = categories(dark = true)
    @Test fun categoriesBigFontLight() = categories(dark = false, fontScale = 1.5f)
    @Test fun categoriesHugeFontLight() = categories(dark = false, fontScale = 2f)
    @Test fun trendBigFontLight() = trend(dark = false, fontScale = 1.5f)
    @Test fun trendHugeFontLight() = trend(dark = false, fontScale = 2f)
    @Test fun monthsBigFontLight() = months(dark = false, fontScale = 1.5f)
    @Test fun monthsHugeFontLight() = months(dark = false, fontScale = 2f)
    @Test fun trendLight() = trend(dark = false)
    @Test fun trendDark() = trend(dark = true)
    @Test fun monthsLight() = months(dark = false)
    @Test fun monthsDark() = months(dark = true)
    @Test fun categoryPageLight() = categoryPage(dark = false)
    @Test fun categoryPageDark() = categoryPage(dark = true)
}
