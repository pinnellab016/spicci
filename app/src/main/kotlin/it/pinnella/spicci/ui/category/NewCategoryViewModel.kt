package it.pinnella.spicci.ui.category

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import it.pinnella.spicci.AppContainer
import it.pinnella.spicci.data.repo.CategoryRepository
import it.pinnella.spicci.data.repo.CreateCategoryResult
import it.pinnella.spicci.data.repo.ExpenseRepository
import it.pinnella.spicci.data.repo.ItemChange
import it.pinnella.spicci.domain.validation.ListItem
import it.pinnella.spicci.domain.validation.canDeleteItem
import it.pinnella.spicci.domain.validation.isNameAvailable
import it.pinnella.spicci.ui.components.CategoryIcon
import it.pinnella.spicci.ui.expense.RecentlyDeleted
import java.time.Clock
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Edit category: what went wrong with Archivia, Ripristina or Elimina. */
enum class EditCategoryProblem { RestoreNameTaken, HasExpenses, Failed, Gone }

data class NewCategoryUiState(
    /** Edit category (the same screen, opened from Categorie): name, colour, icon, Archivia, Elimina. */
    val editing: Boolean = false,
    /** Edit: false until the category is read. */
    val loaded: Boolean = true,
    val archived: Boolean = false,
    /** Edit: Elimina is offered only for a category without expenses (an expense waiting for "Annulla" counts). */
    val canDelete: Boolean = false,
    /** Edit: the count of expenses is done, so [canDelete] is final. */
    val deleteChecked: Boolean = false,
    /** Edit: the name as stored, for the title of "Eliminare X?". */
    val storedName: String = "",
    val confirmingDelete: Boolean = false,
    val problem: EditCategoryProblem? = null,
    /** Edit: saved, archived, restored or deleted: the screen closes. */
    val closed: Boolean = false,
    val name: String = "",
    val colorIndex: Int = 0,
    val iconKey: String = CategoryIcon.Default.key,
    /** Optional subcategories, created together with the category, in this order. */
    val subcategories: List<String> = emptyList(),
    /** Name being typed in the "Aggiungi" dialog; null when the dialog is closed. */
    val subcategoryDraft: String? = null,
    /** The typed subcategory is already in the list (case and outer spaces ignored). */
    val subcategoryTaken: Boolean = false,
    /** The name clashes with an active category: shown under the field until the name changes. */
    val nameTaken: Boolean = false,
    val saving: Boolean = false,
    /** The database refused the category: the form stays, the user can retry. */
    val createFailed: Boolean = false,
    /** Set once the category is stored: the screen closes and hands the id back. */
    val createdId: Long? = null,
) {
    val canCreate: Boolean get() = name.isNotBlank() && !saving && createdId == null && !closed && loaded
}

/**
 * New category, and Edit category when [editId] is given (docs/SPEC.md, "Gestione di categorie e
 * metodi"). In Edit the subcategories are managed from Categorie, not here.
 */
