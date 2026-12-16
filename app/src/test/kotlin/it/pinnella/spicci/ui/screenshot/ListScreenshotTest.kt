package it.pinnella.spicci.ui.screenshot

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.Density
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.captureScreenRoboImage
import it.pinnella.spicci.AppContainer
import it.pinnella.spicci.data.repo.CreateCategoryResult
import it.pinnella.spicci.data.repo.CreatePaymentMethodResult
import it.pinnella.spicci.data.testContainer
import it.pinnella.spicci.domain.model.PaymentGroup
import it.pinnella.spicci.domain.validation.ExpenseDraft
import it.pinnella.spicci.ui.category.CategoriesTags
import it.pinnella.spicci.ui.category.NewCategoryTags
import it.pinnella.spicci.ui.expense.ExpenseEditorTags
import it.pinnella.spicci.ui.home.HomeTags
import it.pinnella.spicci.ui.navigation.AppScaffold
import it.pinnella.spicci.ui.payment.PaymentMethodsTags
import it.pinnella.spicci.ui.settings.SettingsTags
import it.pinnella.spicci.ui.theme.SpicciTheme
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Screenshots of the M5 screens on the real app (categorie.html, metodi-di-pagamento.html,
 * nuova-spesa-pagamento.html, impostazioni.html, Edit category, the long-press menu): in-memory database with the data of the
 * mockups, clock fixed on Sunday 15 November 2026 in Rome. Compared by eye with docs/design/screens.
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w390dp-h844dp-port-xhdpi")
class ListScreenshotTest {
    // Outer rule: the database closes only after the compose rule has disposed the screens, so no
    // flow of a still-open page reads a closed database.
    @get:Rule(order = 0)
    val closeDatabase = object : ExternalResource() {
        override fun after() = container.database.close()
    }

    @get:Rule(order = 1)
    val compose = createComposeRule()

    private val clock = Clock.fixed(Instant.parse("2026-11-15T10:00:00Z"), ZoneId.of("Europe/Rome"))
    private val today = LocalDate.of(2026, 11, 15)
    private lateinit var container: AppContainer
    private var food = 0L
    private var expense = 0L

    @Before
    fun setUp() {
        container = testContainer(clock)
        runBlocking {
            val categories = container.categoryRepository
            suspend fun create(name: String, color: Int, icon: String, vararg subs: String) =
                (categories.create(name, color, icon, subs.toList()) as CreateCategoryResult.Created).id
            food = create("Alimentari", 4, "cart", "Supermercato", "Mercato", "Panetteria")
            create("Casa", 8, "home", "Affitto", "Bollette")
            create("Trasporti", 2, "car", "Carburante", "Treno")
            create("Svago", 9, "star", "Cinema", "Ristoranti")
            create("Salute", 5, "heart")
            val gym = create("Palestra", 1, "fitness")
            categories.archive(gym)
            val methods = container.paymentMethodRepository.observeAll().first()
            val card = methods.first { it.name == "Carta" }.id
            expense = container.expenseRepository.add(ExpenseDraft(1_830, today, food, paymentMethodId = card), today, 1)
            container.budgetRepository.setFromCurrentMonth(140_000, today)
            container.lastExportStore.set(Instant.parse("2026-11-03T18:30:00Z").toEpochMilli())
        }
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
        // Lets the press ripple of the last tap fade, as on the phone.
        compose.mainClock.advanceTimeBy(2_000)
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/${name}_${if (dark) "scuro" else "chiaro"}.png")
    }

    /** A dialog or a menu is a window of its own: the whole screen, with every window. */
    private fun shootWindow(name: String, dark: Boolean) {
        compose.mainClock.advanceTimeBy(2_000)
        compose.waitForIdle()
        captureScreenRoboImage("build/outputs/roborazzi/${name}_${if (dark) "scuro" else "chiaro"}.png")
    }

    private fun waitForTag(tag: String) = compose.waitUntilAtLeastOneExists(hasTestTag(tag), 5_000)

    private fun openSettings() {
        compose.onNodeWithTag("tab_settings").performClick()
        waitForTag(SettingsTags.ABOUT)
    }

    private fun openCategories() {
        openSettings()
        compose.onNodeWithTag(SettingsTags.CATEGORIES).performClick()
        waitForTag(CategoriesTags.expand(food))
        compose.onNodeWithTag(CategoriesTags.expand(food)).performClick()
        waitForTag(CategoriesTags.addSubcategory(food))
    }

    // --- impostazioni.html ---

    private fun settings(dark: Boolean) {
        launch(dark)
        openSettings()
        compose.waitUntilAtLeastOneExists(hasText("5 categorie, 9 sottocategorie"), 5_000)
        shoot("impostazioni_complete", dark)
    }

    @Test fun settingsLight() = settings(dark = false)

    @Test fun settingsDark() = settings(dark = true)

