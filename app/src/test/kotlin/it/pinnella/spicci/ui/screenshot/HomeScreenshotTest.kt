package it.pinnella.spicci.ui.screenshot

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import com.github.takahirom.roborazzi.captureRoboImage
import it.pinnella.spicci.AppContainer
import it.pinnella.spicci.data.testContainer
import it.pinnella.spicci.data.repo.CreateCategoryResult
import it.pinnella.spicci.data.repo.CreateSubcategoryResult
import it.pinnella.spicci.domain.validation.ExpenseDraft
import it.pinnella.spicci.ui.budget.BudgetTags
import it.pinnella.spicci.ui.expense.UndoTags
import it.pinnella.spicci.ui.home.BudgetCardTags
import it.pinnella.spicci.ui.home.HomeTags
import it.pinnella.spicci.ui.navigation.AppScaffold
import it.pinnella.spicci.ui.settings.SettingsTags
import it.pinnella.spicci.ui.theme.SpicciTheme
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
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
 * Screenshots of the M3 screens on the real app (in-memory database, clock fixed on Sunday
 * 15 November 2026), with the sample data of the mockups. They are compared by eye with
 * docs/design/screens, not pixel by pixel. Record them with `recordRoborazziDebug`; the PNGs
 * land in app/build/outputs/roborazzi.
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
// The mockup screen (390 x 844 dp) at 2x.
@Config(qualifiers = "w390dp-h844dp-port-xhdpi")
class HomeScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private lateinit var container: AppContainer
    private val today = LocalDate.of(2026, 11, 15)

    @Before
    fun setUp() {
        val clock = Clock.fixed(Instant.parse("2026-11-15T10:00:00Z"), ZoneId.of("Europe/Rome"))
        container = testContainer(clock)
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
    }

    private fun shoot(name: String, dark: Boolean) {
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/${name}_${if (dark) "scuro" else "chiaro"}.png")
    }

    private fun waitForTag(tag: String) = compose.waitUntilAtLeastOneExists(hasTestTag(tag), 5_000)

    // --- Sample data of home.html and home-budget-superato.html ---

    private class Ids(val groceries: Long, val leisure: Long, val transport: Long, val health: Long, val house: Long,
                      val supermarket: Long, val coffee: Long, val cinema: Long, val fuel: Long, val pharmacy: Long,
                      val dinner: Long, val cash: Long, val card: Long)

    private fun sampleCatalog(): Ids = runBlocking {
        val categories = container.categoryRepository
        fun id(result: CreateCategoryResult) = (result as CreateCategoryResult.Created).id
        suspend fun sub(categoryId: Long, name: String) =
            (categories.createSubcategory(categoryId, name) as CreateSubcategoryResult.Created).id
        val groceries = id(categories.create("Alimentari", 4, "cart"))
        val leisure = id(categories.create("Svago", 9, "star"))
        val transport = id(categories.create("Trasporti", 2, "car"))
        val health = id(categories.create("Salute", 5, "heart"))
        val house = id(categories.create("Casa", 7, "home"))
        val methods = container.paymentMethodRepository.observeAll().first()
        Ids(
            groceries, leisure, transport, health, house,
            supermarket = sub(groceries, "Supermercato"), coffee = sub(leisure, "Caffè"), cinema = sub(leisure, "Cinema"),
            fuel = sub(transport, "Carburante"), pharmacy = sub(health, "Farmacia"), dinner = sub(leisure, "Cena fuori"),
            cash = methods.first { it.name == "Contanti" }.id, card = methods.first { it.name == "Carta" }.id,
        )
    }

    private var created = 0L

    private fun add(cents: Long, date: LocalDate, category: Long, subcategory: Long? = null, method: Long? = null) =
        runBlocking {
            created += 1
            container.expenseRepository.add(ExpenseDraft(cents, date, category, subcategory, method), today, created)
        }

    /** November as in home.html: 987,40 € spent on 1.400,00 €. */
    private fun november(ids: Ids) {
        runBlocking { container.budgetRepository.setFromCurrentMonth(140_000, LocalDate.of(2026, 10, 1)) }
        add(75_000, LocalDate.of(2026, 11, 1), ids.house, method = ids.card)
        add(13_090, LocalDate.of(2026, 11, 7), ids.groceries, ids.supermarket, ids.card)
        add(900, LocalDate.of(2026, 11, 13), ids.leisure, ids.cinema, ids.card)
        add(6_000, LocalDate.of(2026, 11, 14), ids.transport, ids.fuel, ids.card)
        add(1_400, LocalDate.of(2026, 11, 14), ids.health, ids.pharmacy, ids.card)
        add(520, LocalDate.of(2026, 11, 15), ids.leisure, ids.coffee, ids.cash)
        add(1_830, LocalDate.of(2026, 11, 15), ids.groceries, ids.supermarket, ids.card)
    }

    /** October as in home-budget-superato.html: 1.462,40 € spent on 1.400,00 €. */
    private fun octoberOverBudget(ids: Ids) {
        runBlocking { container.budgetRepository.setFromCurrentMonth(140_000, LocalDate.of(2026, 10, 1)) }
        add(75_000, LocalDate.of(2026, 10, 1), ids.house, method = ids.card)
        add(55_100, LocalDate.of(2026, 10, 10), ids.groceries, ids.supermarket, ids.card)
        add(4_150, LocalDate.of(2026, 10, 29), ids.leisure, ids.dinner, ids.card)
        add(3_000, LocalDate.of(2026, 10, 30), ids.health, ids.pharmacy, ids.card)
        add(5_800, LocalDate.of(2026, 10, 30), ids.transport, ids.fuel, ids.card)
        add(900, LocalDate.of(2026, 10, 31), ids.leisure, ids.coffee, ids.cash)
        add(2_290, LocalDate.of(2026, 10, 31), ids.groceries, ids.supermarket, ids.card)
    }

    private fun goToOctober() {
        waitForTag(HomeTags.PREVIOUS_MONTH)
        compose.onNodeWithTag(HomeTags.PREVIOUS_MONTH).performClick()
        compose.waitUntilAtLeastOneExists(hasTestTag(HomeTags.MONTH_TITLE) and hasText("Ottobre 2026"), 5_000)
    }

    private fun normal(dark: Boolean) {
        november(sampleCatalog())
        launch(dark)
        waitForTag(BudgetCardTags.DAYS_LEFT)
        shoot("home_normale", dark)
    }

    @Test fun homeNormalLight() = normal(dark = false)

    @Test fun homeNormalDark() = normal(dark = true)

    @Test
    fun homeNormalFontScale150() {
        november(sampleCatalog())
        launch(dark = false, fontScale = 1.5f)
        waitForTag(BudgetCardTags.DAYS_LEFT)
        shoot("home_normale_fontscale150", dark = false)
    }

    @Test
    fun homeNormalFontScale200() {
        november(sampleCatalog())
        launch(dark = false, fontScale = 2f)
        waitForTag(BudgetCardTags.DAYS_LEFT)
        shoot("home_normale_fontscale200", dark = false)
    }

    private fun futureNote(dark: Boolean, fontScale: Float = 1f) {
        val ids = sampleCatalog()
        november(ids)
        // Two expenses dated after the current month (an import can bring them): the Home says so.
        runBlocking {
            container.expenseRepository.add(ExpenseDraft(2_500, LocalDate.of(2026, 12, 3), ids.groceries), LocalDate.of(2026, 12, 3), 900)
            container.expenseRepository.add(ExpenseDraft(1_000, LocalDate.of(2027, 1, 9), ids.leisure), LocalDate.of(2027, 1, 9), 901)
        }
        launch(dark, fontScale)
        waitForTag(HomeTags.FUTURE_NOTE)
        shoot(if (fontScale == 1f) "home_spese_future" else "home_spese_future_fontscale150", dark)
    }

    @Test fun homeFutureNoteLight() = futureNote(dark = false)

    @Test fun homeFutureNoteDark() = futureNote(dark = true)

    @Test fun homeFutureNoteFontScale150() = futureNote(dark = false, fontScale = 1.5f)

    private fun overBudget(dark: Boolean) {
        octoberOverBudget(sampleCatalog())
        launch(dark)
        goToOctober()
        waitForTag(BudgetCardTags.OVER)
        shoot("home_budget_superato", dark)
    }

    @Test fun homeOverBudgetLight() = overBudget(dark = false)

    @Test fun homeOverBudgetDark() = overBudget(dark = true)

    /** The current month over budget: badge and days left, without the amount per day. */
    @Test
    fun homeOverBudgetCurrentMonthLight() {
        val ids = sampleCatalog()
        november(ids)
        add(50_000, LocalDate.of(2026, 11, 15), ids.house, method = ids.card)
        launch(dark = false)
        waitForTag(BudgetCardTags.OVER)
        shoot("home_budget_superato_mese_corrente", dark = false)
    }

    private fun firstLaunch(dark: Boolean, fontScale: Float = 1f, name: String = "home_nessun_budget") {
        launch(dark, fontScale)
        waitForTag(BudgetCardTags.SET_BUDGET)
        shoot(name, dark)
    }

    @Test fun homeNoBudgetFontScale150() = firstLaunch(dark = false, fontScale = 1.5f, name = "home_nessun_budget_fontscale150")

    @Test fun homeNoBudgetLight() = firstLaunch(dark = false)

    @Test fun homeNoBudgetDark() = firstLaunch(dark = true)

    /** A past month within its budget: spent, budget and residual, no days and no allowance. */
    private fun pastMonth(dark: Boolean) {
        val ids = sampleCatalog()
        runBlocking { container.budgetRepository.setFromCurrentMonth(140_000, LocalDate.of(2026, 10, 1)) }
        add(75_000, LocalDate.of(2026, 10, 1), ids.house, method = ids.card)
        add(23_400, LocalDate.of(2026, 10, 18), ids.groceries, ids.supermarket, ids.card)
        add(900, LocalDate.of(2026, 10, 31), ids.leisure, ids.coffee, ids.cash)
        launch(dark)
        goToOctober()
        waitForTag(BudgetCardTags.CARD)
        shoot("home_mese_passato", dark)
    }

    @Test fun homePastMonthLight() = pastMonth(dark = false)

    @Test fun homePastMonthDark() = pastMonth(dark = true)

    /** home-spesa-eliminata.html: just deleted, the snackbar with "Annulla" and the + button above it. */
    private fun afterDelete(dark: Boolean) {
        val ids = sampleCatalog()
        november(ids)
        val doomed = add(4_000, LocalDate.of(2026, 11, 15), ids.leisure, ids.dinner, ids.card)
        runBlocking {
            val deleted = checkNotNull(container.expenseRepository.delete(doomed))
            container.recentlyDeleted.remember(deleted, deletedAtMillis = container.clock.millis())
        }
        launch(dark)
        waitForTag(UndoTags.SNACKBAR)
        shoot("home_dopo_eliminazione", dark)
    }

    @Test fun homeAfterDeleteLight() = afterDelete(dark = false)

    @Test fun homeAfterDeleteDark() = afterDelete(dark = true)

    // --- Monthly budget (budget-mensile.html) and Settings (first row of impostazioni.html) ---

    private fun budgetPage(dark: Boolean, fontScale: Float = 1f, suffix: String = "") {
        runBlocking { container.budgetRepository.setFromCurrentMonth(140_000, today) }
        launch(dark, fontScale)
        compose.onNodeWithText("Impostazioni").performClick()
        waitForTag(SettingsTags.BUDGET)
        shoot("impostazioni$suffix", dark)
        compose.onNodeWithTag(SettingsTags.BUDGET).performClick()
        waitForTag(BudgetTags.SAVE)
        compose.waitUntilAtLeastOneExists(hasTestTag(BudgetTags.AMOUNT) and hasText("1.400,00 €"), 5_000)
        shoot("budget_mensile$suffix", dark)
    }

    @Test fun budgetPageFontScale150() = budgetPage(dark = false, fontScale = 1.5f, suffix = "_fontscale150")

    @Test fun budgetPageLight() = budgetPage(dark = false)

    @Test fun budgetPageDark() = budgetPage(dark = true)
}
