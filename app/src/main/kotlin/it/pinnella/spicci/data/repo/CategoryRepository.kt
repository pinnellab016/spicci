package it.pinnella.spicci.data.repo

import androidx.room3.withWriteTransaction
import it.pinnella.spicci.data.db.AppDatabase
import it.pinnella.spicci.data.db.CategoryEntity
import it.pinnella.spicci.data.db.SubcategoryEntity
import it.pinnella.spicci.domain.model.Category
import it.pinnella.spicci.domain.model.Expense
import it.pinnella.spicci.domain.model.Subcategory
import it.pinnella.spicci.domain.validation.ListItem
import it.pinnella.spicci.domain.validation.areNamesDistinct
import it.pinnella.spicci.domain.validation.canDeleteItem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

sealed interface CreateCategoryResult {
    data class Created(val id: Long) : CreateCategoryResult

    /** Another active category already has this name (case and outer spaces ignored). */
    data object NameTaken : CreateCategoryResult
}

sealed interface CreateSubcategoryResult {
    data class Created(val id: Long) : CreateSubcategoryResult

    /** Another active subcategory of the same category already has this name. */
    data object NameTaken : CreateSubcategoryResult
}

/**
 * Categories and subcategories (F6, F7, F8). Every write runs in one write transaction, with the
 * name checks inside it. Archiving never touches expenses: their totals stay the same (rule 9).
 */
class CategoryRepository(private val db: AppDatabase) {
    private val dao = db.categoryDao()
    private val expenseDao = db.expenseDao()

    private val categories = ManagedList(
        activeInOrder = { dao.activeInOrder().map { it.toRow() } },
        setName = { _, _ -> error("Categories are renamed with update()") },
        setArchived = { id, archived, position -> dao.setArchived(id, archived, position) },
        setPosition = { id, position -> dao.setPosition(id, position) },
    )

    private fun subcategoriesOf(categoryId: Long) = ManagedList(
        activeInOrder = { dao.activeSubcategoriesInOrder(categoryId).map { it.toRow() } },
        setName = { id, name -> dao.setSubcategoryName(id, name) },
        setArchived = { id, archived, position -> dao.setSubcategoryArchived(id, archived, position) },
        setPosition = { id, position -> dao.setSubcategoryPosition(id, position) },
    )

    /** Every category, archived included, ordered by position. */
    fun observeAll(): Flow<List<Category>> = dao.observeAll().map { list -> list.map { it.toDomain() } }

    /** The categories offered when entering an expense, ordered by position. */
    fun observeActive(): Flow<List<Category>> = dao.observeActive().map { list -> list.map { it.toDomain() } }

    /** Every subcategory, archived included, by category and position. */
    fun observeAllSubcategories(): Flow<List<Subcategory>> =
        dao.observeAllSubcategories().map { list -> list.map { it.toDomain() } }

    suspend fun count(): Int = dao.count()

    suspend fun get(id: Long): Category? = dao.get(id)?.toDomain()

    /**
     * Creates a category at the end of the active list, with its optional subcategories in the order
     * given. Name checks and inserts run in one write transaction, so two creations cannot both take
     * the same name and a failure leaves nothing behind.
     */
    suspend fun create(
        name: String,
        colorIndex: Int,
        iconKey: String,
        subcategoryNames: List<String> = emptyList(),
    ): CreateCategoryResult {
        require(name.isNotBlank()) { "Category name is blank" }
        require(colorIndex in 0..9) { "Colour index out of range: $colorIndex" }
        require(subcategoryNames.none { it.isBlank() }) { "Subcategory name is blank" }
        require(areNamesDistinct(subcategoryNames)) { "Subcategory names repeat: $subcategoryNames" }
        return db.withWriteTransaction {
            if (!categories.isFree(name)) {
                CreateCategoryResult.NameTaken
            } else {
                val id = dao.insert(
                    CategoryEntity(
                        name = name.trim(),
                        colorIndex = colorIndex,
                        iconKey = iconKey,
                        position = categories.nextPosition(),
                    ),
                )
                subcategoryNames.forEachIndexed { index, subName ->
                    dao.insertSubcategory(SubcategoryEntity(categoryId = id, name = subName.trim(), position = index))
                }
                CreateCategoryResult.Created(id)
            }
        }
    }

    /** Adds a subcategory at the end of [categoryId]'s active list. The name is unique among its active ones. */
    suspend fun createSubcategory(categoryId: Long, name: String): CreateSubcategoryResult {
        require(name.isNotBlank()) { "Subcategory name is blank" }
        return db.withWriteTransaction {
            val list = subcategoriesOf(categoryId)
            if (!list.isFree(name)) {
                CreateSubcategoryResult.NameTaken
            } else {
                val id = dao.insertSubcategory(
                    SubcategoryEntity(categoryId = categoryId, name = name.trim(), position = list.nextPosition()),
                )
                CreateSubcategoryResult.Created(id)
            }
        }
    }

