package it.pinnella.spicci.ui.category

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import it.pinnella.spicci.AppContainer
import it.pinnella.spicci.data.repo.CategoryRepository
import it.pinnella.spicci.data.repo.CreateSubcategoryResult
import it.pinnella.spicci.data.repo.ExpenseRepository
import it.pinnella.spicci.data.repo.ItemChange
import it.pinnella.spicci.domain.model.Category
import it.pinnella.spicci.domain.model.Subcategory
import it.pinnella.spicci.domain.validation.ListItem
import it.pinnella.spicci.ui.components.ItemDialogLogic
import it.pinnella.spicci.ui.components.ItemDialogState
import it.pinnella.spicci.ui.expense.RecentlyDeleted
import java.time.Clock
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** One active category of the list, with its subcategories. */
data class CategoryEntry(
    val category: Category,
    /** Active subcategories, in their order: the list the user reorders. */
    val subcategories: List<Subcategory>,
    /** Archived subcategories, shown in grey under the active ones with "Ripristina". */
    val archivedSubcategories: List<Subcategory>,
)

/** A message on the list page itself (not in a dialog). */
enum class CategoriesMessage { CategoryRestoreTaken, SubcategoryRestoreTaken, Failed }

data class CategoriesUiState(
    val active: List<CategoryEntry> = emptyList(),
    /** Section "Archiviate". */
    val archived: List<Category> = emptyList(),
    /** Dialog of a subcategory (rename, archive, delete) or of a new one. */
    val dialog: ItemDialogState? = null,
    val message: CategoriesMessage? = null,
    /** Bumped when a reorder was refused (the list changed meanwhile): the page drops the order it showed. */
    val revision: Int = 0,
    val loaded: Boolean = false,
)

/**
 * Categorie (F7, F8): the active categories in their order, each with its subcategories, and the
 * archived ones. Reordering stores the whole new order; every write goes through the repository,
 * which checks it again in one transaction.
 */
class CategoriesViewModel(
    private val categories: CategoryRepository,
    expenses: ExpenseRepository,
    recentlyDeleted: RecentlyDeleted,
    clock: Clock,
) : ViewModel() {

    private val message = MutableStateFlow<CategoriesMessage?>(null)
    private val revision = MutableStateFlow(0)

    private val dialogLogic = ItemDialogLogic(
        scope = viewModelScope,
        itemOf = { ListItem.Subcategory(it) },
        countUsing = expenses::countUsing,
        waitingForUndo = { recentlyDeleted.waiting(clock.millis()) },
        create = { dialog ->
            when (categories.createSubcategory(checkNotNull(dialog.parentId), dialog.name)) {
                is CreateSubcategoryResult.Created -> ItemChange.Done
                CreateSubcategoryResult.NameTaken -> ItemChange.NameTaken
            }
        },
        rename = categories::renameSubcategory,
        archive = categories::archiveSubcategory,
        restore = categories::restoreSubcategory,
        delete = categories::deleteSubcategory,
    )

    val uiState: StateFlow<CategoriesUiState> = combine(
        categories.observeAll(),
        categories.observeAllSubcategories(),
        dialogLogic.state,
        message,
        revision,
    ) { allCategories, allSubcategories, dialog, shownMessage, shownRevision ->
        val byCategory = allSubcategories.groupBy { it.categoryId }
        CategoriesUiState(
            active = allCategories.filter { !it.archived }.map { category ->
                val subs = byCategory[category.id].orEmpty()
                CategoryEntry(
                    category = category,
                    subcategories = subs.filter { !it.archived },
                    archivedSubcategories = subs.filter { it.archived },
                )
            },
            archived = allCategories.filter { it.archived },
            dialog = dialog,
            message = shownMessage,
            revision = shownRevision,
            loaded = true,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CategoriesUiState())

    /** [orderedIds]: every active category in the new order (drag handle, "Sposta su", "Sposta giù"). */
    fun reorderCategories(orderedIds: List<Long>) = write {
        if (!categories.reorder(orderedIds)) revision.value++
    }

    fun reorderSubcategories(categoryId: Long, orderedIds: List<Long>) = write {
        if (!categories.reorderSubcategories(categoryId, orderedIds)) revision.value++
    }

    /** "Ripristina" of an archived category: back at the end of the list, unless an active one has its name. */
    fun restoreCategory(id: Long) = write {
        if (categories.restore(id) == ItemChange.NameTaken) message.value = CategoriesMessage.CategoryRestoreTaken
    }

    /** "Ripristina" on the row of an archived subcategory. */
    fun restoreSubcategory(id: Long) = write {
        if (categories.restoreSubcategory(id) == ItemChange.NameTaken) {
            message.value = CategoriesMessage.SubcategoryRestoreTaken
        }
    }

    fun openSubcategory(subcategory: Subcategory) {
        message.value = null
        dialogLogic.openExisting(subcategory.id, subcategory.name, subcategory.archived)
    }

    fun addSubcategory(categoryId: Long) {
        message.value = null
        dialogLogic.openNew(parentId = categoryId)
    }

    fun onDialogNameChange(name: String) = dialogLogic.onNameChange(name)
    fun confirmDialog() = dialogLogic.confirm()
    fun archiveFromDialog() = dialogLogic.archive()
    fun restoreFromDialog() = dialogLogic.restore()
    fun askDelete() = dialogLogic.askDelete()
    fun cancelDelete() = dialogLogic.cancelDelete()
    fun confirmDelete() = dialogLogic.confirmDelete()
    fun dismissDialog() = dialogLogic.dismiss()

    private fun write(action: suspend () -> Unit) {
        message.value = null
        viewModelScope.launch {
            try {
                action()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                message.value = CategoriesMessage.Failed
            }
        }
    }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                CategoriesViewModel(
                    categories = container.categoryRepository,
                    expenses = container.expenseRepository,
                    recentlyDeleted = container.recentlyDeleted,
                    clock = container.clock,
                )
            }
        }
    }
}
