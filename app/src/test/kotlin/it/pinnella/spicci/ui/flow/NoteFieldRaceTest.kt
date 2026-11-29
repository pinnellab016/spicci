package it.pinnella.spicci.ui.flow

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import it.pinnella.spicci.domain.money.AmountInput
import it.pinnella.spicci.ui.expense.EditorActions
import it.pinnella.spicci.ui.expense.EditorMode
import it.pinnella.spicci.ui.expense.ExpenseEditorContent
import it.pinnella.spicci.ui.expense.ExpenseEditorTags
import it.pinnella.spicci.ui.expense.ExpenseEditorUiState
import it.pinnella.spicci.ui.theme.SpicciTheme
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The note of Edit and Duplicate arrives from the database after the editor is first drawn with an
 * empty note. If it arrives before the field has reported its first (empty) value, that stale empty
 * value must not overwrite the note just loaded (seen in CI: a duplicate saved without its note).
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w390dp-h844dp-port")
class NoteFieldRaceTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun noteLoadedBeforeTheFieldReportsIsKept() {
        val today = LocalDate.of(2026, 11, 15)
        val state = mutableStateOf(
            ExpenseEditorUiState(mode = EditorMode.Edit(1), amount = AmountInput(), date = today, today = today, loading = true),
        )
        val reported = mutableListOf<String>()
        val actions = EditorActions(
            onKey = {}, onSelectCategory = {}, onSelectSubcategory = {}, onAddSubcategory = {},
            onSelectPaymentMethod = {},
            // As the ViewModel does: the field's text becomes the note.
            onNoteChange = { text ->
                reported += text
                state.value = state.value.copy(note = text)
            },
            onSelectDate = {}, onSave = {}, onClose = {}, onNewCategory = {}, onDuplicate = null, onDelete = {},
        )
        // Frames only when the test says so: the effects of the first composition have not run yet.
        compose.mainClock.autoAdvance = false
        compose.setContent { SpicciTheme { ExpenseEditorContent(state.value, actions) } }
        // The expense has been read: note and revision arrive before the field's effects start.
        state.value = state.value.copy(note = "pane", noteRevision = 1, loading = false)
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()

        assertEquals("pane", state.value.note)
        compose.onNodeWithTag(ExpenseEditorTags.NOTE).assertTextEquals("pane")
        assertTrue("A stale empty note was sent back: $reported", reported.none { it.isEmpty() })
    }
}
