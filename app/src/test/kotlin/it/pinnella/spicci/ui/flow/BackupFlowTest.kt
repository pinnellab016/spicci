package it.pinnella.spicci.ui.flow

import android.net.Uri
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.core.app.ActivityOptionsCompat
import it.pinnella.spicci.AppContainer
import it.pinnella.spicci.data.repo.CreateCategoryResult
import it.pinnella.spicci.data.testContainer
import it.pinnella.spicci.domain.validation.ExpenseDraft
import it.pinnella.spicci.ui.backup.BackupTags
import it.pinnella.spicci.ui.expense.UndoTags
import it.pinnella.spicci.ui.home.HomeTags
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
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The system file picker, replaced: it answers at once with [answer] (null = the user went back)
 * and remembers what the app asked for (the proposed file name, the accepted types).
 */
private class FakeFilePicker : ActivityResultRegistry() {
    var answer: Uri? = null
    val requests = mutableListOf<Any?>()

    override fun <I, O> onLaunch(
        requestCode: Int,
        contract: ActivityResultContract<I, O>,
        input: I,
        options: ActivityOptionsCompat?,
    ) {
        requests += input
        dispatchResult(requestCode, answer)
    }
}

/** M4 on the real screens: Settings → Backup, export, change the data, import, back as exported. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w390dp-h844dp-port")
class BackupFlowTest {
    @get:Rule
    val compose = createComposeRule()

    private val clock = Clock.fixed(Instant.parse("2026-11-15T10:00:00Z"), ZoneId.of("Europe/Rome"))
    private val today = LocalDate.of(2026, 11, 15)
    private lateinit var container: AppContainer
    private val picker = FakeFilePicker()
    private var categoryId = 0L

    @Before
    fun setUp() {
        container = testContainer(clock)
        categoryId = runBlocking {
            (container.categoryRepository.create("Alimentari", 4, "cart") as CreateCategoryResult.Created).id
        }
    }

    @After
    fun tearDown() {
        container.database.close()
    }

    private fun launchApp() {
        val owner = object : ActivityResultRegistryOwner {
            override val activityResultRegistry: ActivityResultRegistry = picker
        }
        compose.setContent {
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides owner) {
                SpicciTheme { AppScaffold(container) }
            }
        }
    }

    private fun waitForTag(tag: String) = compose.waitUntilAtLeastOneExists(hasTestTag(tag), 5_000)
    private fun waitForText(text: String) = compose.waitUntilAtLeastOneExists(hasText(text, substring = true), 10_000)

    private fun addExpense(cents: Long, createdAt: Long = clock.millis()) = runBlocking {
        container.expenseRepository.add(ExpenseDraft(cents, today, categoryId), today, createdAt)
    }

    private fun expenseAmounts(): List<Long> = runBlocking { container.database.backupDao().expenses().map { it.amountCents } }

    private fun tempFile(): File = File.createTempFile("spicci-backup-", ".json").apply {
        delete()
        deleteOnExit()
    }

    private fun openBackup() {
        compose.onNodeWithText("Impostazioni").performClick()
        waitForTag(SettingsTags.BACKUP)
        compose.onNodeWithTag(SettingsTags.BACKUP).performClick()
        waitForTag(BackupTags.LAST_EXPORT)
    }

    @Test
    fun exportChangeImportGivesBackTheExportedData() {
        addExpense(1_250)
        addExpense(4_000)
        launchApp()
        compose.onNodeWithText("Impostazioni").performClick()
        waitForTag(SettingsTags.BACKUP)
        compose.onNodeWithTag(SettingsTags.BACKUP).assertTextContains("Nessun export", substring = true)
        compose.onNodeWithTag(SettingsTags.BACKUP).performClick()
        waitForTag(BackupTags.LAST_EXPORT)
        compose.onNodeWithTag(BackupTags.LAST_EXPORT).assertTextContains("Nessun export", substring = true)

        // Export into a new file.
        val file = tempFile()
        picker.answer = Uri.fromFile(file)
        compose.onNodeWithTag(BackupTags.EXPORT).performClick()
        waitForText("Export riuscito")
        assertEquals("spicci-backup-2026-11-15.json", picker.requests.last())
        compose.onNodeWithTag(BackupTags.LAST_EXPORT).assertTextContains("15 novembre 2026", substring = true)
        compose.onNodeWithTag(BackupTags.LAST_EXPORT).assertTextContains("Oggi · avviso dopo 30 giorni", substring = true)

        // Back in Settings the row says it too.
        compose.onNodeWithTag("back").performClick()
        waitForTag(SettingsTags.BACKUP)
        compose.onNodeWithTag(SettingsTags.BACKUP).assertTextContains("Ultimo export oggi", substring = true)

        // The data changes after the export.
        addExpense(99_00)
        assertEquals(listOf(1_250L, 4_000L, 9_900L), expenseAmounts())

        // Import the same file: confirmation with date and count, then the exported data is back.
        compose.onNodeWithTag(SettingsTags.BACKUP).performClick()
        waitForTag(BackupTags.IMPORT)
        compose.onNodeWithTag(BackupTags.IMPORT).performClick()
        waitForTag(BackupTags.CONFIRM_REPLACE)
        compose.onNodeWithText(
            "Sostituire tutti i dati con il backup del 15 novembre 2026? Contiene 2 spese. I dati attuali andranno persi.",
        ).assertExists()
        assertEquals(listOf(1_250L, 4_000L, 9_900L), expenseAmounts())
        compose.onNodeWithTag(BackupTags.CONFIRM_REPLACE).performClick()
        waitForText("Import riuscito: 2 spese.")
        assertEquals(listOf(1_250L, 4_000L), expenseAmounts())

        compose.onNodeWithTag("back").performClick()
        compose.onNodeWithText("Home").performClick()
        waitForTag(HomeTags.LIST)
        compose.waitUntilDoesNotExist(hasText("99,00", substring = true), 5_000)
    }

    @Test
    fun cancelledConfirmationChangesNothing() {
        addExpense(1_250)
        val file = tempFile()
        launchApp()
        openBackup()
        picker.answer = Uri.fromFile(file)
        compose.onNodeWithTag(BackupTags.EXPORT).performClick()
        waitForText("Export riuscito")
        addExpense(700)

        compose.onNodeWithTag(BackupTags.IMPORT).performClick()
        waitForTag(BackupTags.CONFIRM_CANCEL)
        compose.onNodeWithTag(BackupTags.CONFIRM_CANCEL).performClick()
        compose.waitUntilDoesNotExist(hasTestTag(BackupTags.CONFIRM_CANCEL), 5_000)
        assertEquals(listOf(1_250L, 700L), expenseAmounts())
    }

    @Test
    fun invalidFileIsExplainedAndChangesNothing() {
        addExpense(1_250)
        val file = tempFile().apply { writeText("{\"format\": \"spicci-backup\", \"schemaVersion\": 1}") }
        launchApp()
        openBackup()
        picker.answer = Uri.fromFile(file)
        compose.onNodeWithTag(BackupTags.IMPORT).performClick()
        waitForText("Questo file non è un backup valido di Spicci. I tuoi dati non sono cambiati.")
        compose.onNodeWithTag(BackupTags.CONFIRM).assertDoesNotExist()
        assertEquals(listOf(1_250L), expenseAmounts())
    }

    @Test
    fun goingBackFromThePickerDoesNothing() {
        launchApp()
        openBackup()
        picker.answer = null
        compose.onNodeWithTag(BackupTags.EXPORT).performClick()
        compose.onNodeWithTag(BackupTags.IMPORT).performClick()
        compose.waitForIdle()
        compose.onNodeWithTag(BackupTags.MESSAGE).assertDoesNotExist()
        assertEquals(2, picker.requests.size)
    }

    /** F17 with text and icon, in Settings and on the Backup page. */
    @Test
    fun thirtyDayWarning() {
        addExpense(1_250, createdAt = Instant.parse("2026-09-01T08:00:00Z").toEpochMilli())
        runBlocking { container.lastExportStore.set(Instant.parse("2026-10-01T08:00:00Z").toEpochMilli()) }
        launchApp()
        compose.onNodeWithText("Impostazioni").performClick()
        waitForTag(SettingsTags.BACKUP_OVERDUE)
        compose.onNodeWithTag(SettingsTags.BACKUP).assertTextContains("Ultimo export 45 giorni fa", substring = true)
        compose.onNodeWithTag(SettingsTags.BACKUP_OVERDUE).assertTextContains("Più di 30 giorni senza backup")
        compose.onNodeWithTag(SettingsTags.BACKUP).performClick()
        waitForTag(BackupTags.LAST_EXPORT)
        compose.onNodeWithTag(BackupTags.LAST_EXPORT).assertTextContains("1 ottobre 2026", substring = true)
        compose.onNodeWithTag(BackupTags.LAST_EXPORT).assertTextContains("45 giorni fa", substring = true)
        // The warning is read as a sentence of its own, after the card.
        compose.onNodeWithTag(BackupTags.OVERDUE).assertTextContains("Più di 30 giorni senza backup: esporta i dati")
    }

    /** After an import the "Annulla" of a deletion made before is gone. */
    @Test
    fun importRemovesTheUndoSnackbar() {
        val doomed = addExpense(1_250)
        val file = tempFile()
        launchApp()
        openBackup()
        picker.answer = Uri.fromFile(file)
        compose.onNodeWithTag(BackupTags.EXPORT).performClick()
        waitForText("Export riuscito")
        runBlocking {
            val deleted = checkNotNull(container.expenseRepository.delete(doomed))
            container.recentlyDeleted.remember(deleted, deletedAtMillis = clock.millis())
        }
        compose.onNodeWithTag(BackupTags.IMPORT).performClick()
        waitForTag(BackupTags.CONFIRM_REPLACE)
        compose.onNodeWithTag(BackupTags.CONFIRM_REPLACE).performClick()
        waitForText("Import riuscito: 1 spesa.")
        assertNull(container.recentlyDeleted.entry.value)
        compose.onNodeWithTag("back").performClick()
        compose.onNodeWithText("Home").performClick()
        waitForTag(HomeTags.LIST)
        compose.onNodeWithTag(UndoTags.SNACKBAR).assertDoesNotExist()
        assertEquals(listOf(1_250L), expenseAmounts())
    }
}
