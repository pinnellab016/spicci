package it.pinnella.spicci.ui.screenshot

import android.net.Uri
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import androidx.core.app.ActivityOptionsCompat
import com.github.takahirom.roborazzi.captureRoboImage
import it.pinnella.spicci.AppContainer
import it.pinnella.spicci.data.backup.encodeBackup
import it.pinnella.spicci.data.backup.sampleBackup
import it.pinnella.spicci.data.repo.CreateCategoryResult
import it.pinnella.spicci.data.testContainer
import it.pinnella.spicci.domain.validation.ExpenseDraft
import it.pinnella.spicci.ui.backup.BackupTags
import it.pinnella.spicci.ui.navigation.AppScaffold
import it.pinnella.spicci.ui.settings.SettingsTags
import it.pinnella.spicci.ui.theme.SpicciTheme
import java.io.File
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The system file picker, replaced: it answers at once with [answer]. */
private class InstantPicker : ActivityResultRegistry() {
    var answer: Uri? = null

    override fun <I, O> onLaunch(requestCode: Int, contract: ActivityResultContract<I, O>, input: I, options: ActivityOptionsCompat?) {
        dispatchResult(requestCode, answer)
    }
}

/**
 * Screenshots of the M4 screens (backup.html, the backup row of impostazioni.html and the states
 * the mockup does not draw) on the real app: in-memory database, clock fixed on Sunday
 * 15 November 2026 in Rome. Compared by eye with docs/design/screens.
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w390dp-h844dp-port-xhdpi")
class BackupScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private val clock = Clock.fixed(Instant.parse("2026-11-15T10:00:00Z"), ZoneId.of("Europe/Rome"))
    private val today = LocalDate.of(2026, 11, 15)
    private lateinit var container: AppContainer
    private val picker = InstantPicker()

    @Before
    fun setUp() {
        container = testContainer(clock)
    }

    @After
    fun tearDown() {
        container.database.close()
    }

    private fun launch(dark: Boolean, fontScale: Float = 1f) {
        val owner = object : ActivityResultRegistryOwner {
            override val activityResultRegistry: ActivityResultRegistry = picker
        }
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(density.density, fontScale),
                LocalActivityResultRegistryOwner provides owner,
            ) {
                SpicciTheme(darkTheme = dark) { AppScaffold(container) }
            }
        }
    }

    private fun shoot(name: String, dark: Boolean) {
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/${name}_${if (dark) "scuro" else "chiaro"}.png")
    }

    private fun waitForTag(tag: String) = compose.waitUntilAtLeastOneExists(hasTestTag(tag), 5_000)

    /** Expenses entered on [entered] (the 30-day rule counts from the first one entered). */
    private fun someExpenses(entered: Instant = Instant.parse("2026-11-01T08:00:00Z")) = runBlocking {
        val id = (container.categoryRepository.create("Alimentari", 4, "cart") as CreateCategoryResult.Created).id
        container.expenseRepository.add(ExpenseDraft(1_830, today, id), today, entered.toEpochMilli())
        container.budgetRepository.setFromCurrentMonth(140_000, today)
    }

    private fun lastExport(at: String) = runBlocking { container.lastExportStore.set(Instant.parse(at).toEpochMilli()) }

    private fun openSettings() {
        compose.onNodeWithText("Impostazioni").performClick()
        waitForTag(SettingsTags.BACKUP)
    }

    private fun openBackup() {
        openSettings()
        compose.onNodeWithTag(SettingsTags.BACKUP).performClick()
        waitForTag(BackupTags.LAST_EXPORT)
    }

    // --- backup.html: last export on 3 November, 12 days ago ---

    private fun normal(dark: Boolean, fontScale: Float = 1f, suffix: String = "") {
        someExpenses()
        lastExport("2026-11-03T18:30:00Z")
        launch(dark, fontScale)
        openSettings()
        if (fontScale == 1f) shoot("impostazioni_backup", dark)
        compose.onNodeWithTag(SettingsTags.BACKUP).performClick()
        compose.waitUntilAtLeastOneExists(hasText("12 giorni fa", substring = true), 5_000)
        shoot("backup_normale$suffix", dark)
    }

    @Test fun backupNormalLight() = normal(dark = false)

    @Test fun backupNormalDark() = normal(dark = true)

    @Test fun backupNormalFontScale150() = normal(dark = false, fontScale = 1.5f, suffix = "_fontscale150")

    // --- Never exported ---

    private fun never(dark: Boolean) {
        launch(dark)
        openBackup()
        shoot("backup_mai_esportato", dark)
    }

    @Test fun backupNeverLight() = never(dark = false)

    @Test fun backupNeverDark() = never(dark = true)

    // --- 30-day warning: first expense in September, last export on 1 October ---

    private fun overdue(dark: Boolean) {
        someExpenses(entered = Instant.parse("2026-09-01T08:00:00Z"))
        lastExport("2026-10-01T08:00:00Z")
        launch(dark)
        openSettings()
        waitForTag(SettingsTags.BACKUP_OVERDUE)
        shoot("impostazioni_avviso_backup", dark)
        compose.onNodeWithTag(SettingsTags.BACKUP).performClick()
        waitForTag(BackupTags.OVERDUE)
        shoot("backup_avviso_30_giorni", dark)
    }

    @Test fun backupOverdueLight() = overdue(dark = false)

    @Test fun backupOverdueDark() = overdue(dark = true)

    @Test
    fun backupOverdueFontScale150() {
        someExpenses(entered = Instant.parse("2026-09-01T08:00:00Z"))
        launch(dark = false, fontScale = 1.5f)
        openBackup()
        waitForTag(BackupTags.OVERDUE)
        shoot("backup_avviso_30_giorni_fontscale150", dark = false)
    }

    // --- Confirmation and outcome ---

    private fun confirmation(dark: Boolean) {
        someExpenses()
        val file = File.createTempFile("spicci-backup-", ".json").apply { deleteOnExit() }
        file.writeBytes(encodeBackup(sampleBackup().copy(exportedAt = Instant.parse("2026-11-03T18:30:00Z"))))
        picker.answer = Uri.fromFile(file)
        launch(dark)
        openBackup()
        compose.onNodeWithTag(BackupTags.IMPORT).performClick()
        compose.waitUntilAtLeastOneExists(isDialog(), 5_000)
        shoot("backup_conferma_import", dark)
        compose.onNodeWithTag(BackupTags.CONFIRM_REPLACE).performClick()
        waitForTag(BackupTags.MESSAGE)
        compose.waitUntilAtLeastOneExists(hasText("Import riuscito", substring = true), 5_000)
        shoot("backup_import_riuscito", dark)
    }

    @Test fun confirmationLight() = confirmation(dark = false)

    @Test fun confirmationDark() = confirmation(dark = true)

    private fun invalid(dark: Boolean) {
        val file = File.createTempFile("spicci-backup-", ".json").apply { deleteOnExit() }
        file.writeText("non è un backup")
        picker.answer = Uri.fromFile(file)
        launch(dark)
        openBackup()
        compose.onNodeWithTag(BackupTags.IMPORT).performClick()
        waitForTag(BackupTags.MESSAGE)
        shoot("backup_file_non_valido", dark)
    }

    @Test fun invalidLight() = invalid(dark = false)

    @Test fun invalidDark() = invalid(dark = true)
}