class NewCategoryViewModel(
    private val categories: CategoryRepository,
    private val expenses: ExpenseRepository,
    /** Required: an expense waiting for "Annulla" counts as an expense when deciding whether Elimina is offered. */
    private val recentlyDeleted: RecentlyDeleted,
    private val clock: Clock,
    private val savedState: SavedStateHandle,
    private val editId: Long? = null,
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        NewCategoryUiState(
            name = savedState.get<String>(KEY_NAME).orEmpty(),
            colorIndex = savedState.get<Int>(KEY_COLOR) ?: 0,
            iconKey = savedState.get<String>(KEY_ICON) ?: CategoryIcon.Default.key,
            subcategories = savedState.get<ArrayList<String>>(KEY_SUBCATEGORIES).orEmpty(),
            editing = editId != null,
            loaded = editId == null,
        ),
    )
    val uiState: StateFlow<NewCategoryUiState> = _uiState.asStateFlow()

    init {
        if (editId != null) {
            loadForEdit(editId)
        } else if (!savedState.contains(KEY_COLOR)) {
            // A different colour for each new category, until the user picks one.
            viewModelScope.launch {
                val suggested = categories.count() % 10
                if (!savedState.contains(KEY_COLOR)) _uiState.update { it.copy(colorIndex = suggested) }
            }
        }
    }

    fun onNameChange(name: String) {
        savedState[KEY_NAME] = name
        _uiState.update { it.copy(name = name, nameTaken = false, createFailed = false) }
    }

    fun selectColor(index: Int) {
        require(index in 0..9)
        savedState[KEY_COLOR] = index
        _uiState.update { it.copy(colorIndex = index) }
    }

    fun selectIcon(key: String) {
        savedState[KEY_ICON] = key
        _uiState.update { it.copy(iconKey = key) }
    }

    fun openSubcategoryDialog() = _uiState.update { it.copy(subcategoryDraft = "", subcategoryTaken = false) }

    fun onSubcategoryNameChange(name: String) = _uiState.update {
        if (it.subcategoryDraft == null) it else it.copy(subcategoryDraft = name, subcategoryTaken = false)
    }

    fun dismissSubcategoryDialog() = _uiState.update { it.copy(subcategoryDraft = null, subcategoryTaken = false) }

    /** Adds the typed name to the list; a name already in it is refused, as the database would. */
    fun confirmSubcategory() {
        val state = _uiState.value
        val name = state.subcategoryDraft?.trim() ?: return
        if (name.isEmpty()) return
        if (!isNameAvailable(name, state.subcategories)) {
            _uiState.update { it.copy(subcategoryTaken = true) }
            return
        }
        val list = state.subcategories + name
        savedState[KEY_SUBCATEGORIES] = ArrayList(list)
        _uiState.update { it.copy(subcategories = list, subcategoryDraft = null) }
    }

    fun removeSubcategory(index: Int) {
        val list = _uiState.value.subcategories.filterIndexed { i, _ -> i != index }
        savedState[KEY_SUBCATEGORIES] = ArrayList(list)
        _uiState.update { it.copy(subcategories = list) }
    }

    /** Edit: the stored category, and whether it can be deleted. The draft in [savedState] wins if there is one. */
    private fun loadForEdit(id: Long) {
        viewModelScope.launch {
            try {
                val category = categories.get(id)
                if (category == null) {
                    _uiState.update { it.copy(loaded = true, problem = EditCategoryProblem.Gone) }
                    return@launch
                }
                if (savedState.get<Boolean>(KEY_EDIT_LOADED) != true) {
                    savedState[KEY_EDIT_LOADED] = true
                    savedState[KEY_NAME] = category.name
                    savedState[KEY_COLOR] = category.colorIndex
                    savedState[KEY_ICON] = category.iconKey
                }
                _uiState.update {
                    it.copy(
                        loaded = true,
                        archived = category.archived,
                        storedName = category.name,
                        name = savedState.get<String>(KEY_NAME).orEmpty(),
                        colorIndex = savedState.get<Int>(KEY_COLOR) ?: category.colorIndex,
                        iconKey = savedState.get<String>(KEY_ICON) ?: category.iconKey,
                    )
                }
                val item = ListItem.Category(id)
                val deletable = canDeleteItem(item, expenses.countUsing(item), waitingForUndo())
                _uiState.update { it.copy(canDelete = deletable, deleteChecked = true) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(canDelete = false, problem = EditCategoryProblem.Failed) }
            }
        }
    }

    private fun waitingForUndo() = recentlyDeleted.waiting(clock.millis())

    /**
     * Edit: Archivia (F8). The category leaves New expense; its expenses stay in every total. Name,
     * colour and icon changed on the page are saved first, not lost.
     */
    fun archive() = editAction(onNameTaken = null) { id, state -> savedThen(id, state) { categories.archive(id) } }

    /**
     * Edit: Ripristina, at the end of the active list; refused if an active category has the name. A
     * new name typed on the page is saved first, so renaming and restoring is a single step.
     */
    fun restore() = editAction(onNameTaken = EditCategoryProblem.RestoreNameTaken) { id, state ->
        savedThen(id, state) { categories.restore(id) }
    }

    fun askDelete() = _uiState.update { if (it.canDelete) it.copy(confirmingDelete = true) else it }

    fun cancelDelete() = _uiState.update { it.copy(confirmingDelete = false) }

    /** Edit: Elimina, with its subcategories; refused if it has expenses (an undo waiting counts). */
    fun confirmDelete() = editAction(onNameTaken = null) { id, _ -> categories.delete(id, waitingForUndo()) }

    /** Saves name, colour and icon, then runs [action]. An active category keeps the unique-name rule. */
    private suspend fun savedThen(id: Long, state: NewCategoryUiState, action: suspend () -> ItemChange): ItemChange {
        if (state.name.isBlank()) return action()
        val saved = categories.update(id, state.name, state.colorIndex, state.iconKey)
        return if (saved == ItemChange.Done) action() else saved
    }

    /** [onNameTaken]: the problem a NameTaken from the action means; null = the name field says it. */
    private fun editAction(
        onNameTaken: EditCategoryProblem?,
        action: suspend (Long, NewCategoryUiState) -> ItemChange,
    ) {
        val id = editId ?: return
        val state = _uiState.value
        if (state.saving || state.closed || !state.loaded) return
        _uiState.update { it.copy(saving = true, confirmingDelete = false, problem = null, createFailed = false) }
        viewModelScope.launch {
            val result = try {
                action(id, state)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                null
            }
            _uiState.update {
                when (result) {
                    ItemChange.Done -> it.copy(saving = false, closed = true)
                    ItemChange.NotFound -> it.copy(saving = false, problem = EditCategoryProblem.Gone)
                    ItemChange.NameTaken ->
                        if (onNameTaken == null) it.copy(saving = false, nameTaken = true)
                        else it.copy(saving = false, problem = onNameTaken)
                    ItemChange.HasExpenses ->
                        it.copy(saving = false, canDelete = false, problem = EditCategoryProblem.HasExpenses)
                    // Fixed is only for payment methods.
                    ItemChange.Fixed, null -> it.copy(saving = false, problem = EditCategoryProblem.Failed)
                }
            }
        }
    }

    fun create() {
        val state = _uiState.value
        if (!state.canCreate) return
        if (editId != null) {
            save(editId, state)
            return
        }
        _uiState.update { it.copy(saving = true, createFailed = false) }
        viewModelScope.launch {
            val result = try {
                categories.create(state.name, state.colorIndex, state.iconKey, state.subcategories)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                null
            }
            when (result) {
                is CreateCategoryResult.Created -> _uiState.update { it.copy(saving = false, createdId = result.id) }
                CreateCategoryResult.NameTaken -> _uiState.update { it.copy(saving = false, nameTaken = true) }
                null -> _uiState.update { it.copy(saving = false, createFailed = true) }
            }
        }
    }

    /** Edit: name, colour and icon. Changing colour and icon changes no total. */
    private fun save(id: Long, state: NewCategoryUiState) {
        _uiState.update { it.copy(saving = true, createFailed = false, problem = null) }
        viewModelScope.launch {
            val result = try {
                categories.update(id, state.name, state.colorIndex, state.iconKey)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                null
            }
            _uiState.update {
                when (result) {
                    ItemChange.Done -> it.copy(saving = false, closed = true)
                    ItemChange.NameTaken -> it.copy(saving = false, nameTaken = true)
                    ItemChange.NotFound -> it.copy(saving = false, problem = EditCategoryProblem.Gone)
                    ItemChange.HasExpenses, ItemChange.Fixed, null -> it.copy(saving = false, createFailed = true)
                }
            }
        }
    }

    companion object {
        private const val KEY_EDIT_LOADED = "editLoaded"
        private const val KEY_NAME = "name"
        private const val KEY_COLOR = "colorIndex"
        private const val KEY_ICON = "iconKey"
        private const val KEY_SUBCATEGORIES = "subcategories"

        fun factory(container: AppContainer, editId: Long? = null): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                NewCategoryViewModel(
                    categories = container.categoryRepository,
                    expenses = container.expenseRepository,
                    recentlyDeleted = container.recentlyDeleted,
                    clock = container.clock,
                    savedState = createSavedStateHandle(),
                    editId = editId,
                )
            }
        }
    }
}