    // --- categorie.html ---

    private fun categories(dark: Boolean, fontScale: Float = 1f, suffix: String = "") {
        launch(dark, fontScale)
        openCategories()
        shoot("categorie$suffix", dark)
    }

    @Test fun categoriesLight() = categories(dark = false)

    @Test fun categoriesDark() = categories(dark = true)

    @Test fun categoriesFontScale150() = categories(dark = false, fontScale = 1.5f, suffix = "_fontscale150")

    // --- Edit category (nuova-categoria.html in edit mode) ---

    private fun editCategory(dark: Boolean) {
        launch(dark)
        openCategories()
        compose.onNodeWithTag(CategoriesTags.category(food)).performClick()
        waitForTag(NewCategoryTags.ARCHIVE)
        shoot("modifica_categoria", dark)
    }

    @Test fun editCategoryLight() = editCategory(dark = false)

    @Test fun editCategoryDark() = editCategory(dark = true)

    // --- Subcategory dialog ---

    private fun subcategoryDialog(dark: Boolean) {
        launch(dark)
        openCategories()
        val market = runBlocking { container.categoryRepository.observeAllSubcategories().first().first { it.name == "Mercato" }.id }
        compose.onNodeWithTag(CategoriesTags.subcategory(market)).performClick()
        compose.waitUntilAtLeastOneExists(isDialog(), 5_000)
        waitForTag("item_dialog_delete")
        shoot("sottocategoria_finestra", dark)
    }

    @Test fun subcategoryDialogLight() = subcategoryDialog(dark = false)

    @Test fun subcategoryDialogDark() = subcategoryDialog(dark = true)

    // --- metodi-di-pagamento.html ---

    private fun methods(dark: Boolean) {
        runBlocking {
            val satispay = container.paymentMethodRepository.create("Satispay", PaymentGroup.Electronic)
            container.paymentMethodRepository.archive((satispay as CreatePaymentMethodResult.Created).id)
        }
        launch(dark)
        openSettings()
        compose.onNodeWithTag(SettingsTags.PAYMENT_METHODS).performClick()
        compose.waitUntilAtLeastOneExists(hasText("Predefinito", substring = true), 5_000)
        shoot("metodi_di_pagamento", dark)
    }

    @Test fun methodsLight() = methods(dark = false)

    @Test fun methodsDark() = methods(dark = true)

    private fun methodDialog(dark: Boolean) {
        val card = runBlocking { container.paymentMethodRepository.observeAll().first().first { it.name == "Carta" }.id }
        launch(dark)
        openSettings()
        compose.onNodeWithTag(SettingsTags.PAYMENT_METHODS).performClick()
        waitForTag(PaymentMethodsTags.method(card))
        compose.onNodeWithTag(PaymentMethodsTags.method(card)).performClick()
        compose.waitUntilAtLeastOneExists(isDialog(), 5_000)
        shootWindow("metodo_finestra", dark)
    }

    @Test fun methodDialogLight() = methodDialog(dark = false)

    @Test fun methodDialogDark() = methodDialog(dark = true)

    @Test
    fun methodsFontScale200() {
        launch(dark = false, fontScale = 2f)
        openSettings()
        compose.onNodeWithTag(SettingsTags.PAYMENT_METHODS).performScrollTo().performClick()
        compose.waitUntilAtLeastOneExists(hasText("Predefinito", substring = true), 5_000)
        shoot("metodi_di_pagamento_fontscale200", dark = false)
    }

    // --- nuova-spesa-pagamento.html ---

    private fun methodMenu(dark: Boolean) {
        launch(dark)
        waitForTag(HomeTags.ADD_EXPENSE)
        compose.onNodeWithTag(HomeTags.ADD_EXPENSE).performClick()
        compose.waitUntilAtLeastOneExists(hasTestTag(ExpenseEditorTags.METHOD_CHIP) and hasContentDescription("Contanti", substring = true), 5_000)
        compose.onNodeWithTag(ExpenseEditorTags.METHOD_CHIP).performClick()
        waitForTag(ExpenseEditorTags.METHOD_NONE)
        shootWindow("nuova_spesa_pagamento", dark)
    }

    @Test fun methodMenuLight() = methodMenu(dark = false)

    @Test fun methodMenuDark() = methodMenu(dark = true)

    // --- Long press on a Home row ---

    private fun longPressMenu(dark: Boolean) {
        launch(dark)
        waitForTag(HomeTags.expense(expense))
        compose.onNodeWithTag(HomeTags.expense(expense)).performTouchInput { longClick() }
        waitForTag(HomeTags.MENU_DELETE)
        shoot("home_tocco_lungo", dark)
    }

    @Test fun longPressMenuLight() = longPressMenu(dark = false)

    @Test fun longPressMenuDark() = longPressMenu(dark = true)
}