    /**
     * Edit category (F7): name, colour and icon. Changing colour and icon changes no total. An
     * archived category may take any name; an active one not the name of another active one.
     */
    suspend fun update(id: Long, name: String, colorIndex: Int, iconKey: String): ItemChange {
        require(name.isNotBlank()) { "Category name is blank" }
        require(colorIndex in 0..9) { "Colour index out of range: $colorIndex" }
        return db.withWriteTransaction {
            val row = dao.get(id)
            when {
                row == null -> ItemChange.NotFound
                !row.archived && !categories.isFree(name, except = id) -> ItemChange.NameTaken
                else -> {
                    dao.update(id, name.trim(), colorIndex, iconKey)
                    ItemChange.Done
                }
            }
        }
    }

    /** F8: out of New expense, still in history and reports. Its subcategories keep their own state. */
    suspend fun archive(id: Long): ItemChange = db.withWriteTransaction {
        dao.get(id)?.let { categories.archive(it.toRow()) } ?: ItemChange.NotFound
    }

    /** Back at the end of the active list, unless an active category has its name. */
    suspend fun restore(id: Long): ItemChange = db.withWriteTransaction {
        dao.get(id)?.let { categories.restore(it.toRow()) } ?: ItemChange.NotFound
    }

    /**
     * F8: deletes a category without expenses, with its subcategories (which have none either: an
     * expense of a subcategory is an expense of its category). [waitingForUndo] is the expense whose
     * "Annulla" is still offered: it counts as an expense.
     */
    suspend fun delete(id: Long, waitingForUndo: Expense?): ItemChange = db.withWriteTransaction {
        when {
            dao.get(id) == null -> ItemChange.NotFound
            !canDeleteItem(ListItem.Category(id), expenseDao.countForCategory(id), waitingForUndo) ->
                ItemChange.HasExpenses
            else -> {
                dao.delete(id)
                categories.renumber()
                ItemChange.Done
            }
        }
    }

    /** F7: [orderedIds] is the whole active list in its new order. False if the list changed meanwhile. */
    suspend fun reorder(orderedIds: List<Long>): Boolean = db.withWriteTransaction { categories.reorder(orderedIds) }

    suspend fun renameSubcategory(id: Long, name: String): ItemChange = db.withWriteTransaction {
        val row = dao.subcategory(id)
        if (row == null) ItemChange.NotFound else subcategoriesOf(row.categoryId).rename(row.toRow(), name)
    }

    suspend fun archiveSubcategory(id: Long): ItemChange = db.withWriteTransaction {
        val row = dao.subcategory(id)
        if (row == null) ItemChange.NotFound else subcategoriesOf(row.categoryId).archive(row.toRow())
    }

    suspend fun restoreSubcategory(id: Long): ItemChange = db.withWriteTransaction {
        val row = dao.subcategory(id)
        if (row == null) ItemChange.NotFound else subcategoriesOf(row.categoryId).restore(row.toRow())
    }

    /** F8: only without expenses; [waitingForUndo] counts as one, as in [delete]. */
    suspend fun deleteSubcategory(id: Long, waitingForUndo: Expense?): ItemChange = db.withWriteTransaction {
        val row = dao.subcategory(id)
        when {
            row == null -> ItemChange.NotFound
            !canDeleteItem(ListItem.Subcategory(id), expenseDao.countForSubcategory(id), waitingForUndo) ->
                ItemChange.HasExpenses
            else -> {
                dao.deleteSubcategory(id)
                subcategoriesOf(row.categoryId).renumber()
                ItemChange.Done
            }
        }
    }

    /** F7: the active subcategories of [categoryId] in their new order. False if the list changed meanwhile. */
    suspend fun reorderSubcategories(categoryId: Long, orderedIds: List<Long>): Boolean =
        db.withWriteTransaction { subcategoriesOf(categoryId).reorder(orderedIds) }
}

private fun CategoryEntity.toRow() = ListRow(id = id, name = name, position = position, archived = archived)

private fun SubcategoryEntity.toRow() = ListRow(id = id, name = name, position = position, archived = archived)

private fun CategoryEntity.toDomain() = Category(
    id = id,
    name = name,
    colorIndex = colorIndex,
    iconKey = iconKey,
    position = position,
    archived = archived,
)

private fun SubcategoryEntity.toDomain() = Subcategory(
    id = id,
    categoryId = categoryId,
    name = name,
    position = position,
    archived = archived,
)
